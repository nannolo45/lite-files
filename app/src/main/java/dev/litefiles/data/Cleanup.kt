package dev.litefiles.data

import android.content.Context
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.litefiles.R
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest

/** How carefully a group of files has to be looked at before it goes. */
enum class CleanTier { SAFE, REVIEW, PERSONAL }

enum class CleanKind(@StringRes val label: Int, @StringRes val hint: Int, val tier: CleanTier) {
    PFM_TRASH(R.string.clean_pfm_trash, R.string.clean_pfm_trash_hint, CleanTier.SAFE),
    APP_TRASH(R.string.clean_app_trash, R.string.clean_app_trash_hint, CleanTier.SAFE),
    THUMBS(R.string.clean_thumbs, R.string.clean_thumbs_hint, CleanTier.SAFE),
    TEMP(R.string.clean_temp, R.string.clean_temp_hint, CleanTier.SAFE),
    EMPTY(R.string.clean_empty, R.string.clean_empty_hint, CleanTier.SAFE),
    LARGE(R.string.clean_large, R.string.clean_large_hint, CleanTier.REVIEW),
    MESSAGING(R.string.clean_messaging, R.string.clean_messaging_hint, CleanTier.REVIEW),
    DUPLICATES(R.string.clean_dupes, R.string.clean_dupes_hint, CleanTier.REVIEW),
    INSTALLERS(R.string.clean_apks, R.string.clean_apks_hint, CleanTier.REVIEW),
    RAW_JPG(R.string.clean_raw, R.string.clean_raw_hint, CleanTier.REVIEW),
    OLD_DOWNLOADS(R.string.clean_old, R.string.clean_old_hint, CleanTier.REVIEW),
    SCREENSHOTS(R.string.clean_shots, R.string.clean_shots_hint, CleanTier.PERSONAL),
}

/**
 * One row in a review list: usually one file, sometimes a group (a folder of WhatsApp videos, a trash batch).
 * [detail] is shown under the title; [preselected] rows start ticked.
 */
data class CleanItem(
    val key: String,
    val title: String,
    val detail: String,
    val files: List<File>,
    val bytes: Long,
    val modified: Long,
    val preselected: Boolean,
    /** Shown in front of the title (a file's extension, or a short tag for groups). */
    val tag: String,
    /** A file to draw a thumbnail from, if any. */
    val preview: File? = null,
)

data class CleanGroup(val kind: CleanKind, val items: List<CleanItem>, val count: Int) {
    val bytes: Long get() = items.sumOf { it.bytes }
}

data class CleanReport(val groups: List<CleanGroup>, val scannedFiles: Int, val at: Long) {
    fun group(k: CleanKind) = groups.firstOrNull { it.kind == k }
    fun bytes(t: CleanTier) = groups.filter { it.kind.tier == t }.sumOf { it.bytes }
}

/**
 * The storage scan behind Clean up. One walk over every storage volume feeds all the groups; each file lands in the
 * first group that claims it. Nothing here deletes anything.
 */
object Cleanup {
    /** Last finished scan, kept for the session so Home and the Clean up screen open instantly. */
    var last: CleanReport? by mutableStateOf(null)

    private const val MB = 1024L * 1024
    private const val DAY = 24L * 60 * 60 * 1000
    const val LARGE_BYTES = 100 * MB
    private const val OLD_DAYS = 90
    private const val SHOTS_DAYS = 30
    private const val DUPE_MIN = 256 * 1024L

    private val RAW = setOf("dng", "raf", "cr2", "cr3", "nef", "arw", "orf", "rw2", "pef", "srw", "x3f", "3fr", "nrw", "raw")
    private val TEMP_EXT = setOf("tmp", "temp", "crdownload", "part", "partial", "download", "log")
    private val KEEP_EMPTY = setOf("dcim", "download", "downloads", "pictures", "movies", "music", "documents", "alarms",
        "notifications", "podcasts", "ringtones", "recordings", "audiobooks", "android", "camera", "screenshots")
    private val APK_EXT = setOf("apk", "apks", "xapk", "apkm")

