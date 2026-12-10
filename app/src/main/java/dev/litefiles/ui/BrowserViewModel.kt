package dev.litefiles.ui

import android.app.Application
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.litefiles.R
import dev.litefiles.data.Category
import dev.litefiles.data.OpException
import dev.litefiles.data.FileItem
import dev.litefiles.data.Library
import dev.litefiles.data.FileOps
import dev.litefiles.data.Settings
import dev.litefiles.data.SortRule
import dev.litefiles.data.SettingsStore
import dev.litefiles.data.StorageRoot
import dev.litefiles.data.Trash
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

/** Network items waiting to be pasted, with the connection they came from. */
data class RemoteClip(val conn: dev.litefiles.data.net.NetConn, val dir: String, val entries: List<dev.litefiles.data.net.RemoteEntry>)

/** Copied or cut items: local [files], or network items in [remote]. */
data class Clipboard(val files: List<File>, val cut: Boolean, val remote: RemoteClip? = null) {
    val count: Int get() = remote?.entries?.size ?: files.size
}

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
    /** Start screen (dashboard) vs folder browsing. */
    val home: Boolean = true,
    /** A category or the trash, shown instead of a folder. */
    val virtual: Virtual? = null,
    val virtualItems: List<FileItem>? = null,
    val recents: List<FileItem> = emptyList(),
    /** A refresh the user asked for is running (shown as a progress bar). */
    val refreshing: Boolean = false,
    /** A file to scroll to and flash briefly, after "Go to location". */
    val highlight: String? = null,
)

