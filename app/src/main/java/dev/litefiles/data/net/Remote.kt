package dev.litefiles.data.net

import android.content.Context
import android.os.SystemClock
import dev.litefiles.R
import dev.litefiles.data.FileOps
import dev.litefiles.data.OpException
import dev.litefiles.data.Progress
import dev.litefiles.data.ProgressInput
import dev.litefiles.data.ProgressOutput
import java.io.Closeable
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap

/** One file or folder on a network location. [path] is relative to the connection's top folder and starts with "/". */
data class RemoteEntry(
    val name: String,
    val path: String,
    val isDir: Boolean,
    val size: Long,
    val modified: Long,
    val hidden: Boolean = name.startsWith("."),
)

/** The few operations PFM needs from a network file system. Paths are "/"-separated, relative to the connection. */
interface RemoteFs : Closeable {
    val alive: Boolean
    fun list(path: String): List<RemoteEntry>
    /** null when nothing is there. */
    fun stat(path: String): RemoteEntry?
    fun read(path: String, out: OutputStream)
    /** Up to [len] bytes from [offset] (fewer at the end of the file). For thumbnails without fetching whole files. */
    fun readRange(path: String, offset: Long, len: Int): ByteArray
    fun write(path: String, input: InputStream, size: Long)
    fun mkdir(path: String)
    fun delete(path: String, isDir: Boolean)
    fun rename(from: String, to: String)
    /** Total and free bytes where the server reports them, else null. */
    fun space(): Space? = null
}

data class Space(val total: Long, val free: Long)

/**
 * Network folders are shown in the normal browser as stand-in paths: /network/<connection id>/<path on the server>.
 * Nothing real lives there on the phone (the root folder isn't readable), so these never clash with real files.
 */
object NetPath {
    const val ROOT = "/network"
    fun isNet(f: File): Boolean = f.path == ROOT || f.path.startsWith("$ROOT/")
    fun of(connId: String, path: String): File = File("$ROOT/$connId" + if (path == "/" || path.isEmpty()) "" else path)
    fun connId(f: File): String? = if (!isNet(f)) null else f.path.removePrefix("$ROOT/").substringBefore('/').ifEmpty { null }
    fun path(f: File): String = f.path.removePrefix("$ROOT/").substringAfter('/', "").let { "/$it" }
}

/** How long to wait for a server to answer a new connection before saying it can't be reached. */
const val CONNECT_TIMEOUT_MS = 8_000

/** A message argument that names a connection step; the screen turns it into text. */
data class StageRef(val res: Int)

/** A connection step ([stage], a string resource) failed with [cause]. */
class StageException(val stage: Int, cause: Throwable) : IOException(cause.toString(), cause)

/** Thrown when an SFTP server's key differs from the one remembered. */
class HostKeyChanged(val fingerprint: String) : IOException("host key changed")

object Remote {
    private val open = HashMap<String, RemoteFs>()
    private val locks = HashMap<String, Any>()
    /** When each connection's main slot was last used (elapsed time). */
    private val used = ConcurrentHashMap<String, Long>()

    private fun lockFor(id: String): Any = synchronized(locks) { locks.getOrPut(id) { Any() } }

    fun join(dir: String, name: String): String = if (dir == "/" || dir.isEmpty()) "/$name" else "${dir.trimEnd('/')}/$name"
    fun parent(path: String): String = path.trimEnd('/').substringBeforeLast('/', "").ifEmpty { "/" }
    fun nameOf(path: String): String = path.trimEnd('/').substringAfterLast('/')

    private fun connect(ctx: Context, conn: NetConn): RemoteFs {
        val pw = NetStore.get(ctx).password(conn.id)
        return when (conn.proto) {
            NetProto.SMB -> SmbFs(conn, pw)
            NetProto.SFTP -> SftpFs(conn, pw) { fp -> NetStore.get(ctx).rememberHostKey(conn.id, fp) }
            NetProto.WEBDAV -> DavFs(conn, pw)
        }
    }