    /** Folder order for "which copy to keep": earlier wins. */
    private val KEEP_RANK = listOf("/dcim/", "/pictures/", "/documents/", "/music/", "/movies/", "/download/", "/telegram/", "/whatsapp/")

    private class Entry(val file: File, val size: Long, val modified: Long) {
        val name: String get() = file.name
        val ext: String get() = file.name.substringAfterLast('.', "").lowercase()
        val lowerPath: String get() = file.absolutePath.lowercase() + if (file.isDirectory) "/" else ""
    }

    fun scan(context: Context, roots: List<File>, progress: (Int) -> Unit = {}): CleanReport {
        val now = System.currentTimeMillis()
        val files = ArrayList<Entry>(32768)
        val thumbDirs = ArrayList<File>()
        val emptyDirs = ArrayList<File>()
        var seen = 0

        // Walk: returns true when the folder holds no files at any depth.
        fun walk(dir: File, depth: Int): Boolean {
            val kids = dir.listFiles() ?: return false
            var empty = true
            for (k in kids) {
                val lname = k.name.lowercase()
                if (k.isDirectory) {
                    if (depth == 0 && lname == "android") {
                        // Android/data and obb are closed to us; Android/media (WhatsApp) is readable.
                        File(k, "media").takeIf { it.isDirectory }?.let { walk(it, depth + 2) }
                        empty = false
                        continue
                    }
                    if (k.name == ".LiteFilesTrash") { empty = false; continue }
                    if (lname == ".thumbnails") { thumbDirs += k; empty = false; continue }
                    val kidEmpty = walk(k, depth + 1)
                    if (kidEmpty) {
                        if (!k.name.startsWith(".") && lname !in KEEP_EMPTY) emptyDirs += k else empty = false
                    } else empty = false
                } else {
                    empty = false
                    files += Entry(k, k.length(), k.lastModified())
                    if (++seen % 2000 == 0) progress(seen)
                }
            }
            return empty
        }
        roots.forEach { walk(it, 0) }
        progress(seen)

        val taken = HashSet<String>()
        fun claim(e: Entry): Boolean = taken.add(e.file.absolutePath)
        val groups = ArrayList<CleanGroup>()

        // PFM's own trash.
        Trash.list(roots).let { list ->
            if (list.isNotEmpty()) {
                val items = list.map { e ->
                    val size = sizeOf(e.file)
                    CleanItem("t:" + e.id, File(e.originalPath).name, File(e.originalPath).parent ?: "", listOf(e.file), size, e.deletedAt, true,
                        tagOf(e.file), e.file.takeIf { it.isFile })
                }
                groups += CleanGroup(CleanKind.PFM_TRASH, items, items.size)
            }
        }
        // Other apps' trash (MediaStore puts trashed media in ".trashed-<time>-name").
        files.filter { it.name.startsWith(".trashed-") && claim(it) }.let { l ->
            if (l.isNotEmpty()) groups += CleanGroup(CleanKind.APP_TRASH, l.map { fileItem(it, true, it.name.substringAfter('-').substringAfter('-')) }, l.size)
        }
        // Thumbnail caches: whole folders.
        thumbDirs.map { d -> d to sizeOf(d) }.filter { it.second > 0 }.let { l ->
            if (l.isNotEmpty()) groups += CleanGroup(CleanKind.THUMBS,
                l.map { (d, s) -> CleanItem("h:" + d.path, relative(d, roots), countText(d), listOf(d), s, d.lastModified(), true, "DIR") }, l.size)
        }
        // Temp files and logs, left alone for a day in case something is still writing them.
        files.filter { it.ext in TEMP_EXT && now - it.modified > DAY && claim(it) }.let { l ->
            if (l.isNotEmpty()) groups += CleanGroup(CleanKind.TEMP, l.sortedByDescending { it.size }.map { fileItem(it, true) }, l.size)
        }
        // Empty folders: only the outermost of a nested empty chain is listed.
        emptyDirs.filter { d -> emptyDirs.none { o -> o != d && d.absolutePath.startsWith(o.absolutePath + "/") } }.let { l ->
            if (l.isNotEmpty()) groups += CleanGroup(CleanKind.EMPTY,
                l.map { d -> CleanItem("e:" + d.path, d.name, relative(d.parentFile ?: d, roots), listOf(d), 0, d.lastModified(), true, "DIR") }, l.size)
        }

        // Installers: an APK is pre-ticked when a newer copy of the same app sits next to it, or is installed (PFM itself).
        val apks = files.filter { it.ext in APK_EXT && claim(it) }
        if (apks.isNotEmpty()) {
            val pm = context.packageManager
            data class Apk(val e: Entry, val pkg: String?, val code: Long, val label: String)
            val infos = apks.map { e ->
                val info = if (e.ext == "apk") runCatching { pm.getPackageArchiveInfo(e.file.path, 0) }.getOrNull() else null
                val code = info?.let { versionOf(it) } ?: -1L
                Apk(e, info?.packageName, code, info?.versionName ?: "")
            }
            val newest = infos.filter { it.pkg != null }.groupBy { it.pkg }.mapValues { (_, v) -> v.maxOf { it.code } }
            val items = infos.sortedByDescending { it.e.size }.map { a ->
                val installed = a.pkg?.let { p -> runCatching { pm.getPackageInfo(p, 0) }.getOrNull() }
                val instCode = installed?.let { versionOf(it) } ?: -1L
                val older = a.pkg != null && (a.code < (newest[a.pkg] ?: -1L) || (instCode >= 0 && a.code <= instCode))
                val note = when {
                    instCode >= 0 && a.code <= instCode -> context.getString(R.string.clean_apk_installed)
                    older -> context.getString(R.string.clean_apk_older)
                    else -> a.label.ifEmpty { relative(a.e.file.parentFile ?: a.e.file, roots) }
                }
                fileItem(a.e, older, note, roots)
            }
            groups += CleanGroup(CleanKind.INSTALLERS, items, items.size)
        }

        // Raw + JPG: the JPG copy of a raw photo, by folder + base name.
        run {
            val byDir = files.groupBy { it.file.parent }
            val jpgs = ArrayList<Entry>()
            for ((_, inDir) in byDir) {
                val raws = inDir.filter { it.ext in RAW }.map { it.name.substringBeforeLast('.').lowercase() }.toHashSet()
                if (raws.isEmpty()) continue
                inDir.filter { (it.ext == "jpg" || it.ext == "jpeg") && it.name.substringBeforeLast('.').lowercase() in raws }.forEach { jpgs += it }
            }
            val l = jpgs.filter { claim(it) }
            if (l.isNotEmpty()) groups += CleanGroup(CleanKind.RAW_JPG,
                l.sortedByDescending { it.modified }.map { fileItem(it, true, context.getString(R.string.clean_raw_has_raw), roots) }, l.size)
        }

        // Messaging media, one row per folder (WhatsApp Video, Telegram Images, the Sent folders…).
        run {
            val msg = files.filter { e ->
                val p = e.lowerPath
                ("/whatsapp/media/" in p || "/telegram/" in p) && !e.name.startsWith(".") && e.name != ".nomedia"
            }.filter { it.file.absolutePath !in taken }
            val rows = msg.groupBy { it.file.parentFile!! }.map { (dir, l) ->
                val sent = dir.name.equals("Sent", ignoreCase = true)
                val title = if (dir.name.equals("Sent", true)) (dir.parentFile?.name ?: "") + " · " + context.getString(R.string.clean_sent) else dir.name
                CleanItem("m:" + dir.path, title, context.resources.getQuantityString(R.plurals.files, l.size, l.size), l.map { it.file },
                    l.sumOf { it.size }, l.maxOf { it.modified }, sent, if ("/telegram/" in dir.absolutePath.lowercase()) "TG" else "WA",
                    l.firstOrNull { it.ext in setOf("jpg", "jpeg", "png", "webp", "mp4") }?.file)
            }.filter { it.bytes > 0 }.sortedByDescending { it.bytes }
            if (rows.isNotEmpty()) {
                msg.forEach { taken += it.file.absolutePath }
                groups += CleanGroup(CleanKind.MESSAGING, rows, rows.sumOf { it.files.size })
            }
        }

        // Duplicates: same size, then the same first and last 64 KB, then the same full hash.
        run {
            val pool = files.filter { it.size >= DUPE_MIN && it.file.absolutePath !in taken }.groupBy { it.size }.values.filter { it.size > 1 }
            val items = ArrayList<CleanItem>()
            var groupsFound = 0
            for (same in pool) {
                for (bySample in same.groupBy { sampleHash(it.file) }.filterKeys { it != null }.values.filter { it.size > 1 }) {
                    for (byFull in bySample.groupBy { fullHash(it.file) }.filterKeys { it != null }.values.filter { it.size > 1 }) {
                        val keep = byFull.sortedWith(compareBy<Entry> { rank(it.lowerPath) }.thenBy { it.modified }).first()
                        groupsFound++
                        byFull.filter { it !== keep }.forEach { e ->
                            taken += e.file.absolutePath
                            items += fileItem(e, true, context.getString(R.string.clean_dupe_of, relative(keep.file, roots)), roots)
                        }
                    }
                }
            }
            if (items.isNotEmpty()) groups += CleanGroup(CleanKind.DUPLICATES, items.sortedByDescending { it.bytes }, items.size)
        }

        // Screenshots and screen recordings older than a month.
        files.filter { e ->
            val p = e.lowerPath
            ("/screenshots/" in p || "/screen recordings/" in p || "/screenrecorder/" in p || "/screen_recordings/" in p) &&
                now - e.modified > SHOTS_DAYS * DAY && e.file.absolutePath !in taken
        }.let { l ->
            l.forEach { taken += it.file.absolutePath }
            if (l.isNotEmpty()) groups += CleanGroup(CleanKind.SCREENSHOTS, l.sortedBy { it.modified }.map { fileItem(it, false, null, roots) }, l.size)
        }

        // Large files.
        files.filter { it.size >= LARGE_BYTES && claim(it) }.let { l ->
            if (l.isNotEmpty()) groups += CleanGroup(CleanKind.LARGE, l.sortedByDescending { it.size }.map { fileItem(it, false, null, roots) }, l.size)
        }

        // Old downloads.
        files.filter { e ->
            "/download/" in e.lowerPath && now - e.modified > OLD_DAYS * DAY && !e.name.startsWith(".") && claim(e)
        }.let { l ->
            if (l.isNotEmpty()) groups += CleanGroup(CleanKind.OLD_DOWNLOADS, l.sortedByDescending { it.size }.map { fileItem(it, false, null, roots) }, l.size)
        }

        return CleanReport(groups.sortedBy { it.kind.ordinal }, seen, now).also { last = it }
    }