sealed interface Virtual {
    data class Cat(val category: Category) : Virtual
    data object TrashBin : Virtual
    data object Recent : Virtual
}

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
                if (s.showHidden != last.showHidden || s.sortChain != last.sortChain ||
                    s.folderSorts != last.folderSorts || s.foldersFirst != last.foldersFirst
                ) refresh()
                last = s
            }
        }
    }

    fun goHome() {
        _state.update { it.copy(home = true, selection = emptySet(), searchActive = false, query = "", searchResults = null, virtual = null, virtualItems = null) }
        refreshRecents()
    }

    fun browse() = open(_state.value.dir)

    fun refreshRecents() {
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { Library.recent(getApplication(), store.state.value.recentCount) }
            _state.update { it.copy(recents = r) }
        }
    }

    fun openCategory(cat: Category) {
        if (cat == Category.DOWNLOADS) {
            open(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)); return
        }
        val v = Virtual.Cat(cat)
        _state.update { it.copy(home = false, virtual = v, virtualItems = null, selection = emptySet(), loading = true) }
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) { Library.query(getApplication(), cat) }
            if (_state.value.virtual == v) _state.update { it.copy(virtualItems = items, loading = false) }
        }
    }

    /** Recent files as a full list (up to 500). */
    fun openRecent() {
        _state.update { it.copy(home = false, virtual = Virtual.Recent, virtualItems = null, selection = emptySet(), loading = true) }
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) { Library.recent(getApplication(), store.state.value.recentAll) }
            if (_state.value.virtual == Virtual.Recent) _state.update { it.copy(virtualItems = items, loading = false) }
        }
    }

    fun closeVirtual() = _state.update { it.copy(virtual = null, virtualItems = null, home = true, selection = emptySet()) }

    fun updateSettings(t: (Settings) -> Settings) {
        val before = store.state.value.recentCount
        store.update(t)
        if (store.state.value.recentCount != before) refreshRecents()
    }

    private var purged = false

    fun refreshRoots() {
        viewModelScope.launch {
            val roots = withContext(Dispatchers.IO) { FileOps.storageRoots(getApplication()) }
            _state.update { it.copy(roots = roots) }
            if (!purged && settings.value.trashEnabled) {
                purged = true
                withContext(Dispatchers.IO) { runCatching { Trash.purge(roots.map { it.dir }, settings.value.trashDays) } }
            }
        }
    }

    fun rootDirs(): List<File> = _state.value.roots.map { it.dir }.ifEmpty { listOf(Environment.getExternalStorageDirectory()) }

    val isTrash: Boolean get() = _state.value.virtual == Virtual.TrashBin

    private fun str(res: Int, vararg args: Any): String = getApplication<Application>().getString(res, *args)
    private fun items(n: Int): String = getApplication<Application>().resources.getQuantityString(R.plurals.items, n, n)
    private fun filesN(n: Int): String = getApplication<Application>().resources.getQuantityString(R.plurals.files, n, n)

    fun openTrash() {
        _state.update { it.copy(home = false, virtual = Virtual.TrashBin, virtualItems = null, selection = emptySet(), searchActive = false) }
        loadTrash()
    }

    private fun loadTrash() {
        viewModelScope.launch {
            val items = withContext(Dispatchers.IO) {
                Trash.list(rootDirs()).map { e ->
                    val orig = File(e.originalPath)
                    FileOps.toItem(e.file).copy(
                        name = orig.name,
                        note = str(R.string.trash_from, orig.parentFile?.name ?: "/", formatDate(e.deletedAt)),
                    )
                }
            }
            if (isTrash) _state.update { it.copy(virtualItems = items, loading = false) }
        }
    }

    fun restore(files: List<File>) = runOp(R.string.busy_restoring) {
        val n = Trash.restore(files, rootDirs())
        str(R.string.msg_restored, items(n))
    }

    fun deleteForever(files: List<File>) = runOp(R.string.busy_deleting) {
        val n = Trash.deleteForever(files, rootDirs())
        str(R.string.msg_deleted_forever, items(n))
    }

    fun emptyTrash() = runOp(R.string.busy_emptying) {
        val n = Trash.empty(rootDirs())
        str(R.string.msg_trash_emptied, items(n))
    }

    /**
     * The deepest folder of the current walk up the tree, so "down" can go back into it.
     * Opening a folder that isn't on the way to it starts a new walk.
     */
    private var trail: File? = null

    fun open(dir: File) {
        if (!dir.isDirectory) return
        val t = trail
        if (t == null || !(t.absolutePath == dir.absolutePath || t.absolutePath.startsWith(dir.absolutePath.trimEnd('/') + "/"))) trail = dir
        _state.update {
            it.copy(
                dir = dir, selection = emptySet(), searchActive = false, query = "", searchResults = null,
                home = false, virtual = null, virtualItems = null,
            )
        }
        refresh()
    }

    // ---- watch the open folder so downloads and other apps' changes show up live ----
    private var observer: android.os.FileObserver? = null
    private var observedPath: String? = null
    private var refreshDebounce: Job? = null

    private fun watch(dir: File) {
        if (observedPath == dir.absolutePath) return
        observer?.stopWatching()
        observedPath = dir.absolutePath
        val mask = android.os.FileObserver.CREATE or android.os.FileObserver.DELETE or
            android.os.FileObserver.MOVED_TO or android.os.FileObserver.MOVED_FROM or android.os.FileObserver.CLOSE_WRITE
        val onEvent: () -> Unit = {
            refreshDebounce?.cancel()
            refreshDebounce = viewModelScope.launch {
                delay(400)
                if (_state.value.dir.absolutePath == dir.absolutePath && _state.value.busy == null) refresh()
            }
        }
        observer = (if (android.os.Build.VERSION.SDK_INT >= 29) {
            object : android.os.FileObserver(dir, mask) { override fun onEvent(event: Int, path: String?) = onEvent() }
        } else {
            @Suppress("DEPRECATION")
            object : android.os.FileObserver(dir.absolutePath, mask) { override fun onEvent(event: Int, path: String?) = onEvent() }
        }).also { it.startWatching() }
    }

    override fun onCleared() {
        observer?.stopWatching()
    }

    /**
     * Refresh asked for by the user (menu or gesture): reloads whatever is on screen, shows a progress bar
     * for at least a moment so it's visible, then says how many items there are.
     */
    fun userRefresh() {
        viewModelScope.launch {
            _state.update { it.copy(refreshing = true) }
            dev.litefiles.data.FolderStats.clear()
            val started = System.currentTimeMillis()
            val s = _state.value
            when {
                s.searchActive -> { invalidateIndex(); if (s.query.isNotBlank()) setQuery(s.query) else ensureIndex(s.dir) }
                s.home -> { refreshRoots(); refreshRecents() }
                s.virtual == Virtual.TrashBin -> loadTrash()
                s.virtual is Virtual.Cat -> openCategory(s.virtual.category)
                s.virtual == Virtual.Recent -> openRecent()
                else -> refresh()
            }
            // Wait for the reload, then keep the bar up long enough to be seen.
            while (_state.value.loading && System.currentTimeMillis() - started < 10_000) delay(50)
            val left = 600 - (System.currentTimeMillis() - started)
            if (left > 0) delay(left)
            _state.update { it.copy(refreshing = false) }
            val now = _state.value
            val n = when {
                now.searchActive -> now.searchResults?.size
                now.home -> null
                now.virtual != null -> now.virtualItems?.size
                else -> now.items.size
            }
            say(if (n == null) str(R.string.msg_refreshed) else str(R.string.msg_refreshed_n, items(n)))
        }
    }

    fun refresh() {
        val dir = _state.value.dir
        watch(dir)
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

    /** The child folder on the way back down to where the walk up started, if any. */
    fun downTarget(): File? {
        val s = _state.value
        if (s.home || s.virtual != null) return null
        val t = trail ?: return null
        val base = s.dir.absolutePath.trimEnd('/') + "/"
        if (!t.absolutePath.startsWith(base)) return null
        val next = t.absolutePath.removePrefix(base).substringBefore('/')
        return File(s.dir, next).takeIf { next.isNotEmpty() && it.isDirectory }
    }

    /** Go back down one level, toward the folder the walk up started from. */
    fun down(): Boolean {
        val d = downTarget() ?: return false
        open(d)
        return true
    }

    // ---- selection ----
    fun toggleSelect(item: FileItem) = _state.update {
        val sel = it.selection.toMutableSet()
        if (!sel.add(item.path)) sel.remove(item.path)
        it.copy(selection = sel)
    }

    fun selectAll() = _state.update { s ->
        val list = s.searchResults ?: s.virtualItems ?: s.items
        s.copy(selection = list.mapTo(HashSet()) { it.path })
    }

    fun clearSelection() = _state.update { it.copy(selection = emptySet()) }

    fun selectedFiles(): List<File> = _state.value.selection.map { File(it) }

    // ---- search ----
    /** Set when a search is started from Home, so cancelling it returns there. */
    var searchReturnsHome = false

    fun setSearchActive(active: Boolean) {
        _state.update {
            if (active) it.copy(searchActive = true, selection = emptySet())
            else it.copy(searchActive = false, query = "", searchResults = null, searching = false)
        }
        if (active) ensureIndex(_state.value.dir)
        if (!active) {
            searchJob?.cancel()
            if (searchReturnsHome) { searchReturnsHome = false; goHome() }
        }
    }

    /** Open the folder that holds [f] and point at it. */
    fun reveal(f: File) {
        val parent = f.parentFile ?: return
        searchReturnsHome = false
        searchJob?.cancel()
        _state.update { it.copy(searchActive = false, query = "", searchResults = null, searching = false) }
        open(parent)
        _state.update { it.copy(highlight = f.absolutePath) }
    }

    fun clearHighlight() = _state.update { it.copy(highlight = null) }

    // ---- search: an in-memory index of the folder's tree, so typing only filters names ----
    private var index: dev.litefiles.data.SearchIndex? = null
    private var indexJob: Job? = null

    /** Start (or reuse) the index for the folder being searched. Reused for two minutes, or until files change. */
    private fun ensureIndex(root: File) {
        val hidden = settings.value.showHidden
        val cur = index
        if (cur != null && cur.root == root && cur.showHidden == hidden &&
            (!cur.done || System.currentTimeMillis() - cur.builtAt < 120_000)
        ) return
        indexJob?.cancel()
        val idx = dev.litefiles.data.SearchIndex(root, hidden)
        index = idx
        indexJob = viewModelScope.launch(Dispatchers.IO) {
            idx.build({ isActive }) {
                // While the index grows, refresh the results for what's typed.
                if (_state.value.query.isNotBlank()) viewModelScope.launch { runQuery() }
            }
        }
    }

    /** Files changed: the next search rebuilds the index. */
    private fun invalidateIndex() { indexJob?.cancel(); index = null }

    private suspend fun runQuery() {
        val q = _state.value.query
        val idx = index ?: return
        if (q.isBlank()) return
        val results = withContext(Dispatchers.Default) {
            idx.find(q, 1000).mapNotNull { p -> File(p).takeIf { it.exists() }?.let(FileOps::toItem) }
        }
        if (_state.value.query == q) _state.update { it.copy(searchResults = results, searching = !idx.done) }
    }

    fun setQuery(q: String) {
        _state.update { it.copy(query = q) }
        searchJob?.cancel()
        if (q.isBlank()) {
            _state.update { it.copy(searchResults = null, searching = false) }
            return
        }
        ensureIndex(_state.value.dir)
        searchJob = viewModelScope.launch {
            delay(120)
            _state.update { it.copy(searching = true) }
            runQuery()
        }
    }

    // ---- clipboard / operations ----
    fun copySelection(cut: Boolean) {
        val files = selectedFiles()
        if (files.isEmpty()) return
        _state.update { it.copy(clipboard = Clipboard(files, cut), selection = emptySet()) }
        say(str(if (cut) R.string.msg_ready_move else R.string.msg_copied, items(files.size)))
    }

    fun clearClipboard() = _state.update { it.copy(clipboard = null) }

    /** Copy or cut items on a network location, to paste in a phone folder or another network folder. */
    fun setRemoteClipboard(clip: RemoteClip, cut: Boolean) {
        _state.update { it.copy(clipboard = Clipboard(emptyList(), cut, clip)) }
    }

    fun paste() {
        val clip = _state.value.clipboard ?: return
        val dest = _state.value.dir
        val remote = clip.remote
        if (remote != null) {
            runOp(if (clip.cut) R.string.busy_moving else R.string.busy_copying) { progress ->
                val ctx = getApplication<Application>()
                val created = dev.litefiles.data.net.Remote.use(ctx, remote.conn) { fs ->
                    remote.entries.map { e ->
                        val f = dev.litefiles.data.net.Remote.download(fs, e, dest, progress)
                        if (clip.cut) dev.litefiles.data.net.Remote.deleteTree(fs, e)
                        f
                    }
                }
                FileOps.scan(ctx, created)
                _state.update { it.copy(clipboard = null) }
                str(if (clip.cut) R.string.msg_moved else R.string.msg_copied, items(created.size))
            }
            return
        }
        runOp(if (clip.cut) R.string.busy_moving else R.string.busy_copying) { progress ->
            val created = FileOps.transfer(clip.files, dest, clip.cut, progress)
            FileOps.scan(getApplication(), created + if (clip.cut) clip.files else emptyList())
            _state.update { it.copy(clipboard = null) }
            str(if (clip.cut) R.string.msg_moved else R.string.msg_copied, items(created.size))
        }
    }

    fun delete(files: List<File>) {
        if (isTrash) { deleteForever(files); return }
        if (settings.value.trashEnabled) {
            runOp(R.string.busy_trashing) {
                val n = Trash.moveToTrash(files, rootDirs())
                FileOps.scan(getApplication(), files)
                _state.update { s -> s.copy(clipboard = s.clipboard?.let { c -> c.copy(files = c.files - files.toSet()) }?.takeIf { it.files.isNotEmpty() }) }
                str(R.string.msg_trashed, items(n))
            }
            return
        }
        runOp(R.string.busy_deleting) {
            val n = FileOps.delete(files)
            FileOps.scan(getApplication(), files)
            _state.update { s -> s.copy(clipboard = s.clipboard?.let { c -> c.copy(files = c.files - files.toSet()) }?.takeIf { it.files.isNotEmpty() }) }
            if (n == files.size) str(R.string.msg_deleted, items(n)) else str(R.string.msg_deleted_partial, n, files.size)
        }
    }

    fun rename(file: File, newName: String) = runOp(null) {
        val t = FileOps.rename(file, newName.trim())
        FileOps.scan(getApplication(), listOf(file, t))
        null
    }

    fun mkdir(name: String) = runOp(null) { FileOps.mkdir(_state.value.dir, name.trim()); null }

    fun newFile(name: String) = runOp(null) { FileOps.newFile(_state.value.dir, name.trim()); null }

    /** Save a sort chain, either as the default for every folder or just for the current one. */
    fun setSort(path: String, chain: List<SortRule>, onlyThisFolder: Boolean) {
        updateSettings { s ->
            if (onlyThisFolder) s.copy(folderSorts = s.folderSorts + (path to chain))
            else s.copy(sortChain = chain, folderSorts = s.folderSorts - path)
        }
    }

    /** Copy or move the selection (or given files) straight into [dest]. */
    fun transferTo(files: List<File>, dest: File, move: Boolean) {
        runOp(if (move) R.string.busy_moving else R.string.busy_copying) { progress ->
            val created = FileOps.transfer(files, dest, move, progress)
            FileOps.scan(getApplication(), created + if (move) files else emptyList())
            str(if (move) R.string.msg_moved_to else R.string.msg_copied_to, items(created.size), dest.name)
        }
    }

    fun extract(zip: File, intoOwnFolder: Boolean) {
        val parent = zip.parentFile ?: return
        val dest = if (intoOwnFolder) FileOps.uniqueTarget(parent, zip.nameWithoutExtension) else parent
        runOp(R.string.busy_extracting) { progress ->
            val n = zip.inputStream().use { FileOps.unzip(it, dest, progress) }
            FileOps.scan(getApplication(), listOf(dest))
            if (intoOwnFolder) str(R.string.msg_extracted_to, filesN(n), dest.name) else str(R.string.msg_extracted, filesN(n))
        }
    }

    /** Extract a zip another app handed us (content:// uri) into Download/<name>. */
    fun extractUri(uri: android.net.Uri, displayName: String) {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val dest = FileOps.uniqueTarget(downloads, displayName.substringBeforeLast('.').ifBlank { "archive" })
        runOp(R.string.busy_extracting) { progress ->
            val input = getApplication<Application>().contentResolver.openInputStream(uri)
                ?: throw OpException(R.string.err_read_archive)
            val n = input.use { FileOps.unzip(it, dest, progress) }
            FileOps.scan(getApplication(), listOf(dest))
            str(R.string.msg_extracted_to, filesN(n), "Download/${dest.name}")
        }
        open(dest.parentFile ?: downloads)
    }

    fun zip(files: List<File>, name: String) {
        val dest = _state.value.dir
        runOp(R.string.busy_compressing) { progress ->
            val z = FileOps.zip(files, dest, name.trim(), progress)
            FileOps.scan(getApplication(), listOf(z))
            str(R.string.msg_created, z.name)
        }
    }

    fun toggleBookmark(dir: File) = updateSettings { s ->
        val p = dir.absolutePath
        s.copy(bookmarks = if (p in s.bookmarks) s.bookmarks - p else s.bookmarks + p)
    }

    fun setFavorites(dirs: List<File>, add: Boolean) = updateSettings { s ->
        val paths = dirs.map { it.absolutePath }
        s.copy(bookmarks = if (add) s.bookmarks + paths.filter { it !in s.bookmarks } else s.bookmarks - paths.toSet())
    }

    fun setSelection(paths: Set<String>) = _state.update { it.copy(selection = paths) }

    fun setFolderColor(dir: File, color: Long?) = updateSettings { s ->
        val p = dir.absolutePath
        s.copy(folderColors = if (color == null) s.folderColors - p else s.folderColors + (p to color))
    }

    private fun runOp(labelRes: Int?, block: suspend ((String) -> Unit) -> String?) {
        val label = labelRes?.let { str(it) }
        viewModelScope.launch {
            if (label != null) _state.update { it.copy(busy = label) }
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    block { name -> _state.update { it.copy(busy = "$label $name") } }
                }
            }
            _state.update { it.copy(busy = null, selection = emptySet()) }
            invalidateIndex()
            dev.litefiles.data.FolderStats.clear()
            result.onSuccess { msg -> msg?.let { say(it) } }
                .onFailure { e ->
                    say(
                        when (e) {
                            is OpException -> str(e.res, *e.args.map { a -> if (a is dev.litefiles.data.net.StageRef) str(a.res) else a }.toTypedArray())
                            else -> e.message ?: str(R.string.msg_error)
                        },
                    )
                }
            refresh()
            when (val v = _state.value.virtual) {
                Virtual.TrashBin -> loadTrash()
                is Virtual.Cat -> openCategory(v.category)
                Virtual.Recent -> openRecent()
                null -> Unit
            }
            if (_state.value.home) refreshRecents()
        }
    }

    fun say(msg: String) {
        _messages.trySend(msg)
    }
}
