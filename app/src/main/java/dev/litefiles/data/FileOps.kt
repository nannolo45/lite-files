package dev.litefiles.data

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import android.os.StatFs
import android.webkit.MimeTypeMap
import androidx.annotation.StringRes
import dev.litefiles.R
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class FileItem(
    val file: File,
    val name: String,
    val isDir: Boolean,
    val size: Long,
    val lastModified: Long,
    val childCount: Int,
    val hidden: Boolean,
    /** Extra line shown under the name (e.g. where a trashed file came from). */
    val note: String? = null,
) {
    val path: String get() = file.absolutePath
    val extension: String get() = if (isDir) "" else name.substringAfterLast('.', "").lowercase(Locale.ROOT)
}

/** A failure with a translatable message. */
class OpException(@StringRes val res: Int, vararg val args: Any) : IOException()

data class StorageRoot(val label: String, val dir: File, val total: Long, val free: Long)

enum class FileKind { FOLDER, IMAGE, VIDEO, AUDIO, PDF, ARCHIVE, APK, TEXT, DOC, OTHER }

object FileOps {

    fun list(dir: File, s: Settings): List<FileItem> {
        val files = dir.listFiles() ?: return emptyList()
        return files.asSequence()
            .filter { s.showHidden || !it.name.startsWith(".") }
            .map { toItem(it) }
            .toList()
            .sortedWith(comparator(s.sortFor(dir.absolutePath), s.foldersFirst))
    }

    fun toItem(f: File): FileItem {
        val dir = f.isDirectory
        return FileItem(
            file = f,
            name = f.name,
            isDir = dir,
            size = if (dir) 0L else f.length(),
            lastModified = f.lastModified(),
            childCount = if (dir) (f.list()?.size ?: 0) else 0,
            hidden = f.name.startsWith("."),
        )
    }

    /**
     * Chained comparator: rule 1, ties broken by rule 2, and so on.
     * - Names compare "naturally" (file2 before file10) and ignore case.
     * - Size and type keep folders together (folders have no byte size or extension): folders come first,
     *   in either direction, ordered among themselves by item count (size) or name (type).
     * - Name, then full path, always break remaining ties, so the order never changes between refreshes.
     */
    /** [folderBytes]: compare folders by their size in bytes, mixed with files (Clean up lists). */
    fun comparator(chain: List<SortRule>, foldersFirst: Boolean, folderBytes: Boolean = false): Comparator<FileItem> {
        val nameCmp = Comparator<FileItem> { a, b -> naturalCompare(a.name, b.name) }
        var cmp: Comparator<FileItem> = if (foldersFirst) compareBy { !it.isDir } else Comparator { _, _ -> 0 }
        for (rule in chain) {
            val dir = if (rule.asc) 1 else -1
            val base: Comparator<FileItem> = when (rule.by) {
                SortBy.NAME -> Comparator { a, b -> dir * naturalCompare(a.name, b.name) }
                SortBy.DATE -> Comparator { a, b -> dir * a.lastModified.compareTo(b.lastModified) }
                SortBy.SIZE -> Comparator { a, b ->
                    when {
                        folderBytes -> dir * a.size.compareTo(b.size)
                        a.isDir != b.isDir -> if (a.isDir) -1 else 1
                        a.isDir -> dir * a.childCount.compareTo(b.childCount)
                        else -> dir * a.size.compareTo(b.size)
                    }
                }
                SortBy.TYPE -> Comparator { a, b ->
                    when {
                        a.isDir != b.isDir -> if (a.isDir) -1 else 1
                        else -> dir * a.extension.compareTo(b.extension)
                    }
                }
            }
            cmp = cmp.then(base)
        }
        return cmp.then(nameCmp).then(compareBy { it.path })
    }

