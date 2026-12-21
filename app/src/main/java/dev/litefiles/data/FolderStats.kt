package dev.litefiles.data

import android.os.SystemClock
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/** A folder's total size (every level) and what sits directly inside it (first level only). */
data class FolderStat(val bytes: Long, val files: Int, val folders: Int)

/**
 * Folder sizes for list rows, worked out in the background and remembered until files change.
 * A size that may be out of date is kept as [last], to show while the new one is counted.
 * [generation] changes when sizes expire, so rows ask again.
 */
object FolderStats {
    /** Other apps' changes deep inside a folder go unnoticed, so a size is counted again after this long. */
    private const val MAX_AGE = 5 * 60_000L

    private class Entry(val modified: Long, val countedAt: Long, val stat: FolderStat, val expired: Boolean = false)

    private val cache = ConcurrentHashMap<String, Entry>()
    /** Goes up on every change, so a count that was running meanwhile isn't trusted afterwards. */
    private val changes = AtomicLong()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val io = Dispatchers.IO.limitedParallelism(2)

    val generation = mutableIntStateOf(0)

    /** The size, if it is known and up to date. */
    fun cached(dir: File): FolderStat? = cache[dir.absolutePath]?.takeIf {
        !it.expired && it.modified == dir.lastModified() && SystemClock.elapsedRealtime() - it.countedAt < MAX_AGE
    }?.stat

    /** The size as last counted, even if it may be out of date. */
    fun last(dir: File): FolderStat? = cache[dir.absolutePath]?.stat

    suspend fun get(dir: File): FolderStat = cached(dir) ?: withContext(io) {
        cached(dir) ?: run {
            val before = changes.get()
            val modified = dir.lastModified()
            val stat = compute(dir)
            // compute() makes the check and the store one step, so a change can't slip in between them.
            cache.compute(dir.absolutePath) { _, _ ->
                Entry(modified, SystemClock.elapsedRealtime(), stat, expired = changes.get() != before)
            }
            stat
        }
    }

    /** These files or folders changed: count again only the folders that hold them (or are inside them). */
    fun expire(changed: ChangedPaths) = expireIf { changed.affects(it) }

    /** Anything may have changed: count every folder again. */
    fun expireAll() = expireIf { true }

    private fun expireIf(affected: (String) -> Boolean) {
        changes.incrementAndGet()
        for (path in cache.keys) if (affected(path)) {
            cache.computeIfPresent(path) { _, e -> Entry(e.modified, e.countedAt, e.stat, expired = true) }
        }
        generation.intValue++
    }

    private fun compute(dir: File): FolderStat {
        var files = 0
        var folders = 0
        dir.listFiles()?.forEach { if (it.isDirectory) folders++ else files++ }
        var bytes = 0L
        try {
            // Symbolic links are not followed, so a link back up the tree can't loop forever.
            Files.walkFileTree(dir.toPath(), object : SimpleFileVisitor<Path>() {
                override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                    if (attrs.isRegularFile) bytes += attrs.size()
                    return FileVisitResult.CONTINUE
                }
                override fun visitFileFailed(file: Path, exc: IOException): FileVisitResult = FileVisitResult.CONTINUE
            })
        } catch (_: Exception) { }
        return FolderStat(bytes, files, folders)
    }
}
