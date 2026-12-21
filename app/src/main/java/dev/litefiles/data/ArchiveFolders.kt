package dev.litefiles.data

import dev.litefiles.R
import net.sf.sevenzipjbinding.ExtractAskMode
import net.sf.sevenzipjbinding.ExtractOperationResult
import net.sf.sevenzipjbinding.IArchiveExtractCallback
import net.sf.sevenzipjbinding.ICryptoGetTextPassword
import net.sf.sevenzipjbinding.IInArchive
import net.sf.sevenzipjbinding.ISequentialOutStream
import net.sf.sevenzipjbinding.PropID
import net.sf.sevenzipjbinding.SevenZipException
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.Date
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

/**
 * One file or folder in an archive. [path] is cleaned up ("photos/a.jpg": no leading slash, no ".."), [raw] is the
 * name as the archive has it and [index] its number there (-1: a folder the archive only implies).
 */
data class ArchiveEntry(
    val path: String, val isDir: Boolean, val size: Long, val modified: Long, val raw: String = "", val index: Int = -1,
) {
    val name: String get() = path.substringAfterLast('/')
}

/** An archive's password is needed, or the one [mount] has was [wrong]. */
class ArchiveLocked(val mount: ArchiveMount, val wrong: Boolean) : IOException("password")

/**
 * Archives opened like folders. An open archive is shown in the normal browser at stand-in paths: its own path, then
 * the path inside it (/storage/emulated/0/Download/photos.zip/2025/a.jpg). A real file has no children, so these never
 * clash with real files, and going up from the archive's top lands in the folder that holds it. The archive itself
 * can sit elsewhere: a fetched copy of one on a network folder, or one unpacked from another archive.
 */
object ArchiveFolders {
    private const val KEEP = 8
    private val mounts = LinkedHashMap<String, ArchiveMount>(16, 0.75f, true)

    private fun within(path: String, top: String) = path.startsWith(top) && path.length > top.length && path[top.length] == '/'

    /** The open archive [dir] is the top of or a folder in, if any (the innermost one). */
    fun at(dir: File): ArchiveMount? = synchronized(mounts) {
        mounts.values.filter { it.path == dir.path || within(dir.path, it.path) }.maxByOrNull { it.path.length }
    }

    /** The open archive that holds the item [f]. The archive's own file is an ordinary file, not an item in it. */
    fun holding(f: File): ArchiveMount? = synchronized(mounts) {
        mounts.values.filter { within(f.path, it.path) }.maxByOrNull { it.path.length }
    }

    fun isInside(f: File): Boolean = holding(f) != null

    /** The real (or network) folder [dir] is in: [dir] itself unless it's inside an archive. */
    fun outside(dir: File): File {
        var d = dir
        while (true) d = at(d)?.let { File(it.path).parentFile } ?: return d
    }

    fun forget(path: String) = synchronized(mounts) { mounts.remove(path) }

    /**
     * Open the archive [file], shown at [shownAt] (its own path, or where a fetched copy came from). Reads what it
     * holds; blocking. Throws [Archives.PasswordNeeded] when even its file names are encrypted.
     */
    fun open(shownAt: File, file: File, password: String?, cache: File): ArchiveMount {
        val split = FileOps.splitOf(file)
        val path = split?.let { File(shownAt.parentFile, it.name).path } ?: shownAt.path
        synchronized(mounts) { mounts[path] }?.let { old ->
            if (old.file == file && password == null && !old.changed()) return old
        }
        val m = ArchiveMount(path, file, cache, password)
        m.read()
        synchronized(mounts) {
            mounts[path] = m
            // Forget the longest unused ones, but not an archive this one is inside of.
            val old = mounts.keys.filter { it != path && !within(path, it) }
            old.take((mounts.size - KEEP).coerceAtLeast(0)).forEach { mounts.remove(it) }
        }
        return m
    }

    /** Drop unpacked files nobody opened for a day. Another app may still be showing a recent one. */
    fun clean(cache: File) {
        val old = System.currentTimeMillis() - 24L * 3600 * 1000
        cache.listFiles()?.forEach { if (it.lastModified() < old) it.deleteRecursively() }
    }
}

/** An archive opened like a folder: what it holds, and how to take files out. See [ArchiveFolders]. */
class ArchiveMount(val path: String, val file: File, private val cache: File, @Volatile var password: String?) {
    private enum class Reader { ZIP, ZIP_STREAM, ENGINE }

    private class Tree(val entries: Map<String, ArchiveEntry>, val children: Map<String, List<ArchiveEntry>>, val reader: Reader, val stamp: String)

