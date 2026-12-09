package dev.litefiles.data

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

/** A folder's total size (every level) and what sits directly inside it (first level only). */
data class FolderStat(val bytes: Long, val files: Int, val folders: Int)

/**
 * Folder sizes for list rows, worked out in the background and remembered until files change.
 * [generation] changes when the cache is cleared, so rows ask again.
 */
object FolderStats {
    private val cache = ConcurrentHashMap<String, Pair<Long, FolderStat>>()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val io = Dispatchers.IO.limitedParallelism(2)

    val generation = mutableIntStateOf(0)

    fun cached(dir: File): FolderStat? =
        cache[dir.absolutePath]?.takeIf { it.first == dir.lastModified() }?.second

    suspend fun get(dir: File): FolderStat = cached(dir) ?: withContext(io) {
        cached(dir) ?: compute(dir).also { cache[dir.absolutePath] = dir.lastModified() to it }
    }

    fun clear() {
        cache.clear()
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