    @Suppress("DEPRECATION")
    private fun versionOf(p: android.content.pm.PackageInfo): Long = if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode.toLong()

    private fun rank(lowerPath: String): Int = KEEP_RANK.indexOfFirst { it in lowerPath }.let { if (it < 0) KEEP_RANK.size else it }

    private fun fileItem(e: Entry, pre: Boolean, note: String? = null, roots: List<File> = emptyList()) = CleanItem(
        key = "f:" + e.file.path,
        title = e.name,
        detail = note ?: relative(e.file.parentFile ?: e.file, roots),
        files = listOf(e.file), bytes = e.size, modified = e.modified, preselected = pre,
        tag = e.ext.uppercase().take(4).ifEmpty { "FILE" }, preview = e.file,
    )

    private fun tagOf(f: File) = if (f.isDirectory) "DIR" else f.name.substringAfterLast('.', "").uppercase().take(4).ifEmpty { "FILE" }

    private fun countText(d: File): String = (d.list()?.size ?: 0).toString()

    /** Path under its storage volume, e.g. "Download/Telegram". */
    fun relative(f: File, roots: List<File>): String {
        val r = roots.firstOrNull { f.absolutePath == it.absolutePath || f.absolutePath.startsWith(it.absolutePath + "/") } ?: return f.absolutePath
        return f.absolutePath.removePrefix(r.absolutePath).trimStart('/').ifEmpty { "/" }
    }

