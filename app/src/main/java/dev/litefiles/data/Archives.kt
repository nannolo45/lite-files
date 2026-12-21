package dev.litefiles.data

import dev.litefiles.R
import net.sf.sevenzipjbinding.ExtractAskMode
import net.sf.sevenzipjbinding.ExtractOperationResult
import net.sf.sevenzipjbinding.IArchiveExtractCallback
import net.sf.sevenzipjbinding.IArchiveOpenCallback
import net.sf.sevenzipjbinding.IArchiveOpenVolumeCallback
import net.sf.sevenzipjbinding.ICryptoGetTextPassword
import net.sf.sevenzipjbinding.IInArchive
import net.sf.sevenzipjbinding.IInStream
import net.sf.sevenzipjbinding.ISeekableStream
import net.sf.sevenzipjbinding.ISequentialOutStream
import net.sf.sevenzipjbinding.PropID
import net.sf.sevenzipjbinding.SevenZip
import net.sf.sevenzipjbinding.SevenZipException
import net.sf.sevenzipjbinding.impl.RandomAccessFileInStream
import java.io.BufferedOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.util.Locale

/**
 * Every archive PFM extracts. Zips are read by java.util.zip (fast, and it streams split zips); everything else,
 * and zips Java can't read (encrypted, Deflate64, bzip2...), goes through the 7-Zip engine: RAR (4 and 5, also
 * in volumes), 7z, tar, gz, bz2, Z, ISO, CAB, ARJ, LZH, CPIO, DEB, RPM, WIM. xz and lzma use the XZ library, and
 * tar.gz and friends are unpacked twice (the outer stream to a temporary .tar, then the tar).
 */
object Archives {
    /** The archive is encrypted: ask for its password ([wrong]: the one given didn't open it). */
    class PasswordNeeded(val wrong: Boolean) : IOException("password")

    private val engineExts = setOf(
        "rar", "7z", "tar", "tgz", "gz", "tbz", "tbz2", "bz2", "z", "taz", "iso", "cab", "arj", "lzh", "lha",
        "cpio", "deb", "rpm", "wim", "xz", "txz", "lzma", "tlz",
    )
    private val oldRarVolume = Regex("r\\d{2,3}", RegexOption.IGNORE_CASE)
    internal val compressedTar = Regex(".+\\.(tar\\.(gz|bz2|xz|lzma|z)|tgz|tbz|tbz2|txz|tlz|taz)", RegexOption.IGNORE_CASE)
    private val xzLike = setOf("xz", "txz", "lzma", "tlz")

    private fun ext(name: String) = name.substringAfterLast('.', "").lowercase(Locale.ROOT)

    /** True when PFM can extract a file called [name] (or the archive it is a volume of). */
    fun canOpen(name: String): Boolean = FileOps.isZipName(name) || ext(name) in engineExts || oldRarVolume.matches(ext(name))

    /**
     * True when an archive called [name] can be opened like a folder (see [ArchiveFolders]). A lone compressed file
     * (notes.txt.gz) can't: there is only that one file in it.
     */
    fun canBrowse(name: String): Boolean =
        canOpen(name) && (compressedTar.matches(name) || ext(name) !in setOf("gz", "bz2", "z", "xz", "lzma"))

    /** The folder name for what [name] holds: backup.tar.gz -> backup, photos.part1.rar -> photos. */
    fun baseName(name: String): String {
        val volume = Regex("(.+)\\.part\\d+\\.rar", RegexOption.IGNORE_CASE).matchEntire(name)
        var n = volume?.groupValues?.get(1) ?: name.substringBeforeLast('.', name)
        if (volume == null && compressedTar.matches(name) && n.endsWith(".tar", true)) n = n.dropLast(4)
        return n.ifEmpty { name }
    }

