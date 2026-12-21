package dev.litefiles.data

import dev.litefiles.R
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.file.Files

/** What to do with items whose name is already taken in the destination. */
enum class OnClash {
    /** Files take the place of the old ones; folders are merged. */
    REPLACE,
    /** What's there stays; folders are merged, adding only what's missing. */
    SKIP,
    /** The new item gets a number: "name (1).ext". */
    KEEP_BOTH,
}

/** [created]: what now stands in the destination. [skipped]: files left where they were because their name was taken. */
data class TransferResult(val created: List<File>, val skipped: Int)

/**
 * Copies and moves files on the phone (network files go through [dev.litefiles.data.net.Remote]). The rules:
 *  - A file is written under a temporary name and gets its own once it's whole, so a copy that is cut off never
 *    looks finished, and never costs the file it was going to replace.
 *  - A move to another volume deletes the original only after its copy was flushed to disk and has the same size.
 *  - Only a file replaces a file. A file and a folder of the same name are both kept.
 */
object Transfer {
    private const val STAGE = ".pfm-unpack-"
    private const val DAY = 24 * 60 * 60 * 1000L

    /** The [sources] whose name is taken in [destDir]. Items already in that folder don't count. */
    fun clashes(sources: List<File>, destDir: File): List<File> =
        sources.filter { s -> s.exists() && File(destDir, s.name).let { it.exists() && !isSame(s, it) } }

    /**
     * Copy or move [sources] into [destDir], reporting to [Progress]. [onMoved] gets the old and new place of each
     * item as soon as it has moved; where folders are merged, of each item inside them.
     */
    fun run(
        sources: List<File>, destDir: File, move: Boolean, onClash: OnClash, onProgress: (String) -> Unit,
        onMoved: (File, File) -> Unit = { _, _ -> },
    ): TransferResult {
        val sizes = sources.associateWith { if (it.exists()) FileOps.measure(it) else 0L to 0 }
        Progress.plan(sizes.values.sumOf { it.first }, sizes.values.sumOf { it.second })
        val op = Op(move, onClash, onProgress, onMoved)
        val created = LinkedHashSet<File>()
        // Lowercase, because shared storage ignores case.
        val mine = HashSet<String>()
        for (src in sources) {
            val (bytes, count) = sizes.getValue(src)
            if (!src.exists()) continue
            if (src.isDirectory && FileOps.isInside(destDir, src)) throw OpException(R.string.err_inside_itself, src.name)
            if (move && src.parentFile?.canonicalPath == destDir.canonicalPath) { Progress.skip(bytes, count); continue }
            Progress.check()
            var target = File(destDir, src.name)
            // Keep both, whatever was chosen, when the "old" item is this one (a copy next to itself), holds this one,
            // or was put there a moment ago by this same operation (two picked files of one name).
            if (target.exists() && (onClash == OnClash.KEEP_BOTH || target.path.lowercase() in mine || FileOps.isInside(src, target) || isSame(src, target))) {
                target = FileOps.uniqueTarget(destDir, src.name)
            }
            mine += target.path.lowercase()
            op.put(src, target)?.let { created += it }
        }
        return TransferResult(created.toList(), op.skipped)
    }

    private class Op(val move: Boolean, val onClash: OnClash, val onProgress: (String) -> Unit, val onMoved: (File, File) -> Unit) {
        var skipped = 0

        /** Put [src] at [target]. Returns where it ended up, or null when it was skipped. */
        fun put(src: File, target: File): File? {
            Progress.check()
            if (!target.exists()) return putNew(src, target)
            if (src.isDirectory && target.isDirectory) return merge(src, target)
            if (onClash == OnClash.SKIP) {
                val (bytes, count) = FileOps.measure(src)
                Progress.skip(bytes, count)
                skipped += count.coerceAtLeast(1)
                return null
            }
            if (onClash == OnClash.REPLACE && src.isFile && target.isFile) return replace(src, target)
            return putNew(src, FileOps.uniqueTarget(target.parentFile!!, target.name))
        }

        private fun merge(src: File, target: File): File? {
            var any = false
            for (child in children(src, strict = true)) if (put(child, File(target, child.name)) != null) any = true
            // Not empty when something was skipped: then the folder stays with it.
            if (move && src.list()?.isEmpty() == true) src.delete()
            return if (any) target else null
        }

