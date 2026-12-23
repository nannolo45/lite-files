package dev.litefiles.ui

import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.litefiles.MainActivity
import dev.litefiles.R
import dev.litefiles.data.TopItem
import dev.litefiles.data.FileItem
import dev.litefiles.data.FileKind
import dev.litefiles.data.IconStyle
import dev.litefiles.data.SelAction
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.draw.drawWithContent
import dev.litefiles.data.ButtonStyle
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.SdCard
import dev.litefiles.data.GestureAction
import dev.litefiles.data.GestureTrigger
import dev.litefiles.data.gestureKey
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Search
import dev.litefiles.data.ArchiveFolders
import dev.litefiles.data.Archives
import dev.litefiles.data.FileOps
import dev.litefiles.data.Settings
import dev.litefiles.data.SortRule
import kotlinx.coroutines.launch
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import dev.litefiles.data.net.NetPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.width

/** What works on items inside an opened archive, which PFM only reads: taking them out, opening and sharing. */
private val archiveActions = setOf(SelAction.COPY_TO, SelAction.SHARE, SelAction.COPY, SelAction.OPEN_WITH, SelAction.LOCATE)

private sealed interface DialogState {
    data object NewFolder : DialogState
    data object NewFile : DialogState
    data class Rename(val file: File) : DialogState
    data class BulkRename(val files: List<File>) : DialogState
    data object UndoHistory : DialogState
    data class Delete(val files: List<File>) : DialogState
    data class Properties(val files: List<File>) : DialogState
    data object Sort : DialogState
    data class Transfer(val files: List<File>, val move: Boolean) : DialogState
    data class Archive(val file: File) : DialogState
    data object ExtractWhole : DialogState
    data class Zip(val files: List<File>) : DialogState
    data object EmptyTrash : DialogState
    data class FolderColor(val dir: File) : DialogState
    data object Favorites : DialogState
}

