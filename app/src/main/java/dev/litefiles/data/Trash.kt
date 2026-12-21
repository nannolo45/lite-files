package dev.litefiles.data

import dev.litefiles.R
import java.io.File
import java.io.IOException

data class TrashEntry(val id: String, val file: File, val originalPath: String, val deletedAt: Long)

/**
 * Recycle bin: deleted items are moved (renamed, so it is instant) into a hidden ".LiteFilesTrash"
 * folder on the same storage volume, with an index of where they came from.
 */
object Trash {
    private const val DIR = ".LiteFilesTrash"
    private const val INDEX = ".index"

    private fun trashDirFor(file: File, roots: List<File>): File {
        val root = roots.firstOrNull { file.absolutePath.startsWith(it.absolutePath + "/") } ?: roots.first()
        return File(root, DIR).apply {
            if (!exists()) { mkdirs(); File(this, ".nomedia").createNewFile() }
        }
    }

    fun dirs(roots: List<File>): List<File> = roots.map { File(it, DIR) }.filter { it.isDirectory }

    @Synchronized
    private fun readIndex(dir: File): MutableList<TrashEntry> {
        val f = File(dir, INDEX)
        if (!f.exists()) return mutableListOf()
        return f.readLines().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size < 3) null else TrashEntry(p[0], File(dir, p[0]), p[1], p[2].toLongOrNull() ?: 0L)
        }.filter { it.file.exists() }.toMutableList()
    }

    @Synchronized
    private fun writeIndex(dir: File, entries: List<TrashEntry>) {
        File(dir, INDEX).writeText(entries.joinToString("\n") { "${it.id}\t${it.originalPath}\t${it.deletedAt}" })
    }

    /** Move files to the trash. Returns how many were moved; [onMoved] gets each old and new place. */
    @Synchronized
    fun moveToTrash(files: List<File>, roots: List<File>, onMoved: (File, File) -> Unit = { _, _ -> }): Int {
        var n = 0
        for (f in files) {
            if (!f.exists()) continue
            if (f.absolutePath.contains("/$DIR")) { if (f.deleteRecursively()) n++; continue }
            val dir = trashDirFor(f, roots)
            val id = "${System.currentTimeMillis()}_${n}_${f.name}"
            val target = File(dir, id)
            if (!f.renameTo(target)) throw OpException(R.string.err_trash, f.name)
            val idx = readIndex(dir)
            idx += TrashEntry(id, target, f.absolutePath, System.currentTimeMillis())
            writeIndex(dir, idx)
            onMoved(f, target)
            n++
        }
        return n
    }

    fun list(roots: List<File>): List<TrashEntry> =
        dirs(roots).flatMap { readIndex(it) }.sortedByDescending { it.deletedAt }

    /** Total bytes held in the trash (folders counted at every level, cached by [FolderStats]). */
    suspend fun totalBytes(roots: List<File>): Long =
        list(roots).sumOf { e -> if (e.file.isDirectory) FolderStats.get(e.file).bytes else e.file.length() }

    fun entryFor(file: File, roots: List<File>): TrashEntry? = list(roots).firstOrNull { it.file == file }

    /** Put items back where they were (with a new name if something is in the way). */
    @Synchronized
    fun restore(files: List<File>, roots: List<File>): Int {
        var n = 0
        for (dir in dirs(roots)) {
            val idx = readIndex(dir)
            val (hit, keep) = idx.partition { e -> files.any { it == e.file } }
            for (e in hit) {
                val orig = File(e.originalPath)
                orig.parentFile?.mkdirs()
                val target = FileOps.uniqueTarget(orig.parentFile ?: dir.parentFile!!, orig.name)
                if (e.file.renameTo(target)) n++ else throw OpException(R.string.err_restore, orig.name)
            }
            writeIndex(dir, keep)
        }
        return n
    }

    @Synchronized
    fun deleteForever(files: List<File>, roots: List<File>): Int {
        var n = 0
        for (dir in dirs(roots)) {
            val idx = readIndex(dir)
            val (hit, keep) = idx.partition { e -> files.any { it == e.file } }
            hit.forEach { if (it.file.deleteRecursively()) n++ }
            writeIndex(dir, keep)
        }
        return n
    }

    fun empty(roots: List<File>): Int = deleteForever(list(roots).map { it.file }, roots)

    /** Delete items older than [days]. */
    fun purge(roots: List<File>, days: Int): Int {
        if (days <= 0) return 0
        val cutoff = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
        return deleteForever(list(roots).filter { it.deletedAt < cutoff }.map { it.file }, roots)
    }

}
