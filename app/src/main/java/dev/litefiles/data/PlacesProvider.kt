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
import dev.litefiles.R
import java.io.File
import java.io.FileNotFoundException

/**
 * Shows "Lite Files" as a location inside Android's own file picker (the "save to" / "choose folder"
 * screen other apps open). Its top level lists your bookmarks and common folders; below that it is
 * just the real file system.
 */
class PlacesProvider : DocumentsProvider() {
    companion object {
        const val AUTHORITY = "dev.litefiles.places"
        private const val ROOT_ID = "litefiles"
        private const val PLACES = "places"
        private const val PREFIX = "f:"

        /** Document id of a real folder or file: "f:" + its absolute path. */
        fun idOf(f: File) = PREFIX + f.absolutePath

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
        } else addRow(c, fileOf(documentId))
        return c
    }

    override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): Cursor {
        val c = MatrixCursor(projection ?: DOC_COLS)
        if (parentDocumentId == PLACES) {
            places().forEach { (f, title) -> addRow(c, f, title ?: f.name) }
        } else {
            val dir = fileOf(parentDocumentId)
            dir.listFiles()?.filter { !it.name.startsWith(".") }?.forEach { addRow(c, it) }
            c.setNotificationUri(context!!.contentResolver, DocumentsContract.buildChildDocumentsUri(AUTHORITY, parentDocumentId))
        }
        return c
    }

    override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor {
        val f = fileOf(documentId)
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.parseMode(mode))
    }

    override fun createDocument(parentDocumentId: String, mimeType: String, displayName: String): String {
        val parent = fileOf(parentDocumentId)
        val target = FileOps.uniqueTarget(parent, displayName)
        val ok = if (mimeType == Document.MIME_TYPE_DIR) target.mkdirs() else target.createNewFile()
        if (!ok) throw FileNotFoundException("Couldn't create $displayName")
        notifyChildren(parentDocumentId)
        return idOf(target)
    }

    override fun deleteDocument(documentId: String) {
        val f = fileOf(documentId)
        if (!f.deleteRecursively()) throw FileNotFoundException("Couldn't delete ${f.name}")
        f.parentFile?.let { notifyChildren(idOf(it)) }
    }

    override fun renameDocument(documentId: String, displayName: String): String {
        val f = fileOf(documentId)
        val target = FileOps.rename(f, displayName)
        f.parentFile?.let { notifyChildren(idOf(it)) }
        return idOf(target)
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean {
        if (parentDocumentId == PLACES) return documentId.startsWith(PREFIX)
        if (!documentId.startsWith(PREFIX)) return false
        val p = fileOf(parentDocumentId).absolutePath
        val d = fileOf(documentId).absolutePath
        return d.startsWith("$p/")
    }

    override fun getDocumentType(documentId: String): String =
        if (documentId == PLACES) Document.MIME_TYPE_DIR else mime(fileOf(documentId))

    private fun notifyChildren(parentId: String) {
        context?.contentResolver?.notifyChange(DocumentsContract.buildChildDocumentsUri(AUTHORITY, parentId), null)
    }
}