@Composable
fun BrowserScreen(vm: BrowserViewModel, activity: MainActivity, settings: Settings, onOpenSettings: (Set<GestureTrigger>) -> Unit, onOpenCleanup: () -> Unit = {}) {
    val state by vm.state.collectAsStateWithLifecycle()
    val opProgress by dev.litefiles.data.Progress.state.collectAsStateWithLifecycle()
    val passwordAsk by vm.passwordAsk.collectAsStateWithLifecycle()
    val clashAsk by vm.clashAsk.collectAsStateWithLifecycle()
    val archivePasswordAsk by vm.archivePasswordAsk.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<DialogState?>(null) }

    LaunchedEffect(Unit) {
        // A new note takes the place of the one on screen, so Undo always belongs to the last thing done.
        // One with an action stays a little longer so it can be tapped.
        vm.messages.collectLatest { n ->
            val r = snackbar.showSnackbar(n.text, actionLabel = n.action, duration = if (n.action != null) SnackbarDuration.Long else SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) n.run?.invoke()
        }
    }

    val root = vm.currentRoot()
    // A network folder (see NetPath): its connection, if that's where we are.
    // The archive we're looking inside of, if any (see ArchiveFolders). One from a network folder was fetched.
    val archive = if (state.home || state.virtual != null) null else ArchiveFolders.at(state.dir)
    val net = archive == null && NetPath.isNet(state.dir)
    val netConn = if (net) vm.netConn() else null
    val netActions = LocalNetActions.current
    val upload = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> if (uris.isNotEmpty()) vm.uploadUris(uris) }
    val rootLabel = netConn?.title ?: state.roots.firstOrNull { it.dir == root }?.label
    val atTop = root != null && state.dir.absolutePath == root.absolutePath
    val selecting = state.selection.isNotEmpty()
    val inVirtual = state.virtual != null
    val isTrash = state.virtual == Virtual.TrashBin
    val motion = LocalMotion.current
    val motionLevel = LocalMotionLevel.current
    // ---- gestures ----
    val haptics = LocalHapticFeedback.current
    // Gestures are off while selecting (including right after a long-press) and while rearranging Home.
    val homeEditing = remember { mutableStateOf(false) }
    fun startSearch() {
        vm.searchReturnsHome = state.home
        if (state.home || state.virtual != null) vm.open(root ?: state.roots.firstOrNull()?.dir ?: Environment.getExternalStorageDirectory())
        vm.setSearchActive(true)
    }
    // A gesture that took you somewhere (Search, Trash, Home, a folder): the same or the opposite gesture takes you back.
    class Jump(val back: Set<GestureTrigger>, val stillThere: () -> Boolean, val undo: () -> Unit)
    val lastJump = remember { mutableStateOf<Jump?>(null) }
    // The gesture that opened the side menu, if any: the going-back gesture closes it.
    val menuBy = remember { mutableStateOf<Set<GestureTrigger>>(emptySet()) }
    fun restoreTo(home: Boolean, dir: File, v: Virtual?) = when {
        home -> vm.goHome()
        v is Virtual.Cat -> vm.openCategory(v.category)
        v == Virtual.Recent -> vm.openRecent()
        v == Virtual.TrashBin -> vm.openTrash()
        else -> vm.open(dir)
    }
    fun currentTab(): Int = vm.state.value.let { if (it.searchActive) 2 else if (it.home) 0 else 1 }
    fun goTab(tab: Int) {
        val now = vm.state.value
        if (tab != 2 && now.searchActive) { vm.searchReturnsHome = false; vm.setSearchActive(false) }
        when (tab) {
            0 -> vm.goHome()
            1 -> if (now.home || now.virtual != null) vm.browse()
            else -> if (!now.searchActive) startSearch()
        }
    }
    fun runGesture(t: GestureTrigger) {
        if (vm.state.value.selection.isNotEmpty() || homeEditing.value) return
        lastJump.value?.let { j ->
            if (t in j.back && j.stillThere()) {
                lastJump.value = null
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                j.undo()
                return
            }
        }
        val before = vm.state.value
        // The gestures that undo this one, as set for this gesture in Settings.
        val backSet = backTriggers(t, settings.backFor(t, before.home))
        val wasHome = before.home; val wasDir = before.dir; val wasVirtual = before.virtual; val wasSearch = before.searchActive
        // Home has its own set; long-press Browse is the same everywhere.
        val map = if (state.home && !t.onBrowseTab) settings.homeGestures else settings.gestures
        val a = map[t] ?: GestureAction.NONE
        if (a == GestureAction.NONE) return
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        val inList = !state.home
        when (a) {
            GestureAction.NONE -> Unit
            GestureAction.SEARCH -> startSearch()
            GestureAction.UP -> if (state.virtual != null) vm.closeVirtual() else if (!state.home) vm.up()
            GestureAction.DOWN -> if (state.virtual == null && !state.home) vm.down()
            GestureAction.OPEN_PATH -> settings.gestureTargets[gestureKey(t, state.home)]?.let { File(it) }?.let { f ->
                when {
                    f.isDirectory -> vm.open(f)
                    f.isFile -> activity.openFile(f)
                    else -> android.widget.Toast.makeText(activity, R.string.target_missing, android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            GestureAction.HOME -> goTab(0)
            GestureAction.BROWSE -> goTab(1)
            // Tabs in bottom-bar order: Home, Browse, Search, round and round.
            GestureAction.NEXT_TAB -> goTab((currentTab() + 1) % 3)
            GestureAction.PREV_TAB -> goTab((currentTab() + 2) % 3)
            GestureAction.NEW_FOLDER -> if (inList && state.virtual == null && archive == null) dialog = DialogState.NewFolder
            GestureAction.SORT -> if (inList) dialog = DialogState.Sort
            GestureAction.TOGGLE_VIEW -> vm.updateSettings { it.copy(gridView = !it.gridView) }
            GestureAction.SHOW_HIDDEN -> vm.updateSettings { it.copy(showHidden = !it.showHidden) }
            GestureAction.REFRESH -> vm.userRefresh()
            GestureAction.SELECT_ALL -> if (inList) vm.selectAll()
            GestureAction.TRASH -> vm.openTrash()
            GestureAction.FAVORITE -> dialog = DialogState.Favorites
            GestureAction.MENU -> { menuBy.value = backSet; scope.launch { drawerState.open() } }
            GestureAction.SETTINGS -> onOpenSettings(backSet)
            GestureAction.CLEANUP -> onOpenCleanup()
        }
        // Remember where we came from when this gesture moved us somewhere else.
        val now = vm.state.value
        lastJump.value = when (a) {
            GestureAction.SEARCH -> if (!wasSearch && now.searchActive) Jump(backSet, { vm.state.value.searchActive }) {
                vm.setSearchActive(false); restoreTo(wasHome, wasDir, wasVirtual)
            } else null
            GestureAction.TRASH, GestureAction.HOME, GestureAction.OPEN_PATH, GestureAction.BROWSE, GestureAction.NEXT_TAB, GestureAction.PREV_TAB ->
                if (now.home != wasHome || now.dir != wasDir || now.virtual != wasVirtual || now.searchActive != wasSearch) {
                    fun spot(u: UiState) = listOf(u.home, u.dir, u.virtual, u.searchActive)
                    val there = spot(now)
                    Jump(backSet, { spot(vm.state.value) == there }) {
                        if (vm.state.value.searchActive) { vm.searchReturnsHome = false; vm.setSearchActive(false) }
                        restoreTo(wasHome, wasDir, wasVirtual)
                        if (wasSearch) { vm.searchReturnsHome = wasHome; vm.setSearchActive(true) }
                    }
                } else null
            else -> null
        }
    }
    val density = LocalDensity.current
    val sens = if (state.home) settings.homeGestureSensitivity else settings.gestureSensitivity
    val pullConnection = remember(settings.gestures, settings.homeGestures, sens, state.home, state.virtual, state.dir) {
        object : NestedScrollConnection {
            var pulled = 0f
            var fired = false
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    if (available.y > 0f) {
                        pulled += available.y
                        if (!fired && pulled > with(density) { sens.pullDp.dp.toPx() }) { fired = true; runGesture(GestureTrigger.PULL_DOWN) }
                    } else if (available.y < 0f) {
                        pulled += available.y
                        if (!fired && pulled < -with(density) { sens.pullDp.dp.toPx() }) { fired = true; runGesture(GestureTrigger.TITLE_SWIPE_UP) }
                    } else if (consumed.y != 0f) pulled = 0f
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity { pulled = 0f; fired = false; return Velocity.Zero }
        }
    }
    val titleGestures = Modifier
        .pointerInput(settings.gestures, settings.homeGestures, sens, state.home, state.virtual, state.dir) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val edge = 32.dp.toPx()
                val fromEdge = down.position.x < edge || down.position.x > size.width - edge
                var last = down.position
                var lastTime = down.uptimeMillis
                var aborted = false
                while (true) {
                    val ev = awaitPointerEvent()
                    val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (c.isConsumed && c.positionChanged()) aborted = true
                    last = c.position
                    lastTime = c.uptimeMillis
                    if (!c.pressed) break
                }
                if (aborted) return@awaitEachGesture
                // A swipe must be long, straight and quick (not a slow drag) to count.
                if (lastTime - down.uptimeMillis > 600) return@awaitEachGesture
                val d = last - down.position
                val min = sens.swipeDp.dp.toPx()
                val k = sens.straightness
                when {
                    abs(d.y) > min && abs(d.y) > abs(d.x) * k && d.y < 0 -> runGesture(GestureTrigger.TITLE_SWIPE_UP)
                    !fromEdge && abs(d.x) > min && abs(d.x) > abs(d.y) * k ->
                        runGesture(if (d.x < 0) GestureTrigger.TITLE_SWIPE_LEFT else GestureTrigger.TITLE_SWIPE_RIGHT)
                }
            }
        }
        .pointerInput(settings.gestures, settings.homeGestures, sens, state.home, state.virtual, state.dir) {
            detectTapGestures(onDoubleTap = { runGesture(GestureTrigger.TITLE_DOUBLE_TAP) })
        }

    // ---- selection actions ----
    val selFiles = remember(state.selection) { state.selection.map { File(it) } }
    val single = selFiles.singleOrNull()
    val selArchive = selFiles.firstOrNull()?.let { ArchiveFolders.holding(it) }
    val selNet = selArchive == null && selFiles.any { NetPath.isNet(it) }
    fun isDir(f: File) = if (NetPath.isNet(f)) vm.netIsDir(f.path) else f.isDirectory
    val allDirs = selFiles.isNotEmpty() && selFiles.all { isDir(it) }
    val allFavorite = allDirs && selFiles.all { it.absolutePath in settings.bookmarks }
    // In an archive most actions don't apply: the few that do all fit in the bar, in the user's order.
    val (selBar, selMenu) = if (selArchive != null) settings.selActions.filter { it in archiveActions && (it != SelAction.LOCATE || state.searchResults != null) } to emptyList() else settings.selActions.barAndMenu()
    fun available(a: SelAction): Boolean = selFiles.isNotEmpty() && if (selArchive != null) when (a) {
        SelAction.SHARE -> selFiles.none { selArchive.isDir(it) }
        SelAction.OPEN_WITH -> single != null && !selArchive.isDir(single)
        SelAction.LOCATE -> single != null && state.searchResults != null
        else -> a in archiveActions
    } else if (selNet) when (a) {
        // Network items: what works without a local copy, plus share/open with (downloaded first).
        SelAction.SHARE -> state.items.plus(state.searchResults.orEmpty()).filter { it.path in state.selection }.none { it.isDir }
        SelAction.RENAME -> single != null
        SelAction.OPEN_WITH -> single != null && state.items.plus(state.searchResults.orEmpty()).firstOrNull { it.path == single.path }?.isDir == false
        SelAction.LOCATE -> single != null && state.searchResults != null
        SelAction.FAVORITE -> allDirs
        SelAction.COLOR -> single != null && isDir(single)
        SelAction.COPY_TO, SelAction.MOVE_TO, SelAction.DELETE, SelAction.CUT, SelAction.COPY, SelAction.ZIP, SelAction.SAVE_LOCAL -> true
        else -> false
    } else when (a) {
        SelAction.FAVORITE -> allDirs
        SelAction.SHARE -> selFiles.none { it.isDirectory }
        SelAction.OPEN_WITH -> single?.isFile == true
        SelAction.COLOR -> single?.isDirectory == true
        // Useful where files come from many folders: search, categories, Recent.
        SelAction.LOCATE -> single != null && (state.searchResults != null || state.virtual != null || single.parentFile?.absolutePath != state.dir.absolutePath)
        SelAction.DIVIDER, SelAction.SAVE_LOCAL -> false
        else -> true
    }
    // Runs on the selection, or on one swiped file.
    fun perform(a: SelAction, files: List<File> = vm.selectedFiles()) {
        if (files.any { ArchiveFolders.isInside(it) }) {
            when (a) {
                SelAction.COPY_TO -> dialog = DialogState.Transfer(files, move = false)
                SelAction.SHARE -> vm.fetchFromArchive(files) { activity.share(it) }
                SelAction.COPY -> vm.copySelection(cut = false)
                SelAction.OPEN_WITH -> vm.fetchFromArchive(files) { l -> l.firstOrNull()?.let { activity.openFile(it, chooser = true) } }
                SelAction.LOCATE -> files.singleOrNull()?.let { vm.reveal(it) }
                else -> Unit
            }
            return
        }
        when (a) {
            SelAction.COPY_TO -> dialog = DialogState.Transfer(files, move = false)
            SelAction.MOVE_TO -> dialog = DialogState.Transfer(files, move = true)
            SelAction.FAVORITE -> { vm.setFavorites(files, add = !files.all { it.absolutePath in settings.bookmarks }); vm.clearSelection() }
            SelAction.SHARE -> if (files.any { NetPath.isNet(it) }) vm.fetchNet(files) { activity.share(it) } else activity.share(files)
            SelAction.DELETE -> if (settings.confirmDelete) dialog = DialogState.Delete(files) else vm.delete(files)
            SelAction.ZIP -> dialog = DialogState.Zip(files)
            SelAction.CUT -> vm.copySelection(cut = true)
            SelAction.COPY -> vm.copySelection(cut = false)
            SelAction.RENAME -> dialog = files.singleOrNull()?.let { DialogState.Rename(it) } ?: DialogState.BulkRename(files)
            SelAction.OPEN_WITH -> files.singleOrNull()?.let { f ->
                if (NetPath.isNet(f)) vm.fetchNet(listOf(f)) { l -> l.firstOrNull()?.let { activity.openFile(it, chooser = true) } }
                else activity.openFile(f, chooser = true)
            }
            SelAction.COLOR -> files.singleOrNull()?.let { dialog = DialogState.FolderColor(it) }
            SelAction.PROPERTIES -> dialog = DialogState.Properties(files)
            SelAction.LOCATE -> files.singleOrNull()?.let { vm.reveal(it) }
            SelAction.SAVE_LOCAL -> vm.saveLocally(files)
            SelAction.DIVIDER -> Unit
        }
    }
    fun showUndo() { vm.pruneUndo(); dialog = DialogState.UndoHistory }
    val browsing = !state.home && !inVirtual
    // Sort settings key: the folder path, or "#cat:IMAGES" / "#trash" for the virtual lists.
    val sortPath = if (state.searchActive) "#search" else when (val v = state.virtual) {
        is Virtual.Cat -> "#cat:${v.category.name}"
        Virtual.TrashBin -> "#trash"
        Virtual.Recent -> "#recent"
        null -> state.dir.absolutePath
    }
    val sortChain = settings.sortFor(sortPath)

    BackHandler(enabled = drawerState.isOpen || selecting || state.searchActive || !state.home) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            selecting -> vm.clearSelection()
            state.searchActive -> vm.setSearchActive(false)
            inVirtual -> vm.closeVirtual()
            else -> if (!vm.backToSearch() && !vm.up()) vm.goHome()
        }
    }

    fun onItemClick(item: FileItem) {
        // Read the live state: in selection mode a tap must always toggle, never open.
        val live = vm.state.value
        when {
            live.selection.isNotEmpty() || live.virtual == Virtual.TrashBin -> vm.toggleSelect(item)
            item.isDir -> vm.open(item.file, fromSearch = true)
            ArchiveFolders.isInside(item.file) ->
                // An archive in the archive opens like a folder too; books and app bundles are for their own apps.
                if (!vm.pickMode && Archives.canBrowse(item.name) && FileOps.kindOf(item).let { it == FileKind.ARCHIVE || it == FileKind.OTHER }) vm.openArchive(item.file)
                else vm.fetchFromArchive(listOf(item.file)) { l ->
                    l.firstOrNull()?.let { if (vm.pickFolderMode) Unit else if (vm.pickMode) activity.deliverPick(it) else activity.openFile(it) }
                }
            NetPath.isNet(item.file) && !vm.pickMode && Archives.canOpen(item.name) -> dialog = DialogState.Archive(item.file)
            NetPath.isNet(item.file) -> vm.fetchNet(listOf(item.file)) { l ->
                l.firstOrNull()?.let { if (vm.pickFolderMode) Unit else if (vm.pickMode) activity.deliverPick(it) else activity.openFile(it) }
            }
            vm.pickFolderMode -> Unit
            vm.pickMode -> activity.deliverPick(item.file)
            item.file.isFile && Archives.canOpen(item.name) -> dialog = DialogState.Archive(item.file)
            // Tapping any part of a split file offers to extract (zips) or join it as a whole.
            FileOps.isPartName(item.name) && FileOps.splitOf(item.file) != null -> dialog = DialogState.Archive(item.file)
            else -> activity.openFile(item.file)
        }
    }

    val title = when (val v = state.virtual) {
        is Virtual.Cat -> stringResource(v.category.label)
        Virtual.TrashBin -> stringResource(R.string.trash)
        Virtual.Recent -> stringResource(R.string.section_recent)
        null -> if (atTop) rootLabel ?: "/" else state.dir.name.ifEmpty { "/" }
    }

    LaunchedEffect(drawerState.isOpen) { if (!drawerState.isOpen) menuBy.value = emptySet() }
    val menuBack = menuBy.value
    ModalNavigationDrawer(
        modifier = Modifier.quickSwipes(settings.gestureSensitivity, enabled = drawerState.isOpen && menuBack.isNotEmpty()) { dir ->
            if (dir.triggers().any { it in menuBack }) scope.launch { drawerState.close() }
        },
        drawerState = drawerState,
        // The drawer's own edge swipe is off: opening it is a mappable gesture, so it never fights "swipe right".
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            DrawerContent(vm, state, settings, { onOpenSettings(emptySet()) }, { scope.launch { drawerState.close() } }, onCleanup = { scope.launch { drawerState.close() }; onOpenCleanup() }, onUndoHistory = { scope.launch { drawerState.close() }; showUndo() }) { dir ->
                vm.open(dir)
                scope.launch { drawerState.close() }
            }
        },
    ) {
        Scaffold(
            // Swipes and double-taps work on the title and on any empty spot (see titleGestures).
            modifier = titleGestures,
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Column(Modifier.background(MaterialTheme.colorScheme.background).statusBarsPadding()) {
                    val headerMode = when { selecting -> 1; state.searchActive -> 2; else -> 0 }
                    // The selection header takes the height of the one it replaces, so the list under it stays put.
                    // Measured again after a rotation or a change of text size.
                    val config = LocalConfiguration.current
                    var headerPx by remember(config) { mutableIntStateOf(0) }
                    AnimatedContent(headerMode, transitionSpec = { fadeSwap(motionLevel) }, label = "header") { mode ->
                    Column(Modifier.onSizeChanged { if (mode != 1 && mode == headerMode) headerPx = it.height }) {
                    when {
                        mode == 1 -> SelectionHeader(
                            count = state.selection.size,
                            selection = state.selection,
                            menuItems = if (isTrash) emptyList() else selMenu.filter { available(it) }.map { a -> a.menuLabel(allFavorite) to { perform(a) } },
                            onClose = vm::clearSelection,
                            onSelectAll = vm::selectAll,
                            knownSize = vm::knownSize,
                            height = with(LocalDensity.current) { headerPx.toDp() },
                        )
                        mode == 2 -> SearchHeader(state.query, state.dir.name.ifEmpty { "/" }, vm::setQuery) { vm.setSearchActive(false) }
                        else -> MainHeader(
                            home = state.home,
                            title = if (state.home) stringResource(R.string.home_title) else title,
                            pickMode = vm.pickMode,
                            pickFolder = vm.pickFolderMode,
                            browsing = browsing,
                            settings = settings,
                            bookmarked = state.dir.absolutePath in settings.bookmarks,
                            network = net,
                            archive = archive != null,
                            onExtractAll = { dialog = DialogState.ExtractWhole },
                            onUpload = { upload.launch(arrayOf("*/*")) },
                            onEditConnection = { netConn?.let { netActions.edit(it.id) } },
                            onMenu = { scope.launch { drawerState.open() } },
                            onSettings = { onOpenSettings(emptySet()) },
                            onSearch = ::startSearch,
                            onNewFolder = { dialog = DialogState.NewFolder },
                            onNewFile = { dialog = DialogState.NewFile },
                            onToggleHidden = { vm.updateSettings { it.copy(showHidden = !it.showHidden) } },
                            onBookmark = { vm.toggleBookmark(state.dir) },
                            onColor = { dialog = DialogState.FolderColor(state.dir) },
                            onRefresh = vm::userRefresh,
                            onUndoHistory = ::showUndo,
                            breadcrumbs = {
                                if (browsing) Breadcrumbs(state.dir, root, rootLabel) { vm.open(it) }
                            },
                        )
                    }
                    }
                    }
                    if (((browsing || inVirtual) && !state.searchActive || state.searchResults != null)) SortViewRow(
                        chain = sortChain,
                        folderOnly = sortPath in settings.folderSorts,
                        count = (state.searchResults ?: state.virtualItems ?: state.items).size,
                        relevance = state.searchActive && "#search" !in settings.folderSorts,
                        grid = settings.gridView,
                        onSort = { dialog = DialogState.Sort },
                        onGrid = { g -> vm.updateSettings { it.copy(gridView = g) } },
                    )
                    // Total size of everything in the trash, shown before the auto-delete note.
                    val trashItems = if (isTrash) state.virtualItems else null
                    val trashBytes by produceState<Long?>(null, trashItems, dev.litefiles.data.FolderStats.generation.intValue) {
                        value = trashItems?.takeIf { it.isNotEmpty() }?.let { list ->
                            withContext(Dispatchers.IO) {
                                list.sumOf { if (it.isDir) dev.litefiles.data.FolderStats.get(it.file).bytes else it.file.length() }
                            }
                        }
                    }
                    if (isTrash) Row(
                        Modifier.fillMaxWidth().padding(start = Space.edge, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!trashItems.isNullOrEmpty()) Text(
                            trashBytes?.let { formatSize(it) } ?: "…",
                            Modifier.padding(end = Space.m),
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), maxLines = 1,
                        )
                        Text(
                            if (settings.trashDays > 0) stringResource(R.string.trash_auto, settings.trashDays) else stringResource(R.string.trash_never),
                            Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        // Not offered while selecting, but its room is kept so the list doesn't move.
                        if (selecting) Spacer(Modifier.height(44.dp))
                        else if (!state.virtualItems.isNullOrEmpty()) TextAction(stringResource(R.string.trash_empty_action), color = MaterialTheme.colorScheme.primary) {
                            dialog = DialogState.EmptyTrash
                        }
                    }
                    Rule()
                    val busy = state.busy
                    val op = opProgress
                    if (busy != null && op != null) TransferBar(op, vm::cancelOp)
                    else if (busy != null || state.searching || state.refreshing || (state.loading && state.items.isEmpty() && browsing)) {
                        LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary, trackColor = Color.Transparent)
                        if (busy != null) Text(
                            busy, Modifier.padding(horizontal = Space.edge, vertical = 4.dp),
                            style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            },
            bottomBar = {
                val barMode = when { selecting && isTrash -> 2; selecting -> 1; else -> 0 }
                AnimatedContent(barMode, transitionSpec = { fadeSwap(motionLevel) }, label = "bar") { mode ->
                when {
                    mode == 2 -> BlackBar {
                        BarCell(stringResource(R.string.restore), Icons.Outlined.Restore) { vm.restore(vm.selectedFiles()) }
                        BarCell(stringResource(R.string.delete_forever), Icons.Outlined.DeleteForever, color = MaterialTheme.colorScheme.primary) {
                            dialog = DialogState.Delete(vm.selectedFiles())
                        }
                    }
                    mode == 1 -> BlackBar {
                        selBar.forEach { a ->
                            BarCell(
                                if (selArchive != null && a == SelAction.COPY_TO) stringResource(R.string.arc_extract_to) else a.label(), a.icon(on = a == SelAction.FAVORITE && allFavorite),
                                color = if (a == SelAction.DELETE) MaterialTheme.colorScheme.primary else Color.White,
                                enabled = available(a),
                            ) { perform(a) }
                        }
                    }
                    else -> Column {
                        val clip = state.clipboard
                        val ms = motionMs()
                        AnimatedVisibility(browsing && archive == null && clip != null, enter = if (motion) expandVertically(tween(ms)) + fadeIn(tween(ms)) else EnterTransition.None, exit = if (motion) shrinkVertically(tween(ms)) + fadeOut(tween(ms)) else ExitTransition.None) {
                            if (clip != null) {
                            Row(
                                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.onBackground).padding(start = Space.edge),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    stringResource(if (clip.cut) R.string.clip_move_here else R.string.clip_copy_here, itemsText(clip.count)),
                                    Modifier.weight(1f), color = MaterialTheme.colorScheme.background,
                                    style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                TextAction(stringResource(R.string.cancel), color = MaterialTheme.colorScheme.background, modifier = Modifier.padding(horizontal = 12.dp), onClick = vm::clearClipboard)
                                BlockButton(stringResource(R.string.paste), accent = true, enabled = state.busy == null, onClick = vm::paste)
                            }
                        }
                            }
                        // Looking inside an archive: its name and a way to take everything out.
                        if (archive != null && !state.searchActive && !vm.pickMode) Row(
                            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.onBackground).padding(start = Space.edge),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                archive.name, Modifier.weight(1f).padding(end = 12.dp), color = MaterialTheme.colorScheme.background,
                                style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            BlockButton(stringResource(R.string.arc_extract_all), accent = true, enabled = state.busy == null) { dialog = DialogState.ExtractWhole }
                        }
                        // Folder picking: the open folder's name and "use this folder".
                        if (vm.pickFolderMode) {
                            // Network folders too: the asking app reads them in place through PlacesProvider.
                            val usable = browsing && !state.searchActive && (if (net) state.netError == null && NetPath.connId(state.dir) != null else state.dir.isDirectory)
                            Row(
                                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.onBackground).navigationBarsPadding().padding(start = Space.edge),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    if (usable) title else stringResource(R.string.pick_folder_open_one),
                                    Modifier.weight(1f), color = MaterialTheme.colorScheme.background,
                                    style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                TextAction(stringResource(R.string.cancel), color = MaterialTheme.colorScheme.background, modifier = Modifier.padding(horizontal = 12.dp)) { activity.finish() }
                                BlockButton(stringResource(R.string.pick_folder_use), accent = true, enabled = usable) { activity.deliverFolder(state.dir) }
                            }
                        }
                        if (!vm.pickMode) BlackBar {
                            BarCell(stringResource(R.string.nav_home), Icons.Outlined.Home, selected = state.home, onClick = vm::goHome)
                            // Browse shows the open folder's name; swipe it to walk up and back down the tree.
                            val inFolder = browsing && !state.searchActive
                            BrowseCell(
                                text = if (inFolder) title else stringResource(R.string.nav_browse),
                                selected = !state.home && !state.searchActive,
                                canUp = inFolder && settings.gestures[GestureTrigger.BROWSE_SWIPE_RIGHT] == GestureAction.UP && state.dir.parentFile != null && root?.absolutePath != state.dir.absolutePath,
                                canDown = inFolder && settings.gestures[GestureTrigger.BROWSE_SWIPE_LEFT] == GestureAction.DOWN && vm.downTarget() != null,
                                sensitivity = settings.browseSensitivity,
                                swipes = settings.gestures[GestureTrigger.BROWSE_SWIPE_LEFT] != GestureAction.NONE || settings.gestures[GestureTrigger.BROWSE_SWIPE_RIGHT] != GestureAction.NONE,
                                onSwipe = { right -> runGesture(if (right) GestureTrigger.BROWSE_SWIPE_RIGHT else GestureTrigger.BROWSE_SWIPE_LEFT) },
                                onLongClick = if (settings.gestures[GestureTrigger.BROWSE_LONG_PRESS] != GestureAction.NONE) ({ runGesture(GestureTrigger.BROWSE_LONG_PRESS) }) else null,
                                modifier = Modifier.guideSpot(GuideSpot.BROWSE),
                            ) {
                                if (inVirtual || state.home || state.searchActive) {
                                    if (state.searchActive) vm.setSearchActive(false)
                                    if (inVirtual || state.home) vm.browse()
                                } else runGesture(GestureTrigger.BROWSE_TAP)
                            }
                            BarCell(stringResource(R.string.search), Icons.Outlined.Search, selected = state.searchActive, modifier = Modifier.guideSpot(GuideSpot.SEARCH)) {
                                if (state.searchActive) vm.setSearchActive(false) else startSearch()
                            }
                        }
                    }
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbar) { Snackbar(it, shape = RectangleShape, actionColor = MaterialTheme.colorScheme.primary) } },
        ) { pad ->
            val virtualSorted = remember(state.virtualItems, sortChain, settings.foldersFirst) {
                state.virtualItems?.sortedWith(FileOps.comparator(sortChain, settings.foldersFirst))
            }
            // Search results keep their best-match order until a sort is picked for them.
            val searchSorted = remember(state.searchResults, sortChain, settings.foldersFirst, sortPath) {
                state.searchResults?.let { r -> if ("#search" in settings.folderSorts) r.sortedWith(FileOps.comparator(sortChain, settings.foldersFirst)) else r }
            }
            val items = searchSorted ?: virtualSorted ?: state.items
            Box(Modifier.fillMaxSize().padding(pad).nestedScroll(pullConnection)) {
                when {
                    state.home && !state.searchActive -> HomeContent(
                        state = state,
                        settings = settings,
                        update = vm::updateSettings,
                        onRoot = { vm.open(it) },
                        onCategory = vm::openCategory,
                        onAllRecent = vm::openRecent,
                        onEditingChange = { homeEditing.value = it },
                        onRecent = ::onItemClick,
                        onRecentLongPress = { vm.toggleSelect(it) },
                        onBookmark = { vm.open(File(it)) },
                        onTrash = vm::openTrash,
                        onCleanup = onOpenCleanup,
                    )
                    inVirtual && state.virtualItems == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    net && state.netError != null && !state.searchActive -> Column(Modifier.fillMaxWidth().padding(Space.edge)) {
                        Column(Modifier.fillMaxWidth().border(2.dp, MaterialTheme.colorScheme.onBackground).padding(Space.l)) {
                            Caption(stringResource(R.string.net_cant_connect), color = MaterialTheme.colorScheme.primary)
                            Text(state.netError ?: "", Modifier.padding(top = Space.s), style = MaterialTheme.typography.titleMedium)
                            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                BlockButton(stringResource(R.string.net_retry), accent = true) { vm.refresh() }
                                LineButton(stringResource(R.string.net_edit)) { netConn?.let { netActions.edit(it.id) } }
                            }
                        }
                    }
                    items.isEmpty() && !state.loading && !state.searching -> Text(
                        when {
                            state.searchActive && state.query.isBlank() -> stringResource(R.string.search_hint, state.dir.name.ifEmpty { "/" })
                            state.searchActive -> stringResource(R.string.no_matches)
                            isTrash -> stringResource(R.string.trash_empty)
                            inVirtual -> stringResource(R.string.nothing_here)
                            !net && archive == null && !state.dir.canRead() -> stringResource(R.string.cant_open_folder)
                            else -> stringResource(R.string.empty_folder)
                        },
                        Modifier.padding(Space.edge),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    // In an archive: the counts come from its own list; pictures get no thumbnails (that would unpack them).
                    archive != null -> CompositionLocalProvider(LocalFolderInfo provides false) {
                        FileList(vm, state, items, settings.copy(thumbnails = false), sortChain, ::onItemClick, inArchive = true) { item, a ->
                            val sel = a.sel
                            if (sel == null) { if (item.path !in vm.state.value.selection) vm.toggleSelect(item) } else perform(sel, listOf(item.file))
                        }
                    }
                    // Network folders: no counted folder contents (that would mean listing every subfolder);
                    // thumbnails come from the server, cached on the phone.
                    net -> CompositionLocalProvider(LocalFolderInfo provides false, LocalThumbSource provides vm.netThumbs) {
                        FileList(vm, state, items, settings, sortChain, ::onItemClick) { item, a ->
                            val sel = a.sel
                            if (sel == null) { if (item.path !in vm.state.value.selection) vm.toggleSelect(item) } else perform(sel, listOf(item.file))
                        }
                    }
                    else -> FileList(vm, state, items, settings, sortChain, ::onItemClick) { item, a ->
                        val sel = a.sel
                        if (sel == null) { if (item.path !in vm.state.value.selection) vm.toggleSelect(item) } else perform(sel, listOf(item.file))
                    }
                }
            }
        }
    }

    passwordAsk?.let { ask ->
        PasswordDialog(ask.file.name, ask.wrong, onDismiss = { vm.dismissPassword() }) { vm.extract(ask.file, ask.intoOwnFolder, it) }
    }
    clashAsk?.let { ask -> ClashDialog(ask.names, placeName(ask.dest.path)) { ask.answer.complete(it) } }
    archivePasswordAsk?.let { ask ->
        PasswordDialog(ask.name, ask.wrong, onDismiss = { vm.dismissArchivePassword() }, confirm = stringResource(R.string.arc_open)) { ask.retry(it) }
    }
    when (val d = dialog) {
        null -> Unit
        DialogState.ExtractWhole -> FolderPickerDialog(
            title = stringResource(R.string.arc_extract_n_to, archive?.name ?: ""),
            start = ArchiveFolders.outside(state.dir).takeIf { !NetPath.isNet(it) } ?: Environment.getExternalStorageDirectory(),
            roots = state.roots.map { it.dir },
            confirmLabel = stringResource(R.string.extract_here),
            onDismiss = { dialog = null },
        ) { dest -> vm.extractWhole(dest); dialog = null }
        DialogState.NewFolder -> NameDialog(stringResource(R.string.menu_new_folder), "", stringResource(R.string.create), { dialog = null }) { vm.mkdir(it); dialog = null }
        DialogState.NewFile -> NameDialog(stringResource(R.string.menu_new_file), "", stringResource(R.string.create), { dialog = null }) { vm.newFile(it); dialog = null }
        is DialogState.Rename -> NameDialog(stringResource(R.string.rename), d.file.name, stringResource(R.string.rename), { dialog = null }) { vm.rename(d.file, it); dialog = null }
        is DialogState.BulkRename -> {
            // Numbers follow the order on screen.
            val ordered = remember(d.files) {
                val shown = state.searchResults ?: state.virtualItems ?: state.items
                val picked = d.files.mapTo(HashSet()) { it.path }.let { p -> shown.filter { it.path in p } }
                val sorted = if (state.searchResults == null && state.virtualItems == null || state.searchResults != null && "#search" !in settings.folderSorts) picked
                else picked.sortedWith(FileOps.comparator(sortChain, settings.foldersFirst))
                val seen = sorted.mapTo(HashSet()) { it.path }
                sorted.map { it.file } + d.files.filter { it.path !in seen }
            }
            RenameScreen(ordered, { dialog = null }) { vm.renameAll(it); dialog = null }
        }
        DialogState.UndoHistory -> {
            val entries by vm.undoEntries.collectAsStateWithLifecycle()
            UndoDialog(entries, { dialog = null }, onClear = { vm.clearUndo(); dialog = null }) { vm.undo(it.id); dialog = null }
        }
        is DialogState.Delete -> DeleteDialog(d.files, toTrash = settings.trashEnabled && !isTrash && d.files.none { NetPath.isNet(it) }, { dialog = null }) { vm.delete(d.files); dialog = null }
        DialogState.EmptyTrash -> DeleteDialog(state.virtualItems.orEmpty().map { it.file }, toTrash = false, { dialog = null }, title = stringResource(R.string.empty_trash_q)) {
            vm.emptyTrash(); dialog = null
        }
        is DialogState.Properties -> PropertiesDialog(d.files) { dialog = null }
        DialogState.Favorites -> SwissDialog(stringResource(R.string.choose_favorite), { dialog = null }, confirm = null) {
            Column {
                if (settings.bookmarks.isEmpty()) Text(stringResource(R.string.no_favorites), color = MaterialTheme.colorScheme.onSurfaceVariant)
                settings.bookmarks.forEach { p ->
                    Row(
                        Modifier.fillMaxWidth().clickable { dialog = null; vm.open(File(p)) }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        KindIcon(FileKind.FOLDER, settings.folderColors[p]?.let { Color(it) } ?: MaterialTheme.colorScheme.onBackground, 32.dp)
                        HSpace(Space.iconGap)
                        Text(placeName(p), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Hairline()
                }
            }
        }
        is DialogState.FolderColor -> FolderColorDialog(placeName(d.dir.path), settings.folderColors[d.dir.absolutePath], { dialog = null }) {
            vm.setFolderColor(d.dir, it)
            vm.clearSelection()
            dialog = null
        }
        DialogState.Sort -> SortSheet(
            folderName = if (state.searchActive) stringResource(R.string.search_results) else if (inVirtual) title else state.dir.name.ifEmpty { "/" },
            initialChain = sortChain,
            initiallyFolderOnly = sortPath in settings.folderSorts,
            foldersFirst = settings.foldersFirst,
            onFoldersFirst = { v -> vm.updateSettings { it.copy(foldersFirst = v) } },
            // Search results keep their own order (best match until you pick one).
            onApply = { chain, only -> vm.setSort(sortPath, chain, only || state.searchActive) },
            onDismiss = { dialog = null },
        )
        is DialogState.Transfer -> FolderPickerDialog(
            title = stringResource(if (archive != null) R.string.arc_extract_n_to else if (d.move) R.string.move_n_to else R.string.copy_n_to, itemsText(d.files.size)),
            start = ArchiveFolders.outside(state.dir).takeIf { !NetPath.isNet(it) } ?: Environment.getExternalStorageDirectory(),
            roots = state.roots.map { it.dir },
            confirmLabel = stringResource(if (archive != null) R.string.extract_here else if (d.move) R.string.move_here else R.string.copy_here),
            onDismiss = { dialog = null },
        ) { dest -> vm.transferTo(d.files, dest, d.move); dialog = null }
        is DialogState.Archive -> {
            val split = remember(d.file) { if (NetPath.isNet(d.file)) null else FileOps.splitOf(d.file) }
            ArchiveDialog(
            d.file, { dialog = null },
            onExtract = { own -> vm.extract(d.file, own); dialog = null },
            onOpenWith = {
                if (NetPath.isNet(d.file)) vm.fetchNet(listOf(d.file)) { l -> l.firstOrNull()?.let { activity.openFile(it, chooser = true) } }
                else activity.openFile(d.file, chooser = true)
                dialog = null
            },
            size = if (NetPath.isNet(d.file)) vm.netSize(d.file.path) ?: 0L else split?.size ?: d.file.length(),
            split = split,
            onJoin = { vm.join(d.file); dialog = null },
            onBrowse = { vm.openArchive(d.file); dialog = null },
        )
        }
        is DialogState.Zip -> NameDialog(
            stringResource(R.string.dlg_compress),
            (d.files.singleOrNull()?.nameWithoutExtension ?: (if (net && atTop) rootLabel else null) ?: state.dir.name.ifEmpty { "Archive" }) + ".zip",
            stringResource(R.string.create), { dialog = null }, allowUnchanged = true,
        ) { vm.zip(d.files, it); dialog = null }
    }
}

@Composable
private fun FileList(
    vm: BrowserViewModel, state: UiState, items: List<FileItem>, settings: Settings, sortChain: List<SortRule>,
    onClick: (FileItem) -> Unit, inArchive: Boolean = false, onSwipe: (FileItem, dev.litefiles.data.FileAction) -> Unit,
) {
    val path = when (val v = state.virtual) {
        is Virtual.Cat -> "#cat:${v.category}"
        Virtual.TrashBin -> "#trash"
        Virtual.Recent -> "#recent"
        null -> if (state.searchResults != null) vm.searchKey(state) else state.dir.absolutePath
    }
    // Inside an archive only some actions apply; the others do nothing there.
    fun works(a: dev.litefiles.data.FileAction, item: FileItem) = a.fits(item.isDir) && (!inArchive || a.sel == null || a.sel in archiveActions)
    val saved = vm.scrollPositions[path] ?: (0 to 0)
    val showParent = state.searchResults != null || state.virtualItems != null
    val searching = state.searchResults != null
    // Results for something else typed start at the top, like a new sort order.
    val sortKey = Triple(sortChain, settings.foldersFirst, if (searching) state.resultsFor else null)
    val motion = LocalMotion.current
    val ms = motionMs()
    key(path, settings.gridView) {
      // Drag-select: after a long-press selects an item, sliding the finger selects the range to it.
      val anchor = remember { mutableStateOf<Int?>(null) }
      val base = remember { mutableStateOf<Set<String>>(emptySet()) }
      val currentItems by rememberUpdatedState(items)
      val scope = rememberCoroutineScope()
      // Always read the live selection: row lambdas can outlive a recomposition.
      // A long-press selects the item (never unselects it) and starts a drag-select from it that adds to the selection.
      fun startDragSelect(item: FileItem) {
          if (item.path !in vm.state.value.selection) vm.toggleSelect(item)
          if (!settings.dragSelect) return
          anchor.value = currentItems.indexOfFirst { it.path == item.path }.takeIf { it >= 0 }
          base.value = vm.state.value.selection + item.path
      }
      // Long-press: select (the default), or another action chosen in Settings > Gestures > Files.
      fun onLongPress(item: FileItem) {
          val a = settings.fileLongPress
          when {
              vm.state.value.selection.isNotEmpty() || a == dev.litefiles.data.FileAction.SELECT || vm.state.value.virtual == Virtual.TrashBin -> startDragSelect(item)
              a != null && works(a, item) -> onSwipe(item, a)
              inArchive -> startDragSelect(item)
          }
      }
      /*
       * Drag-select, watched before the list and rows see the touch:
       * - after a long-press selects an item, sliding the finger selects everything up to where it is;
       * - while selecting, a sideways drag that starts on an item does the same, from that item.
       * Vertical drags are left alone so the list still scrolls.
       */
      fun dragSelectModifier(hit: (Offset) -> Int?, scrollBy: suspend (Float) -> Unit) = Modifier.pointerInput(settings.dragSelect, settings.dragSelectSensitivity) {
          awaitPointerEventScope {
              while (true) {
                  val first = awaitPointerEvent(PointerEventPass.Initial)
                  val down = first.changes.firstOrNull { it.pressed && !it.previousPressed } ?: continue
                  val startIdx = hit(down.position)
                  var active: Int? = null // anchor index once drag-select has started
                  var undecided = true
                  var activeY = down.position.y // where the finger was when it started
                  while (true) {
                      val ev = awaitPointerEvent(PointerEventPass.Initial)
                      val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                      if (!ch.pressed) break
                      if (active == null && anchor.value != null) { active = anchor.value; undecided = false }
                      if (active == null && undecided) {
                          val d = ch.position - down.position
                          val slop = viewConfiguration.touchSlop
                          // While selecting: a sideways swipe on a row, or a drag in any direction that starts on the
                          // icon column, adds files. Other up/down drags scroll the list as usual.
                          val onIcons = !settings.gridView && down.position.x < 72.dp.toPx()
                          val selectingNow = settings.dragSelect && startIdx != null && vm.state.value.selection.isNotEmpty()
                          if (abs(d.x) > slop || abs(d.y) > slop) {
                              val sideways = abs(d.x) > abs(d.y) * when (settings.dragSelectSensitivity) {
                                  dev.litefiles.data.GestureSensitivity.LOW -> 1.6f
                                  dev.litefiles.data.GestureSensitivity.MEDIUM -> 1.1f
                                  else -> 0.8f
                              }
                              if (selectingNow && (sideways || onIcons)) {
                                  val list = currentItems
                                  if (startIdx in list.indices) {
                                      base.value = vm.state.value.selection + list[startIdx].path
                                      active = startIdx
                                      vm.setSelection(base.value)
                                  }
                              }
                              undecided = false
                          }
                      }
                      val a = active
                      if (a == null) { activeY = ch.position.y; continue }
                      ch.consume()
                      // Scroll at the edges only once the finger moves towards them: just holding a file there must not.
                      val edge = 72.dp.toPx()
                      val dy = ch.position.y - activeY
                      when {
                          ch.position.y < edge && dy < -viewConfiguration.touchSlop -> scope.launch { scrollBy(-24f) }
                          ch.position.y > size.height - edge && dy > viewConfiguration.touchSlop -> scope.launch { scrollBy(24f) }
                      }
                      val i = hit(ch.position) ?: continue
                      val list = currentItems
                      if (a !in list.indices || i !in list.indices) continue
                      val range = list.subList(minOf(a, i), maxOf(a, i) + 1).mapTo(HashSet()) { it.path }
                      vm.setSelection(base.value + range)
                  }
                  anchor.value = null
              }
          }
      }
      // After "Go to location": bring the file into view and flash it.
      val highlight = state.highlight
      val hlColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
      fun Modifier.flash(item: FileItem) = if (item.path == highlight) drawWithContent { drawContent(); drawRect(hlColor) } else this
      Box(Modifier.fillMaxSize().enterOnChange(Unit)) {
        if (settings.gridView) {
            val grid = rememberLazyGridState(saved.first, saved.second)
            DisposableEffect(Unit) { onDispose { vm.scrollPositions[path] = grid.firstVisibleItemIndex to grid.firstVisibleItemScrollOffset } }
            RevealNewItems(items, sortKey, arrivals = !searching) { i -> grid.animateScrollToItem(i) }
            val gridDrag = dragSelectModifier(
                hit = { p -> grid.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                    p.x >= info.offset.x && p.x < info.offset.x + info.size.width && p.y >= info.offset.y && p.y < info.offset.y + info.size.height
                }?.index },
                scrollBy = { grid.scrollBy(it) },
            )
            LaunchedEffect(highlight, items) {
                val i = items.indexOfFirst { it.path == highlight }
                if (highlight != null && i >= 0) { grid.scrollToItem(i); delay(2500); vm.clearHighlight() }
            }
            LazyVerticalGrid(GridCells.Adaptive(108.dp * LocalIconScale.current), Modifier.fillMaxSize().then(gridDrag), grid, contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 120.dp)) {
                items(items, key = { it.path }) { item ->
                    Box(if (motion) Modifier.animateItem(fadeInSpec = tween(ms), placementSpec = tween(ms), fadeOutSpec = tween(ms / 2)) else Modifier) {
                        Box(Modifier.flash(item)) { FileCell(item, item.path in state.selection, settings.thumbnails, { onClick(item) }, { onLongPress(item) }) }
                    }
                }
            }
        } else {
            val list = rememberLazyListState(saved.first, saved.second)
            DisposableEffect(Unit) { onDispose { vm.scrollPositions[path] = list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset } }
            RevealNewItems(items, sortKey, arrivals = !searching) { i ->
                // Only move if the new item is above what's on screen or below it.
                val visible = list.layoutInfo.visibleItemsInfo
                if (visible.isEmpty() || i < visible.first().index || i > visible.last().index) list.animateScrollToItem(i)
            }
            val listDrag = dragSelectModifier(
                hit = { p -> list.layoutInfo.visibleItemsInfo.firstOrNull { info -> p.y >= info.offset && p.y < info.offset + info.size }?.index },
                scrollBy = { list.scrollBy(it) },
            )
            LaunchedEffect(highlight, items) {
                val i = items.indexOfFirst { it.path == highlight }
                if (highlight != null && i >= 0) { list.scrollToItem(maxOf(0, i - 2)); delay(2500); vm.clearHighlight() }
            }
            LazyColumn(Modifier.fillMaxSize().then(listDrag), list, contentPadding = PaddingValues(bottom = 120.dp)) {
                items(items, key = { it.path }) { item ->
                  Box(if (motion) Modifier.animateItem(fadeInSpec = tween(ms), placementSpec = tween(ms), fadeOutSpec = tween(ms / 2)) else Modifier) {
                    // Swipe a row for an action; off while selecting (sideways drags select then) and in Trash.
                    val swipeOn = state.selection.isEmpty() && state.virtual != Virtual.TrashBin && !vm.pickMode
                    Box(Modifier.flash(item)) {
                    SwipeToAct(
                        left = settings.fileSwipeLeft?.takeIf { swipeOn && works(it, item) },
                        right = settings.fileSwipeRight?.takeIf { swipeOn && works(it, item) },
                        sensitivity = settings.fileSwipeSensitivity,
                        onAct = { a -> onSwipe(item, a) },
                    ) {
                    FileRow(
                        item = item,
                        selected = item.path in state.selection,
                        compact = settings.compactRows,
                        thumbnails = settings.thumbnails,
                        extraLine = item.note ?: if (showParent) item.file.parent else null,
                        onClick = { onClick(item) },
                        onLongClick = { onLongPress(item) },
                    )
                    }
                    }
                  }
                }
            }
        }
      }
    }
}