    /** What a lone compressed stream (x.gz) holds when it doesn't say: x, or x.tar for .tgz. */
    private fun innerName(name: String): String = when (ext(name)) {
        "tgz", "tbz", "tbz2", "txz", "tlz", "taz" -> name.substringBeforeLast('.') + ".tar"
        else -> name.substringBeforeLast('.', name)
    }

    /**
     * Extract [file] (an archive, or any part of a split one) into [dest]. [tmp] holds the inner .tar of a tar.gz
     * while it's unpacked. Throws [PasswordNeeded] for an encrypted archive without the right [password].
     */
    fun extract(file: File, dest: File, password: String?, tmp: File, onProgress: (String) -> Unit): Int {
        val split = FileOps.splitOf(file)
        split?.missing?.let { throw OpException(R.string.err_part_missing, it) }
        val name = split?.name ?: file.name
        if (!dest.exists() && !dest.mkdirs()) throw OpException(R.string.err_create_folder)

        if (FileOps.isZipName(name) && password == null) {
            try {
                return (split?.let { FileOps.openSplit(it) } ?: file.inputStream()).use { FileOps.unzip(it, dest, onProgress) }
            } catch (e: java.util.zip.ZipException) {
                // Encrypted or an unusual method: 7-Zip reads those. A spanned zip it can't take from here.
                if (split?.spanned == true) throw OpException(R.string.err_read_archive)
            }
        }

        if (compressedTar.matches(name)) {
            tmp.mkdirs()
            val inner = File(tmp, "inner-${System.nanoTime()}.tar")
            try {
                onProgress(innerName(name))
                decompressTo(file, split, name, password, inner)
                return withArchive(inner, null, null) { a, o -> extractAll(a, o, dest, null, "archive", onProgress) }
            } finally {
                inner.delete()
            }
        }

        if (ext(name) in xzLike) {
            val out = File(dest, innerName(name))
            onProgress(out.name)
            decompressTo(file, split, name, password, out)
            return 1
        }

        return withArchive(file, split, password) { a, o -> extractAll(a, o, dest, password, innerName(name), onProgress) }
    }

    /** Unpack a single compressed stream ([name] is .gz, .xz ...) into [out]. */
    internal fun decompressTo(file: File, split: FileOps.Split?, name: String, password: String?, out: File) {
        if (ext(name) in xzLike) {
            val raw: InputStream = split?.let { FileOps.openSplit(it) } ?: file.inputStream()
            val input = if (ext(name) == "lzma" || ext(name) == "tlz") org.tukaani.xz.LZMAInputStream(raw.buffered()) else org.tukaani.xz.XZInputStream(raw.buffered())
            input.use { i -> BufferedOutputStream(FileOutputStream(out), 1 shl 16).use { o -> copy(i, o) } }
            return
        }
        withArchive(file, split, password) { a, _ ->
            BufferedOutputStream(FileOutputStream(out), 1 shl 16).use { o ->
                var pending: Throwable? = null
                val result = try {
                    a.extractSlow(0, ISequentialOutStream { data ->
                        try { o.write(data); Progress.bytes(data.size.toLong()) } catch (t: Throwable) { pending = t; throw SevenZipException(t.message) }
                        data.size
                    })
                } catch (e: SevenZipException) {
                    pending?.let { throw it }; throw OpException(R.string.err_read_archive)
                }
                if (result != ExtractOperationResult.OK) throw OpException(R.string.err_archive_damaged, innerName(name))
            }
        }
    }

    private fun copy(i: InputStream, o: OutputStream) {
        val buf = ByteArray(1 shl 16)
        while (true) {
            val n = i.read(buf); if (n < 0) break
            o.write(buf, 0, n); Progress.bytes(n.toLong())
        }
    }

