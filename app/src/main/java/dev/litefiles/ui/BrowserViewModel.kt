package dev.litefiles.ui

import android.app.Application
import android.os.Environment
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.litefiles.OpService
import dev.litefiles.R
import dev.litefiles.data.Category
import dev.litefiles.data.ChangedPaths
import dev.litefiles.data.Cleanup
import dev.litefiles.data.ArchiveEntry
import dev.litefiles.data.ArchiveFolders
import dev.litefiles.data.ArchiveLocked
import dev.litefiles.data.ArchiveMount
import dev.litefiles.data.Archives
import dev.litefiles.data.ClashAsk
import dev.litefiles.data.OnClash
import dev.litefiles.data.OpException
import dev.litefiles.data.CancelledException
import dev.litefiles.data.Progress
import dev.litefiles.data.FileItem
import dev.litefiles.data.FileKind
import android.graphics.Bitmap
import dev.litefiles.data.Library
import dev.litefiles.data.FileOps
import dev.litefiles.data.Settings
import dev.litefiles.data.SortRule
import dev.litefiles.data.SettingsStore
import dev.litefiles.data.StorageRoot
import dev.litefiles.data.Transfer
import dev.litefiles.data.TransferResult
import dev.litefiles.data.Trash
import dev.litefiles.data.BulkRename
import dev.litefiles.data.RenameLine
import dev.litefiles.data.RenameStatus
import dev.litefiles.data.UndoEntry
import dev.litefiles.data.UndoKind
import dev.litefiles.data.UndoLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import dev.litefiles.data.net.NetConn
import dev.litefiles.data.net.NetPath
import dev.litefiles.data.net.NetSpace
import dev.litefiles.data.net.NetStore
import dev.litefiles.data.net.Remote
import dev.litefiles.data.net.RemoteEntry

/** Network items waiting to be pasted, with the connection they came from. */
data class RemoteClip(val conn: dev.litefiles.data.net.NetConn, val dir: String, val entries: List<dev.litefiles.data.net.RemoteEntry>)

/** Items copied inside an opened archive: pasting extracts them. */
data class ArchiveClip(val mount: ArchiveMount, val entries: List<ArchiveEntry>)

/** Copied or cut items: local [files], network items in [remote], or items of an archive in [archive]. */
data class Clipboard(val files: List<File>, val cut: Boolean, val remote: RemoteClip? = null, val archive: ArchiveClip? = null) {
    val count: Int get() = archive?.entries?.size ?: remote?.entries?.size ?: files.size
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
    /** What was typed when [searchResults] were found (the query can already be a letter ahead). */
    val resultsFor: String = "",
    /** Searches left by opening a result, newest last: going back from that result brings them back. */
    val kept: List<KeptSearch> = emptyList(),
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
    /** Why the open network folder couldn't be listed, if it couldn't. */
    val netError: String? = null,
)