/**
 * Keeps new arrivals in view: when the sort order changes, jump to the top; when files appear in the
 * folder (a download, a paste, a new folder), scroll to the first one. Without [arrivals] (a search that is
 * still finding files) new files don't move the list.
 */
@Composable
private fun RevealNewItems(items: List<FileItem>, sortKey: Any, arrivals: Boolean, scrollTo: suspend (Int) -> Unit) {
    val known = remember { mutableStateOf<Set<String>?>(null) }
    val lastSort = remember { mutableStateOf(sortKey) }
    LaunchedEffect(items, sortKey) {
        val paths = items.mapTo(HashSet()) { it.path }
        val before = known.value
        known.value = paths
        if (lastSort.value != sortKey) {
            lastSort.value = sortKey
            if (items.isNotEmpty()) scrollTo(0)
            return@LaunchedEffect
        }
        if (!arrivals || before == null || before.isEmpty()) return@LaunchedEffect
        val firstNew = items.indexOfFirst { it.path !in before }
        if (firstNew >= 0) scrollTo(firstNew)
    }
}

@Composable
private fun MainHeader(
    home: Boolean,
    title: String,
    pickMode: Boolean,
    pickFolder: Boolean = false,
    browsing: Boolean,
    settings: Settings,
    bookmarked: Boolean,
    network: Boolean = false,
    archive: Boolean = false,
    onExtractAll: () -> Unit = {},
    onUpload: () -> Unit = {},
    onEditConnection: () -> Unit = {},
    onMenu: () -> Unit,
    onSettings: () -> Unit,
    onSearch: () -> Unit,
    onNewFolder: () -> Unit,
    onNewFile: () -> Unit,
    onToggleHidden: () -> Unit,
    onBookmark: () -> Unit,
    onColor: () -> Unit,
    onRefresh: () -> Unit,
    onUndoHistory: () -> Unit,
    breadcrumbs: @Composable () -> Unit,
) {
    var newMenu by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // Buttons in the user's order (Settings > Appearance > Top bar); the gap pushes the rest to the right.
        settings.topBar.forEach { item ->
            when (item) {
                TopItem.MENU -> SquareIcon(Icons.Filled.Menu, stringResource(R.string.menu), Modifier.guideSpot(GuideSpot.MENU), onClick = onMenu)
                TopItem.GAP -> Spacer(Modifier.weight(1f))
                // Search sits in the bottom bar; pick mode has no bottom bar, so it keeps Search up here.
                TopItem.SETTINGS ->
                    if (pickMode) SquareIcon(Icons.Filled.Search, stringResource(R.string.search), onClick = onSearch)
                    else SquareIcon(Icons.Outlined.Settings, stringResource(R.string.nav_settings), Modifier.guideSpot(GuideSpot.SETTINGS), onClick = onSettings)
                TopItem.NEW -> if (browsing && !archive && (!pickMode || pickFolder)) Box {
                    SquareIcon(Icons.Filled.Add, stringResource(R.string.new_item)) { newMenu = true }
                    DropdownMenu(expanded = newMenu, onDismissRequest = { newMenu = false }, shape = RectangleShape) {
                        MenuText(stringResource(R.string.menu_new_folder)) { newMenu = false; onNewFolder() }
                        MenuText(stringResource(R.string.menu_new_file)) { newMenu = false; onNewFile() }
                        if (network) MenuText(stringResource(R.string.net_upload)) { newMenu = false; onUpload() }
                    }
                }
                TopItem.MORE -> if (browsing) Box {
                    SquareIcon(Icons.Filled.MoreVert, stringResource(R.string.more)) { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RectangleShape) {
                        MenuText(stringResource(if (settings.showHidden) R.string.menu_hide_hidden else R.string.menu_show_hidden)) { menu = false; onToggleHidden() }
                        if (network) MenuText(stringResource(R.string.net_upload)) { menu = false; onUpload() }
                        if (network) MenuText(stringResource(R.string.net_edit)) { menu = false; onEditConnection() }
                        if (archive) MenuText(stringResource(R.string.arc_extract_all)) { menu = false; onExtractAll() }
                        else {
                            MenuText(stringResource(if (bookmarked) R.string.menu_unbookmark else R.string.menu_bookmark)) { menu = false; onBookmark() }
                            MenuText(stringResource(R.string.menu_color)) { menu = false; onColor() }
                        }
                        MenuText(stringResource(R.string.menu_refresh)) { menu = false; onRefresh() }
                        MenuText(stringResource(R.string.undo_history)) { menu = false; onUndoHistory() }
                    }
                }
            }
        }
    }
    breadcrumbs()
    Text(
        title,
        Modifier.padding(start = Space.edge, end = Space.edge, bottom = if (home) 16.dp else 4.dp),
        style = if (title.length > 16) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
        maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
    if (pickMode) Caption(stringResource(if (pickFolder) R.string.choose_folder else R.string.choose_file), Modifier.padding(start = Space.edge, bottom = 4.dp), color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun MenuText(text: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text, style = MaterialTheme.typography.bodyLarge) }, onClick = onClick)
}