    @Volatile private var tree: Tree? = null

    val name: String get() = path.substringAfterLast('/')

    private fun stamp() = "${file.length()}:${file.lastModified()}"

    /** The archive was replaced or deleted since it was read. */
    fun changed(): Boolean = tree?.stamp != stamp()

    /** Where opened files and an unpacked .tar go. A changed archive gets a new place. */
    private fun place(): File {
        val key = java.security.MessageDigest.getInstance("SHA-1").digest("$path:${stamp()}".toByteArray()).joinToString("") { "%02x".format(it) }
        return File(cache, key).also { it.mkdirs(); it.setLastModified(System.currentTimeMillis()) }
    }

    /** The path inside the archive of the stand-in path [f] ("" for its top folder). */
    fun inner(f: File): String = f.path.removePrefix(path).trimStart('/')

    fun shown(e: ArchiveEntry): File = File("$path/${e.path}")

    fun entry(f: File): ArchiveEntry? = tree?.entries?.get(inner(f))

    fun isDir(f: File): Boolean = inner(f).isEmpty() || entry(f)?.isDir == true

    fun list(folder: String): List<ArchiveEntry> = tree?.children?.get(folder).orEmpty()

    fun childCount(e: ArchiveEntry): Int = if (e.isDir) list(e.path).size else 0

    /** Everything under [folder], at any depth. */
    fun under(folder: String): List<ArchiveEntry> {
        val all = tree?.entries?.values ?: return emptyList()
        return if (folder.isEmpty()) all.toList() else all.filter { it.path.startsWith("$folder/") }
    }

    /** Bytes in [e]: its own, or those of all the files under a folder. */
    fun size(e: ArchiveEntry): Long = if (e.isDir) under(e.path).sumOf { it.size } else e.size

    // ---- reading what's inside ----

    /** (Re)read the list of what the archive holds. Blocking. */
    fun read() {
        val stamp = stamp()
        val split = FileOps.splitOf(file)
        split?.missing?.let { throw OpException(R.string.err_part_missing, it) }
        val whole = split?.name ?: file.name
        if (FileOps.isZipName(whole)) {
            try {
                tree = if (split == null) ZipFile(file).use { z ->
                    build(z.entries().asSequence().map { Found(it.name, it.isDirectory, it.size, it.time) }, Reader.ZIP, stamp)
                } else ZipInputStream(ProgressInput(FileOps.openSplit(split)).buffered()).use { z ->
                    // Split zips are read front to back; sizes are only sure once an entry has gone by.
                    build(generateSequence { z.nextEntry }.map { e -> z.closeEntry(); Found(e.name, e.isDirectory, e.size, e.time) }, Reader.ZIP_STREAM, stamp)
                }
                return
            } catch (e: ZipException) {
                // Encrypted or an unusual method: 7-Zip reads those (but not a spanned zip, see Archives.extract).
                if (split?.spanned == true) throw OpException(R.string.err_read_archive)
            } catch (e: IllegalArgumentException) {
                // Names that aren't valid text to Java.
            }
        }
        tree = engine { a, _ ->
            build((0 until a.numberOfItems).asSequence().map { i ->
                Found(
                    a.getStringProperty(i, PropID.PATH).orEmpty().ifEmpty { Archives.baseName(whole) },
                    a.getProperty(i, PropID.IS_FOLDER) == true,
                    (a.getProperty(i, PropID.SIZE) as? Number)?.toLong() ?: 0L,
                    (a.getProperty(i, PropID.LAST_MODIFICATION_TIME) as? Date)?.time ?: 0L,
                )
            }, Reader.ENGINE, stamp)
        }
    }

    private class Found(val raw: String, val isDir: Boolean, val size: Long, val modified: Long)

    private fun build(found: Sequence<Found>, reader: Reader, stamp: String): Tree {
        val entries = LinkedHashMap<String, ArchiveEntry>()
        /** Archives may list only files: make the folders their paths go through. */
        fun folder(path: String) {
            var p = path
            while (p.isNotEmpty() && entries[p]?.isDir != true) {
                entries[p] = ArchiveEntry(p, true, 0, 0)
                p = p.substringBeforeLast('/', "")
            }
        }
        found.forEachIndexed { i, f ->
            Progress.check()
            // Names can't lead out of the archive's folder: "..", "." and empty steps are left out.
            val path = f.raw.replace('\\', '/').split('/').filter { it.isNotEmpty() && it != "." && it != ".." }.joinToString("/")
            if (path.isEmpty()) return@forEachIndexed
            folder(path.substringBeforeLast('/', ""))
            if (f.isDir) entries[path] = ArchiveEntry(path, true, 0, f.modified.coerceAtLeast(0), f.raw, i)
            else if (entries[path]?.isDir != true) entries[path] = ArchiveEntry(path, false, f.size.coerceAtLeast(0), f.modified.coerceAtLeast(0), f.raw, i)
        }
        return Tree(entries, entries.values.groupBy { it.path.substringBeforeLast('/', "") }, reader, stamp)
    }

