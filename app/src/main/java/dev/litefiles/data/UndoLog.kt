package dev.litefiles.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class UndoKind { TRASH, MOVE, RENAME }

/** One change that can be taken back. [moves]: where each item was, and where it is now. */
data class UndoEntry(val id: Long, val kind: UndoKind, val at: Long, val moves: List<Pair<File, File>>)

/**
 * The last changes to files on the phone (moves to the trash, moves and renames), newest first. Kept in a small
 * file so they can still be undone after PFM was closed.
 */
class UndoLog(private val store: File) {
    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<List<UndoEntry>> = _entries

    /** Remember a change. Returns its entry, or null when nothing was changed. */
    @Synchronized
    fun add(kind: UndoKind, moves: List<Pair<File, File>>): UndoEntry? {
        if (moves.isEmpty()) return null
        val now = System.currentTimeMillis()
        val e = UndoEntry(maxOf(now, (_entries.value.maxOfOrNull { it.id } ?: 0L) + 1), kind, now, moves)
        save((listOf(e) + _entries.value).take(MAX))
        return e
    }

    /** Forget trashed items that are gone for good (the trash was emptied) or were restored from the Trash. */
    @Synchronized
    fun prune() {
        val kept = _entries.value.mapNotNull { e ->
            if (e.kind != UndoKind.TRASH) e
            else e.copy(moves = e.moves.filter { it.second.exists() }).takeIf { it.moves.isNotEmpty() }
        }
        if (kept != _entries.value) save(kept)
    }

    @Synchronized
    fun clear() = save(emptyList())

    /**
     * Take [entry] back. What can't be (the file was moved, changed name or was deleted since) stays in the list,
     * so undoing the later change first still works. Returns the items put back, as they are named now.
     */
    fun undo(entry: UndoEntry, roots: List<File>, onProgress: (String) -> Unit): List<File> {
        val back = ArrayList<File>()
        val undone = HashSet<Pair<File, File>>()
        try {
            when (entry.kind) {
                UndoKind.TRASH -> entry.moves.filter { it.second.exists() }.forEach { m ->
                    if (Trash.restore(listOf(m.second), roots) > 0) { undone += m; back += m.first }
                }
                UndoKind.MOVE -> entry.moves.asReversed().forEach { m ->
                    if (m.second.exists()) { back += moveBack(m.second, m.first, onProgress); undone += m }
                }
                UndoKind.RENAME -> BulkRename.groups(entry.moves, parentsFirst = true).forEach { group ->
                    val found = group.filter { it.second.exists() }
                    val leaving = found.mapTo(HashSet()) { it.second.name.lowercase() }
                    // Skip a file whose old name is taken by something that isn't being renamed itself.
                    val ok = found.filter { (old, _) -> old.name.lowercase() in leaving || !old.exists() }
                    BulkRename.apply(ok.map { it.second to it.first })
                    undone += ok
                    back += ok.map { it.first }
                }
            }
        } finally {
            settle(entry.id, undone)
        }
        return back
    }

    /** Back to [old], under another name if something took its place meanwhile. */
    private fun moveBack(now: File, old: File, onProgress: (String) -> Unit): File {
        val dir = old.parentFile ?: throw OpException(dev.litefiles.R.string.err_restore, old.name)
        dir.mkdirs()
        val target = FileOps.uniqueTarget(dir, old.name)
        if (now.renameTo(target)) return target
        // Another storage volume: copy it over, then give it its old name if the move had changed it.
        val made = Transfer.run(listOf(now), dir, move = true, OnClash.KEEP_BOTH, onProgress).created.firstOrNull()
            ?: throw OpException(dev.litefiles.R.string.err_restore, old.name)
        if (made.name == target.name || target.exists()) return made
        return if (made.renameTo(target)) target else made
    }

    @Synchronized
    private fun settle(id: Long, undone: Set<Pair<File, File>>) = save(
        _entries.value.mapNotNull { e ->
            if (e.id != id) e else e.copy(moves = e.moves.filter { it !in undone }).takeIf { it.moves.isNotEmpty() }
        },
    )

    private fun save(list: List<UndoEntry>) {
        _entries.value = list
        val json = JSONArray()
        list.forEach { e ->
            val moves = JSONArray()
            e.moves.forEach { (from, to) -> moves.put(from.path).put(to.path) }
            json.put(JSONObject().put("id", e.id).put("kind", e.kind.name).put("at", e.at).put("moves", moves))
        }
        // Losing the history must never make the operation itself look failed.
        runCatching {
            val tmp = File(store.path + ".tmp")
            tmp.writeText(json.toString())
            tmp.renameTo(store)
        }
    }

    private fun load(): List<UndoEntry> = runCatching {
        if (!store.exists()) return emptyList()
        val json = JSONArray(store.readText())
        (0 until json.length()).map { i ->
            val o = json.getJSONObject(i)
            val m = o.getJSONArray("moves")
            UndoEntry(
                o.getLong("id"), UndoKind.valueOf(o.getString("kind")), o.getLong("at"),
                (0 until m.length() step 2).map { File(m.getString(it)) to File(m.getString(it + 1)) },
            )
        }
    }.getOrDefault(emptyList())

    companion object {
        private const val MAX = 20
        @Volatile private var instance: UndoLog? = null
        fun get(context: Context): UndoLog = instance ?: synchronized(this) {
            instance ?: UndoLog(File(context.applicationContext.filesDir, "undo.json")).also { instance = it }
        }
    }
}