@Composable
private fun SelectionHeader(
    count: Int,
    selection: Set<String>,
    menuItems: List<Pair<String, () -> Unit>>,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    knownSize: (String) -> Long? = { null },
    /** Total height to fill, with the count at the bottom; 0 = as tall as it needs. */
    height: Dp = 0.dp,
) = Column(if (height > 0.dp) Modifier.height(height) else Modifier) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        SquareIcon(Icons.Filled.Close, stringResource(R.string.close), onClick = onClose)
        Spacer(Modifier.weight(1f))
        SquareIcon(Icons.Filled.SelectAll, stringResource(R.string.select_all), onClick = onSelectAll)
        if (menuItems.isNotEmpty()) Box {
            SquareIcon(Icons.Filled.MoreVert, stringResource(R.string.more)) { menu = true }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RectangleShape) {
                menuItems.forEach { (label, action) -> MenuText(label) { menu = false; action() } }
            }
        }
    }
    // Total size of the selection: files right away, folders (every level) as they are counted.
    val gen = dev.litefiles.data.FolderStats.generation.intValue
    val total by produceState<Long?>(null, selection, gen) {
        value = withContext(Dispatchers.IO) {
            var bytes = 0L
            for (p in selection) {
                val f = File(p)
                bytes += knownSize(p) ?: if (NetPath.isNet(f)) 0L
                else if (f.isDirectory) dev.litefiles.data.FolderStats.get(f).bytes else f.length()
            }
            bytes
        }
    }
    // Unbounded: when the space is a little short, the count reaches up into the buttons' padding instead of being cut.
    val place = if (height > 0.dp) Modifier.weight(1f).wrapContentHeight(Alignment.Bottom, unbounded = true) else Modifier
    Row(place.padding(start = Space.edge, end = Space.edge, bottom = 4.dp), verticalAlignment = Alignment.Bottom) {
        Text(
            stringResource(R.string.selected_count, count), Modifier.alignByBaseline(),
            style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary, maxLines = 1,
        )
        Spacer(Modifier.width(14.dp))
        Text(
            total?.let { formatSize(it) } ?: "…", Modifier.alignByBaseline().weight(1f, fill = false),
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
        )
    }
}