    /**
     * Run [block] on the connection's file system, connecting first if needed. One operation at a time per
     * connection. If the connection dropped, it reconnects once and tries again. [slot] opens a second,
     * independent connection to the same server (thumbnails use one so browsing never waits behind them).
     */
    fun <T> use(ctx: Context, conn: NetConn, slot: String = "", block: (RemoteFs) -> T): T {
        val key = if (slot.isEmpty()) conn.id else "${conn.id}#$slot"
        return synchronized(lockFor(key)) {
            val fs: RemoteFs = synchronized(open) { open[key] }?.takeIf { it.alive } ?: reconnect(ctx, conn, key)
            if (slot.isEmpty()) used[conn.id] = SystemClock.elapsedRealtime()
            try {
                explained { block(fs) }
            } catch (e: IOException) {
                if (fs.alive) throw e
                runCatching { fs.close() }
                val again = reconnect(ctx, conn, key)
                explained { block(again) }
            }
        }
    }

    /** Ids of the connections files were listed, read or changed on since [time] (elapsed time). */
    fun usedSince(time: Long): List<String> = used.filterValues { it >= time }.keys.toList()

    private fun reconnect(ctx: Context, conn: NetConn, key: String): RemoteFs {
        val fs = explained { connect(ctx, conn) }
        synchronized(open) { open.put(key, fs) }?.let { old -> runCatching { old.close() } }
        return fs
    }

    /** Drop a connection (and its extra slots), e.g. after its settings changed. */
    fun disconnect(id: String) {
        val gone = synchronized(open) { open.keys.filter { it == id || it.startsWith("$id#") }.mapNotNull { open.remove(it) } }
        if (gone.isNotEmpty()) Thread { gone.forEach { runCatching { it.close() } } }.start()
    }

    fun disconnectAll() = synchronized(open) { open.keys.map { it.substringBefore('#') }.toSet() }.forEach(::disconnect)

    /** Turn library errors into messages people can act on. */
    private inline fun <T> explained(block: () -> T): T = try {
        block()
    } catch (e: OpException) {
        throw e
    } catch (e: HostKeyChanged) {
        throw OpException(R.string.net_err_hostkey)
    } catch (e: UnknownHostException) {
        throw OpException(R.string.net_err_host)
    } catch (e: SocketTimeoutException) {
        throw OpException(R.string.net_err_unreachable)
    } catch (e: NoRouteToHostException) {
        throw OpException(R.string.net_err_unreachable)
    } catch (e: ConnectException) {
        throw OpException(if (e.message.orEmpty().contains("refused", true)) R.string.net_err_refused else R.string.net_err_unreachable)
    } catch (e: Exception) {
        val m = (e.message ?: "") + " " + (e.cause?.message ?: "") + " " + (e.cause?.javaClass?.simpleName ?: "")
        when {
            m.contains("SMB1NotSupported") || m.contains("SMBv1 is not supported") -> throw OpException(R.string.net_err_smb1)
            // Connected, then the server hung up without answering: a proxy in front of it (e.g. Tailscale in
            // a container on the NAS) or a server that refuses this phone.
            m.contains("EOF while reading") || m.contains("transport is disconnected") || m.contains("EOFException") ->
                throw OpException(R.string.net_err_closed, stageOf(e))
            e.cause is UnknownHostException || m.contains("UnknownHost") -> throw OpException(R.string.net_err_host)
            m.contains("unreachable", true) || m.contains("No route", true) || m.contains("NoRouteToHost") ||
                m.contains("socket is not established") || m.contains("SocketTimeout") || m.contains("connect timed out", true) ->
                throw OpException(R.string.net_err_unreachable)
            m.contains("LOGON_FAILURE") || m.contains("Auth fail", true) || m.contains("HTTP 401") -> throw OpException(R.string.net_err_auth)
            m.contains("BAD_NETWORK_NAME") -> throw OpException(R.string.net_err_share)
            m.contains("ACCESS_DENIED") || m.contains("HTTP 403") || m.contains("Permission denied", true) -> throw OpException(R.string.net_err_denied)
            m.contains("OBJECT_NAME_NOT_FOUND") || m.contains("OBJECT_PATH_NOT_FOUND") || m.contains("HTTP 404") || m.contains("No such file", true) -> throw OpException(R.string.net_err_missing)
            m.contains("OBJECT_NAME_COLLISION") || m.contains("HTTP 412") -> throw OpException(R.string.net_err_exists)
            m.contains("timeout", true) || m.contains("timed out", true) -> throw OpException(R.string.net_err_timeout)
            m.contains("Connection refused", true) -> throw OpException(R.string.net_err_refused)
            m.contains("cancelled") -> throw e as? IOException ?: IOException("cancelled", e)
            else -> {
                var root: Throwable = e
                while (root.cause != null && root.cause !== root) root = root.cause!!
                throw OpException(R.string.net_err_other, stageOf(e), root.message?.takeIf { it.isNotBlank() } ?: root.javaClass.simpleName)
            }
        }
    }