        private fun putNew(src: File, target: File): File {
            if (move) {
                val (bytes, count) = FileOps.measure(src)
                if (src.renameTo(target)) { Progress.skip(bytes, count); onMoved(src, target); return target }
            }
            try {
                copyTree(src, target)
                if (move) verify(src, target)
            } catch (e: Throwable) {
                // Don't leave half a copy behind (when moving, the original is still whole at this point).
                target.deleteRecursively()
                throw e
            }
            if (move && !src.deleteRecursively()) throw OpException(R.string.err_remove, src.name)
            if (move) onMoved(src, target)
            return target
        }

        private fun replace(src: File, target: File): File {
            // On one volume a rename takes the old file's place in a single step.
            val bytes = src.length()
            if (move && src.renameTo(target)) { Progress.skip(bytes, 1); onMoved(src, target); return target }
            val part = partFor(target)
            try {
                copyFile(src, part)
                verify(src, part)
                swapIn(part, target)
            } finally {
                part.delete()
            }
            if (move && !src.delete()) throw OpException(R.string.err_remove, src.name)
            if (move) onMoved(src, target)
            return target
        }

        private fun copyTree(src: File, target: File) {
            if (src.isDirectory) {
                if (!target.isDirectory && !target.mkdirs()) throw OpException(R.string.err_copy, src.name)
                children(src, strict = move).forEach { copyTree(it, File(target, it.name)) }
                if (move) target.setLastModified(src.lastModified())
            } else {
                val part = partFor(target)
                try {
                    copyFile(src, part)
                    if (!part.renameTo(target)) throw OpException(R.string.err_copy, src.name)
                } finally {
                    part.delete()
                }
            }
        }

        private fun copyFile(src: File, to: File) {
            onProgress(src.name)
            src.inputStream().use { i -> to.outputStream().use { o -> Progress.pump(i, o) } }
            // A copy is a new file: like copied folders, it gets the time it was made. Moves keep their date.
            if (move) to.setLastModified(src.lastModified())
        }

        /** What's in [dir]. [strict]: a folder that can't be read is an error, not an empty folder. */
        private fun children(dir: File, strict: Boolean): Array<File> =
            dir.listFiles() ?: if (strict) throw OpException(R.string.err_copy, dir.name) else emptyArray()
    }

    /** Make sure the copy of [src] at [copy] is on the disk and complete, before anything old is deleted. */
    private fun verify(src: File, copy: File) {
        Progress.check()
        if (src.isDirectory) {
            val files = src.listFiles() ?: throw OpException(R.string.err_copy_check, src.name)
            files.forEach { verify(it, File(copy, it.name)) }
        } else {
            val whole = try {
                RandomAccessFile(copy, "rw").use { it.fd.sync() }
                copy.length() == src.length()
            } catch (_: IOException) { false }
            if (!whole) throw OpException(R.string.err_copy_check, src.name)
        }
    }

    /** Give the finished [part] the name of [target], which is there already. The old file goes last. */
    private fun swapIn(part: File, target: File) {
        if (part.renameTo(target)) return
        // A file system that won't rename over a file: move the old one aside, and back if that fails.
        val old = partFor(target)
        if (!target.renameTo(old)) throw OpException(R.string.err_copy, target.name)
        if (!part.renameTo(target)) {
            old.renameTo(target)
            throw OpException(R.string.err_copy, target.name)
        }
        old.delete()
    }

    /** A hidden name next to [target]. Clean up knows .part files and removes any that a crash left behind. */
    private fun partFor(target: File) = File(target.parentFile, ".pfm-${System.nanoTime()}.part")

    private fun isSame(a: File, b: File) = try { Files.isSameFile(a.toPath(), b.toPath()) } catch (_: IOException) { false }

    // ---- extracting into a folder that already holds things ----

    /**
     * A hidden folder in [dest] to extract into first. The contents then move into place with [run], so a damaged
     * archive, a wrong password or Cancel touches nothing in [dest], and clashes are known before any file changes.
     */
    fun stage(dest: File): File {
        val now = System.currentTimeMillis()
        dest.listFiles()?.filter { it.isDirectory && it.name.startsWith(STAGE) && now - it.lastModified() > DAY }?.forEach { it.deleteRecursively() }
        val dir = File(dest, "$STAGE$now")
        if (!dir.mkdirs()) throw OpException(R.string.err_create_folder)
        return dir
    }
}