@Composable
internal fun SearchHeader(query: String, folder: String, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    // Coming back to results: no keyboard over them.
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        SquareIcon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onClick = onClose)
        Spacer(Modifier.weight(1f))
        if (query.isNotEmpty()) SquareIcon(Icons.Filled.Close, stringResource(R.string.close)) { onQuery("") }
    }
    Box(Modifier.padding(start = Space.edge, end = Space.edge, bottom = 12.dp)) {
        if (query.isEmpty()) Text(
            stringResource(R.string.search_hint, folder), style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        BasicTextField(
            value = query, onValueChange = onQuery, singleLine = true,
            textStyle = MaterialTheme.typography.headlineMedium.copy(color = MaterialTheme.colorScheme.onBackground),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
        )
    }
}

/** SORT and VIEW as plain text columns, as in the Swiss mockup. */
@Composable
internal fun SortViewRow(
    chain: List<SortRule>,
    folderOnly: Boolean,
    count: Int,
    grid: Boolean,
    onSort: () -> Unit,
    onGrid: (Boolean) -> Unit,
    relevance: Boolean = false,
) {
    Row(Modifier.fillMaxWidth().padding(start = Space.edge, end = Space.edge, top = Space.m)) {
        Column(Modifier.weight(1f).clickable(onClick = onSort)) {
            Caption(stringResource(R.string.label_sort) + if (folderOnly) " · " + stringResource(R.string.this_folder) else "")
            Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                if (relevance) Text(stringResource(R.string.sort_best_match), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                else chain.forEachIndexed { i, r ->
                    Text(
                        stringResource(r.by.label) + if (r.asc) " ↑" else " ↓",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                    )
                    if (i < chain.lastIndex) Spacer(Modifier.size(10.dp))
                }
            }
        }
        Column(Modifier.weight(1f)) {
            Caption(stringResource(R.string.label_view) + " · " + itemsText(count))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextAction(stringResource(R.string.view_list), selected = !grid, modifier = Modifier.padding(end = Space.l)) { onGrid(false) }
                TextAction(stringResource(R.string.view_grid), selected = grid) { onGrid(true) }
            }
        }
    }
}

