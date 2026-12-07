package dev.litefiles.ui

import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.AssistChip
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.litefiles.MainActivity
import dev.litefiles.data.FileItem
import dev.litefiles.data.FileOps
import dev.litefiles.data.Settings
import dev.litefiles.data.SortRule
import kotlinx.coroutines.launch
import java.io.File

private sealed interface DialogState {
    data object NewFolder : DialogState
    data object NewFile : DialogState
    data class Rename(val file: File) : DialogState
    data class Delete(val files: List<File>) : DialogState
    data class Properties(val files: List<File>) : DialogState
    data object Sort : DialogState
    data class Transfer(val files: List<File>, val move: Boolean) : DialogState
    data class Archive(val file: File) : DialogState
    data class Zip(val files: List<File>) : DialogState
    data object EmptyTrash : DialogState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(vm: BrowserViewModel, activity: MainActivity, settings: Settings, onOpenSettings: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<DialogState?>(null) }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    val root = vm.currentRoot()
    val atTop = root != null && state.dir.absolutePath == root.absolutePath
    val selecting = state.selection.isNotEmpty()

    val inVirtual = state.virtualTitle != null
    val browsing = !state.home && !inVirtual
    BackHandler(enabled = drawerState.isOpen || selecting || state.searchActive || !state.home) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            selecting -> vm.clearSelection()
            state.searchActive -> vm.setSearchActive(false)
            inVirtual -> vm.closeVirtual()
            else -> if (!vm.up()) vm.goHome()
        }
    }

    fun onItemClick(item: FileItem) {
        when {
            selecting || vm.isTrash -> vm.toggleSelect(item)
            item.isDir -> vm.open(item.file)
            vm.pickMode -> activity.deliverPick(item.file)
            FileOps.isZip(item.file) -> dialog = DialogState.Archive(item.file)
            else -> activity.openFile(item.file)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            DrawerContent(vm, state, settings, onOpenSettings, { scope.launch { drawerState.close() } }) { dir ->
                vm.open(dir)
                scope.launch { drawerState.close() }
            }
        },
    ) {
        Scaffold(
            topBar = {
                Column {
                    when {
                        selecting -> SelectionBar(
                            count = state.selection.size,
                            onClose = vm::clearSelection,
                            onSelectAll = vm::selectAll,
                            onCopy = { vm.copySelection(cut = false) },
                            onCut = { vm.copySelection(cut = true) },
                            single = vm.selectedFiles().singleOrNull(),
                            isBookmarked = { it.absolutePath in settings.bookmarks },
                            onRename = { dialog = DialogState.Rename(it) },
                            onOpenWith = { activity.openFile(it, chooser = true) },
                            onProperties = { dialog = DialogState.Properties(vm.selectedFiles()) },
                            onBookmark = { vm.toggleBookmark(it); vm.clearSelection() },
                        )
                        state.searchActive -> SearchBar(state.query, vm::setQuery) { vm.setSearchActive(false) }
                        state.home -> HomeBar(
                            onMenu = { scope.launch { drawerState.open() } },
                            onSearch = {
                                vm.open(state.roots.firstOrNull()?.dir ?: Environment.getExternalStorageDirectory())
                                vm.setSearchActive(true)
                            },
                        )
                        else -> MainBar(
                            title = if (inVirtual) state.virtualTitle!! else if (atTop) state.roots.firstOrNull { it.dir == root }?.label ?: "Storage" else state.dir.name.ifEmpty { "/" },
                            pickMode = vm.pickMode,
                            settings = settings,
                            onMenu = { scope.launch { drawerState.open() } },
                            onSearch = { vm.setSearchActive(true) },
                            onSort = { dialog = DialogState.Sort },
                            onToggleView = { vm.updateSettings { it.copy(gridView = !it.gridView) } },
                            onNewFolder = { dialog = DialogState.NewFolder },
                            onNewFile = { dialog = DialogState.NewFile },
                            onToggleHidden = { vm.updateSettings { it.copy(showHidden = !it.showHidden) } },
                            bookmarked = state.dir.absolutePath in settings.bookmarks,
                            onBookmark = { vm.toggleBookmark(state.dir) },
                            onRefresh = vm::refresh,
                            onSettings = onOpenSettings,
                        )
                    }
                    if (!state.searchActive && browsing) {
                        Breadcrumbs(state.dir, root, state.roots.firstOrNull { it.dir == root }?.label) { vm.open(it) }
                        if (!selecting) ViewRow(
                            chain = settings.sortFor(state.dir.absolutePath),
                            folderOnly = state.dir.absolutePath in settings.folderSorts,
                            count = state.items.size,
                            grid = settings.gridView,
                            onSort = { dialog = DialogState.Sort },
                            onGrid = { g -> vm.updateSettings { it.copy(gridView = g) } },
                        )
                    }
                    if (vm.isTrash && !selecting) Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (settings.trashDays > 0) "Deleted for good after ${settings.trashDays} days" else "Kept until you empty it",
                            Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = { dialog = DialogState.EmptyTrash },
                            enabled = !state.virtualItems.isNullOrEmpty(),
                        ) { Text("Empty trash") }
                    }
                    val busy = state.busy
                    if (busy != null || state.searching || (state.loading && state.items.isEmpty())) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (busy != null) Text(
                            busy, Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            },
            bottomBar = {
                if (selecting && vm.isTrash) TrashActions(
                    onRestore = { vm.restore(vm.selectedFiles()) },
                    onDelete = { dialog = DialogState.Delete(vm.selectedFiles()) },
                ) else if (selecting) SelectionActions(
                    onCopyTo = { dialog = DialogState.Transfer(vm.selectedFiles(), move = false) },
                    onMoveTo = { dialog = DialogState.Transfer(vm.selectedFiles(), move = true) },
                    onZip = { dialog = DialogState.Zip(vm.selectedFiles()) },
                    onShare = { activity.share(vm.selectedFiles()) },
                    onDelete = {
                        val files = vm.selectedFiles()
                        if (settings.confirmDelete) dialog = DialogState.Delete(files) else vm.delete(files)
                    },
                ) else Column {
                  if (browsing) state.clipboard?.let { clip ->
                    Surface(tonalElevation = 3.dp, color = MaterialTheme.colorScheme.surfaceContainer) {
                        Row(
                            Modifier.fillMaxWidth().then(if (vm.pickMode) Modifier.navigationBarsPadding() else Modifier).padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${if (clip.cut) "Move" else "Copy"} ${plural(clip.files.size, "item")} here?",
                                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                            )
                            TextButton(onClick = vm::clearClipboard) { Text("Cancel") }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = vm::paste, enabled = state.busy == null) { Text("Paste") }
                        }
                    }
                  }
                  if (!vm.pickMode) NavigationBar {
                      NavigationBarItem(
                          selected = state.home, onClick = vm::goHome,
                          icon = { Icon(Icons.Outlined.Home, null) }, label = { Text("Home") },
                      )
                      NavigationBarItem(
                          selected = !state.home, onClick = { if (inVirtual || state.home) vm.browse() },
                          icon = { Icon(Icons.Outlined.Folder, null) }, label = { Text("Browse") },
                      )
                      NavigationBarItem(
                          selected = false, onClick = onOpenSettings,
                          icon = { Icon(Icons.Outlined.Settings, null) }, label = { Text("Settings") },
                      )
                  }
                }
            },
            floatingActionButton = {
                if (browsing && !selecting && !state.searchActive && state.clipboard == null && !vm.pickMode) {
                    var newMenu by remember { mutableStateOf(false) }
                    Box {
                        ExtendedFloatingActionButton(
                            onClick = { newMenu = true },
                            icon = { Icon(Icons.Filled.Add, null) },
                            text = { Text("New") },
                        )
                        DropdownMenu(expanded = newMenu, onDismissRequest = { newMenu = false }) {
                            MenuItem("Folder", Icons.Outlined.CreateNewFolder) { newMenu = false; dialog = DialogState.NewFolder }
                            MenuItem("Empty file", Icons.AutoMirrored.Outlined.NoteAdd) { newMenu = false; dialog = DialogState.NewFile }
                        }
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbar) },
        ) { pad ->
            val items = state.searchResults ?: state.virtualItems ?: state.items
            Box(Modifier.fillMaxSize().padding(pad)) {
                if (state.home && !state.searchActive) {
                    HomeContent(
                        state = state,
                        thumbnails = settings.thumbnails,
                        bookmarks = settings.bookmarks,
                        onRoot = { vm.open(it) },
                        onCategory = vm::openCategory,
                        onRecent = ::onItemClick,
                        onRecentLongPress = { vm.toggleSelect(it) },
                        onBookmark = { vm.open(File(it)) },
                        trashDays = if (settings.trashEnabled) settings.trashDays else null,
                        onTrash = vm::openTrash,
                    )
                } else if (inVirtual && state.virtualItems == null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else if (items.isEmpty() && !state.loading && !state.searching) {
                    Text(
                        when {
                            state.searchActive && state.query.isBlank() -> "Type to search in ${state.dir.name.ifEmpty { "/" }}"
                            state.searchActive -> "No matches"
                            vm.isTrash -> "Trash is empty"
                            inVirtual -> "Nothing here yet"
                            !state.dir.canRead() -> "This folder can't be opened"
                            else -> "This folder is empty"
                        },
                        Modifier.align(Alignment.Center).padding(32.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    FileList(vm, state, items, settings, ::onItemClick)
                }
            }
        }
    }

    when (val d = dialog) {
        null -> Unit
        DialogState.NewFolder -> NameDialog("New folder", "", "Create", { dialog = null }) { vm.mkdir(it); dialog = null }
        DialogState.NewFile -> NameDialog("New file", "", "Create", { dialog = null }) { vm.newFile(it); dialog = null }
        is DialogState.Rename -> NameDialog("Rename", d.file.name, "Rename", { dialog = null }) { vm.rename(d.file, it); dialog = null }
        is DialogState.Delete -> DeleteDialog(d.files, toTrash = settings.trashEnabled && !vm.isTrash, { dialog = null }) { vm.delete(d.files); dialog = null }
        DialogState.EmptyTrash -> DeleteDialog(state.virtualItems.orEmpty().map { it.file }, toTrash = false, { dialog = null }, title = "Empty the trash?") {
            vm.emptyTrash(); dialog = null
        }
        is DialogState.Properties -> PropertiesDialog(d.files) { dialog = null }
        DialogState.Sort -> SortSheet(
            folderName = state.dir.name.ifEmpty { "/" },
            initialChain = settings.sortFor(state.dir.absolutePath),
            initiallyFolderOnly = state.dir.absolutePath in settings.folderSorts,
            foldersFirst = settings.foldersFirst,
            onFoldersFirst = { v -> vm.updateSettings { it.copy(foldersFirst = v) } },
            onApply = vm::setSort,
            onDismiss = { dialog = null },
        )
        is DialogState.Transfer -> FolderPickerDialog(
            title = if (d.move) "Move ${plural(d.files.size, "item")} to" else "Copy ${plural(d.files.size, "item")} to",
            start = state.dir,
            roots = state.roots.map { it.dir },
            confirmLabel = if (d.move) "Move here" else "Copy here",
            onDismiss = { dialog = null },
        ) { dest -> vm.transferTo(d.files, dest, d.move); dialog = null }
        is DialogState.Archive -> ArchiveDialog(
            d.file, { dialog = null },
            onExtract = { own -> vm.extract(d.file, own); dialog = null },
            onOpenWith = { activity.openFile(d.file, chooser = true); dialog = null },
        )
        is DialogState.Zip -> NameDialog(
            "Compress to zip",
            (d.files.singleOrNull()?.nameWithoutExtension ?: state.dir.name.ifEmpty { "Archive" }) + ".zip",
            "Create", { dialog = null }, allowUnchanged = true,
        ) { vm.zip(d.files, it); dialog = null }
    }
}

@Composable
private fun FileList(vm: BrowserViewModel, state: UiState, items: List<FileItem>, settings: Settings, onClick: (FileItem) -> Unit) {
    val path = state.virtualTitle?.let { "#cat:$it" } ?: (state.dir.absolutePath + if (state.searchResults != null) "#search" else "")
    val saved = vm.scrollPositions[path] ?: (0 to 0)
    val bottomPad = PaddingValues(bottom = 88.dp)
    key(path, settings.gridView) {
        if (settings.gridView) {
            val grid = rememberLazyGridState(saved.first, saved.second)
            DisposableEffect(Unit) {
                onDispose { vm.scrollPositions[path] = grid.firstVisibleItemIndex to grid.firstVisibleItemScrollOffset }
            }
            LazyVerticalGrid(GridCells.Adaptive(104.dp), Modifier.fillMaxSize(), grid, contentPadding = PaddingValues(4.dp, 4.dp, 4.dp, 88.dp)) {
                items(items, key = { it.path }) { item ->
                    FileCell(item, item.path in state.selection, settings.thumbnails, { onClick(item) }, { vm.toggleSelect(item) })
                }
            }
        } else {
            val list = rememberLazyListState(saved.first, saved.second)
            DisposableEffect(Unit) {
                onDispose { vm.scrollPositions[path] = list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset }
            }
            LazyColumn(Modifier.fillMaxSize(), list, contentPadding = bottomPad) {
                items(items, key = { it.path }) { item ->
                    FileRow(
                        item = item,
                        selected = item.path in state.selection,
                        compact = settings.compactRows,
                        thumbnails = settings.thumbnails,
                        extraLine = item.note ?: if (state.searchResults != null || state.virtualItems != null) item.file.parent else null,
                        onClick = { onClick(item) },
                        onLongClick = { vm.toggleSelect(item) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainBar(
    title: String,
    pickMode: Boolean,
    settings: Settings,
    onMenu: () -> Unit,
    onSearch: () -> Unit,
    onSort: () -> Unit,
    onToggleView: () -> Unit,
    onNewFolder: () -> Unit,
    onNewFile: () -> Unit,
    onToggleHidden: () -> Unit,
    bookmarked: Boolean,
    onBookmark: () -> Unit,
    onRefresh: () -> Unit,
    onSettings: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    TopAppBar(
        navigationIcon = { IconButton(onClick = onMenu) { Icon(Icons.Filled.Menu, "Menu") } },
        title = {
            Column {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (pickMode) Text("Choose a file", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        },
        actions = {
            IconButton(onClick = onSearch) { Icon(Icons.Filled.Search, "Search") }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    MenuItem("Sort by…", Icons.AutoMirrored.Filled.Sort) { menu = false; onSort() }
                    MenuItem("New folder", Icons.Outlined.CreateNewFolder) { menu = false; onNewFolder() }
                    MenuItem("New file", Icons.AutoMirrored.Outlined.NoteAdd) { menu = false; onNewFile() }
                    MenuItem(
                        if (settings.showHidden) "Hide hidden files" else "Show hidden files",
                        if (settings.showHidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    ) { menu = false; onToggleHidden() }
                    MenuItem(
                        if (bookmarked) "Remove bookmark" else "Bookmark this folder",
                        if (bookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    ) { menu = false; onBookmark() }
                    MenuItem("Refresh", Icons.Outlined.Refresh) { menu = false; onRefresh() }
                    HorizontalDivider()
                    MenuItem("Settings", Icons.Outlined.Settings) { menu = false; onSettings() }
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeBar(onMenu: () -> Unit, onSearch: () -> Unit) {
    TopAppBar(
        navigationIcon = { IconButton(onClick = onMenu) { Icon(Icons.Filled.Menu, "Menu") } },
        title = { Text("Files", fontWeight = FontWeight.Bold) },
        actions = { IconButton(onClick = onSearch) { Icon(Icons.Filled.Search, "Search") } },
    )
}

@Composable
private fun MenuItem(text: String, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text) }, leadingIcon = { Icon(icon, null) }, onClick = onClick)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionBar(
    count: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    single: File?,
    isBookmarked: (File) -> Boolean,
    onRename: (File) -> Unit,
    onOpenWith: (File) -> Unit,
    onProperties: () -> Unit,
    onBookmark: (File) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    TopAppBar(
        navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Clear selection") } },
        title = { Text("$count selected") },
        actions = {
            IconButton(onClick = onSelectAll) { Icon(Icons.Filled.SelectAll, "Select all") }
            if (single != null) IconButton(onClick = { onRename(single) }) { Icon(Icons.Outlined.DriveFileRenameOutline, "Rename") }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    MenuItem("Cut (paste later)", Icons.Filled.ContentCut) { menu = false; onCut() }
                    MenuItem("Copy (paste later)", Icons.Filled.ContentCopy) { menu = false; onCopy() }
                    if (single != null && single.isFile) MenuItem("Open with…", Icons.AutoMirrored.Filled.OpenInNew) { menu = false; onOpenWith(single) }
                    if (single != null && single.isDirectory) MenuItem(
                        if (isBookmarked(single)) "Remove bookmark" else "Bookmark",
                        Icons.Outlined.BookmarkBorder,
                    ) { menu = false; onBookmark(single) }
                    MenuItem("Properties", Icons.Outlined.Info) { menu = false; onProperties() }
                }
            }
        },
        colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    )
}

/** Thumb-reach action bar shown while files are selected. */
@Composable
private fun SelectionActions(
    onCopyTo: () -> Unit,
    onMoveTo: () -> Unit,
    onZip: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp)) {
            ActionButton("Copy to", Icons.Filled.ContentCopy, onCopyTo)
            ActionButton("Move to", Icons.Outlined.DriveFileMove, onMoveTo)
            ActionButton("Zip", Icons.Outlined.FolderZip, onZip)
            ActionButton("Share", Icons.Outlined.Share, onShare)
            ActionButton("Delete", Icons.Filled.Delete, onDelete, MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun RowScope.ActionButton(label: String, icon: ImageVector, onClick: () -> Unit, tint: Color = MaterialTheme.colorScheme.onSurface) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = tint)
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}

@Composable
private fun TrashActions(onRestore: () -> Unit, onDelete: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 3.dp) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp)) {
            ActionButton("Restore", Icons.Outlined.Restore, onRestore)
            ActionButton("Delete forever", Icons.Filled.Delete, onDelete, MaterialTheme.colorScheme.error)
        }
    }
}

/** Always-visible sort summary + list/grid switch. */
@Composable
private fun ViewRow(
    chain: List<SortRule>,
    folderOnly: Boolean,
    count: Int,
    grid: Boolean,
    onSort: () -> Unit,
    onGrid: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        val summary = chain.mapIndexed { i, r ->
            (if (i == 0) r.by.label else r.by.label.lowercase()) + if (r.asc) " ↑" else " ↓"
        }.joinToString(", then ")
        AssistChip(
            onClick = onSort,
            label = { Text(summary + if (folderOnly) " · this folder" else "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, null, Modifier.size(18.dp)) },
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.weight(0.01f))
        Text(plural(count, "item"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        SingleChoiceSegmentedButtonRow {
            SegmentedButton(
                selected = !grid, onClick = { onGrid(false) },
                shape = SegmentedButtonDefaults.itemShape(0, 2), icon = {},
            ) { Icon(Icons.AutoMirrored.Outlined.ViewList, "List view", Modifier.size(18.dp)) }
            SegmentedButton(
                selected = grid, onClick = { onGrid(true) },
                shape = SegmentedButtonDefaults.itemShape(1, 2), icon = {},
            ) { Icon(Icons.Outlined.GridView, "Grid view", Modifier.size(18.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchBar(query: String, onQuery: (String) -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    TopAppBar(
        navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Close search") } },
        title = {
            TextField(
                value = query, onValueChange = onQuery, singleLine = true,
                placeholder = { Text("Search this folder") },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { onQuery("") }) { Icon(Icons.Filled.Close, "Clear") }
                },
            )
        },
    )
}

@Composable
private fun Breadcrumbs(dir: File, root: File?, rootLabel: String?, onOpen: (File) -> Unit) {
    val crumbs = remember(dir, root) {
        val list = ArrayList<Pair<String, File>>()
        var f: File? = dir
        while (f != null) {
            if (root != null && f.absolutePath == root.absolutePath) {
                list += (rootLabel ?: "Storage") to f; break
            }
            list += (f.name.ifEmpty { "/" }) to f
            f = f.parentFile
        }
        list.reversed()
    }
    val listState = rememberLazyListState()
    LaunchedEffect(crumbs) { listState.scrollToItem((crumbs.size - 1).coerceAtLeast(0)) }
    LazyRow(
        Modifier.fillMaxWidth(), listState,
        contentPadding = PaddingValues(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(crumbs) { i, (label, file) ->
            val last = i == crumbs.lastIndex
            Text(
                label,
                Modifier.clip(RoundedCornerShape(8.dp)).clickable { onOpen(file) }.padding(horizontal = 6.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (last) FontWeight.Bold else FontWeight.Normal,
                color = if (last) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!last) Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
    onOpen: (File) -> Unit,
) {
    val ext = Environment.getExternalStorageDirectory()
    val quick = remember {
        listOf(
            Triple("Downloads", Icons.Outlined.Download, File(ext, Environment.DIRECTORY_DOWNLOADS)),
            Triple("Camera", Icons.Outlined.CameraAlt, File(ext, "DCIM/Camera")),
            Triple("Pictures", Icons.Outlined.Image, File(ext, Environment.DIRECTORY_PICTURES)),
            Triple("Documents", Icons.Outlined.Description, File(ext, Environment.DIRECTORY_DOCUMENTS)),
            Triple("Music", Icons.Outlined.MusicNote, File(ext, Environment.DIRECTORY_MUSIC)),
            Triple("Movies", Icons.Outlined.Movie, File(ext, Environment.DIRECTORY_MOVIES)),
        ).filter { it.third.isDirectory }
    }
    ModalDrawerSheet {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            Text(
                "Lite Files", Modifier.padding(16.dp),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            )
            state.roots.forEachIndexed { i, r ->
                NavigationDrawerItem(
                    label = {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Text(r.label)
                            if (r.total > 0) {
                                Text(
                                    "${formatSize(r.free)} free of ${formatSize(r.total)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { (1f - r.free.toFloat() / r.total).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                )
                            }
                        }
                    },
                    icon = { Icon(if (i == 0) Icons.Outlined.PhoneAndroid else Icons.Outlined.SdCard, null) },
                    selected = state.dir == r.dir,
                    onClick = { onOpen(r.dir) },
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            quick.forEach { (label, icon, dir) ->
                NavigationDrawerItem(
                    label = { Text(label) }, icon = { Icon(icon, null) },
                    selected = state.dir == dir, onClick = { onOpen(dir) },
                )
            }
            if (settings.bookmarks.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text(
                    "Bookmarks", Modifier.padding(start = 16.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                )
                settings.bookmarks.forEach { p ->
                    val dir = File(p)
                    NavigationDrawerItem(
                        label = { Text(dir.name.ifEmpty { "/" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        icon = { Icon(Icons.Outlined.Folder, null) },
                        badge = {
                            IconButton(onClick = { vm.toggleBookmark(dir) }, Modifier.size(32.dp)) {
                                Icon(Icons.Filled.Close, "Remove bookmark", Modifier.size(16.dp))
                            }
                        },
                        selected = state.dir == dir,
                        onClick = { onOpen(dir) },
                    )
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            if (settings.trashEnabled) NavigationDrawerItem(
                label = { Text("Trash") }, icon = { Icon(Icons.Outlined.Delete, null) },
                selected = vm.isTrash, onClick = { vm.openTrash(); onClose() },
            )
            NavigationDrawerItem(
                label = { Text("Settings") }, icon = { Icon(Icons.Outlined.Settings, null) },
                selected = false, onClick = onSettings,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