/** A search as it was when one of its results was [opened]. [dir] is the folder it looked in, with its [items]. */
data class KeptSearch(
    val opened: File, val dir: File, val items: List<FileItem>,
    val query: String, val results: List<FileItem>, val resultsFor: String, val searching: Boolean, val returnsHome: Boolean,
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

    /** A snackbar message, optionally with one action button. */
    class Note(val text: String, val action: String? = null, val run: (() -> Unit)? = null)

    private val _messages = Channel<Note>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Remembered scroll positions per folder: path -> (index, offset). */
    val scrollPositions = HashMap<String, Pair<Int, Int>>()

    var pickMode = false

    /** Another app asked for a folder (PICK_FOLDER): folders open, files are shown but not picked. */
    var pickFolderMode = false

    private var loadJob: Job? = null
    private var searchJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) { runCatching { ArchiveFolders.clean(archiveCache()); ArchiveFolders.clean(shareCache()) } }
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
        viewModelScope.launch {
            // An operation started before this screen was opened (PFM was closed and came back): show it, and its result.
            var adopted = false
            Progress.state.map { it?.label }.distinctUntilChanged().collect { label ->
                if (label != null) {
                    if (_state.value.busy == null) { adopted = true; _state.update { it.copy(busy = label) } }
                } else if (adopted) {
                    adopted = false
                    _state.update { it.copy(busy = null) }
                    reloadAfterOp()
                }
            }
        }
    }

    fun goHome() {
        _state.update { it.copy(home = true, selection = emptySet(), searchActive = false, query = "", searchResults = null, searching = false, kept = emptyList(), virtual = null, virtualItems = null) }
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

    fun closeVirtual() = _state.update { it.copy(virtual = null, virtualItems = null, home = true, selection = emptySet(), kept = emptyList()) }

    fun updateSettings(t: (Settings) -> Settings) {
        val before = store.state.value.recentCount
        store.update(t)
        if (store.state.value.recentCount != before) refreshRecents()
    }

    private var purged = false

    /** One reading at a time, so an older one never replaces a newer one. */
    private val rootsLock = Mutex()

    /** Read the storage volumes again, with their used and free space. */
    fun refreshRoots() {
        viewModelScope.launch {
            val roots = rootsLock.withLock {
                withContext(Dispatchers.IO) { FileOps.storageRoots(getApplication()) }.also { r -> _state.update { it.copy(roots = r) } }
            }
            if (!purged && settings.value.trashEnabled) {
                purged = true
                val dirs = roots.map { it.dir }
                val n = withContext(Dispatchers.IO) { runCatching { Trash.purge(dirs, settings.value.trashDays) }.getOrDefault(0) }
                if (n > 0) reloadAfterOp(ChangedPaths(Trash.dirs(dirs).map { it.absolutePath }))
            }
        }
    }

    private var spaceJob: Job? = null

    /** Files changed: show the new free space now, and once more shortly after, as the system can free big files late. */
    private fun refreshSpace() {
        spaceJob?.cancel()
        spaceJob = viewModelScope.launch {
            refreshRoots()
            delay(2_000)
            refreshRoots()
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

    /**
     * What changes when an item is put back at [orig]: the item, or the first missing folder above it. If its name
     * is taken it gets a new one, so then the whole folder counts as changed.
     */
    private fun willAppear(orig: File): File? =
        generateSequence(orig) { it.parentFile }.takeWhile { !it.exists() }.lastOrNull() ?: orig.parentFile

    fun restore(files: List<File>) = runOp(R.string.busy_restoring) {
        val back = Trash.list(rootDirs()).filter { it.file in files }.mapNotNull { willAppear(File(it.originalPath)) }
        val n = Trash.restore(files, rootDirs())
        noteChanged(files + back)
        str(R.string.msg_restored, items(n))
    }

    fun deleteForever(files: List<File>) = runOp(R.string.busy_deleting) {
        val n = Trash.deleteForever(files, rootDirs())
        noteChanged(files)
        str(R.string.msg_deleted_forever, items(n))
    }

    fun emptyTrash() = runOp(R.string.busy_emptying) {
        val n = Trash.empty(rootDirs())
        noteChanged(Trash.dirs(rootDirs()))
        str(R.string.msg_trash_emptied, items(n))
    }

    /**
     * The deepest folder of the current walk up the tree, so "down" can go back into it.
     * Opening a folder that isn't on the way to it starts a new walk.
     */
    private var trail: File? = null

    /** Open the folder (or opened archive) [dir]. [fromSearch]: it was picked in the search on screen, which is kept for going back. */
    fun open(dir: File, fromSearch: Boolean = false) {
        if (dir.isDirectory) ArchiveFolders.forget(dir.path) // a real folder now has the name of an archive opened before
        val inArchive = ArchiveFolders.at(dir) != null
        if (!dir.isDirectory && !NetPath.isNet(dir) && !inArchive) return
        val t = trail
        if (t == null || !(t.absolutePath == dir.absolutePath || t.absolutePath.startsWith(dir.absolutePath.trimEnd('/') + "/"))) trail = dir
        // A network folder can take a moment to list: until it arrives, show what it held last time (or nothing),
        // never the previous folder's items.
        val net = NetPath.isNet(dir) && !inArchive
        searchJob?.cancel()
        _state.update {
            val results = it.searchResults
            val left = if (fromSearch && it.searchActive && results != null)
                it.kept + KeptSearch(dir, it.dir, it.items, it.query, results, it.resultsFor, it.searching, searchReturnsHome)
            else it.kept
            it.copy(
                // Leaving the result a search was left for (up, or to another place) lets go of that search.
                kept = left.filter { k -> dir.path == k.opened.path || dir.path.startsWith(k.opened.path.trimEnd('/') + "/") },
                dir = dir, selection = emptySet(), searchActive = false, query = "", searchResults = null, searching = false,
                home = false, virtual = null, virtualItems = null, netError = null,
                items = if (net && it.dir != dir) synchronized(netLists) { netLists[dir.path] } ?: emptyList() else it.items,
                loading = if (net && it.dir != dir) true else it.loading,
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
        if (NetPath.isNet(dir) || ArchiveFolders.at(dir) != null) { observer?.stopWatching(); observer = null; observedPath = null; return }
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
            dev.litefiles.data.FolderStats.expireAll()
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
        ArchiveFolders.at(dir)?.let { refreshArchive(it, dir); return }
        if (NetPath.isNet(dir)) { refreshNet(dir); return }
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            val items = withContext(Dispatchers.IO) { FileOps.list(dir, settings.value) }
            if (_state.value.dir == dir) {
                val valid = items.mapTo(HashSet()) { it.path }
                _state.update { it.copy(items = items, loading = false, selection = it.selection.filterTo(HashSet()) { p -> p in valid }) }
            }
        }
        requery()
    }

    /** Root of the storage volume that contains the current folder, if any. */
    fun currentRoot(): File? {
        NetPath.connId(_state.value.dir)?.let { return NetPath.of(it, "/") }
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
        return File(s.dir, next).takeIf { next.isNotEmpty() && (it.isDirectory || NetPath.isNet(it) || ArchiveFolders.at(it)?.isDir(it) == true) }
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
        open(parent, fromSearch = true)
        _state.update { it.copy(highlight = f.absolutePath) }
    }

    /** Back from a search result: show that search again as it was left. Returns false when this folder wasn't opened from one. */
    fun backToSearch(): Boolean {
        val s = _state.value
        val k = s.kept.lastOrNull() ?: return false
        if (s.home || s.virtual != null || s.dir.path != k.opened.path) return false
        searchReturnsHome = k.returnsHome
        _state.update {
            it.copy(
                dir = k.dir, items = k.items, netError = null, selection = emptySet(), highlight = null,
                searchActive = true, query = k.query, searchResults = k.results, resultsFor = k.resultsFor,
                searching = k.searching, kept = it.kept.dropLast(1),
            )
        }
        refresh()
        // Refreshing a network folder leaves its search alone, but this one may still have to finish.
        if (NetPath.isNet(k.dir) && ArchiveFolders.at(k.dir) == null) requery()
        return true
    }

    fun clearHighlight() = _state.update { it.copy(highlight = null) }

    // ---- search: an in-memory index of the folder's tree, so typing only filters names ----
    private var index: dev.litefiles.data.SearchIndex? = null
    private var indexJob: Job? = null

    /** Start (or reuse) the index for the folder being searched. Reused for two minutes, or until files change. */
    private fun ensureIndex(root: File) {
        if (ArchiveFolders.at(root) != null) return // already read whole
        if (NetPath.isNet(root)) { ensureNetIndex(root); return }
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
    private fun invalidateIndex() { indexJob?.cancel(); index = null; invalidateNetIndex() }

    /** An operation touched only these paths: update them in the index and keep the rest. */
    private fun updateIndex(changed: ChangedPaths) {
        val idx = index ?: return
        // Still being built: it may already have passed the changed folders, so start over.
        if (!idx.done) { indexJob?.cancel(); index = null; return }
        viewModelScope.launch {
            withContext(Dispatchers.IO) { idx.update(changed) }
            if (index === idx && _state.value.searchActive && _state.value.query.isNotBlank()) runQuery()
        }
    }

    private fun invalidateNetIndex() { netIndexJob?.cancel(); netIndexRoot = null }

    /** The list of files is being made again for results already on screen: they stay until it's complete. */
    private var holdResults = false

    /** Show [results] for the query [q] typed in [dir], unless the search moved on. [done]: nothing more will be found. */
    private fun publish(dir: File, q: String, results: List<FileItem>, done: Boolean) {
        val s = _state.value
        if (!s.searchActive || s.query != q || s.dir != dir) return
        if (holdResults && !done) return
        holdResults = false
        _state.update { it.copy(searchResults = results, resultsFor = q, searching = !done) }
    }

    /**
     * Brings the results on screen up to date (after going back to them, or when files changed) without starting
     * over: files already listed are not listed again, however long ago that was.
     */
    private fun requery() {
        val s = _state.value
        if (!s.searchActive || s.query.isBlank()) return
        val archive = ArchiveFolders.at(s.dir) != null
        val net = !archive && NetPath.isNet(s.dir)
        val idx = index
        val listed = archive || if (net) netIndexRoot == s.dir else idx != null && idx.root == s.dir
        if (listed && !archive && !net && idx?.showHidden != settings.value.showHidden) { setQuery(s.query); return }
        searchJob?.cancel()
        if (!listed) {
            holdResults = s.searchResults != null && s.resultsFor == s.query
            _state.update { it.copy(searching = true) }
            ensureIndex(s.dir)
        }
        searchJob = viewModelScope.launch {
            val shown = s.searchResults
            if (!listed && !net && holdResults && shown != null) {
                // Deleted files leave the kept results at once.
                val left = withContext(Dispatchers.IO) { shown.filter { it.file.exists() } }
                _state.update { if (it.searchResults === shown) it.copy(searchResults = left) else it }
            }
            runQuery()
        }
    }

    private suspend fun runQuery() {
        ArchiveFolders.at(_state.value.dir)?.let { runArchiveQuery(it); return }
        if (NetPath.isNet(_state.value.dir)) { runNetQuery(); return }
        val q = _state.value.query
        val idx = index ?: return
        if (q.isBlank() || idx.root != _state.value.dir) return
        val done = idx.done // before looking: files listed meanwhile are for the next run
        val results = withContext(Dispatchers.Default) {
            idx.find(q, 1000).mapNotNull { p -> File(p).takeIf { it.exists() }?.let(FileOps::toItem) }
        }
        // A run that was overtaken by the finished list must not put back fewer results.
        if (index === idx && done == idx.done) publish(idx.root, q, results, done)
    }

    /** Where the scroll position of the search on screen is remembered; a search started from a result has its own. */
    fun searchKey(s: UiState = _state.value) = s.dir.absolutePath + "#search" + s.kept.size

    fun setQuery(q: String) {
        if (_state.value.searchResults == null) scrollPositions.remove(searchKey())
        _state.update { it.copy(query = q) }
        searchJob?.cancel()
        holdResults = false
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
        archiveItems(selectedFiles())?.let { clip ->
            _state.update { it.copy(clipboard = Clipboard(emptyList(), false, archive = clip), selection = emptySet()) }
            say(str(R.string.msg_copied, items(clip.entries.size)))
            return
        }
        if (NetPath.isNet(_state.value.dir)) {
            val conn = netConn() ?: return
            val entries = _state.value.selection.mapNotNull { netEntries[it] }
            if (entries.isEmpty()) return
            _state.update { it.copy(clipboard = Clipboard(emptyList(), cut, RemoteClip(conn, NetPath.path(it.dir), entries)), selection = emptySet()) }
            say(str(if (cut) R.string.msg_ready_move else R.string.msg_copied, items(entries.size)))
            return
        }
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
        if (ArchiveFolders.at(dest) != null) return // archives are read-only here
        clip.archive?.let { pasteFromArchive(it, dest); return }
        if (NetPath.isNet(dest)) { pasteToNet(clip, dest); return }
        val remote = clip.remote
        if (remote != null) {
            runOp(if (clip.cut) R.string.busy_moving else R.string.busy_copying) { progress ->
                val ctx = getApplication<Application>()
                val created = dev.litefiles.data.net.Remote.use(ctx, remote.conn) { fs ->
                    plan(Remote.measure(fs, remote.entries))
                    remote.entries.map { e ->
                        val f = dev.litefiles.data.net.Remote.download(fs, e, dest, progress)
                        if (clip.cut) { Remote.checkDownload(fs, e, f); Remote.deleteTree(fs, e) }
                        f
                    }
                }
                changed(created)
                _state.update { it.copy(clipboard = null) }
                str(if (clip.cut) R.string.msg_moved else R.string.msg_copied, items(created.size))
            }
            return
        }
        runUndoable(if (clip.cut) R.string.busy_moving else R.string.busy_copying, UndoKind.MOVE) { progress, moved ->
            val done = transferLocal(clip.files, dest, clip.cut, progress, moved)
            _state.update { it.copy(clipboard = null) }
            str(if (clip.cut) R.string.msg_moved else R.string.msg_copied, items(done.created.size)) + skippedNote(done.skipped)
        }
    }

    fun delete(files: List<File>) {
        if (files.any { NetPath.isNet(it) }) {
            runOp(R.string.busy_deleting) {
                val conn = netConn() ?: return@runOp null
                val entries = files.mapNotNull { netEntries[it.path] }
                Remote.use(getApplication(), conn) { fs -> entries.forEach { Remote.deleteTree(fs, it) } }
                noteChanged(emptyList())
                str(R.string.msg_deleted, items(entries.size))
            }
            return
        }
        if (isTrash) { deleteForever(files); return }
        if (settings.value.trashEnabled) {
            runUndoable(R.string.busy_trashing, UndoKind.TRASH) { _, moved ->
                val n = Trash.moveToTrash(files, rootDirs(), moved)
                changed(files)
                _state.update { s -> s.copy(clipboard = s.clipboard?.let { c -> c.copy(files = c.files - files.toSet()) }?.takeIf { it.files.isNotEmpty() }) }
                str(R.string.msg_trashed, items(n))
            }
            return
        }
        runOp(R.string.busy_deleting) {
            val n = FileOps.delete(files)
            changed(files)
            _state.update { s -> s.copy(clipboard = s.clipboard?.let { c -> c.copy(files = c.files - files.toSet()) }?.takeIf { it.files.isNotEmpty() }) }
            if (n == files.size) str(R.string.msg_deleted, items(n)) else str(R.string.msg_deleted_partial, n, files.size)
        }
    }

    fun rename(file: File, newName: String) = runUndoable(null, UndoKind.RENAME) { _, moved ->
        if (NetPath.isNet(file)) {
            val conn = netConn() ?: return@runUndoable null
            val from = NetPath.path(file)
            Remote.use(getApplication(), conn) { it.rename(from, Remote.join(Remote.parent(from), newName.trim())) }
            noteChanged(emptyList())
            return@runUndoable null
        }
        val t = FileOps.rename(file, newName.trim())
        moved(file, t)
        changed(listOf(file, t))
        str(R.string.msg_renamed_to, t.name)
    }

    /** Rename many files at once, all or none (see [BulkRename]). */
    fun renameAll(lines: List<RenameLine>) = runUndoable(null, UndoKind.RENAME) { _, moved ->
        val pairs = lines.filter { it.status == RenameStatus.OK }.map { it.file to File(it.file.parentFile, it.newName) }
        BulkRename.apply(pairs)
        pairs.forEach { (from, to) -> moved(from, to) }
        changed(pairs.flatMap { listOf(it.first, it.second) })
        str(R.string.msg_renamed, items(pairs.size))
    }

    // ---- undo ----

    private val undoLog = UndoLog.get(app)
    val undoEntries: StateFlow<List<UndoEntry>> = undoLog.entries

    /**
     * [runOp] for a change that can be taken back: the block reports the old and new place of each item it moved.
     * They are remembered, also when it stopped halfway, and its message gets an Undo button.
     */
    private fun runUndoable(labelRes: Int?, kind: UndoKind, block: suspend ((String) -> Unit, (File, File) -> Unit) -> String?) {
        val moves = ArrayList<Pair<File, File>>()
        var entry: UndoEntry? = null
        runOp(labelRes, undo = { entry?.id }) { progress ->
            try {
                block(progress) { from, to -> moves += from to to }
            } finally {
                entry = undoLog.add(kind, moves)
            }
        }
    }

    fun undo(id: Long) {
        val e = undoLog.entries.value.firstOrNull { it.id == id }
        if (e == null) { say(str(R.string.msg_undo_gone)); return }
        runOp(R.string.busy_undoing) { progress ->
            val appear = e.moves.mapNotNull { willAppear(it.first) }
            val back = undoLog.undo(e, rootDirs(), progress)
            FileOps.scan(getApplication(), back + e.moves.map { it.second })
            noteChanged(appear + e.moves.map { it.second })
            when (back.size) {
                0 -> str(R.string.msg_undo_gone)
                e.moves.size -> str(R.string.msg_undone, items(back.size))
                else -> str(R.string.msg_undone_partial, back.size, e.moves.size)
            }
        }
    }

    /** Drop trashed items that no longer exist before the history is shown. */
    fun pruneUndo() { viewModelScope.launch(Dispatchers.IO) { undoLog.prune() } }

    fun clearUndo() { viewModelScope.launch(Dispatchers.IO) { undoLog.clear() } }

    fun mkdir(name: String) = runOp(null) {
        val dir = _state.value.dir
        if (NetPath.isNet(dir)) netConn()?.let { c -> Remote.use(getApplication(), c) { it.mkdir(Remote.join(NetPath.path(dir), name.trim())) } }
        else FileOps.mkdir(dir, name.trim())
        noteChanged(if (NetPath.isNet(dir)) emptyList() else listOf(File(dir, name.trim())))
        null
    }

    fun newFile(name: String) = runOp(null) {
        val dir = _state.value.dir
        if (NetPath.isNet(dir)) netConn()?.let { c ->
            Remote.use(getApplication(), c) { fs -> Remote.uploadStream(fs, java.io.ByteArrayInputStream(ByteArray(0)), name.trim(), 0, NetPath.path(dir)) }
        } else FileOps.newFile(dir, name.trim())
        noteChanged(if (NetPath.isNet(dir)) emptyList() else listOf(File(dir, name.trim())))
        null
    }

    /** Save a sort chain, either as the default for every folder or just for the current one. */
    fun setSort(path: String, chain: List<SortRule>, onlyThisFolder: Boolean) {
        updateSettings { s ->
            if (onlyThisFolder) s.copy(folderSorts = s.folderSorts + (path to chain))
            else s.copy(sortChain = chain, folderSorts = s.folderSorts - path)
        }
    }

    /** Copy or move the selection (or given files) straight into [dest]. */
    fun transferTo(files: List<File>, dest: File, move: Boolean) {
        archiveItems(files)?.let { extractItems(it, dest); return }
        if (files.any { NetPath.isNet(it) }) {
            runOp(if (move) R.string.busy_moving else R.string.busy_copying) { progress ->
                val conn = netConn() ?: return@runOp null
                val entries = files.mapNotNull { netEntries[it.path] }
                val made = Remote.use(getApplication(), conn) { fs ->
                    plan(Remote.measure(fs, entries))
                    entries.map { e -> Remote.download(fs, e, dest, progress).also { if (move) { Remote.checkDownload(fs, e, it); Remote.deleteTree(fs, e) } } }
                }
                changed(made)
                str(if (move) R.string.msg_moved_to else R.string.msg_copied_to, items(made.size), dest.name)
            }
            return
        }
        runUndoable(if (move) R.string.busy_moving else R.string.busy_copying, UndoKind.MOVE) { progress, moved ->
            val done = transferLocal(files, dest, move, progress, moved)
            str(if (move) R.string.msg_moved_to else R.string.msg_copied_to, items(done.created.size), dest.name) + skippedNote(done.skipped)
        }
    }

    /** Copy or move phone files, asking first when names in [dest] are taken. */
    private suspend fun transferLocal(
        files: List<File>, dest: File, move: Boolean, progress: (String) -> Unit, moved: (File, File) -> Unit,
    ): TransferResult {
        val how = askClash(Transfer.clashes(files, dest), dest)
        try {
            return Transfer.run(files, dest, move, how, progress, moved).also { changed(it.created) }
        } finally {
            if (move) changed(files)
        }
    }

    private fun skippedNote(n: Int): String = if (n == 0) "" else " · " + str(R.string.msg_skipped, filesN(n))

    val clashAsk: StateFlow<ClashAsk.Question?> = ClashAsk.state

    private suspend fun askClash(taken: List<File>, dest: File): OnClash = ClashAsk.ask(taken, dest) { n ->
        val ctx = getApplication<Application>()
        OpService.finished(ctx, str(R.string.app_name), ctx.resources.getQuantityString(R.plurals.clash_title, n, n))
    }

    /** The folder "Save locally" copies network items into (Download unless chosen in Settings). */
    fun saveLocalDir(): File = settings.value.saveLocalDir.takeIf { it.isNotEmpty() }?.let(::File)?.takeIf { it.isDirectory }
        ?: Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)

    /** Copy selected network items to the phone in one tap. */
    fun saveLocally(files: List<File>) {
        val conn = netConn() ?: return
        val entries = files.mapNotNull { netEntries[it.path] }
        if (entries.isEmpty()) return
        val dest = saveLocalDir()
        runOp(R.string.busy_saving) { progress ->
            dest.mkdirs()
            val made = Remote.use(getApplication(), conn) { fs ->
                plan(Remote.measure(fs, entries))
                entries.map { e -> Remote.download(fs, e, dest, progress) }
            }
            // Saved now, so dated now: the copy sorts to the top of "Date modified" like any download.
            // Files inside a saved folder keep the server's dates.
            val now = System.currentTimeMillis()
            made.forEach { it.setLastModified(now) }
            changed(made)
            made.firstOrNull()?.let { first ->
                say(str(R.string.msg_saved_to, items(made.size), dest.name), str(R.string.act_show)) { reveal(first) }
            }
            null
        }
    }

    /** An encrypted archive waits for its password: [wrong] when the last one didn't open it. */
    data class PasswordAsk(val file: File, val intoOwnFolder: Boolean, val wrong: Boolean)

    private val _passwordAsk = MutableStateFlow<PasswordAsk?>(null)
    val passwordAsk: StateFlow<PasswordAsk?> = _passwordAsk

    fun dismissPassword() { _passwordAsk.value = null }

    fun extract(zip: File, intoOwnFolder: Boolean, password: String? = null) {
        _passwordAsk.value = null
        if (NetPath.isNet(zip)) { extractNet(zip, intoOwnFolder); return }
        val parent = zip.parentFile ?: return
        // Any archive, or any part of a split one (name.z01, name.7z.001, name.part1.rar ...): see Archives.
        val whole = FileOps.splitOf(zip)?.name ?: zip.name
        val dest = if (intoOwnFolder) FileOps.uniqueTarget(parent, Archives.baseName(whole)) else parent
        val ctx = getApplication<Application>()
        runOp(R.string.busy_extracting) { progress ->
            // Into a folder that already holds things: unpack beside them first, then move the contents into place.
            val out = if (intoOwnFolder) dest else Transfer.stage(dest)
            var skipped = 0
            val n = try {
                val count = Archives.extract(zip, out, password, File(ctx.cacheDir, "unpack"), progress)
                if (!intoOwnFolder) {
                    val made = out.listFiles()?.toList() ?: throw OpException(R.string.err_read_archive)
                    val done = Transfer.run(made, dest, move = true, askClash(Transfer.clashes(made, dest), dest), progress)
                    changed(done.created)
                    skipped = done.skipped
                }
                count - skipped
            } catch (e: Archives.PasswordNeeded) {
                if (intoOwnFolder) dest.deleteRecursively()
                _passwordAsk.value = PasswordAsk(zip, intoOwnFolder, e.wrong)
                return@runOp null
            } catch (e: Exception) {
                // Nothing usable came out: don't leave an empty folder behind.
                if (intoOwnFolder && dest.list().isNullOrEmpty()) dest.delete()
                throw e
            } finally {
                if (!intoOwnFolder) out.deleteRecursively()
            }
            if (intoOwnFolder) changed(listOf(dest))
            if (intoOwnFolder) str(R.string.msg_extracted_to, filesN(n), dest.name) else str(R.string.msg_extracted, filesN(n)) + skippedNote(skipped)
        }
    }

    /** Join the parts of the split file [part] belongs to back into one file next to them. */
    fun join(part: File) {
        runOp(R.string.busy_joining) { progress ->
            val split = FileOps.splitOf(part) ?: throw OpException(R.string.err_read_archive)
            val made = FileOps.joinSplit(split, progress)
            changed(listOf(made))
            say(str(R.string.msg_joined, split.parts.size, made.name), str(R.string.act_show)) { reveal(made) }
            null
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
            changed(listOf(dest))
            str(R.string.msg_extracted_to, filesN(n), "Download/${dest.name}")
        }
        open(dest.parentFile ?: downloads)
    }

    fun zip(files: List<File>, name: String) {
        val dest = _state.value.dir
        if (NetPath.isNet(dest)) { zipNet(files, name.trim(), dest); return }
        runOp(R.string.busy_compressing) { progress ->
            val z = FileOps.zip(files, dest, name.trim(), progress)
            changed(listOf(z))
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

    // ---- archives opened like folders (see ArchiveFolders) ----

    private fun archiveCache() = File(getApplication<Application>().cacheDir, "archives")

    /** Something in an opened archive needs its password; [retry] goes on with it. */
    class ArchivePasswordAsk(val name: String, val wrong: Boolean, val retry: (String) -> Unit)

    private val _archivePasswordAsk = MutableStateFlow<ArchivePasswordAsk?>(null)
    val archivePasswordAsk: StateFlow<ArchivePasswordAsk?> = _archivePasswordAsk

    fun dismissArchivePassword() { _archivePasswordAsk.value = null }

    private fun askPassword(e: ArchiveLocked, again: () -> Unit) {
        _archivePasswordAsk.value = ArchivePasswordAsk(e.mount.name, e.wrong) { pw -> _archivePasswordAsk.value = null; e.mount.password = pw; again() }
    }

    /** The items [files] of an opened archive, or null when they aren't in one. */
    private fun archiveItems(files: List<File>): ArchiveClip? {
        val m = files.firstOrNull()?.let { ArchiveFolders.holding(it) } ?: return null
        return ArchiveClip(m, files.mapNotNull { m.entry(it) })
    }

    /** Show the archive [f] like a folder: one on the phone, on a network folder (fetched first) or inside an open archive. */
    fun openArchive(f: File, password: String? = null) {
        val ctx = getApplication<Application>()
        val holder = ArchiveFolders.holding(f)
        val entry = holder?.entry(f)
        val conn = if (holder == null && NetPath.isNet(f)) netConn(f) ?: return else null
        val remote = conn?.let { netEntries[f.path] ?: return }
        background(R.string.arc_reading, { openArchive(f, password) }, {
            val real = when {
                holder != null -> holder.cached(listOf(entry ?: throw OpException(R.string.err_archive_gone))).first()
                conn != null && remote != null -> {
                    plan(remote.size to 1)
                    Remote.use(ctx, conn) { fs -> Remote.cached(ctx, fs, conn.id, remote) { n -> Progress.file(n) } }
                }
                else -> f
            }
            // Only the tapped part was fetched.
            if (real != f && (FileOps.isPartName(real.name) || FileOps.isSplitZip(real))) throw OpException(R.string.err_split_net)
            try {
                ArchiveFolders.open(f, real, password, archiveCache())
            } catch (e: Archives.PasswordNeeded) {
                _archivePasswordAsk.value = ArchivePasswordAsk(f.name, e.wrong) { pw -> _archivePasswordAsk.value = null; openArchive(f, pw) }
                null
            }
        }) { m -> if (m != null) open(File(m.path), fromSearch = true) }
    }

    /** Unpack files of an opened archive to the cache (for opening or sharing), then hand them over. */
    fun fetchFromArchive(files: List<File>, onReady: (List<File>) -> Unit) {
        val clip = archiveItems(files) ?: return
        val only = clip.entries.filter { !it.isDir }
        if (only.isEmpty()) return
        background(R.string.net_busy_opening, { fetchFromArchive(files, onReady) }, { clip.mount.cached(only) }, onReady = onReady)
    }

    // ---- sharing ----

    private fun shareCache() = File(getApplication<Application>().cacheDir, "shared")

    /**
     * Turn [files] (on the phone, on a server or in an opened archive) into plain local files, then hand them over.
     * Android's share menu only takes files, so every folder becomes a zip in the cache; files go as they are.
     */
    fun prepareShare(files: List<File>, onReady: (List<File>) -> Unit) {
        val clip = archiveItems(files)
        val conn = if (clip == null && files.any { NetPath.isNet(it) }) netConn() ?: return else null
        val entries = if (conn != null) files.mapNotNull { netEntries[it.path] } else emptyList()
        when {
            clip != null -> if (clip.entries.none { it.isDir }) return fetchFromArchive(files, onReady)
            conn != null -> if (entries.none { it.isDir }) return fetchNet(files, onReady)
            files.none { it.isDirectory } -> return onReady(files)
        }
        val ctx = getApplication<Application>()
        // Sharing can start while something else is being copied, but not twice at once.
        background(R.string.busy_compressing, { prepareShare(files, onReady) }, alongside = true, work = {
            ArchiveFolders.clean(shareCache())
            // Its own folder: the app that got an earlier share may still be reading it.
            val out = File(shareCache(), java.util.UUID.randomUUID().toString())
            if (!out.mkdirs()) throw OpException(R.string.err_create_folder)
            val src = File(out, "src")
            // Room for [copies] of the data. Compressing may need less, but most big folders are photos and videos.
            fun needs(bytes: Long, copies: Int) { if (bytes * copies > out.usableSpace) throw OpException(R.string.err_share_space) }
            fun zipped(dir: File, onFile: (String) -> Unit) = FileOps.zip(listOf(dir), out, "${dir.name}.zip", onFile)
            // Fetched folders were counted while they came in: when they're zipped only the bytes move the bar on.
            val quiet: (String) -> Unit = { Progress.check() }
            try {
                when {
                    clip != null -> {
                        val dirs = clip.entries.filter { it.isDir }
                        val bytes = dirs.sumOf { clip.mount.size(it) }
                        needs(bytes, 2)
                        plan(bytes to 0)
                        src.mkdirs()
                        clip.entries.map { e ->
                            if (e.isDir) zipped(clip.mount.extract(listOf(e), src).single(), quiet) else clip.mount.cached(listOf(e)).single()
                        }
                    }
                    conn != null -> Remote.use(ctx, conn) { fs ->
                        val (dirBytes, dirFiles) = Remote.measure(fs, entries.filter { it.isDir })
                        needs(dirBytes, 2)
                        plan(dirBytes * 2 to dirFiles)
                        plan(Remote.measure(fs, entries.filter { !it.isDir }))
                        src.mkdirs()
                        entries.map { e ->
                            if (e.isDir) zipped(Remote.download(fs, e, src) { n -> Progress.file(n) }, quiet)
                            else Remote.cached(ctx, fs, conn.id, e) { n -> Progress.file(n) }
                        }
                    }
                    else -> {
                        val sizes = files.filter { it.isDirectory }.map { FileOps.measure(it) }
                        val bytes = sizes.sumOf { it.first }
                        needs(bytes, 1)
                        plan(bytes to sizes.sumOf { it.second })
                        files.map { f -> if (f.isDirectory) zipped(f) { n -> Progress.file(n) } else f }
                    }
                }.also { src.deleteRecursively() }
            } catch (e: Throwable) {
                out.deleteRecursively()
                throw e
            }
        }, onReady = onReady)
    }

    /**
     * Run [work] with the progress bar, then [onReady]. Unlike runOp it changes no files the lists show.
     * Does nothing while the app is busy, unless it may run [alongside] other work.
     */
    private fun <T> background(labelRes: Int, again: () -> Unit, work: () -> T, alongside: Boolean = false, onReady: (T) -> Unit) {
        val label = str(labelRes)
        _state.value.busy?.let { if (!alongside || it == label) return }
        _state.update { it.copy(busy = label) }
        viewModelScope.launch {
            Progress.begin(label)
            OpService.follow(getApplication())
            var cancelled = false
            // The screen may be closed meanwhile, which ends this coroutine: the bar and notification must go either way.
            val r = try { withContext(Dispatchers.IO) { runCatching(work) } } finally { cancelled = Progress.cancelled; Progress.end() }
            _state.update { it.copy(busy = Progress.state.value?.label) }
            r.onSuccess(onReady).onFailure { e ->
                when {
                    cancelled || e is CancelledException -> Unit
                    e is ArchiveLocked -> askPassword(e, again)
                    else -> say(explain(e))
                }
            }
        }
    }

    /** Extract items of an opened archive into the phone folder [dest] (into a new folder [into] there, if given). */
    private fun extractItems(clip: ArchiveClip, dest: File, into: String? = null) {
        runOp(R.string.busy_extracting) {
            val made = try {
                clip.mount.extract(clip.entries, dest, into)
            } catch (e: ArchiveLocked) {
                askPassword(e) { extractItems(clip, dest, into) }
                noteChanged(emptyList()) // nothing was left behind
                return@runOp null
            }
            changed(made)
            made.firstOrNull()?.let { first ->
                say(str(R.string.msg_extracted_to, items(clip.entries.size), if (into != null) first.name else dest.name), str(R.string.act_show)) { reveal(first) }
            }
            null
        }
    }

    /** Extract the whole open archive into a new folder in [dest], named after it. */
    fun extractWhole(dest: File) {
        val m = ArchiveFolders.at(_state.value.dir) ?: return
        extractItems(ArchiveClip(m, m.list("")), dest, Archives.baseName(m.name))
    }

    /** Paste items copied inside an archive into the open phone or network folder. */
    private fun pasteFromArchive(clip: ArchiveClip, dest: File) {
        val conn = if (NetPath.isNet(dest)) netConn(dest) ?: return else null
        val ctx = getApplication<Application>()
        runOp(R.string.busy_extracting) { p ->
            val tmp = File(ctx.cacheDir, "archive-transfer")
            try {
                if (conn == null) changed(clip.mount.extract(clip.entries, dest))
                else {
                    tmp.deleteRecursively(); tmp.mkdirs()
                    val made = clip.mount.extract(clip.entries, tmp)
                    made.forEach { f -> plan(FileOps.measure(f)) }
                    Remote.use(ctx, conn) { fs -> made.forEach { Remote.upload(fs, it, NetPath.path(dest), p) } }
                    noteChanged(emptyList())
                }
            } catch (e: ArchiveLocked) {
                askPassword(e) { pasteFromArchive(clip, dest) }
                noteChanged(emptyList())
                return@runOp null
            } finally {
                tmp.deleteRecursively()
            }
            _state.update { it.copy(clipboard = null) }
            str(R.string.msg_extracted, items(clip.entries.size))
        }
    }

    private fun archiveItem(m: ArchiveMount, e: ArchiveEntry, note: String? = null) =
        FileItem(m.shown(e), e.name, e.isDir, e.size, e.modified, m.childCount(e), e.name.startsWith("."), note)

    private fun refreshArchive(m: ArchiveMount, dir: File) {
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    if (!m.file.isFile) throw OpException(R.string.err_archive_gone)
                    if (m.changed()) m.read()
                    val s = settings.value
                    if (!m.isDir(dir)) null
                    else m.list(m.inner(dir)).map { archiveItem(m, it) }.filter { s.showHidden || !it.hidden }
                        .sortedWith(FileOps.comparator(s.sortFor(dir.absolutePath), s.foldersFirst))
                }
            }
            if (_state.value.dir != dir) return@launch
            r.onSuccess { items ->
                // The archive was replaced by one without this folder.
                if (items == null) { open(File(m.path)); return@launch }
                val valid = items.mapTo(HashSet()) { it.path }
                _state.update { it.copy(items = items, loading = false, selection = it.selection.filterTo(HashSet()) { p -> p in valid }) }
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) return@onFailure
                // Deleted, or replaced by something that can't be read: back to the folder it was in, if that's on screen.
                ArchiveFolders.forget(m.path)
                _state.update { it.copy(loading = false) }
                say(if (e is Archives.PasswordNeeded) str(R.string.err_archive_changed) else explain(e))
                val parent = File(m.path).parentFile
                val s = _state.value
                if (parent != null) { if (s.home || s.virtual != null) _state.update { it.copy(dir = parent, items = emptyList()) } else open(parent) }
            }
        }
        requery()
    }

    private suspend fun runArchiveQuery(m: ArchiveMount) {
        val s = _state.value
        val q = s.query.trim()
        if (q.isEmpty()) return
        val hidden = settings.value.showHidden
        val found = withContext(Dispatchers.Default) {
            m.under(m.inner(s.dir)).asSequence()
                .filter { it.name.contains(q, ignoreCase = true) && (hidden || it.path.split('/').none { n -> n.startsWith(".") }) }
                .take(1000)
                .map { archiveItem(m, it, (m.name + "/" + it.path).substringBeforeLast('/')) }
                .toList()
        }
        publish(s.dir, s.query, found, done = true)
    }

    /** Size of a selected item that isn't a phone file: in an archive or on the network. Null when not known. */
    fun knownSize(path: String): Long? {
        val f = File(path)
        ArchiveFolders.holding(f)?.let { m -> return m.entry(f)?.let(m::size) }
        return netSize(path)
    }

    // ---- network folders (shown at NetPath stand-in paths) ----

    /** What each listed or found network item is, by its stand-in path. */
    private val netEntries = java.util.concurrent.ConcurrentHashMap<String, RemoteEntry>()

    fun netConn(dir: File = _state.value.dir): NetConn? = NetPath.connId(dir)?.let { NetStore.get(getApplication()).get(it) }

    fun openNetwork(connId: String) = open(NetPath.of(connId, "/"))

    /** A connection was deleted: drop its favorites and folder colors. */
    fun forgetNetwork(connId: String) {
        val root = NetPath.of(connId, "/").path
        fun gone(p: String) = p == root || p.startsWith("$root/")
        updateSettings { s -> s.copy(bookmarks = s.bookmarks.filterNot(::gone), folderColors = s.folderColors.filterKeys { !gone(it) }) }
    }

    fun netIsDir(path: String): Boolean = netEntries[path]?.isDir == true

    /** Zip network items: fetched to a temporary folder, zipped there, the zip sent back next to them. */
    private fun zipNet(files: List<File>, name: String, dest: File) {
        val conn = netConn(dest) ?: return
        val entries = files.mapNotNull { netEntries[it.path] }
        val ctx = getApplication<Application>()
        runOp(R.string.busy_compressing) { p ->
            val tmp = File(ctx.cacheDir, "net-zip").apply { deleteRecursively(); mkdirs() }
            try {
                val src = File(tmp, "src").apply { mkdirs() }
                val local = Remote.use(ctx, conn) { fs -> entries.map { Remote.download(fs, it, src, p) } }
                val z = FileOps.zip(local, tmp, name, p)
                val path = Remote.use(ctx, conn) { Remote.upload(it, z, NetPath.path(dest), p) }
                noteChanged(emptyList())
                str(R.string.msg_created, Remote.nameOf(path))
            } finally {
                tmp.deleteRecursively()
            }
        }
    }

    /** Extract a network zip: fetched, extracted on the phone, the contents sent back next to it. */
    private fun extractNet(zip: File, intoOwnFolder: Boolean) {
        val conn = netConn(zip) ?: return
        val e = netEntries[zip.path] ?: return
        val parent = Remote.parent(e.path)
        val ctx = getApplication<Application>()
        runOp(R.string.busy_extracting) { p ->
            val tmp = File(ctx.cacheDir, "net-unzip").apply { deleteRecursively(); mkdirs() }
            try {
                val archive = Remote.use(ctx, conn) { Remote.download(it, e, tmp, p) }
                if (FileOps.isSplitZip(archive) || FileOps.isPartName(archive.name)) throw OpException(R.string.err_split_net)
                val out = File(tmp, Archives.baseName(zip.name).ifEmpty { "archive" })
                val n = try {
                    Archives.extract(archive, out, null, File(tmp, "unpack"), p)
                } catch (_: Archives.PasswordNeeded) {
                    throw OpException(R.string.err_password_net)
                }
                archive.delete()
                noteChanged(emptyList())
                if (intoOwnFolder) {
                    val made = Remote.use(ctx, conn) { Remote.upload(it, out, parent, p) }
                    str(R.string.msg_extracted_to, filesN(n), Remote.nameOf(made))
                } else {
                    Remote.use(ctx, conn) { fs -> out.listFiles()?.forEach { Remote.upload(fs, it, parent, p) } }
                    str(R.string.msg_extracted, filesN(n))
                }
            } finally {
                tmp.deleteRecursively()
            }
        }
    }

    /** Size of a selected network file (folders: null). */
    fun netSize(path: String): Long? = netEntries[path]?.takeIf { !it.isDir }?.size

    private fun netItem(conn: NetConn, e: RemoteEntry, note: String? = null): FileItem {
        val f = NetPath.of(conn.id, e.path)
        netEntries[f.path] = e
        return FileItem(f, e.name, e.isDir, e.size, e.modified, -1, e.hidden, note)
    }

    /** Thumbnails for network pictures and videos on screen. */
    val netThumbs = object : ThumbSource {
        override fun cached(item: FileItem, px: Int): Bitmap? {
            val e = netEntries[item.path] ?: return null
            return NetPath.connId(item.file)?.let { dev.litefiles.data.net.NetThumbs.cached(it, e, px) }
        }
        override suspend fun load(item: FileItem, kind: FileKind, px: Int): Bitmap? {
            val e = netEntries[item.path] ?: return null
            val conn = netConn(item.file) ?: return null
            return withContext(Dispatchers.IO) { dev.litefiles.data.net.NetThumbs.load(getApplication(), conn, e, kind, px) }
        }
    }

    private fun explain(e: Throwable): String = when (e) {
        is OpException -> str(e.res, *e.args.map { a -> if (a is dev.litefiles.data.net.StageRef) str(a.res) else a }.toTypedArray())
        else -> e.message ?: str(R.string.msg_error)
    }

    /** Last listing of recently opened network folders, shown at once while the fresh one loads. */
    private val netLists = object : LinkedHashMap<String, List<FileItem>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<FileItem>>?) = size > 40
    }

    private fun refreshNet(dir: File) {
        val conn = netConn(dir)
        if (conn == null) { goHome(); return }
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val s = settings.value
                    Remote.use(getApplication(), conn) { it.list(NetPath.path(dir)) }
                        .filter { s.showHidden || !it.hidden }
                        .map { netItem(conn, it) }
                        .sortedWith(FileOps.comparator(s.sortFor(dir.absolutePath), s.foldersFirst))
                }
            }
            r.getOrNull()?.let { synchronized(netLists) { netLists[dir.path] = it } }
            if (_state.value.dir != dir) return@launch
            r.onSuccess { items ->
                val valid = items.mapTo(HashSet()) { it.path }
                _state.update { it.copy(items = items, loading = false, netError = null, selection = it.selection.filterTo(HashSet()) { p -> p in valid }) }
            }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) return@onFailure
                _state.update { it.copy(items = emptyList(), loading = false, netError = explain(e)) }
            }
        }
    }

    // Search in a network folder: its whole tree is listed once in the background, then typing filters it.
    private var netIndex: List<RemoteEntry> = emptyList()
    private var netIndexRoot: File? = null
    private var netIndexDone = false
    private var netIndexAt = 0L
    private var netIndexJob: Job? = null
    private var netIndexGen = 0

    private fun ensureNetIndex(root: File) {
        val hidden = settings.value.showHidden
        if (netIndexRoot == root && (!netIndexDone || System.currentTimeMillis() - netIndexAt < 120_000)) return
        val conn = netConn(root) ?: return
        netIndexJob?.cancel()
        val gen = ++netIndexGen
        netIndexRoot = root; netIndex = emptyList(); netIndexDone = false
        netIndexJob = viewModelScope.launch(Dispatchers.IO) {
            // A cancelled walk (refresh, a new search) must not overwrite the one that replaced it.
            fun current() = isActive && gen == netIndexGen
            val acc = ArrayList<RemoteEntry>()
            val queue = ArrayDeque(listOf(NetPath.path(root)))
            var failed = 0
            var published = 0L
            while (queue.isNotEmpty() && current() && acc.size < 200_000) {
                val d = queue.removeFirst()
                // A slow or flaky link (Tailscale over mobile data) can drop one listing: try again before
                // giving up, and count the folders that stayed unreadable instead of silently skipping them.
                var l: List<RemoteEntry>? = null
                for (attempt in 0 until 3) {
                    if (!current()) break
                    l = runCatching { Remote.use(getApplication(), conn) { it.list(d) } }.getOrNull()
                    if (l != null) break
                    delay(500L * (attempt + 1))
                }
                if (l == null) { if (current()) failed++; continue }
                val shown = l.filter { hidden || !it.hidden }
                acc.addAll(shown)
                shown.filter { it.isDir }.forEach { queue.add(it.path) }
                val now = System.currentTimeMillis()
                if (now - published > 400 && current()) {
                    published = now; netIndex = acc.toList()
                    if (_state.value.query.isNotBlank()) viewModelScope.launch { runQuery() }
                }
            }
            if (!current()) return@launch
            netIndex = acc.toList(); netIndexDone = true
            // An incomplete index is not reused: the next search walks the tree again.
            netIndexAt = if (failed > 0) 0L else System.currentTimeMillis()
            if (_state.value.query.isNotBlank()) viewModelScope.launch { runQuery() }
            if (failed > 0 && _state.value.searchActive) say(getApplication<Application>().resources.getQuantityString(R.plurals.net_search_unreadable, failed, failed))
        }
    }

    private suspend fun runNetQuery() {
        val s = _state.value
        val q = s.query.trim()
        val conn = netConn() ?: return
        if (q.isEmpty() || netIndexRoot != s.dir) return
        val gen = netIndexGen
        val done = netIndexDone
        val here = s.items
        val found = withContext(Dispatchers.Default) {
            val fromIndex = netIndex.filter { it.name.contains(q, ignoreCase = true) }.take(1000)
                .map { netItem(conn, it, conn.title + Remote.parent(it.path).trimEnd('/')) }
            // What the open folder already shows is always found, even before (or without) the index.
            val seen = fromIndex.mapTo(HashSet()) { it.path }
            here.filter { it.name.contains(q, ignoreCase = true) && it.path !in seen }
                .map { it.copy(note = conn.title + Remote.parent(NetPath.path(it.file)).trimEnd('/')) } + fromIndex
        }
        if (gen == netIndexGen && done == netIndexDone) publish(s.dir, s.query, found, done)
    }

    /** Download network files to the cache (for opening or sharing), then hand them over. */
    fun fetchNet(files: List<File>, onReady: (List<File>) -> Unit) {
        val conn = netConn() ?: return
        val entries = files.mapNotNull { netEntries[it.path] }.filter { !it.isDir }
        if (entries.isEmpty()) return
        val label = str(R.string.net_busy_opening)
        viewModelScope.launch {
            _state.update { it.copy(busy = label) }
            Progress.begin(label)
            OpService.follow(getApplication())
            Progress.plan(entries.sumOf { it.size }, entries.size)
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    Remote.use(getApplication(), conn) { fs ->
                        entries.map { e -> Remote.cached(getApplication(), fs, conn.id, e) { n -> Progress.file(n) } }
                    }
                }
            }
            val cancelled = Progress.cancelled
            Progress.end()
            _state.update { it.copy(busy = Progress.state.value?.label) }
            r.onSuccess(onReady).onFailure { if (!cancelled && it !is CancelledException) say(explain(it)) }
        }
    }

    /** Files picked in another app, uploaded into the open network folder. */
    fun uploadUris(uris: List<android.net.Uri>) {
        val dir = _state.value.dir
        val conn = netConn(dir) ?: return
        runOp(R.string.net_busy_uploading) { p ->
            plan(0L to uris.size)
            val cr = getApplication<Application>().contentResolver
            Remote.use(getApplication(), conn) { fs ->
                uris.forEach { uri ->
                    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "file"
                    var size = -1L
                    cr.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE), null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            c.getString(0)?.let { name = it }
                            if (!c.isNull(1)) size = c.getLong(1)
                        }
                    }
                    if (size > 0) plan(size to 0)
                    p(name)
                    (cr.openInputStream(uri) ?: throw OpException(R.string.msg_error)).use { Remote.uploadStream(fs, it, name, size, NetPath.path(dir)) }
                }
            }
            noteChanged(emptyList())
            str(R.string.net_msg_uploaded, items(uris.size))
        }
    }

    /** Paste phone files or network items into the open network folder. */
    private fun pasteToNet(clip: Clipboard, dest: File) {
        val conn = netConn(dest) ?: return
        val here = NetPath.path(dest)
        val ctx = getApplication<Application>()
        runOp(if (clip.cut) R.string.busy_moving else R.string.busy_copying) { p ->
            val remote = clip.remote
            val n = when {
                remote == null -> {
                    plan(clip.files.fold(0L to 0) { acc, f -> FileOps.measure(f).let { (b, c) -> acc.first + b to acc.second + c } })
                    val sent = Remote.use(ctx, conn) { fs -> clip.files.count { f -> Remote.upload(fs, f, here, p).also { if (clip.cut) Remote.checkUpload(fs, f, it) }; true } }
                    if (clip.cut) { FileOps.delete(clip.files); changed(clip.files) }
                    sent
                }
                // Same server: a move is just a rename.
                remote.conn.id == conn.id && clip.cut -> Remote.use(ctx, conn) { fs ->
                    remote.entries.count { e ->
                        if (Remote.parent(e.path) == here) false
                        else { p(e.name); fs.rename(e.path, Remote.join(here, Remote.uniqueName(fs, here, e.name))); true }
                    }
                }
                // Another server, or a copy: through a temporary local copy.
                else -> {
                    val tmp = File(ctx.cacheDir, "net-transfer").apply { deleteRecursively(); mkdirs() }
                    try {
                        // Down, then up again: every byte goes through twice.
                        Remote.use(ctx, remote.conn) { fs -> Remote.measure(fs, remote.entries) }.let { (b, c) -> plan(b * 2 to c * 2) }
                        remote.entries.count { e ->
                            val local = Remote.use(ctx, remote.conn) { fs -> Remote.download(fs, e, tmp, p).also { if (clip.cut) Remote.checkDownload(fs, e, it) } }
                            Remote.use(ctx, conn) { fs -> Remote.upload(fs, local, here, p).also { if (clip.cut) Remote.checkUpload(fs, local, it) } }
                            if (clip.cut) Remote.use(ctx, remote.conn) { Remote.deleteTree(it, e) }
                            local.deleteRecursively()
                            true
                        }
                    } finally {
                        tmp.deleteRecursively()
                    }
                }
            }
            if (remote != null || !clip.cut) noteChanged(emptyList())
            _state.update { it.copy(clipboard = null) }
            str(if (clip.cut) R.string.msg_moved else R.string.msg_copied, items(n))
        }
    }

    private fun plan(sizes: Pair<Long, Int>) = Progress.plan(sizes.first, sizes.second)

    /** Cancel the running copy, move, upload or download (at the next chunk). */
    fun cancelOp() = Progress.cancel()

    /** Collects the local paths a running operation touched; null until it says so. */
    private class Touched : AbstractCoroutineContextElement(Touched) {
        companion object Key : CoroutineContext.Key<Touched>
        @Volatile var paths: Set<String>? = null
    }

    /**
     * Called inside [runOp] with every local path the operation added, changed or removed (none, for one that only
     * touched a server), so only those folder sizes and search entries are worked out again. An operation that
     * doesn't call it, or fails halfway, refreshes everything.
     */
    private suspend fun noteChanged(files: Collection<File>) {
        val t = currentCoroutineContext()[Touched] ?: return
        t.paths = t.paths.orEmpty() + files.map { it.absolutePath }
    }

    /** [noteChanged], and tells the system media index about the files too. */
    private suspend fun changed(files: Collection<File>) {
        FileOps.scan(getApplication(), files)
        noteChanged(files)
    }

    /** Runs a file operation. It goes on when the user leaves the app or closes this screen (see [OpService]). [undo]: what its message can undo. */
    private fun runOp(labelRes: Int?, undo: () -> Long? = { null }, block: suspend ((String) -> Unit) -> String?) {
        val label = labelRes?.let { str(it) }
        OpService.scope.launch {
            if (label != null) {
                _state.update { it.copy(busy = label) }
                Progress.begin(label)
                OpService.follow(getApplication())
            }
            val touched = Touched()
            val started = SystemClock.elapsedRealtime()
            val result = runCatching {
                withContext(Dispatchers.IO + touched) {
                    block { name -> if (label != null) Progress.file(name) }
                }
            }
            // A server library may wrap the cancel in its own error: the flag says what really happened.
            val cancelled = label != null && Progress.cancelled
            if (label != null) Progress.end()
            _state.update { it.copy(busy = Progress.state.value?.label, selection = emptySet()) }
            val stopped = cancelled || result.exceptionOrNull() is CancelledException
            val msg = result.getOrElse { e ->
                when {
                    stopped -> str(R.string.msg_cancelled)
                    e is OpException -> explain(e)
                    else -> e.message ?: str(R.string.msg_error)
                }
            }
            msg?.let { m ->
                val id = undo()
                if (id == null) say(m) else say(m, str(R.string.undo)) { this@BrowserViewModel.undo(id) }
            }
            if (label != null && msg != null && !stopped) OpService.finished(getApplication(), label, msg)
            // Servers it wrote to or deleted from have a different free space now.
            val app = getApplication<Application>()
            Remote.usedSince(started).mapNotNull { NetStore.get(app).get(it) }.let { if (it.isNotEmpty()) NetSpace.refresh(app, it, now = true) }
            // The screen this started from may be gone by now.
            val paths = touched.paths?.takeIf { result.isSuccess }
            val changed = paths?.let { withContext(Dispatchers.Default) { ChangedPaths(it) } }
            if (viewModelScope.isActive) reloadAfterOp(changed) else expireSizes(changed)
        }
    }

    /** Files were changed outside [runOp] (Clean up): bring everything shown about them up to date. */
    fun filesChanged(files: Collection<File>) {
        viewModelScope.launch {
            val changed = withContext(Dispatchers.IO) {
                FileOps.scan(getApplication(), files)
                ChangedPaths(files.map { it.absolutePath })
            }
            reloadAfterOp(changed)
        }
    }

    private fun expireSizes(changed: ChangedPaths?) =
        if (changed == null) dev.litefiles.data.FolderStats.expireAll() else dev.litefiles.data.FolderStats.expire(changed)

    /** Files changed (only [changed] ones, or anything if null): forget what was cached about them and reload what's on screen. */
    private fun reloadAfterOp(changed: ChangedPaths? = null) {
        if (changed == null) invalidateIndex() else { invalidateNetIndex(); updateIndex(changed) }
        synchronized(netLists) { netLists.clear() }
        expireSizes(changed)
        refreshSpace()
        viewModelScope.launch(Dispatchers.IO) { Cleanup.prune() }
        refresh()
        when (val v = _state.value.virtual) {
            Virtual.TrashBin -> loadTrash()
            is Virtual.Cat -> openCategory(v.category)
            Virtual.Recent -> openRecent()
            null -> Unit
        }
        if (_state.value.home) refreshRecents()
    }

    fun say(msg: String) {
        _messages.trySend(Note(msg))
    }

    fun say(msg: String, action: String, run: () -> Unit) {
        _messages.trySend(Note(msg, action, run))
    }
}