    fun sizeOf(f: File): Long = if (f.isDirectory) (f.listFiles()?.sumOf { sizeOf(it) } ?: 0L) else f.length()

    private fun sampleHash(f: File): String? = runCatching {
        RandomAccessFile(f, "r").use { r ->
            val md = MessageDigest.getInstance("MD5")
            val buf = ByteArray(64 * 1024)
            val n1 = r.read(buf); if (n1 > 0) md.update(buf, 0, n1)
            if (r.length() > buf.size * 2) { r.seek(r.length() - buf.size); val n2 = r.read(buf); if (n2 > 0) md.update(buf, 0, n2) }
            md.digest().joinToString("") { "%02x".format(it) }
        }
    }.getOrNull()

    private fun fullHash(f: File): String? = runCatching {
        f.inputStream().buffered(256 * 1024).use { input ->
            val md = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(256 * 1024)
            while (true) { val n = input.read(buf); if (n <= 0) break; md.update(buf, 0, n) }
            md.digest().joinToString("") { "%02x".format(it) }
        }
    }.getOrNull()

    /** What a sweep did, checked on disk afterwards. */
    data class SweepResult(val freed: Long, val files: Int, val failed: Int, val goneKeys: Set<String>)

    /** Delete for good (Safe group), reporting progress as (done, total) rows. Every row is checked on disk after. */
    fun deleteForever(items: List<CleanItem>, roots: List<File>, progress: (Int, Int) -> Unit = { _, _ -> }): SweepResult {
        var freed = 0L; var failed = 0; var files = 0
        val gone = HashSet<String>()
        items.forEachIndexed { n, it ->
            for (f in it.files) {
                val inTrash = f.absolutePath.contains("/.LiteFilesTrash/")
                runCatching {
                    when {
                        inTrash -> Trash.deleteForever(listOf(f), roots)
                        f.isDirectory && it.key.startsWith("h:") -> f.listFiles()?.forEach { c -> c.deleteRecursively() }
                        else -> f.deleteRecursively()
                    }
                }
            }
            if (isGone(it)) { freed += it.bytes; files += it.files.size; gone += it.key } else failed++
            progress(n + 1, items.size)
        }
        return SweepResult(freed, files, failed, gone)
    }

