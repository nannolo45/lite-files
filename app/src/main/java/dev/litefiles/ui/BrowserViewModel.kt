package dev.litefiles.ui

import android.app.Application
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.litefiles.data.FileItem
import dev.litefiles.data.FileOps
import dev.litefiles.data.Settings
import dev.litefiles.data.SettingsStore
import dev.litefiles.data.StorageRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class Clipboard(val files: List<File>, val cut: Boolean)

data class UiState(
    val dir: File = Environment.getExternalStorageDirectory(),
    val items: List<FileItem> = emptyList(),
    val loading: Boolean = true,
    val selection: Set<String> = emptySet(),
    val clipboard: Clipboard? = null,
    val searchActive: Boolean = false,
    val query: String = "",
    val searchResults: List<FileItem>? = null,
    val searching: Boolean = false,
    val busy: String? = null,
    val roots: List<StorageRoot> = emptyList(),
)

class BrowserViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore.get(app)
    val settings: StateFlow<Settings> = store.state

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Remembered scroll positions per folder: path -> (index, offset). */
    val scrollPositions = HashMap<String, Pair<Int, Int>>()

    var pickMode = false

    private var loadJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            // Re-sort / re-filter when list-affecting settings change.
            var last = settings.value
            settings.drop(1).collect { s ->
                if (s.showHidden != last.showHidden || s.sortBy != last.sortBy ||
                    s.sortAsc != last.sortAsc || s.foldersFirst != last.foldersFirst
                ) refresh()
                last = s
            }
        }
    }

    fun updateSettings(t: (Settings) -> Settings) = store.update(t)

    fun refreshRoots() {
        viewModelScope.launch {
            val roots = withContext(Dispatchers.IO) { FileOps.storageRoots(getApplication()) }
            _state.update { it.copy(roots = roots) }
        }
    }

    fun open(dir: File) {
        if (!dir.isDirectory) return
        _state.update {
            it.copy(dir = dir, selection = emptySet(), searchActive = false, query = "", searchResults = null)
        }
        refresh()
    }

    fun refresh() {
        val dir = _state.value.dir
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            val items = withContext(Dispatchers.IO) { FileOps.list(dir, settings.value) }
            if (_state.value.dir == dir) {
                val valid = items.mapTo(HashSet()) { it.path }
                _state.update { it.copy(items = items, loading = false, selection = it.selection.filterTo(HashSet()) { p -> p in valid }) }
            }
        }
        if (_state.value.searchActive && _state.value.query.isNotBlank()) setQuery(_state.value.query)
    }

    /** Root of the storage volume that contains the current folder, if any. */
    fun currentRoot(): File? {
        val dir = _state.value.dir.absolutePath
        return _state.value.roots.map { it.dir }
            .ifEmpty { listOf(Environment.getExternalStorageDirectory()) }
            .firstOrNull { dir == it.absolutePath || dir.startsWith(it.absolutePath + "/") }
    }

    /** Go up one level. Returns false when already at the top. */
    fun up(): Boolean {
        val s = _state.value
        val root = currentRoot()
        if (root != null && s.dir.absolutePath == root.absolutePath) return false
        val parent = s.dir.parentFile ?: return false
        if (!parent.canRead() && root == null) return false
        open(parent)
        return true
    }

    // ---- selection ----
    fun toggleSelect(item: FileItem) = _state.update {
        val sel = it.selection.toMutableSet()
        if (!sel.add(item.path)) sel.remove(item.path)
        it.copy(selection = sel)
    }

    fun selectAll() = _state.update { s ->
        val list = s.searchResults ?: s.items
        s.copy(selection = list.mapTo(HashSet()) { it.path })
    }

    fun clearSelection() = _state.update { it.copy(selection = emptySet()) }

    fun selectedFiles(): List<File> = _state.value.selection.map { File(it) }

    // ---- search ----
    fun setSearchActive(active: Boolean) = _state.update {
        if (active) it.copy(searchActive = true, selection = emptySet())
        else it.copy(searchActive = false, query = "", searchResults = null, searching = false)
    }.also { if (!active) searchJob?.cancel() }

    fun setQuery(q: String) {
        _state.update { it.copy(query = q) }
        searchJob?.cancel()
        if (q.isBlank()) {
            _state.update { it.copy(searchResults = null, searching = false) }
            return
        }
        val root = _state.value.dir
        searchJob = viewModelScope.launch {
            delay(250)
            _state.update { it.copy(searching = true) }
            val results = withContext(Dispatchers.IO) {
                val res = FileOps.search(root, q, settings.value.showHidden) { isActive }
                res.sortedWith(FileOps.comparator(settings.value))
            }
            _state.update { it.copy(searchResults = results, searching = false) }
        }
    }

    // ---- clipboard / operations ----
    fun copySelection(cut: Boolean) {
        val files = selectedFiles()
        if (files.isEmpty()) return
        _state.update { it.copy(clipboard = Clipboard(files, cut), selection = emptySet()) }
        say("${files.size} item${if (files.size == 1) "" else "s"} ${if (cut) "ready to move" else "copied"}")
    }

    fun clearClipboard() = _state.update { it.copy(clipboard = null) }

    fun paste() {
        val clip = _state.value.clipboard ?: return
        val dest = _state.value.dir
        runOp(if (clip.cut) "Moving" else "Copying") { progress ->
            val created = FileOps.transfer(clip.files, dest, clip.cut, progress)
            FileOps.scan(getApplication(), created + if (clip.cut) clip.files else emptyList())
            _state.update { it.copy(clipboard = null) }
            "${created.size} item${if (created.size == 1) "" else "s"} ${if (clip.cut) "moved" else "copied"}"
        }
    }

    fun delete(files: List<File>) {
        runOp("Deleting") {
            val n = FileOps.delete(files)
            FileOps.scan(getApplication(), files)
            _state.update { s -> s.copy(clipboard = s.clipboard?.let { c -> c.copy(files = c.files - files.toSet()) }?.takeIf { it.files.isNotEmpty() }) }
            if (n == files.size) "Deleted $n item${if (n == 1) "" else "s"}" else "Deleted $n of ${files.size}"
        }
    }

    fun rename(file: File, newName: String) = runOp(null) {
        val t = FileOps.rename(file, newName.trim())
        FileOps.scan(getApplication(), listOf(file, t))
        null
    }

    fun mkdir(name: String) = runOp(null) { FileOps.mkdir(_state.value.dir, name.trim()); null }

    fun newFile(name: String) = runOp(null) { FileOps.newFile(_state.value.dir, name.trim()); null }

    fun toggleBookmark(dir: File) = updateSettings { s ->
        val p = dir.absolutePath
        s.copy(bookmarks = if (p in s.bookmarks) s.bookmarks - p else s.bookmarks + p)
    }

    private fun runOp(label: String?, block: suspend ((String) -> Unit) -> String?) {
        viewModelScope.launch {
            if (label != null) _state.update { it.copy(busy = label) }
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    block { name -> _state.update { it.copy(busy = "$label $name") } }
                }
            }
            _state.update { it.copy(busy = null, selection = emptySet()) }
            result.onSuccess { msg -> msg?.let { say(it) } }
                .onFailure { e -> say(e.message ?: "Something went wrong") }
            refresh()
        }
    }

    fun say(msg: String) {
        _messages.trySend(msg)
    }
}