    /** Open [file] with 7-Zip (its volumes from [split] when it has them) and run [block] on it. */
    internal fun <T> withArchive(file: File, split: FileOps.Split?, password: String?, block: (IInArchive, Opener) -> T): T {
        val opener = Opener(file.parentFile, split?.parts.orEmpty(), password)
        try {
            val stream: IInStream =
                if (split != null && !split.spanned) ConcatInStream(split.parts).also { opener.streams += it }
                else opener.getStream((split?.parts?.first() ?: file).absolutePath) ?: throw OpException(R.string.err_read_archive)
            val archive = try {
                SevenZip.openInArchive(null, stream, opener)
            } catch (e: SevenZipException) {
                if (opener.asked) throw PasswordNeeded(password != null)
                throw OpException(R.string.err_read_archive)
            } catch (e: OpException) {
                throw e
            } catch (e: Throwable) {
                // The engine didn't load (a phone without the arm64 library) or another failure inside it.
                throw OpException(R.string.err_read_archive)
            }
            try { return block(archive, opener) } finally { runCatching { archive.close() } }
        } finally {
            opener.streams.forEach { runCatching { it.close() } }
        }
    }

    private fun extractAll(a: IInArchive, opener: Opener, dest: File, password: String?, fallbackName: String, onProgress: (String) -> Unit): Int {
        val x = Extractor(a, dest, password, fallbackName, onProgress)
        try {
            a.extract(IntArray(a.numberOfItems) { it }, false, x)
        } catch (e: SevenZipException) {
            x.pending?.let { throw it }
            if (x.asked && password == null) throw PasswordNeeded(false)
            throw OpException(R.string.err_read_archive)
        } finally {
            runCatching { x.out?.close() }
            x.discardUnfinished()
        }
        x.pending?.let { throw it }
        x.failure?.let { r ->
            if (r == ExtractOperationResult.WRONG_PASSWORD || x.failedEncrypted || x.asked) throw PasswordNeeded(password != null)
            // A volume 7-Zip asked for and didn't get is the likely cause (after the last one it always asks once).
            opener.missing?.let { throw OpException(R.string.err_part_missing, it) }
            throw OpException(R.string.err_archive_damaged, x.failedItem ?: "")
        }
        return x.count
    }

    /** Gives 7-Zip the first file and, when it asks, the next volumes and the password. */
    internal class Opener(val dir: File?, val parts: List<File>, val password: String?) :
        IArchiveOpenCallback, IArchiveOpenVolumeCallback, ICryptoGetTextPassword {
        val streams = mutableListOf<Closeable>()
        var current: String? = null
        var asked = false
        var missing: String? = null

        override fun setTotal(files: Long?, bytes: Long?) {}
        override fun setCompleted(files: Long?, bytes: Long?) {}
        override fun getProperty(propID: PropID): Any? = if (propID == PropID.NAME) current else null

        override fun getStream(filename: String): IInStream? {
            val want = File(filename)
            val f = parts.firstOrNull { it.name.equals(want.name, true) }
                ?: (if (want.isAbsolute) want else File(dir, filename)).takeIf { it.isFile }
                ?: run { missing = want.name; return null } // 7-Zip also asks for the volume after the last one
            val raf = try { RandomAccessFile(f, "r") } catch (e: IOException) { return null }
            streams += raf
            current = f.absolutePath
            return RandomAccessFileInStream(raf)
        }

        override fun cryptoGetTextPassword(): String {
            asked = true
            return password ?: throw SevenZipException("password needed")
        }
    }