    /** Run [block] on the archive in the 7-Zip engine. A tar.gz is unpacked to a .tar in the cache once. */
    private fun <T> engine(block: (IInArchive, Archives.Opener) -> T): T {
        val split = FileOps.splitOf(file)
        split?.missing?.let { throw OpException(R.string.err_part_missing, it) }
        val whole = split?.name ?: file.name
        if (!Archives.compressedTar.matches(whole)) return Archives.withArchive(file, split, password, block)
        val here = place()
        val tar = File(here, "inner.tar")
        if (!tar.isFile) {
            // These can be big: keep only the one in use.
            cache.listFiles()?.forEach { if (it != here) File(it, "inner.tar").delete() }
            val part = File(here, "inner.part")
            try {
                Archives.decompressTo(file, split, whole, password, part)
                if (!part.renameTo(tar)) throw OpException(R.string.err_read_archive)
            } finally {
                part.delete()
            }
        }
        return Archives.withArchive(tar, null, null, block)
    }

    // ---- taking files out ----

    /** Copies of the files [items] in the cache, for opening or sharing. Made once. */
    fun cached(items: List<ArchiveEntry>): List<File> {
        val files = File(place(), "files")
        val out = items.map { it to File(files, it.path) }
        val need = out.filter { (e, f) -> !f.isFile || f.length() != e.size }
        if (need.isNotEmpty()) {
            val parts = need.map { (e, f) -> f.parentFile?.mkdirs(); e to File(f.parentFile, ".${f.name}.part") }
            Progress.plan(need.sumOf { it.first.size }, need.size)
            try {
                write(parts)
                need.forEachIndexed { i, (_, f) -> if (!parts[i].second.renameTo(f)) throw OpException(R.string.err_read_archive) }
            } finally {
                parts.forEach { it.second.delete() }
            }
        }
        return out.map { it.second }
    }

    /**
     * Extract [items] (files, and folders with all they hold) into [dest], or into a new folder [into] there.
     * Nothing already there is replaced: a taken name gets a number. If it fails, what was written is removed.
     * Returns the new items in [dest].
     */
    fun extract(items: List<ArchiveEntry>, dest: File, into: String? = null): List<File> {
        val made = ArrayList<File>()
        val files = ArrayList<Pair<ArchiveEntry, File>>()
        fun claim(e: ArchiveEntry, dir: File): File {
            val t = FileOps.uniqueTarget(dir, e.name)
            if (e.isDir) { if (!t.mkdirs()) throw OpException(R.string.err_create_folder) }
            else { if (!t.createNewFile()) throw OpException(R.string.err_create_file); files += e to t }
            return t
        }
        fun fill(e: ArchiveEntry, dir: File) {
            Progress.check()
            list(e.path).forEach { c -> val t = claim(c, dir); if (c.isDir) fill(c, t) }
        }
        try {
            val base = if (into == null) dest else FileOps.uniqueTarget(dest, into).also { made += it; if (!it.mkdirs()) throw OpException(R.string.err_create_folder) }
            for (e in items) {
                val t = claim(e, base)
                if (into == null) made += t
                if (e.isDir) fill(e, t)
            }
            Progress.plan(files.sumOf { it.first.size }, files.size)
            write(files)
        } catch (t: Throwable) {
            files.forEach { it.second.delete() }
            made.forEach { it.deleteRecursively() }
            throw t
        }
        return made
    }