    /** The step a connection failed at, for messages (resolved to text by the screen). */
    private fun stageOf(e: Throwable): Any = (e as? StageException)?.stage?.let { StageRef(it) } ?: ""

    // ---- transfers ----

    /** A name in [dir] that isn't taken yet: "a.txt", then "a (1).txt", ... */
    fun uniqueName(fs: RemoteFs, dir: String, name: String): String {
        if (fs.stat(join(dir, name)) == null) return name
        val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
        val base = name.substring(0, dot); val ext = name.substring(dot)
        var i = 1
        while (fs.stat(join(dir, "$base ($i)$ext")) != null) i++
        return "$base ($i)$ext"
    }

    /** Copy [entry] (a file or a whole folder) from the network into the local folder [dest]. */
    fun download(fs: RemoteFs, entry: RemoteEntry, dest: File, onProgress: (String) -> Unit): File {
        val target = FileOps.uniqueTarget(dest, entry.name)
        try {
            fetch(fs, entry, target, onProgress)
        } catch (e: Throwable) {
            target.deleteRecursively() // no half-copied folders left behind
            throw e
        }
        return target
    }

    private fun fetch(fs: RemoteFs, entry: RemoteEntry, target: File, onProgress: (String) -> Unit) {
        if (Thread.currentThread().isInterrupted) throw IOException("cancelled")
        if (entry.isDir) {
            if (!target.isDirectory && !target.mkdirs()) throw OpException(R.string.err_create_folder)
            fs.list(entry.path).forEach { fetch(fs, it, File(target, it.name), onProgress) }
        } else {
            onProgress(entry.name)
            val part = File(target.parentFile, ".${target.name}.part")
            try {
                part.outputStream().use { fs.read(entry.path, ProgressOutput(it)) }
                if (!part.renameTo(target)) throw IOException("rename failed")
                if (entry.modified > 0) target.setLastModified(entry.modified)
            } finally {
                part.delete()
            }
        }
    }

    /** Copy a local file or folder into the network folder [dir]. Returns its new path. */
    fun upload(fs: RemoteFs, src: File, dir: String, onProgress: (String) -> Unit): String {
        val path = join(dir, uniqueName(fs, dir, src.name))
        try {
            send(fs, src, path, onProgress)
        } catch (e: Throwable) {
            // Take the half-sent copy away again, if the server still answers.
            runCatching { fs.stat(path)?.let { deleteTree(fs, it) } }
            throw e
        }
        return path
    }

    private fun send(fs: RemoteFs, src: File, path: String, onProgress: (String) -> Unit) {
        if (src.isDirectory) {
            fs.mkdir(path)
            src.listFiles()?.forEach { send(fs, it, join(path, it.name), onProgress) }
        } else {
            onProgress(src.name)
            src.inputStream().use { fs.write(path, ProgressInput(it), src.length()) }
        }
    }

    /** Upload from any stream (e.g. a file picked in another app). */
    fun uploadStream(fs: RemoteFs, input: InputStream, name: String, size: Long, dir: String): String {
        val path = join(dir, uniqueName(fs, dir, name))
        try {
            fs.write(path, ProgressInput(input), size)
        } catch (e: Throwable) {
            runCatching { fs.delete(path, false) }
            throw e
        }
        return path
    }