    /** Writes each item under [dest], refusing paths that would land outside it. */
    private class Extractor(
        val a: IInArchive, val dest: File, val password: String?, val fallbackName: String, val onProgress: (String) -> Unit,
    ) : IArchiveExtractCallback, ICryptoGetTextPassword {
        private val destPath = dest.canonicalPath + File.separator
        var out: OutputStream? = null
        var count = 0
        var asked = false
        var pending: Throwable? = null
        var failure: ExtractOperationResult? = null
        var failedItem: String? = null
        var failedEncrypted = false
        private var current: String? = null
        private var currentFile: File? = null
        private var encrypted = false

        override fun getStream(index: Int, mode: ExtractAskMode): ISequentialOutStream? {
            if (mode != ExtractAskMode.EXTRACT) return null
            try {
                val path = a.getStringProperty(index, PropID.PATH).orEmpty().replace('\\', '/').trimStart('/').ifEmpty { fallbackName }
                val isDir = a.getProperty(index, PropID.IS_FOLDER) == true
                encrypted = a.getProperty(index, PropID.ENCRYPTED) == true
                current = path
                val f = File(dest, path)
                if (!(f.canonicalPath + if (isDir) File.separator else "").startsWith(destPath)) throw OpException(R.string.err_unsafe_zip, path)
                if (isDir) { f.mkdirs(); return null }
                // No password yet: stop before writing anything, so no empty files are left behind.
                if (encrypted && password == null) { asked = true; pending = PasswordNeeded(false); throw SevenZipException("password needed") }
                f.parentFile?.mkdirs()
                currentFile = f
                onProgress(f.name)
                val o = BufferedOutputStream(FileOutputStream(f), 1 shl 16)
                out = o
                count++
                return ISequentialOutStream { data ->
                    try { o.write(data); Progress.bytes(data.size.toLong()) } catch (t: Throwable) { pending = t; throw SevenZipException(t.message) }
                    data.size
                }
            } catch (t: Throwable) {
                if (pending == null) pending = t
                throw SevenZipException(t.message)
            }
        }

        override fun prepareOperation(mode: ExtractAskMode) {}

        /** Stopped halfway (cancel, error): the file being written is incomplete. */
        fun discardUnfinished() { currentFile?.delete(); currentFile = null }

        override fun setOperationResult(result: ExtractOperationResult) {
            runCatching { out?.close() }
            out = null
            if (result != ExtractOperationResult.OK) {
                currentFile?.let { it.delete(); count-- } // a wrong password or damaged data leaves only garbage
                if (failure == null) { failure = result; failedItem = current; failedEncrypted = encrypted }
            }
            currentFile = null
        }

        override fun setTotal(total: Long) {}
        override fun setCompleted(complete: Long) {
            try { Progress.check() } catch (t: Throwable) { pending = t; throw SevenZipException("cancelled") }
        }

        override fun cryptoGetTextPassword(): String {
            asked = true
            if (password == null) { pending = PasswordNeeded(false); throw SevenZipException("password needed") }
            return password
        }
    }

    /** The parts of a byte-split archive (x.7z.001, .002 ...) read as one seekable file. */
    private class ConcatInStream(parts: List<File>) : IInStream {
        private val files = parts.map { RandomAccessFile(it, "r") }
        private val starts = LongArray(files.size)
        private val total: Long
        private var pos = 0L

        init {
            var s = 0L
            files.forEachIndexed { i, f -> starts[i] = s; s += f.length() }
            total = s
        }

        override fun seek(offset: Long, seekOrigin: Int): Long {
            pos = when (seekOrigin) {
                ISeekableStream.SEEK_SET -> offset
                ISeekableStream.SEEK_CUR -> pos + offset
                ISeekableStream.SEEK_END -> total + offset
                else -> throw SevenZipException("bad seek origin")
            }
            return pos
        }

        override fun read(data: ByteArray): Int {
            if (pos >= total || data.isEmpty()) return 0
            var i = starts.indexOfLast { it <= pos }
            while (i < files.size - 1 && pos - starts[i] >= files[i].length()) i++
            val f = files[i]
            val within = pos - starts[i]
            val n = try {
                f.seek(within)
                f.read(data, 0, minOf(data.size.toLong(), f.length() - within).toInt())
            } catch (e: IOException) { throw SevenZipException(e.message) }
            if (n <= 0) return 0
            pos += n
            return n
        }

        override fun close() { files.forEach { runCatching { it.close() } } }
    }
}
