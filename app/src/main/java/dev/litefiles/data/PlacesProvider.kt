package dev.litefiles.data

import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import android.webkit.MimeTypeMap
import android.os.Handler
import android.os.HandlerThread
import android.os.ProxyFileDescriptorCallback
import android.os.storage.StorageManager
import android.system.ErrnoException
import android.system.OsConstants
import dev.litefiles.R
import dev.litefiles.data.net.NetConn
import dev.litefiles.data.net.NetStore
import dev.litefiles.data.net.Remote
import dev.litefiles.data.net.RemoteEntry
import java.io.File
import java.io.FileNotFoundException

/**
 * Shows "Lite Files" as a location inside Android's own file picker (the "save to" / "choose folder"
 * screen other apps open). Its top level lists your bookmarks and common folders; below that it is
 * just the real file system. Network locations (SMB, SFTP, WebDAV) are listed there too, read piece by piece on demand
 * (document ids "n:<connection id>:<path on the server>"), so another app can use a NAS folder in place.
 */
class PlacesProvider : DocumentsProvider() {
    companion object {
        const val AUTHORITY = "dev.litefiles.places"
        private const val ROOT_ID = "litefiles"
        private const val PLACES = "places"
        private const val PREFIX = "f:"

        /** Document id of a real folder or file: "f:" + its absolute path. */
        fun idOf(f: File) = PREFIX + f.absolutePath

        private const val NET = "n:"
        /** Document id of a network folder or file: "n:<connection id>:<path on the server>". */
        fun netIdOf(connId: String, path: String) = "$NET$connId:${path.ifEmpty { "/" }}"

        /** Bytes fetched per network read; a RAW's header and its embedded preview usually fit in the first one. */
        private const val BLOCK = 1 shl 20

        private val io: Handler by lazy { Handler(HandlerThread("pfm-provider-io").apply { start() }.looper) }

        private val ROOT_COLS = arrayOf(
            Root.COLUMN_ROOT_ID, Root.COLUMN_DOCUMENT_ID, Root.COLUMN_TITLE, Root.COLUMN_SUMMARY,
            Root.COLUMN_FLAGS, Root.COLUMN_ICON, Root.COLUMN_AVAILABLE_BYTES, Root.COLUMN_MIME_TYPES,
        )
        private val DOC_COLS = arrayOf(
            Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE,
            Document.COLUMN_FLAGS, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED,
        )
    }

    override fun onCreate(): Boolean = true

    private data class NetRef(val conn: NetConn, val path: String)

    private fun netOf(id: String): NetRef {
        val rest = id.removePrefix(NET)
        val conn = NetStore.get(context!!).get(rest.substringBefore(':')) ?: throw FileNotFoundException(id)
        return NetRef(conn, rest.substringAfter(':', "/").ifEmpty { "/" })
    }

    private fun <T> net(ref: NetRef, block: (dev.litefiles.data.net.RemoteFs) -> T): T =
        try { Remote.use(context!!, ref.conn, "provider", block) } catch (e: FileNotFoundException) { throw e } catch (e: Exception) { throw FileNotFoundException(e.message ?: "network error") }

