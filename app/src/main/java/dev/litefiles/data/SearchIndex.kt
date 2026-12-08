package dev.litefiles.data

import java.io.File
import java.util.Locale

/**
 * A list of every path under a folder, built once in the background so each keystroke only filters
 * names in memory instead of walking the disk again. Appends happen on one thread; readers take a snapshot.
 */
class SearchIndex(val root: File, val showHidden: Boolean) {
    private val lock = Any()
    private val paths = ArrayList<String>(16_384)
    private val names = ArrayList<String>(16_384) // lowercase file names, same order as paths
    @Volatile var done = false
        private set
    @Volatile var builtAt = 0L
        private set

    /** Walks the tree breadth-first, so nearby folders are searchable first. Calls [onProgress] now and then. */
    fun build(isActive: () -> Boolean, onProgress: () -> Unit) {
        val rootPath = root.absolutePath.trimEnd('/')
        // Android/data and Android/obb are closed to apps on recent Android and only slow the walk down.
        val skip = setOf("$rootPath/Android/data", "$rootPath/Android/obb")
        val queue = ArrayDeque<String>()
        queue.add(rootPath)
        val batchP = ArrayList<String>(512)
        val batchN = ArrayList<String>(512)
        var last = System.currentTimeMillis()
        fun flush() {
            synchronized(lock) { paths.addAll(batchP); names.addAll(batchN) }
            batchP.clear(); batchN.clear()
        }
        while (queue.isNotEmpty()) {
            if (!isActive()) return
            val dir = queue.removeFirst()
            val children = File(dir).list() ?: continue
            for (name in children) {
                if (!showHidden && name.startsWith(".")) continue
                val p = "$dir/$name"
                batchP += p
                batchN += name.lowercase(Locale.ROOT)
                // A cheap check first: most names have an extension, and files are not walked.
                if (p !in skip && File(p).isDirectory) queue.add(p)
            }
            if (batchP.size >= 512) flush()
            val now = System.currentTimeMillis()
            if (now - last > 300) { flush(); last = now; onProgress() }
        }
        flush()
        builtAt = System.currentTimeMillis()
        done = true
        onProgress()
    }

    /** Paths whose name contains [query], best matches first (name starts with it), at most [limit]. */
    fun find(query: String, limit: Int): List<String> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return emptyList()
        val namesArr: Array<String>
        val pathsArr: Array<String>
        synchronized(lock) { namesArr = names.toTypedArray(); pathsArr = paths.toTypedArray() }
        val starts = ArrayList<String>()
        val contains = ArrayList<String>()
        for (i in namesArr.indices) {
            val at = namesArr[i].indexOf(q)
            if (at < 0) continue
            if (at == 0) starts += pathsArr[i] else if (contains.size < limit) contains += pathsArr[i]
            if (starts.size >= limit) break
        }
        return (starts + contains).take(limit)
    }
}