@Composable
private fun Breadcrumbs(dir: File, root: File?, rootLabel: String?, onOpen: (File) -> Unit) {
    val crumbs = remember(dir, root, rootLabel) {
        val list = ArrayList<Pair<String, File>>()
        var f: File? = dir.parentFile
        if (root != null && dir.absolutePath == root.absolutePath) f = null
        while (f != null) {
            if (root != null && f.absolutePath == root.absolutePath) { list += (rootLabel ?: "/") to f; break }
            list += f.name.ifEmpty { "/" } to f
            f = f.parentFile
        }
        list.reversed()
    }
    if (crumbs.isEmpty()) return
    val listState = rememberLazyListState()
    LaunchedEffect(crumbs) { listState.scrollToItem((crumbs.size - 1).coerceAtLeast(0)) }
    LazyRow(Modifier.fillMaxWidth(), listState, contentPadding = PaddingValues(horizontal = Space.edge - Space.xxs), verticalAlignment = Alignment.CenterVertically) {
        itemsIndexed(crumbs) { _, (label, file) ->
            Text(
                "$label /",
                Modifier.clickable { onOpen(file) }.padding(horizontal = 2.dp, vertical = Space.s),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DrawerContent(
    vm: BrowserViewModel,
    state: UiState,
    settings: Settings,
    onSettings: () -> Unit,
    onClose: () -> Unit,
    onCleanup: () -> Unit = {},
    onUndoHistory: () -> Unit = {},
    onOpen: (File) -> Unit,
) {
    val ext = Environment.getExternalStorageDirectory()
    val quick = listOf(
        Triple(R.string.cat_downloads, File(ext, Environment.DIRECTORY_DOWNLOADS), Icons.Outlined.Download to Icons.Filled.Download),
        Triple(R.string.quick_camera, File(ext, "DCIM/Camera"), Icons.Outlined.PhotoCamera to Icons.Filled.PhotoCamera),
        Triple(R.string.quick_pictures, File(ext, Environment.DIRECTORY_PICTURES), Icons.Outlined.Image to Icons.Filled.Image),
        Triple(R.string.quick_documents, File(ext, Environment.DIRECTORY_DOCUMENTS), Icons.Outlined.Description to Icons.Filled.Description),
        Triple(R.string.quick_music, File(ext, Environment.DIRECTORY_MUSIC), Icons.Outlined.MusicNote to Icons.Filled.MusicNote),
        Triple(R.string.quick_movies, File(ext, Environment.DIRECTORY_MOVIES), Icons.Outlined.Movie to Icons.Filled.Movie),
    ).filter { it.second.isDirectory }
    ModalDrawerSheet(drawerShape = RectangleShape, drawerContainerColor = MaterialTheme.colorScheme.background) {
        Column(Modifier.statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.app_name), Modifier.padding(Space.edge), style = MaterialTheme.typography.headlineMedium)
            Rule()
            Caption(stringResource(R.string.section_storage), Modifier.padding(start = Space.edge, top = Space.section, bottom = Space.caption))
            state.roots.forEach { r ->
                DrawerRow(
                    r.label, if (r.total > 0) stringResource(R.string.storage_free, formatSize(r.free)) else null, state.dir == r.dir,
                    icon = if (r.dir == ext) Icons.Outlined.PhoneAndroid to Icons.Filled.PhoneAndroid else Icons.Outlined.SdCard to Icons.Filled.SdCard,
                ) { onOpen(r.dir) }
            }
            val netActions = LocalNetActions.current
            val conns by remember { dev.litefiles.data.net.NetStore.get(vm.getApplication()) }.conns.collectAsStateWithLifecycle()
            conns.forEach { c ->
                DrawerRow(c.title, c.proto.label + " · " + c.host, false, icon = Icons.Outlined.Dns to Icons.Filled.Dns) { onClose(); netActions.open(c.id) }
            }
            DrawerRow(stringResource(R.string.net_add), null, false, icon = Icons.Outlined.Add to Icons.Filled.Add) { onClose(); netActions.add() }
            Caption(stringResource(R.string.section_places), Modifier.padding(start = Space.edge, top = Space.section, bottom = Space.caption))
            quick.forEach { (label, dir, icon) -> DrawerRow(stringResource(label), null, state.dir == dir && state.virtual == null, icon = icon) { onOpen(dir) } }
            if (settings.bookmarks.isNotEmpty()) {
                Caption(stringResource(R.string.section_bookmarks), Modifier.padding(start = Space.edge, top = Space.section, bottom = Space.caption))
                settings.bookmarks.forEach { p ->
                    val dir = File(p)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            DrawerRow(placeName(p), null, state.dir == dir, folderColor = settings.folderColors[p]?.let { Color(it) } ?: MaterialTheme.colorScheme.onBackground) { onOpen(dir) }
                        }
                        SquareIcon(Icons.Filled.Close, stringResource(R.string.menu_unbookmark), tint = MaterialTheme.colorScheme.onSurfaceVariant) { vm.toggleBookmark(dir) }
                    }
                }
            }
            Gap(12.dp)
            Rule()
            if (settings.trashEnabled) DrawerRow(
                stringResource(R.string.trash), null, state.virtual == Virtual.TrashBin, icon = Icons.Outlined.Delete to Icons.Filled.Delete,
            ) { vm.openTrash(); onClose() }
            DrawerRow(stringResource(R.string.undo_history), null, false, icon = Icons.Outlined.History to Icons.Filled.History) { onUndoHistory() }
            DrawerRow(stringResource(R.string.clean_title), null, false, icon = Icons.Outlined.CleaningServices to Icons.Filled.CleaningServices) { onCleanup() }
            DrawerRow(stringResource(R.string.nav_settings), null, false, icon = Icons.Outlined.Settings to Icons.Filled.Settings) { onSettings() }
            Gap(16.dp)
        }
    }
}

