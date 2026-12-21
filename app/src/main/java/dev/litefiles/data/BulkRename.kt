package dev.litefiles.data

import dev.litefiles.R
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** How letters are written in the new names. */
enum class NameCase { KEEP, LOWER, UPPER, TITLE }

/**
 * What to do to every name. [pattern] may hold {name}, {n} (a counter) and {date} (the file's date);
 * [find] is replaced with [replace] in the old name first. The extension always stays.
 */
data class RenameRule(
    val pattern: String = NAME,
    val find: String = "",
    val replace: String = "",
    val case: NameCase = NameCase.KEEP,
    val start: Int = 1,
    val digits: Int = 1,
) {
    companion object {
        const val NAME = "{name}"
        const val NUMBER = "{n}"
        const val DATE = "{date}"
    }
}

/** A file as the preview needs it, read once so typing never touches the disk. */
data class RenameSource(val file: File, val isDir: Boolean, val modified: Long)

/** Why a new name can't be used, or [SAME] when nothing changes. */
enum class RenameStatus { OK, SAME, INVALID, DUPLICATE, TAKEN }

data class RenameLine(val file: File, val newName: String, val status: RenameStatus)

/** Renaming many files at once: works out the names, checks them, and renames all or none. */
object BulkRename {
    private val doubleExt = Regex("(.+)(\\.tar\\.[a-z0-9]{1,4})", RegexOption.IGNORE_CASE)
    private val token = Regex("\\{(name|n|date)\\}")

    /** Shared storage and SD cards treat "A.jpg" and "a.jpg" as the same file. */
    private fun key(name: String) = name.lowercase(Locale.ROOT)

    /** "photo.jpg" -> "photo" and ".jpg". Folders and dot files have no extension. */
    fun split(name: String, isDir: Boolean): Pair<String, String> {
        if (isDir) return name to ""
        doubleExt.matchEntire(name)?.let { return it.groupValues[1] to it.groupValues[2] }
        val dot = name.lastIndexOf('.')
        return if (dot > 0) name.substring(0, dot) to name.substring(dot) else name to ""
    }

    /** The names already in the folders of [files], by folder path. Reads the disk. */
    fun existing(files: List<File>): Map<String, Set<String>> =
        files.mapNotNull { it.parentFile }.distinct().associate { d -> d.path to d.list().orEmpty().mapTo(HashSet()) { key(it) } }

    fun preview(sources: List<RenameSource>, rule: RenameRule, existing: Map<String, Set<String>>): List<RenameLine> {
        val dates = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
        val names = sources.mapIndexed { i, s ->
            val (base, ext) = split(s.file.name, s.isDir)
            val old = if (rule.find.isEmpty()) base else base.replace(rule.find, rule.replace, ignoreCase = true)
            // One pass, so a file whose own name holds "{n}" is not expanded again.
            val made = token.replace(rule.pattern) { m ->
                when (m.value) {
                    RenameRule.NAME -> old
                    RenameRule.NUMBER -> (rule.start.toLong() + i).toString().padStart(rule.digits, '0')
                    else -> dates.format(Date(s.modified))
                }
            }
            val cased = when (rule.case) {
                NameCase.KEEP -> made
                NameCase.LOWER -> made.lowercase()
                NameCase.UPPER -> made.uppercase()
                NameCase.TITLE -> titleCase(made)
            }.trim()
            cased to ext
        }
        // Names are compared inside each folder: a selection from a search can span many.
        val own = HashMap<String, MutableSet<String>>()
        val wanted = HashMap<Pair<String, String>, Int>()
        sources.forEachIndexed { i, s ->
            val dir = s.file.parent.orEmpty()
            own.getOrPut(dir) { HashSet() } += key(s.file.name)
            wanted.merge(dir to key(names[i].first + names[i].second), 1, Int::plus)
        }
        return sources.mapIndexed { i, s ->
            val (base, ext) = names[i]
            val name = base + ext
            val dir = s.file.parent.orEmpty()
            val k = key(name)
            val status = when {
                base.isEmpty() || !valid(name) -> RenameStatus.INVALID
                wanted.getValue(dir to k) > 1 -> RenameStatus.DUPLICATE
                name == s.file.name -> RenameStatus.SAME
                k in existing[dir].orEmpty() && k !in own.getValue(dir) -> RenameStatus.TAKEN
                else -> RenameStatus.OK
            }
            RenameLine(s.file, name, status)
        }
    }

    private fun titleCase(s: String): String {
        val out = StringBuilder(s.length)
        var start = true
        for (c in s) {
            out.append(if (start) c.titlecaseChar() else c.lowercaseChar())
            start = !c.isLetterOrDigit() && c != '\'' && c != '’'
        }
        return out.toString()
    }

    private fun valid(name: String) =
        '/' !in name && '\u0000' !in name && name != "." && name != ".." && name.toByteArray().size <= 255

    /**
     * Rename every pair (old file, new file in the same folder), or none: a failure puts back what was done.
     * Names may swap or shift along (1 to 2, 2 to 3). [parentsFirst] is for undoing, where a renamed folder
     * has to get its name back before the files in it can be found.
     */
    fun apply(pairs: List<Pair<File, File>>, parentsFirst: Boolean = false) {
        val done = ArrayList<Pair<File, File>>()
        try {
            for (group in groups(pairs, parentsFirst)) applyFolder(group, done)
        } catch (e: Exception) {
            done.asReversed().forEach { (from, to) -> to.renameTo(from) }
            throw e
        }
    }

    /** Pairs by folder: deepest folders first, or last with [parentsFirst]. */
    fun groups(pairs: List<Pair<File, File>>, parentsFirst: Boolean): List<List<Pair<File, File>>> {
        val byDir = pairs.groupBy { it.first.parent.orEmpty() }.entries.sortedBy { e -> e.key.count { it == '/' } }
        return (if (parentsFirst) byDir else byDir.asReversed()).map { it.value }
    }

    private fun applyFolder(pairs: List<Pair<File, File>>, done: MutableList<Pair<File, File>>) {
        fun move(from: File, to: File) {
            if (to.exists()) throw OpException(R.string.err_exists, to.name)
            if (!from.renameTo(to)) throw OpException(R.string.err_rename_one, from.name)
            done += from to to
        }
        val pending = LinkedHashMap<String, Pair<File, File>>()
        pairs.forEach { pending[key(it.first.name)] = it }
        while (pending.isNotEmpty()) {
            // Follow who sits on whose new name, then rename from the free end back.
            val chain = LinkedHashMap<String, Pair<File, File>>()
            var k = pending.keys.first()
            while (true) {
                val p = pending[k] ?: break
                if (k in chain) break
                chain[k] = p
                k = key(p.second.name)
            }
            val order = chain.values.reversed()
            // A closed loop (a swap, or only a change of case) has no free end: one file steps aside first.
            val last = order.first()
            val aside = if (k in chain) File(last.first.parentFile, ".pfm-rename-${System.nanoTime()}") else null
            if (aside != null) move(last.first, aside)
            order.drop(if (aside != null) 1 else 0).forEach { (from, to) -> move(from, to) }
            if (aside != null) move(aside, last.second)
            chain.keys.forEach { pending.remove(it) }
        }
    }
}
