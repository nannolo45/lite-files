package dev.litefiles.data

import android.content.Context
import android.provider.MediaStore
import java.io.File

enum class Category(val label: String) {
    IMAGES("Images"), VIDEOS("Videos"), AUDIO("Audio"), DOCS("Docs"),
    DOWNLOADS("Downloads"), ARCHIVES("Archives"), APKS("APKs"), LARGE("Large files"),
}

/** Fast category and recent-file lookups through the system media index (no disk walk). */
object Library {
    private val docExt = listOf("pdf", "doc", "docx", "odt", "xls", "xlsx", "ods", "ppt", "pptx", "odp", "txt", "rtf", "epub", "csv", "md")
    private val archiveExt = listOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "zst")

    private fun extClause(exts: List<String>): Pair<String, List<String>> =
        exts.joinToString(" OR ") { "${MediaStore.Files.FileColumns.DATA} LIKE ?" } to exts.map { "%.$it" }

    fun query(context: Context, category: Category?, limit: Int = 2000): List<FileItem> {
        val c = MediaStore.Files.FileColumns
        val (sel, args) = when (category) {
            Category.IMAGES -> "${c.MEDIA_TYPE}=${c.MEDIA_TYPE_IMAGE}" to emptyList()
            Category.VIDEOS -> "${c.MEDIA_TYPE}=${c.MEDIA_TYPE_VIDEO}" to emptyList()
            Category.AUDIO -> "${c.MEDIA_TYPE}=${c.MEDIA_TYPE_AUDIO}" to emptyList()
            Category.DOCS -> extClause(docExt)
            Category.ARCHIVES -> extClause(archiveExt)
            Category.APKS -> extClause(listOf("apk", "apks", "xapk"))
            Category.LARGE -> "${c.SIZE} > ?" to listOf((100L * 1024 * 1024).toString())
            Category.DOWNLOADS, null -> "${c.SIZE} > 0" to emptyList()
        }
        val order = if (category == Category.LARGE) "${c.SIZE} DESC" else "${c.DATE_MODIFIED} DESC"
        val out = ArrayList<FileItem>()
        runCatching {
            context.contentResolver.query(
                MediaStore.Files.getContentUri("external"),
                arrayOf(c.DATA), "($sel) AND ${c.DATA} NOT LIKE '%/.%'", args.toTypedArray(), order,
            )?.use { cur ->
                while (cur.moveToNext() && out.size < limit) {
                    val path = cur.getString(0) ?: continue
                    val f = File(path)
                    if (f.isFile) out += FileOps.toItem(f)
                }
            }
        }
        return out
    }

    fun recent(context: Context, n: Int = 12): List<FileItem> = query(context, null, n)
}