@Composable
private fun DrawerRow(
    label: String, sub: String?, selected: Boolean, folderColor: Color? = null,
    icon: Pair<ImageVector, ImageVector>? = null, onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = Space.edge, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Icons follow the icon style and size; with "Labels" bottom-bar buttons they fall back to a plain square.
        val tint = folderColor ?: if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
        val box = 28.dp * LocalIconScale.current
        when {
            LocalButtonStyle.current == ButtonStyle.LABELS || LocalIconStyle.current == IconStyle.MINIMAL ->
                Box(Modifier.size(10.dp).background(tint))
            folderColor != null -> KindIcon(FileKind.FOLDER, folderColor, box)
            icon != null -> GlyphIcon(icon.first, icon.second, tint, box)
            else -> KindIcon(FileKind.FOLDER, tint, box)
        }
        HSpace(Space.iconGap)
        Column {
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The gesture that undoes this one: swipe up and pull down, left and right; taps undo themselves. */
fun GestureTrigger.opposite(): GestureTrigger = when (this) {
    GestureTrigger.PULL_DOWN -> GestureTrigger.TITLE_SWIPE_UP
    GestureTrigger.TITLE_SWIPE_UP -> GestureTrigger.PULL_DOWN
    GestureTrigger.TITLE_SWIPE_LEFT -> GestureTrigger.TITLE_SWIPE_RIGHT
    GestureTrigger.TITLE_SWIPE_RIGHT -> GestureTrigger.TITLE_SWIPE_LEFT
    GestureTrigger.BROWSE_SWIPE_LEFT -> GestureTrigger.BROWSE_SWIPE_RIGHT
    GestureTrigger.BROWSE_SWIPE_RIGHT -> GestureTrigger.BROWSE_SWIPE_LEFT
    else -> this
}
