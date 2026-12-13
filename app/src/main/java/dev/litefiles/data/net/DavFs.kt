package dev.litefiles.data.net

import android.util.Xml
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSink
import okio.source
import org.xmlpull.v1.XmlPullParser
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** WebDAV (Nextcloud, Synology/QNAP WebDAV, many NAS web shares) over OkHttp. Basic authentication. */
class DavFs(conn: NetConn, password: String) : RemoteFs {
    private val auth: String? = if (conn.user.isBlank()) null else Credentials.basic(conn.user.trim(), password)
    private val client = OkHttpClient.Builder()
        .connectTimeout(CONNECT_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
    private val base: HttpUrl = HttpUrl.Builder()
        .scheme(if (conn.secure) "https" else "http")
        .host(conn.host.trim())
        .port(conn.portOrDefault)
        .apply { conn.path.trim('/').split('/').filter { it.isNotEmpty() }.forEach { addPathSegment(it) } }
        .build()
    private val basePath: String = base.pathSegments.filter { it.isNotEmpty() }.joinToString("/", prefix = "/").trimEnd('/')

    private val propBody = """<?xml version="1.0" encoding="utf-8"?><d:propfind xmlns:d="DAV:"><d:prop><d:resourcetype/><d:getcontentlength/><d:getlastmodified/></d:prop></d:propfind>"""
        .toRequestBody("application/xml; charset=utf-8".toMediaType())

    @Volatile private var ok = true

    init {
        // Check address and password now, so a wrong one shows up when connecting rather than on the first list.
        propfind("/", 0).close()
    }

    private fun url(path: String, dir: Boolean = false): HttpUrl = base.newBuilder().apply {
        path.trim('/').split('/').filter { it.isNotEmpty() }.forEach { addPathSegment(it) }
        if (dir) addPathSegment("")
    }.build()

    private fun req(u: HttpUrl) = Request.Builder().url(u).apply { auth?.let { header("Authorization", it) } }

    private fun call(r: Request): Response {
        val resp = try {
            client.newCall(r).execute()
        } catch (e: IOException) {
            ok = false; throw e
        }
        if (!resp.isSuccessful) {
            resp.close()
            throw IOException("HTTP ${resp.code}")
        }
        return resp
    }

    private fun propfind(path: String, depth: Int): Response =
        call(req(url(path, dir = depth > 0)).method("PROPFIND", propBody).header("Depth", depth.toString()).build())

    override val alive: Boolean get() = ok

    /** RFC 4331 quota properties; many servers leave them out, then there is nothing to show. */
    override fun space(): Space? {
        val body = """<?xml version="1.0" encoding="utf-8"?><d:propfind xmlns:d="DAV:"><d:prop><d:quota-available-bytes/><d:quota-used-bytes/></d:prop></d:propfind>"""
            .toRequestBody("application/xml; charset=utf-8".toMediaType())
        return call(req(url("/", dir = true)).method("PROPFIND", body).header("Depth", "0").build()).use { r ->
            val p = Xml.newPullParser()
            p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
            p.setInput(r.body!!.byteStream(), null)
            var free = -1L; var used = -1L
            val text = StringBuilder()
            while (true) {
                when (p.next()) {
                    XmlPullParser.END_DOCUMENT -> break
                    XmlPullParser.START_TAG -> text.setLength(0)
                    XmlPullParser.TEXT -> text.append(p.text)
                    XmlPullParser.END_TAG -> when (p.name) {
                        "quota-available-bytes" -> if (free < 0) free = text.toString().trim().toLongOrNull() ?: -1
                        "quota-used-bytes" -> if (used < 0) used = text.toString().trim().toLongOrNull() ?: -1
                    }
                }
            }
            if (free < 0 || used < 0 || free + used <= 0) null else Space(free + used, free)
        }
    }

    override fun list(path: String): List<RemoteEntry> {
        val self = (basePath + "/" + path.trim('/')).trimEnd('/')
        return propfind(path, 1).use { r -> parse(r.body!!.byteStream()) }
            .filter { it.first.trimEnd('/') != self && it.first.trimEnd('/').isNotEmpty() }
            .map { (href, e) ->
                val name = href.trimEnd('/').substringAfterLast('/')
                e.copy(name = name, path = Remote.join(path, name), hidden = name.startsWith("."))
            }
    }

    override fun stat(path: String): RemoteEntry? = try {
        propfind(path, 0).use { r -> parse(r.body!!.byteStream()) }.firstOrNull()?.second
            ?.copy(name = Remote.nameOf(path), path = path)
    } catch (e: IOException) {
        if (e.message == "HTTP 404") null else throw e
    }

    override fun read(path: String, out: OutputStream) {
        call(req(url(path)).get().build()).use { r -> CountingInput(r.body!!.byteStream()).use { it.copyTo(out, 128 * 1024) } }
    }

    override fun readRange(path: String, offset: Long, len: Int): ByteArray =
        call(req(url(path)).header("Range", "bytes=$offset-${offset + len - 1}").get().build()).use { r ->
            r.body!!.byteStream().use { input ->
                // A server that ignores Range sends the whole file: skip to the part asked for.
                if (r.code != 206 && offset > 0) input.skipFully(offset)
                input.readUpTo(len)
            }
        }

    override fun write(path: String, input: InputStream, size: Long) {
        val body = object : RequestBody() {
            override fun contentType() = "application/octet-stream".toMediaType()
            override fun contentLength() = size
            override fun writeTo(sink: BufferedSink) { sink.writeAll(CountingInput(input).source()) }
        }
        call(req(url(path)).put(body).build()).close()
    }

    override fun mkdir(path: String) = call(req(url(path, dir = true)).method("MKCOL", null).build()).close()

    override fun delete(path: String, isDir: Boolean) = call(req(url(path, isDir)).delete().build()).close()

    override fun rename(from: String, to: String) {
        val dir = stat(from)?.isDir == true
        call(req(url(from, dir)).method("MOVE", null).header("Destination", url(to, dir).toString()).header("Overwrite", "F").build()).close()
    }

    override fun close() {
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    /** (decoded href path, entry) for each <response> in a multistatus answer. */
    private fun parse(input: InputStream): List<Pair<String, RemoteEntry>> {
        val p = Xml.newPullParser()
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        p.setInput(input, null)
        val out = ArrayList<Pair<String, RemoteEntry>>()
        var href = ""; var dir = false; var size = 0L; var mod = 0L
        var text = StringBuilder()
        while (true) {
            when (p.next()) {
                XmlPullParser.END_DOCUMENT -> break
                XmlPullParser.START_TAG -> {
                    text = StringBuilder()
                    when (p.name) {
                        "response" -> { href = ""; dir = false; size = 0; mod = 0 }
                        "collection" -> dir = true
                    }
                }
                XmlPullParser.TEXT -> text.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "href" -> href = decodeHref(text.toString().trim())
                    "getcontentlength" -> size = text.toString().trim().toLongOrNull() ?: 0
                    "getlastmodified" -> mod = parseDate(text.toString().trim())
                    "response" -> out += href to RemoteEntry("", "", dir, size, mod)
                }
            }
        }
        return out
    }

    private fun decodeHref(h: String): String {
        val path = if (h.startsWith("http://") || h.startsWith("https://")) h.substringAfter("://").let { r -> "/" + r.substringAfter('/', "") } else h
        return runCatching { URLDecoder.decode(path.replace("+", "%2B"), "UTF-8") }.getOrDefault(path)
    }

    private fun parseDate(s: String): Long = runCatching {
        SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).apply { timeZone = TimeZone.getTimeZone("GMT") }.parse(s)?.time ?: 0L
    }.getOrDefault(0L)
}