    /** Forget rows that are gone from disk, so the cached report stays truthful after a clean. */
    @Synchronized
    fun drop(keys: Set<String>) {
        val r = last ?: return
        last = r.copy(groups = r.groups.map { g ->
            val items = g.items.filter { it.key !in keys }
            g.copy(items = items, count = if (g.kind == CleanKind.MESSAGING) items.sumOf { it.files.size } else items.size)
        }.filter { it.items.isNotEmpty() })
    }

    /** Forget rows whose files were deleted or moved elsewhere in the app, such as by emptying the trash. */
    fun prune() {
        val r = last ?: return
        val gone = r.groups.flatMap { it.items }.filter(::isGone).mapTo(HashSet()) { it.key }
        if (gone.isNotEmpty()) drop(gone)
    }

    /** Nothing is left to clean in this row. A thumbnail folder ("h:") stays and is only emptied. */
    private fun isGone(it: CleanItem): Boolean =
        if (it.key.startsWith("h:")) it.files.all { d -> d.list()?.isEmpty() ?: true } else it.files.none { f -> f.exists() }

    /** Put rows back into the cached report (after Undo). */
    @Synchronized
    fun restore(kind: CleanKind, items: List<CleanItem>) {
        val r = last ?: return
        val existing = r.groups.firstOrNull { it.kind == kind }
        val merged = ((existing?.items ?: emptyList()) + items).distinctBy { it.key }.sortedByDescending { it.bytes }
        val g = CleanGroup(kind, merged, if (kind == CleanKind.MESSAGING) merged.sumOf { it.files.size } else merged.size)
        last = r.copy(groups = (r.groups.filter { it.kind != kind } + g).sortedBy { it.kind.ordinal })
    }
}