    /** Bytes and files under [entries], listing folders on the server. */
    fun measure(fs: RemoteFs, entries: List<RemoteEntry>): Pair<Long, Int> {
        var bytes = 0L; var count = 0
        fun walk(e: RemoteEntry) {
            Progress.check()
            if (e.isDir) fs.list(e.path).forEach(::walk) else { bytes += e.size.coerceAtLeast(0); count++ }
        }
        entries.forEach(::walk)
        return bytes to count
    }

    /**
     * Before a move deletes the original: is everything in [entry], on the server, also in [local] at the same size?
     * A size of 0 can mean that the server doesn't report it (WebDAV), so that isn't held against the copy.
     */
    fun checkDownload(fs: RemoteFs, entry: RemoteEntry, local: File) {
        Progress.check()
        if (entry.isDir) fs.list(entry.path).forEach { checkDownload(fs, it, File(local, it.name)) }
        else if (!local.isFile || (entry.size > 0 && local.length() != entry.size)) throw OpException(R.string.err_copy_check, entry.name)
    }

    /** The same for an upload: is all of [local] on the server at [path]? */
    fun checkUpload(fs: RemoteFs, local: File, path: String) {
        val there = fs.stat(path) ?: throw OpException(R.string.err_copy_check, local.name)
        checkUpload(fs, local, there)
    }

    private fun checkUpload(fs: RemoteFs, local: File, there: RemoteEntry) {
        Progress.check()
        if (local.isDirectory) {
            val names = fs.list(there.path).associateBy { it.name }
            val files = local.listFiles() ?: throw OpException(R.string.err_copy_check, local.name)
            files.forEach { f -> checkUpload(fs, f, names[f.name] ?: throw OpException(R.string.err_copy_check, f.name)) }
        } else if (there.isDir || (there.size > 0 && there.size != local.length())) throw OpException(R.string.err_copy_check, local.name)
    }

    fun deleteTree(fs: RemoteFs, entry: RemoteEntry) {
        if (entry.isDir) fs.list(entry.path).forEach { deleteTree(fs, it) }
        fs.delete(entry.path, entry.isDir)
    }

    /** Where opened network files are kept (deleted with "Clear downloaded copies" or by Android when space runs low). */
    fun cacheRoot(ctx: Context): File = File(ctx.cacheDir, "network")

    /** A local copy of a network file, for opening or sharing. Reused while the file hasn't changed. */
    fun cached(ctx: Context, fs: RemoteFs, connId: String, entry: RemoteEntry, onProgress: (String) -> Unit): File {
        val f = File(File(cacheRoot(ctx), connId), entry.path.trimStart('/'))
        if (f.isFile && f.length() == entry.size && (entry.modified <= 0 || f.lastModified() == entry.modified)) return f
        f.parentFile?.mkdirs()
        f.delete()
        fetch(fs, entry, f, onProgress)
        return f
    }

    fun cacheSize(ctx: Context): Long = cacheRoot(ctx).walkBottomUp().filter { it.isFile }.sumOf { it.length() }
    fun clearCache(ctx: Context) { cacheRoot(ctx).deleteRecursively() }
}

/** Counts bytes as they pass, so long transfers can be cancelled between chunks. */
internal class CountingInput(input: InputStream) : FilterInputStream(input) {
    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (Thread.currentThread().isInterrupted) throw IOException("cancelled")
        return super.read(b, off, len)
    }
}

/** Read until [len] bytes or the end of the stream. */
internal fun InputStream.readUpTo(len: Int): ByteArray {
    val buf = ByteArray(len)
    var got = 0
    while (got < len) {
        val n = read(buf, got, len - got)
        if (n < 0) break
        got += n
    }
    return if (got == len) buf else buf.copyOf(got)
}

internal fun InputStream.skipFully(n: Long) {
    var left = n
    while (left > 0) {
        val s = skip(left)
        if (s <= 0) { if (read() < 0) return; left-- } else left -= s
    }
}