    /** Case-insensitive compare that reads runs of digits as numbers: "IMG_2" < "IMG_10". */
    fun naturalCompare(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a[i]
            val cb = b[j]
            if (ca.isDigit() && cb.isDigit()) {
                val si = i; val sj = j
                while (i < a.length && a[i].isDigit()) i++
                while (j < b.length && b[j].isDigit()) j++
                val na = a.substring(si, i).trimStart('0')
                val nb = b.substring(sj, j).trimStart('0')
                if (na.length != nb.length) return na.length.compareTo(nb.length)
                val c = na.compareTo(nb)
                if (c != 0) return c
            } else {
                val c = ca.lowercaseChar().compareTo(cb.lowercaseChar())
                if (c != 0) return c
                i++; j++
            }
        }
        val rest = (a.length - i).compareTo(b.length - j)
        return if (rest != 0) rest else a.compareTo(b)
    }

    fun search(root: File, query: String, showHidden: Boolean, limit: Int = 1000, isActive: () -> Boolean): List<FileItem> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return emptyList()
        val out = ArrayList<FileItem>()
        root.walkTopDown()
            .onEnter { d -> d == root || (isActive() && (showHidden || !d.name.startsWith("."))) }
            .forEach { f ->
                if (!isActive() || out.size >= limit) return out
                if (f != root && (showHidden || !f.name.startsWith(".")) &&
                    f.name.lowercase(Locale.ROOT).contains(q)
                ) out += toItem(f)
            }
        return out
    }

    /** Returns a non-clashing destination like "name (1).ext". */
    fun uniqueTarget(destDir: File, name: String): File {
        var target = File(destDir, name)
        if (!target.exists()) return target
        val dot = name.lastIndexOf('.')
        val (base, ext) = if (dot > 0) name.substring(0, dot) to name.substring(dot) else name to ""
        var i = 1
        while (target.exists()) target = File(destDir, "$base ($i)$ext").also { i++ }
        return target
    }

    fun isInside(child: File, parent: File): Boolean {
        val c = child.canonicalPath
        val p = parent.canonicalPath
        return c == p || c.startsWith("$p/")
    }

    /** Bytes and files under [f] (itself, if it's a file). */
    fun measure(f: File): Pair<Long, Int> =
        if (f.isDirectory) folderSize(f) else f.length() to 1

    /**
     * Copy or move [sources] into [destDir], reporting to [Progress]. Returns the list of created files;
     * [onMoved] gets the old and new place of each item as soon as it has moved.
     */
    fun transfer(
        sources: List<File>, destDir: File, move: Boolean, onProgress: (String) -> Unit, onMoved: (File, File) -> Unit = { _, _ -> },
    ): List<File> {
        val created = ArrayList<File>()
        val sizes = sources.associateWith { if (it.exists()) measure(it) else 0L to 0 }
        Progress.plan(sizes.values.sumOf { it.first }, sizes.values.sumOf { it.second })
        for (src in sources) {
            val (bytes, count) = sizes.getValue(src)
            if (!src.exists()) continue
            if (src.isDirectory && isInside(destDir, src)) throw OpException(R.string.err_inside_itself, src.name)
            if (move && src.parentFile?.canonicalPath == destDir.canonicalPath) { Progress.skip(bytes, count); continue }
            Progress.check()
            val target = uniqueTarget(destDir, src.name)
            if (move && src.renameTo(target)) {
                Progress.skip(bytes, count)
                created += target; onMoved(src, target); continue
            }
            // A copy is a new file: like copied folders, it gets the time it was made. Moves keep their date.
            try {
                copyTree(src, target, keepDate = move, onProgress)
            } catch (e: Throwable) {
                // Don't leave half a copy behind (when moving, the original is still whole at this point).
                target.deleteRecursively()
                throw e
            }
            if (move && !src.deleteRecursively()) throw OpException(R.string.err_remove, src.name)
            if (move) onMoved(src, target)
            created += target
        }
        return created
    }

    private fun copyTree(src: File, target: File, keepDate: Boolean, onProgress: (String) -> Unit) {
        if (src.isDirectory) {
            if (!target.isDirectory && !target.mkdirs()) throw OpException(R.string.err_copy, src.name)
            src.listFiles()?.forEach { copyTree(it, File(target, it.name), keepDate, onProgress) }
        } else {
            onProgress(src.name)
            src.inputStream().use { i -> target.outputStream().use { o -> Progress.pump(i, o) } }
        }
        if (keepDate) target.setLastModified(src.lastModified())
    }

    fun delete(files: List<File>): Int = files.count { it.deleteRecursively() }

    fun rename(file: File, newName: String): File {
        if (newName.isBlank() || newName.contains('/')) throw OpException(R.string.err_invalid_name)
        val target = File(file.parentFile, newName)
        if (target.exists()) throw OpException(R.string.err_exists, newName)
        if (!file.renameTo(target)) throw OpException(R.string.err_rename)
        return target
    }

    fun mkdir(parent: File, name: String): File {
        if (name.isBlank() || name.contains('/')) throw OpException(R.string.err_invalid_name)
        val f = File(parent, name)
        if (f.exists()) throw OpException(R.string.err_exists, name)
        if (!f.mkdirs()) throw OpException(R.string.err_create_folder)
        return f
    }

    fun newFile(parent: File, name: String): File {
        if (name.isBlank() || name.contains('/')) throw OpException(R.string.err_invalid_name)
        val f = File(parent, name)
        if (f.exists()) throw OpException(R.string.err_exists, name)
        if (!f.createNewFile()) throw OpException(R.string.err_create_file)
        return f
    }

    fun folderSize(dir: File): Pair<Long, Int> {
        var size = 0L
        var count = 0
        dir.walkTopDown().forEach { if (it.isFile) { size += it.length(); count++ } }
        return size to count
    }

    fun scan(context: Context, files: Collection<File>) {
        val paths = files.flatMap { f -> if (f.isDirectory) f.walkTopDown().filter { it.isFile }.take(2000).map { it.absolutePath }.toList() else listOf(f.absolutePath) }
        if (paths.isNotEmpty()) MediaScannerConnection.scanFile(context, paths.toTypedArray(), null, null)
    }

    fun mimeOf(file: File): String {
        val ext = file.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: when (ext) {
            "apk" -> "application/vnd.android.package-archive"
            "md", "log", "kt", "java", "json", "xml", "yml", "yaml", "ini", "conf", "sh", "py", "js", "ts", "csv" -> "text/plain"
            else -> "*/*"
        }
    }

    fun kindOf(item: FileItem): FileKind {
        if (item.isDir) return FileKind.FOLDER
        return when (item.extension) {
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "avif", "svg",
            // Camera raw files (DNG and the common makers' formats)
            "dng", "cr2", "cr3", "nef", "nrw", "arw", "srf", "sr2", "orf", "rw2", "raf", "srw", "pef", "raw" -> FileKind.IMAGE
            "mp4", "mkv", "webm", "avi", "mov", "3gp", "m4v", "ts" -> FileKind.VIDEO
            "mp3", "m4a", "aac", "flac", "ogg", "opus", "wav", "amr", "mid" -> FileKind.AUDIO
            "pdf" -> FileKind.PDF
            "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "zst", "tgz", "tbz", "tbz2", "txz", "lzma", "tlz", "z", "taz",
            "cab", "arj", "lzh", "lha", "cpio", "deb", "rpm", "wim" -> FileKind.ARCHIVE
            "apk", "apks", "xapk" -> FileKind.APK
            "txt", "md", "log", "json", "xml", "csv", "kt", "java", "py", "js", "html", "css", "sh", "yml", "yaml", "ini", "conf" -> FileKind.TEXT
            "doc", "docx", "odt", "xls", "xlsx", "ods", "ppt", "pptx", "odp", "rtf", "epub" -> FileKind.DOC
            else -> if (isPartName(item.name)) FileKind.ARCHIVE else FileKind.OTHER
        }
    }

    fun storageRoots(context: Context): List<StorageRoot> {
        val roots = LinkedHashMap<String, File>()
        roots[Environment.getExternalStorageDirectory().absolutePath] = Environment.getExternalStorageDirectory()
        context.getExternalFilesDirs(null).filterNotNull().forEach { appDir ->
            val p = appDir.absolutePath
            val idx = p.indexOf("/Android/")
            if (idx > 0) {
                val root = File(p.substring(0, idx))
                roots.putIfAbsent(root.absolutePath, root)
            }
        }
        return roots.values.mapIndexed { i, dir ->
            val (total, free) = runCatching { StatFs(dir.absolutePath).let { it.totalBytes to it.availableBytes } }.getOrDefault(0L to 0L)
            StorageRoot(if (i == 0) context.getString(R.string.storage_internal) else context.getString(R.string.storage_sd) + if (roots.size > 2) " $i" else "", dir, total, free)
        }
    }

    // ---- zip ----

    fun isZip(f: File) = f.isFile && isZipName(f.name)
    fun isZipName(name: String) = name.substringAfterLast('.', "").lowercase(Locale.ROOT) in setOf("zip", "apks", "xapk", "jar", "epub", "cbz")

    // ---- files split into parts ----
    //
    // Two kinds of split are read:
    //  - Spanned zips (Info-ZIP `zip -s`, WinZip, WinRAR's zip mode): name.z01, name.z02, ... name.zip.
    //    The first part opens with a marker; read in order they hold every entry one after another.
    //  - Byte splits, where the parts are just pieces of the original file: name.ext.001, .002 ... (7-Zip,
    //    HJSplit, Total Commander, `split -d`; .00 or .000 may come first), name.ext.aa, .ab ... (Unix `split`) and
    //    name.ext.part1, .part2 ... Joined in order they give back the original file.
    //  - RAR volumes: name.part1.rar, name.part2.rar ... (RAR 3 and later) or name.rar, name.r00, name.r01 ...
    //    (older). The 7-Zip engine reads them as one archive (see Archives).

    /** A file in [parts], [name] when whole. [missing] names the first part that isn't there. [spanned]: a split zip. */
    data class Split(val name: String, val parts: List<File>, val spanned: Boolean, val missing: String? = null) {
        val isZip get() = isZipName(name)
        val size get() = parts.sumOf { it.length() }
    }

    private val spannedPart = Regex("z(\\d{2,3})", RegexOption.IGNORE_CASE)
    private val numberedPart = Regex("(.+)\\.(\\d{2,3})")
    private val letteredPart = Regex("(.+\\..+)\\.([a-z]{2,3})")
    private val namedPart = Regex("(.+\\..+)\\.part(\\d{1,3})", RegexOption.IGNORE_CASE)
    private val rarVolume = Regex("(.+)\\.part(\\d{1,4})\\.rar", RegexOption.IGNORE_CASE)
    private val oldRarPart = Regex("r(\\d{2,3})", RegexOption.IGNORE_CASE)

    /** How a byte-split part is named: [base] is the whole file's name, [index] counts from 0 at the first part. */
    private data class PartName(val base: String, val scheme: Char, val width: Int, val index: Int, val first: Int)

    private fun partName(name: String): PartName? {
        numberedPart.matchEntire(name)?.let { m ->
            val d = m.groupValues[2]
            return PartName(m.groupValues[1], '#', d.length, d.toInt(), -1)
        }
        namedPart.matchEntire(name)?.let { m -> return PartName(m.groupValues[1], 'p', 0, m.groupValues[2].toInt(), -1) }
        letteredPart.matchEntire(name)?.let { m ->
            val l = m.groupValues[2]
            if (l != l.lowercase(Locale.ROOT)) return null
            return PartName(m.groupValues[1], 'a', l.length, l.fold(0) { acc, c -> acc * 26 + (c - 'a') }, 0)
        }
        return null
    }

    private fun partLabel(p: PartName, i: Int): String = when (p.scheme) {
        '#' -> "${p.base}.%0${p.width}d".format(Locale.ROOT, i)
        'p' -> "${p.base}.part$i"
        else -> "${p.base}." + (p.width - 1 downTo 0).map { k -> 'a' + (i / Math.pow(26.0, k.toDouble()).toInt()) % 26 }.joinToString("")
    }

    /**
     * True for a name that looks like a part of a split file (.z01, .001, .part1, .aa ...). Two letters are a
     * common extension too, so a lettered name counts only after an archive's name (backup.zip.aa).
     */
    fun isPartName(name: String): Boolean {
        val ext = name.substringAfterLast('.', "")
        return spannedPart.matches(ext) || numberedPart.matches(name) || namedPart.matches(name) ||
            rarVolume.matches(name) || oldRarPart.matches(ext) ||
            (letteredPart.matches(name) && ext == ext.lowercase(Locale.ROOT) &&
                name.substringBeforeLast('.').substringAfterLast('.').lowercase(Locale.ROOT) in splitArchiveExts)
    }

    private val splitArchiveExts = setOf("zip", "7z", "rar", "tar", "gz", "tgz", "bz2", "xz", "zst", "iso", "img", "apk", "apks", "xapk")

    /** The split [f] is part of (or the .zip that ends), or null when it's an ordinary file. Local files only. */
    fun splitOf(f: File): Split? {
        if (!f.isFile) return null
        val dir = f.parentFile ?: return null
        val ext = f.name.substringAfterLast('.', "")
        if (ext.equals("zip", true)) return spannedOf(f)
        rarVolumesOf(f)?.let { return it }
        if (ext.equals("rar", true)) return null
        if (spannedPart.matches(ext)) {
            val base = f.name.substringBeforeLast('.')
            val zip = dir.listFiles()?.firstOrNull { it.isFile && it.name.equals("$base.zip", true) }
                ?: return Split("$base.zip", listOf(f), true, "$base.zip")
            return spannedOf(zip)
        }
        val me = partName(f.name) ?: return null
        val siblings = dir.listFiles()?.mapNotNull { s ->
            partName(s.name)?.takeIf { s.isFile && it.base == me.base && it.scheme == me.scheme && (it.scheme == 'p' || it.width == me.width) }
                ?.let { it.index to s }
        }?.toMap().orEmpty()
        // Numbered and .part series start at 0 or 1, lettered ones at aa.
        val start = if (me.scheme == 'a') 0 else if (0 in siblings) 0 else 1
        val last = siblings.keys.maxOrNull() ?: return null
        if (siblings.size < 2 || (start !in siblings && me.scheme == 'a')) return null
        val parts = mutableListOf<File>()
        var missing: String? = null
        for (i in start..last) {
            val p = siblings[i]
            if (p == null) { if (missing == null) missing = partLabel(me, i) } else parts += p
        }
        return Split(me.base, parts, false, missing)
    }

    /** The volumes of a multi-volume RAR that [f] is one of, first to last, or null. */
    private fun rarVolumesOf(f: File): Split? {
        val siblings = f.parentFile?.listFiles()?.filter { it.isFile }.orEmpty()
        rarVolume.matchEntire(f.name)?.let { m ->
            val base = m.groupValues[1]
            val width = m.groupValues[2].length
            val vols = siblings.mapNotNull { s -> rarVolume.matchEntire(s.name)?.takeIf { it.groupValues[1] == base }?.let { it.groupValues[2].toInt() to s } }.toMap()
            if (vols.size < 2 && 1 in vols) return null // a single .part1.rar is just a RAR
            val last = vols.keys.max()
            val missing = (1..last).firstOrNull { it !in vols }?.let { "$base.part%0${width}d.rar".format(Locale.ROOT, it) }
            return Split("$base.rar", (1..last).mapNotNull { vols[it] }, spanned = true, missing = missing)
        }
        val ext = f.name.substringAfterLast('.', "")
        if (!ext.equals("rar", true) && !oldRarPart.matches(ext)) return null
        val base = f.name.substringBeforeLast('.')
        val rar = siblings.firstOrNull { it.name.equals("$base.rar", true) }
        val olds = siblings.filter { it.name.startsWith("$base.", true) && oldRarPart.matches(it.name.substringAfterLast('.')) }
            .associateBy { it.name.substringAfterLast('.').drop(1).toInt() }
        if (olds.isEmpty()) return null
        val last = olds.keys.max()
        val missing = when {
            rar == null -> "$base.rar"
            else -> (0..last).firstOrNull { it !in olds }?.let { "$base.r%02d".format(Locale.ROOT, it) }
        }
        return Split("$base.rar", listOfNotNull(rar) + (0..last).mapNotNull { olds[it] }, spanned = true, missing = missing)
    }

    /** How many disks the zip says it was split over (1 for an ordinary zip), from its end record. */
    private fun diskCount(zip: File): Int = try {
        java.io.RandomAccessFile(zip, "r").use { raf ->
            val len = raf.length()
            val tail = minOf(len, 22L + 65535L).toInt()
            val buf = ByteArray(tail)
            raf.seek(len - tail); raf.readFully(buf)
            var i = tail - 22
            while (i >= 0 && !(buf[i] == 0x50.toByte() && buf[i + 1] == 0x4b.toByte() && buf[i + 2] == 5.toByte() && buf[i + 3] == 6.toByte())) i--
            if (i < 0) 1 else ((buf[i + 4].toInt() and 0xff) or ((buf[i + 5].toInt() and 0xff) shl 8)) + 1
        }
    } catch (_: IOException) { 1 }

    /** True when [zip] is the last part of a spanned zip. */
    fun isSplitZip(zip: File) = diskCount(zip) > 1

    /** The parts of [zip] in order (.z01 ... .zip), or null when it isn't split. */
    private fun spannedOf(zip: File): Split? {
        val base = zip.nameWithoutExtension
        val siblings = zip.parentFile?.listFiles()?.filter { it.isFile && it.name.startsWith("$base.", true) && spannedPart.matches(it.name.substringAfterLast('.')) }
            ?.associateBy { it.name.substringAfterLast('.').drop(1).toInt() }.orEmpty()
        val disks = maxOf(diskCount(zip), (siblings.keys.maxOrNull() ?: 0) + 1)
        if (disks <= 1) return null
        val missing = (1 until disks).firstOrNull { it !in siblings }?.let { "$base.z%02d".format(Locale.ROOT, it) }
        return Split(zip.name, (1 until disks).mapNotNull { siblings[it] } + zip, true, missing)
    }

    /** One stream over all the parts, as if the file had never been split. Throws if a part is missing. */
    fun openSplit(split: Split): InputStream {
        split.missing?.let { throw OpException(R.string.err_part_missing, it) }
        val first = BufferedInputStream(split.parts.first().inputStream())
        if (split.spanned) {
            // A spanned zip opens with a 4-byte marker (PK 07 08, or PK 0 0) before its first entry.
            first.mark(4)
            val sig = ByteArray(4).also { first.read(it) }
            val marker = sig[0] == 0x50.toByte() && sig[1] == 0x4b.toByte() &&
                ((sig[2] == 7.toByte() && sig[3] == 8.toByte()) || (sig[2] == 0x30.toByte() && sig[3] == 0x30.toByte()))
            if (!marker) first.reset()
        }
        val rest = split.parts.drop(1).iterator()
        return java.io.SequenceInputStream(object : java.util.Enumeration<InputStream> {
            var gaveFirst = false
            override fun hasMoreElements() = !gaveFirst || rest.hasNext()
            override fun nextElement(): InputStream = if (!gaveFirst) { gaveFirst = true; first } else rest.next().inputStream()
        })
    }

    /** Join a byte split back into one file next to its parts. Returns the new file. */
    fun joinSplit(split: Split, onProgress: (String) -> Unit): File {
        val dir = split.parts.first().parentFile ?: throw OpException(R.string.err_read_archive)
        val target = uniqueTarget(dir, split.name)
        try {
            split.missing?.let { throw OpException(R.string.err_part_missing, it) }
            FileOutputStream(target).use { out ->
                split.parts.forEach { p -> onProgress(p.name); p.inputStream().use { it.copyTo(out, 1 shl 16) } }
            }
        } catch (e: Exception) {
            target.delete(); throw e
        }
        return target
    }

    /**
     * Extract a zip stream into [dest] (created if needed). Guards against "zip slip" paths.
     * Returns the number of files written.
     */
    fun unzip(input: InputStream, dest: File, onProgress: (String) -> Unit): Int {
        if (!dest.exists() && !dest.mkdirs()) throw OpException(R.string.err_create_folder)
        val destPath = dest.canonicalPath + File.separator
        var count = 0
        ZipInputStream(BufferedInputStream(input)).use { zin ->
            while (true) {
                val e: ZipEntry = zin.nextEntry ?: break
                val out = File(dest, e.name)
                if (!(out.canonicalPath + if (e.isDirectory) File.separator else "").startsWith(destPath)) {
                    throw OpException(R.string.err_unsafe_zip, e.name)
                }
                if (e.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    onProgress(out.name)
                    // Extracted files are new here: they keep the time they were written (now), so "Date modified"
                    // puts them at the top, like any file just created.
                    try {
                        BufferedOutputStream(FileOutputStream(out)).use { zin.copyTo(it) }
                    } catch (e: IOException) {
                        out.delete() // half a file (or none, for an entry Java can't read) is no use
                        throw e
                    }
                    count++
                }
                zin.closeEntry()
            }
        }
        return count
    }

    /**
     * Formats whose data is already compressed. Deflate can't shrink them (it saves well under 1%),
     * so they're stored as-is: the zip comes out the same size but is made much faster.
     */
    private val precompressed = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "avif", "dng",
        "mp4", "mkv", "webm", "mov", "3gp", "avi", "m4v",
        "mp3", "m4a", "aac", "ogg", "opus", "flac",
        "zip", "rar", "7z", "gz", "bz2", "xz", "zst", "apk", "apks", "xapk", "aab", "jar", "epub", "cbz",
        "docx", "xlsx", "pptx", "odt", "ods", "odp",
    )

    private fun storedEntry(f: File, rel: String): ZipEntry {
        val crc = CRC32()
        val buf = ByteArray(64 * 1024)
        f.inputStream().use { ins -> while (true) { val n = ins.read(buf); if (n < 0) break; crc.update(buf, 0, n) } }
        return ZipEntry(rel).apply {
            method = ZipEntry.STORED; size = f.length(); compressedSize = f.length(); this.crc = crc.value
        }
    }

    /** Zip [sources] into a new archive inside [destDir], at maximum Deflate level. */
    fun zip(sources: List<File>, destDir: File, name: String, onProgress: (String) -> Unit): File {
        val target = uniqueTarget(destDir, if (name.endsWith(".zip", true)) name else "$name.zip")
        ZipOutputStream(BufferedOutputStream(FileOutputStream(target))).use { zout ->
            zout.setLevel(Deflater.BEST_COMPRESSION)
            for (src in sources) {
                val base = src.parentFile ?: continue
                src.walkTopDown().forEach { f ->
                    if (f == target) return@forEach
                    val rel = f.relativeTo(base).invariantSeparatorsPath
                    if (f.isDirectory) {
                        zout.putNextEntry(ZipEntry("$rel/").apply { time = f.lastModified() }); zout.closeEntry()
                    } else {
                        onProgress(f.name)
                        val ext = f.extension.lowercase(Locale.ROOT)
                        val entry = if (ext in precompressed) storedEntry(f, rel) else ZipEntry(rel)
                        zout.putNextEntry(entry.apply { time = f.lastModified() })
                        f.inputStream().buffered().use { it.copyTo(zout) }
                        zout.closeEntry()
                    }
                }
            }
        }
        return target
    }
}