    private fun mimeOfName(name: String): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()) ?: "application/octet-stream"

    private fun addNetRow(c: MatrixCursor, connId: String, e: RemoteEntry, title: String? = null) {
        val flags = if (e.isDir) Document.FLAG_DIR_SUPPORTS_CREATE
        else Document.FLAG_SUPPORTS_WRITE or Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_RENAME
        c.newRow()
            .add(Document.COLUMN_DOCUMENT_ID, netIdOf(connId, e.path))
            .add(Document.COLUMN_DISPLAY_NAME, title ?: e.name)
            .add(Document.COLUMN_MIME_TYPE, if (e.isDir) Document.MIME_TYPE_DIR else mimeOfName(e.name))
            .add(Document.COLUMN_FLAGS, flags)
            .add(Document.COLUMN_SIZE, if (e.isDir) null else e.size)
            .add(Document.COLUMN_LAST_MODIFIED, e.modified.takeIf { it > 0 })
    }

    private fun fileOf(id: String): File {
        if (!id.startsWith(PREFIX)) throw FileNotFoundException(id)
        return File(id.removePrefix(PREFIX))
    }

    private fun mime(f: File): String =
        if (f.isDirectory) Document.MIME_TYPE_DIR
        else MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "application/octet-stream"

    /** Top-level places: storage, bookmarks, then common folders that exist. */
    private fun places(): List<Pair<File, String?>> {
        val ctx = context ?: return emptyList()
        val ext = Environment.getExternalStorageDirectory()
        val out = LinkedHashMap<String, Pair<File, String?>>()
        out[ext.absolutePath] = ext to ctx.getString(R.string.storage_internal)
        SettingsStore.get(ctx).state.value.bookmarks.map(::File).filter { it.isDirectory }.forEach { out.putIfAbsent(it.absolutePath, it to null) }
        listOf(Environment.DIRECTORY_DOWNLOADS, Environment.DIRECTORY_DOCUMENTS, "DCIM", Environment.DIRECTORY_PICTURES, Environment.DIRECTORY_MUSIC, Environment.DIRECTORY_MOVIES)
            .map { File(ext, it) }.filter { it.isDirectory }.forEach { out.putIfAbsent(it.absolutePath, it to null) }
        return out.values.toList()
    }

    override fun queryRoots(projection: Array<out String>?): Cursor {
        val ctx = context!!
        val c = MatrixCursor(projection ?: ROOT_COLS)
        val free = runCatching { StatFs(Environment.getExternalStorageDirectory().absolutePath).availableBytes }.getOrDefault(0L)
        c.newRow()
            .add(Root.COLUMN_ROOT_ID, ROOT_ID)
            .add(Root.COLUMN_DOCUMENT_ID, PLACES)
            .add(Root.COLUMN_TITLE, ctx.getString(R.string.app_name))
            .add(Root.COLUMN_SUMMARY, ctx.getString(R.string.section_bookmarks))
            .add(Root.COLUMN_FLAGS, Root.FLAG_SUPPORTS_CREATE or Root.FLAG_SUPPORTS_IS_CHILD or Root.FLAG_LOCAL_ONLY)
            .add(Root.COLUMN_ICON, R.mipmap.ic_launcher)
            .add(Root.COLUMN_AVAILABLE_BYTES, free)
            .add(Root.COLUMN_MIME_TYPES, "*/*")
        return c
    }

    private fun addRow(c: MatrixCursor, f: File, title: String? = null) {
        var flags = 0
        if (f.isDirectory) {
            if (f.canWrite()) flags = flags or Document.FLAG_DIR_SUPPORTS_CREATE
        } else if (f.canWrite()) flags = flags or Document.FLAG_SUPPORTS_WRITE
        if (f.canWrite() && title == null) flags = flags or Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_RENAME
        c.newRow()
            .add(Document.COLUMN_DOCUMENT_ID, idOf(f))
            .add(Document.COLUMN_DISPLAY_NAME, title ?: f.name)
            .add(Document.COLUMN_MIME_TYPE, mime(f))
            .add(Document.COLUMN_FLAGS, flags)
            .add(Document.COLUMN_SIZE, if (f.isFile) f.length() else null)
            .add(Document.COLUMN_LAST_MODIFIED, f.lastModified())
    }

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        val c = MatrixCursor(projection ?: DOC_COLS)
        if (documentId == PLACES) {
            c.newRow()
                .add(Document.COLUMN_DOCUMENT_ID, PLACES)
                .add(Document.COLUMN_DISPLAY_NAME, context!!.getString(R.string.app_name))
                .add(Document.COLUMN_MIME_TYPE, Document.MIME_TYPE_DIR)
                .add(Document.COLUMN_FLAGS, 0)
        } else if (documentId.startsWith(NET)) {
            val ref = netOf(documentId)
            val e = if (ref.path == "/") RemoteEntry(ref.conn.title, "/", true, 0, 0)
            else net(ref) { it.stat(ref.path) } ?: throw FileNotFoundException(documentId)
            addNetRow(c, ref.conn.id, e, if (ref.path == "/") ref.conn.title else null)
        } else addRow(c, fileOf(documentId))
        return c
    }

    override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): Cursor {
        val c = MatrixCursor(projection ?: DOC_COLS)
        if (parentDocumentId == PLACES) {
            places().forEach { (f, title) -> addRow(c, f, title ?: f.name) }
            // network locations, after the phone's folders
            NetStore.get(context!!).conns.value.forEach { conn -> addNetRow(c, conn.id, RemoteEntry(conn.title, "/", true, 0, 0), conn.title) }
        } else if (parentDocumentId.startsWith(NET)) {
            val ref = netOf(parentDocumentId)
            net(ref) { it.list(ref.path) }.filter { !it.hidden }.forEach { addNetRow(c, ref.conn.id, it) }
        } else {
            val dir = fileOf(parentDocumentId)
            dir.listFiles()?.filter { !it.name.startsWith(".") }?.forEach { addRow(c, it) }
            c.setNotificationUri(context!!.contentResolver, DocumentsContract.buildChildDocumentsUri(AUTHORITY, parentDocumentId))
        }
        return c
    }

    override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor {
        if (documentId.startsWith(NET)) return openNet(netOf(documentId), mode)
        val f = fileOf(documentId)
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.parseMode(mode))
    }

    /**
     * A network file for another app. Reading: a seekable descriptor that fetches [BLOCK]-sized pieces as they are asked
     * for (a RAW's thumbnail needs only its start). Writing ("w", "wt", "rw", ...): a local temporary copy, sent to the
     * server when the app closes it.
     */
    private fun openNet(ref: NetRef, mode: String): ParcelFileDescriptor {
        val ctx = context!!
        if (mode == "r") {
            val size = net(ref) { it.stat(ref.path) }?.takeIf { !it.isDir }?.size ?: throw FileNotFoundException(ref.path)
            val sm = ctx.getSystemService(StorageManager::class.java)
            return sm.openProxyFileDescriptor(ParcelFileDescriptor.MODE_READ_ONLY, object : ProxyFileDescriptorCallback() {
                private var blockAt = -1L
                private var block = ByteArray(0)
                override fun onGetSize(): Long = size
                override fun onRead(offset: Long, len: Int, data: ByteArray): Int {
                    var done = 0
                    while (done < len && offset + done < size) {
                        val at = offset + done
                        val start = at - at % BLOCK
                        if (start != blockAt) {
                            block = try { Remote.use(ctx, ref.conn, "provider") { it.readRange(ref.path, start, BLOCK) } } catch (e: Exception) { throw ErrnoException("read", OsConstants.EIO) }
                            blockAt = start
                        }
                        val inBlock = (at - start).toInt()
                        if (inBlock >= block.size) break
                        val n = minOf(len - done, block.size - inBlock)
                        System.arraycopy(block, inBlock, data, done, n)
                        done += n
                    }
                    return done
                }
                override fun onRelease() { block = ByteArray(0) }
            }, io)
        }
        val tmp = File(File(ctx.cacheDir, "provider-writes").apply { mkdirs() }, java.util.UUID.randomUUID().toString())
        val keep = !mode.contains('t') && mode != "w"
        if (keep) runCatching { net(ref) { fs -> tmp.outputStream().use { fs.read(ref.path, it) } } }
        return ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.parseMode(mode) or ParcelFileDescriptor.MODE_CREATE, io) { e ->
            try {
                if (e == null) net(ref) { fs -> tmp.inputStream().use { fs.write(ref.path, it, tmp.length()) } }
                notifyChildren(netIdOf(ref.conn.id, Remote.parent(ref.path)))
            } finally { tmp.delete() }
        }
    }

    override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String {
        if (parentDocumentId.startsWith(NET)) {
            val ref = netOf(parentDocumentId)
            val path = net(ref) { fs ->
                val p = Remote.join(ref.path, Remote.uniqueName(fs, ref.path, displayName))
                if (mimeType == Document.MIME_TYPE_DIR) fs.mkdir(p) else fs.write(p, ByteArray(0).inputStream(), 0)
                p
            }
            notifyChildren(parentDocumentId)
            return netIdOf(ref.conn.id, path)
        }
        val parent = fileOf(parentDocumentId)
        val target = FileOps.uniqueTarget(parent, displayName)
        val ok = if (mimeType == Document.MIME_TYPE_DIR) target.mkdirs() else target.createNewFile()
        if (!ok) throw FileNotFoundException("Couldn't create $displayName")
        notifyChildren(parentDocumentId)
        return idOf(target)
    }

    override fun deleteDocument(documentId: String) {
        if (documentId.startsWith(NET)) {
            val ref = netOf(documentId)
            net(ref) { fs -> fs.stat(ref.path)?.let { Remote.deleteTree(fs, it) } }
            notifyChildren(netIdOf(ref.conn.id, Remote.parent(ref.path)))
            return
        }
        val f = fileOf(documentId)
        if (!f.deleteRecursively()) throw FileNotFoundException("Couldn't delete ${f.name}")
        f.parentFile?.let { notifyChildren(idOf(it)) }
    }

    override fun renameDocument(documentId: String, displayName: String): String {
        if (documentId.startsWith(NET)) {
            val ref = netOf(documentId)
            val to = Remote.join(Remote.parent(ref.path), displayName)
            net(ref) { it.rename(ref.path, to) }
            notifyChildren(netIdOf(ref.conn.id, Remote.parent(ref.path)))
            return netIdOf(ref.conn.id, to)
        }
        val f = fileOf(documentId)
        val target = FileOps.rename(f, displayName)
        f.parentFile?.let { notifyChildren(idOf(it)) }
        return idOf(target)
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean {
        if (parentDocumentId == PLACES) return documentId.startsWith(PREFIX) || documentId.startsWith(NET)
        if (parentDocumentId.startsWith(NET)) {
            if (!documentId.startsWith(NET)) return false
            val p = netOf(parentDocumentId); val d = netOf(documentId)
            return p.conn.id == d.conn.id && (p.path == "/" || d.path.startsWith(p.path.trimEnd('/') + "/"))
        }
        if (!documentId.startsWith(PREFIX)) return false
        val p = fileOf(parentDocumentId).absolutePath
        val d = fileOf(documentId).absolutePath
        return d.startsWith("$p/")
    }

    override fun getDocumentType(documentId: String): String =
        if (documentId == PLACES) Document.MIME_TYPE_DIR
        else if (documentId.startsWith(NET)) netOf(documentId).let { r -> if (r.path == "/") Document.MIME_TYPE_DIR else net(r) { it.stat(r.path) }?.let { e -> if (e.isDir) Document.MIME_TYPE_DIR else mimeOfName(e.name) } ?: throw FileNotFoundException(documentId) }
        else mime(fileOf(documentId))

    private fun notifyChildren(parentId: String) {
        context?.contentResolver?.notifyChange(DocumentsContract.buildChildDocumentsUri(AUTHORITY, parentId), null)
    }
}
