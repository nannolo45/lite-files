package dev.litefiles.data

/**
 * The files and folders an operation touched, for updating what the app remembers about them (folder sizes,
 * the search index) without throwing the rest away. Lookups climb the path, so they stay quick for long lists.
 */
class ChangedPaths(paths: Collection<String>) {
    private val all = paths.mapTo(HashSet()) { it.trimEnd('/').ifEmpty { "/" } }

    /** The changed paths, leaving out those inside another one. */
    val tops: List<String> = all.filter { p -> parents(p).none { it in all } }

    private val above: Set<String> = tops.flatMapTo(HashSet()) { parents(it) }

    /** [path] changed, or sits inside something that did. */
    fun covers(path: String): Boolean = path in all || parents(path).any { it in all }

    /** Whether a folder's total size may be different now: it changed, is inside a change, or holds one. */
    fun affects(folder: String): Boolean = folder in above || covers(folder)

    private fun parents(path: String): Sequence<String> =
        generateSequence(parent(path)) { parent(it) }

    private fun parent(path: String): String? = when (val cut = path.lastIndexOf('/')) {
        -1 -> null
        0 -> if (path.length > 1) "/" else null
        else -> path.substring(0, cut)
    }
}