    private fun write(files: List<Pair<ArchiveEntry, File>>) {
        if (files.isEmpty()) return
        // The entries' numbers are only good for the archive they were read from.
        if (changed()) throw OpException(if (file.isFile) R.string.err_archive_changed else R.string.err_archive_gone)
        when (tree?.reader) {
            Reader.ZIP -> try {
                ZipFile(file).use { z ->
                    for ((e, f) in files) {
                        Progress.file(e.name)
                        val ze = z.getEntry(e.raw) ?: throw OpException(R.string.err_archive_damaged, e.name)
                        z.getInputStream(ze).use { copy(it, f) }
                    }
                }
            } catch (e: ZipException) {
                throw OpException(R.string.err_archive_damaged, Progress.state.value?.name ?: name)
            }
            Reader.ZIP_STREAM -> {
                val want = files.associateByTo(HashMap()) { it.first.index }
                val split = FileOps.splitOf(file) ?: throw OpException(R.string.err_read_archive)
                ZipInputStream(FileOps.openSplit(split).buffered()).use { z ->
                    var i = 0
                    while (want.isNotEmpty()) {
                        Progress.check()
                        z.nextEntry ?: break
                        want.remove(i++)?.let { (e, f) -> Progress.file(e.name); copy(z, f) }
                    }
                }
                want.values.firstOrNull()?.let { throw OpException(R.string.err_archive_damaged, it.first.name) }
            }
            else -> try {
                engine { a, opener -> Picker(a, opener, files, password).run() }
            } catch (e: Archives.PasswordNeeded) {
                if (e.wrong) password = null
                throw ArchiveLocked(this, e.wrong)
            }
        }
    }

    private fun copy(input: InputStream, f: File) = FileOutputStream(f).use { Progress.pump(input, it) }

    /** Has 7-Zip write just the wanted entries, in one pass (solid archives unpack from the start each time). */
    private class Picker(val a: IInArchive, val opener: Archives.Opener, files: List<Pair<ArchiveEntry, File>>, val password: String?) :
        IArchiveExtractCallback, ICryptoGetTextPassword {
        private val want = files.associateBy { it.first.index }
        private var out: OutputStream? = null
        private var current: ArchiveEntry? = null
        private var asked = false
        private var pending: Throwable? = null
        private var failed: Throwable? = null
        private val done = HashSet<Int>()

        fun run() {
            try {
                a.extract(want.keys.sorted().toIntArray(), false, this)
            } catch (e: SevenZipException) {
                pending?.let { throw it }
                if (asked || opener.asked) throw Archives.PasswordNeeded(password != null)
                throw OpException(R.string.err_read_archive)
            } finally {
                runCatching { out?.close() }
            }
            pending?.let { throw it }
            failed?.let { throw it }
            want.entries.firstOrNull { it.key !in done }?.let { throw OpException(R.string.err_archive_damaged, it.value.first.name) }
        }

        override fun getStream(index: Int, mode: ExtractAskMode): ISequentialOutStream? {
            // A solid archive also runs through files that weren't asked for (SKIP). One it can't unpack, say because the
            // password is wrong, comes as TEST with a bad result: that must count as a failure of the wanted entry.
            current = if (mode == ExtractAskMode.SKIP) null else want[index]?.first
            if (mode != ExtractAskMode.EXTRACT) return null
            val (e, f) = want[index] ?: return null
            try {
                if (password == null && a.getProperty(index, PropID.ENCRYPTED) == true) throw Archives.PasswordNeeded(false)
                Progress.file(e.name)
                val o = BufferedOutputStream(FileOutputStream(f), 1 shl 16)
                out = o
                return ISequentialOutStream { data ->
                    try { o.write(data); Progress.bytes(data.size.toLong()) } catch (t: Throwable) { pending = t; throw SevenZipException(t.message) }
                    data.size
                }
            } catch (t: Throwable) {
                pending = t
                throw SevenZipException(t.message)
            }
        }

        override fun prepareOperation(mode: ExtractAskMode) {}

        override fun setOperationResult(result: ExtractOperationResult) {
            val e = current ?: return
            current = null
            // Closing writes the last bytes: a full disk can show only here.
            try { out?.close() } catch (t: Throwable) { if (pending == null) pending = t; throw SevenZipException(t.message) } finally { out = null }
            if (result == ExtractOperationResult.OK) { done += e.index; return }
            if (failed != null) return
            failed = when {
                result == ExtractOperationResult.WRONG_PASSWORD || asked || a.getProperty(e.index, PropID.ENCRYPTED) == true -> Archives.PasswordNeeded(password != null)
                opener.missing != null -> OpException(R.string.err_part_missing, opener.missing ?: "")
                else -> OpException(R.string.err_archive_damaged, e.name)
            }
        }

        override fun setTotal(total: Long) {}
        override fun setCompleted(complete: Long) {
            try { Progress.check() } catch (t: Throwable) { pending = t; throw SevenZipException("cancelled") }
        }

        override fun cryptoGetTextPassword(): String {
            asked = true
            return password ?: run { pending = Archives.PasswordNeeded(false); throw SevenZipException("password needed") }
        }
    }
}
