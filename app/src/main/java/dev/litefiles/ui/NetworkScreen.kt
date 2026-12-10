package dev.litefiles.ui

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import dev.litefiles.data.RowDetail
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.CopyAll
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.litefiles.MainActivity
import dev.litefiles.R
import dev.litefiles.data.FileItem
import dev.litefiles.data.FileOps
import dev.litefiles.data.OpException
import dev.litefiles.data.Settings
import dev.litefiles.data.net.NetConn
import dev.litefiles.data.net.NetProto
import dev.litefiles.data.net.NetStore
import dev.litefiles.data.net.Remote
import dev.litefiles.data.net.RemoteEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.isActive
import java.io.File

/** Ways into network storage from anywhere in the app (Home, side menu, Settings). */
class NetActions(val open: (String) -> Unit, val add: () -> Unit, val edit: (String) -> Unit)

val LocalNetActions = staticCompositionLocalOf { NetActions({}, {}, {}) }

/** A network item dressed as a [FileItem], so it gets the same icons and colours as local files. */
private fun RemoteEntry.asItem(connId: String) =
    FileItem(File("/network/$connId$path"), name, isDir, size, modified, -1, hidden)

private fun explain(ctx: android.content.Context, e: Throwable): String = when (e) {
    is OpException -> ctx.getString(e.res, *e.args.map { a -> if (a is dev.litefiles.data.net.StageRef) ctx.getString(a.res) else a }.toTypedArray())
    else -> e.message?.takeIf { it.isNotBlank() } ?: ctx.getString(R.string.msg_error)
}

private sealed interface NetDialog {
    data object NewFolder : NetDialog
    data class Rename(val entry: RemoteEntry) : NetDialog
    data class Delete(val entries: List<RemoteEntry>) : NetDialog
    data class DownloadTo(val entries: List<RemoteEntry>) : NetDialog
}

/**
 * Browse one network location. Tap a folder to go in, a file to open a copy of it. Long-press to select; selected
 * items can be copied or cut (then pasted in a phone folder or another network folder), downloaded, shared,
 * renamed or deleted. Copied phone files are pasted here to upload them.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NetworkScreen(
    vm: BrowserViewModel,
    activity: MainActivity,
    settings: Settings,
    connId: String,
    onOpenLocal: (File) -> Unit,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val store = remember { NetStore.get(ctx) }
    val conns by store.conns.collectAsStateWithLifecycle()
    val found = conns.firstOrNull { it.id == connId }
    if (found == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val conn: NetConn = found
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = LocalNetActions.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme

    var path by rememberSaveable(connId) { mutableStateOf("/") }
    var entries by remember { mutableStateOf<List<RemoteEntry>?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var selection by remember { mutableStateOf(setOf<String>()) }
    var reload by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<NetDialog?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    LaunchedEffect(toast) { if (toast != null) { delay(3500); toast = null } }

    // The remembered SFTP key changing must not reload the list.
    val connKey = conn.copy(hostKey = "")
    LaunchedEffect(connKey, path, reload) {
        loading = true
        val r = withContext(Dispatchers.IO) { runCatching { Remote.use(ctx, conn) { it.list(path) } } }
        r.onSuccess { list -> entries = list; error = null }
            .onFailure { e -> error = explain(ctx, e); entries = null }
        loading = false
        selection = selection.filterTo(HashSet()) { p -> entries?.any { it.path == p } == true }
    }

    // Same sorting, hidden-file and view settings as phone folders. A per-folder sort is remembered under this key.
    val sortPath = "net:${conn.id}$path"
    val chain = settings.sortFor(sortPath)
    var showSort by remember { mutableStateOf(false) }
    fun arrange(list: List<RemoteEntry>): List<Pair<FileItem, RemoteEntry>> = list
        .filter { settings.showHidden || !it.hidden }
        .map { it.asItem(conn.id) to it }
        .sortedWith(Comparator { a, b -> FileOps.comparator(chain, settings.foldersFirst).compare(a.first, b.first) })
    val folderRows = remember(entries, settings.showHidden, chain, settings.foldersFirst) { arrange(entries.orEmpty()) }

    // Search: names in this folder and everything under it. The tree is listed once in the background
    // (results grow as it goes) and typing only filters it, like search on the phone.
    var searchOn by rememberSaveable(connId) { mutableStateOf(false) }
    var query by rememberSaveable(connId) { mutableStateOf("") }
    var tree by remember { mutableStateOf<List<RemoteEntry>>(emptyList()) }
    var indexing by remember { mutableStateOf(false) }
    LaunchedEffect(searchOn, path, connKey) {
        tree = emptyList()
        if (!searchOn) return@LaunchedEffect
        indexing = true
        withContext(Dispatchers.IO) {
            val acc = ArrayList<RemoteEntry>()
            val queue = ArrayDeque(listOf(path))
            var published = 0L
            while (queue.isNotEmpty() && kotlinx.coroutines.currentCoroutineContext().isActive && acc.size < 200_000) {
                val d = queue.removeFirst()
                val l = runCatching { Remote.use(ctx, conn) { it.list(d) } }.getOrDefault(emptyList())
                acc.addAll(l)
                l.filter { it.isDir }.forEach { queue.add(it.path) }
                val now = System.currentTimeMillis()
                if (now - published > 400) { published = now; val snap = acc.toList(); withContext(Dispatchers.Main) { tree = snap } }
            }
            val snap = acc.toList()
            withContext(Dispatchers.Main) { tree = snap }
        }
        indexing = false
    }
    val results = remember(tree, query, settings.showHidden, chain, settings.foldersFirst) {
        val q = query.trim()
        if (!searchOn || q.isEmpty()) null else arrange(tree.filter { it.name.contains(q, ignoreCase = true) }).take(1000)
    }
    val rows = results ?: folderRows
    val shown = rows.map { it.second }
    val selected = shown.filter { it.path in selection }

    /** Run a network job with a busy line; [block] returns the message to show when it's done. */
    fun op(label: Int?, block: suspend ((String) -> Unit) -> String?) {
        if (busy != null) return
        val text = label?.let { ctx.getString(it) } ?: ""
        busy = text
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { block { name -> busy = "$text $name" } } }
            busy = null
            selection = emptySet()
            r.onSuccess { m -> if (m != null) toast = m }.onFailure { e -> toast = explain(ctx, e) }
            reload++
        }
    }
    fun items(n: Int) = ctx.resources.getQuantityString(R.plurals.items, n, n)

    fun open(e: RemoteEntry) {
        if (e.isDir) { path = e.path; selection = emptySet(); return }
        op(R.string.net_busy_opening) { p ->
            val f = Remote.use(ctx, conn) { Remote.cached(ctx, it, conn.id, e, p) }
            withContext(Dispatchers.Main) { activity.openFile(f) }
            null
        }
    }

    fun paste() {
        val clip = state.clipboard ?: return
        val here = path
        op(if (clip.cut) R.string.busy_moving else R.string.busy_copying) { p ->
            val remote = clip.remote
            val n = when {
                remote == null -> {
                    val sent = Remote.use(ctx, conn) { fs -> clip.files.count { f -> Remote.upload(fs, f, here, p); true } }
                    if (clip.cut) { FileOps.delete(clip.files); FileOps.scan(ctx, clip.files) }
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
                        remote.entries.count { e ->
                            val local = Remote.use(ctx, remote.conn) { Remote.download(it, e, tmp, p) }
                            Remote.use(ctx, conn) { Remote.upload(it, local, here, p) }
                            if (clip.cut) Remote.use(ctx, remote.conn) { Remote.deleteTree(it, e) }
                            local.deleteRecursively()
                            true
                        }
                    } finally {
                        tmp.deleteRecursively()
                    }
                }
            }
            withContext(Dispatchers.Main) { vm.clearClipboard() }
            ctx.getString(if (clip.cut) R.string.msg_moved else R.string.msg_copied, items(n))
        }
    }

    val upload = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val here = path
        op(R.string.net_busy_uploading) { p ->
            val cr = ctx.contentResolver
            Remote.use(ctx, conn) { fs ->
                uris.forEach { uri ->
                    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "file"
                    var size = -1L
                    cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            c.getString(0)?.let { name = it }
                            if (!c.isNull(1)) size = c.getLong(1)
                        }
                    }
                    p(name)
                    val input = cr.openInputStream(uri) ?: throw OpException(R.string.msg_error)
                    input.use { Remote.uploadStream(fs, it, name, size, here) }
                }
            }
            ctx.getString(R.string.net_msg_uploaded, items(uris.size))
        }
    }

    BackHandler {
        when {
            selection.isNotEmpty() -> selection = emptySet()
            searchOn -> { searchOn = false; query = "" }
            path != "/" -> path = Remote.parent(path)
            else -> onClose()
        }
    }

    Column(Modifier.fillMaxSize().background(scheme.background)) {
        // ---- header ----
        Column(Modifier.statusBarsPadding()) {
            if (searchOn && selection.isEmpty()) {
                SearchHeader(query, if (path == "/") conn.title else Remote.nameOf(path), { query = it }) { searchOn = false; query = "" }
            } else if (selection.isEmpty()) {
                Row(Modifier.padding(start = 4.dp, top = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    SquareIcon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(if (path == "/") R.string.back else R.string.up)) {
                        if (path == "/") onClose() else path = Remote.parent(path)
                    }
                    Box(Modifier.weight(1f))
                    SquareIcon(Icons.Filled.Search, stringResource(R.string.search)) { searchOn = true }
                    SquareIcon(Icons.Filled.Refresh, stringResource(R.string.menu_refresh)) { reload++ }
                    Box {
                        SquareIcon(Icons.Filled.MoreVert, stringResource(R.string.more)) { menu = true }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RectangleShape) {
                            NetMenuItem(stringResource(R.string.menu_new_folder)) { menu = false; dialog = NetDialog.NewFolder }
                            NetMenuItem(stringResource(R.string.net_upload)) { menu = false; upload.launch(arrayOf("*/*")) }
                            NetMenuItem(stringResource(R.string.select_all)) { menu = false; selection = shown.mapTo(HashSet()) { it.path } }
                            NetMenuItem(stringResource(if (settings.showHidden) R.string.menu_hide_hidden else R.string.menu_show_hidden)) {
                                menu = false; vm.updateSettings { it.copy(showHidden = !it.showHidden) }
                            }
                            NetMenuItem(stringResource(R.string.net_edit)) { menu = false; actions.edit(conn.id) }
                        }
                    }
                }
                Text(
                    if (path == "/") conn.title else Remote.nameOf(path),
                    Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.displaySmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Caption(
                    conn.proto.label + " · " + conn.host + (if (path == "/") "" else " · " + path.trimStart('/')),
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
                )
            } else {
                Row(Modifier.padding(start = 4.dp, top = 8.dp, end = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SquareIcon(Icons.Filled.Close, stringResource(R.string.close)) { selection = emptySet() }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.net_selected, selection.size), style = MaterialTheme.typography.titleLarge)
                        val bytes = selected.filter { !it.isDir }.sumOf { it.size }
                        if (bytes > 0) Caption(formatSize(bytes))
                    }
                    TextAction(stringResource(R.string.select_all), color = scheme.onBackground, modifier = Modifier.padding(end = 12.dp)) {
                        selection = shown.mapTo(HashSet()) { it.path }
                    }
                }
            }
            Rule()
            val b = busy
            if (b != null || loading) {
                LinearProgressIndicator(
                    Modifier.fillMaxWidth().height(4.dp), color = scheme.primary, trackColor = scheme.outlineVariant,
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Butt,
                )
                if (!b.isNullOrBlank()) Caption(b, Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 6.dp))
            }
            if (searchOn && indexing && selection.isEmpty()) Caption(
                stringResource(R.string.net_searching, tree.size), Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp),
            )
            if (selection.isEmpty() && error == null && (!searchOn || results != null)) SortViewRow(
                chain = chain,
                folderOnly = sortPath in settings.folderSorts,
                count = rows.size,
                grid = settings.gridView,
                onSort = { showSort = true },
                onGrid = { g -> vm.updateSettings { it.copy(gridView = g) } },
            )
        }

        // ---- list ----
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val err = error
            when {
                err != null -> Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Column(Modifier.fillMaxWidth().border(2.dp, scheme.onBackground).padding(18.dp)) {
                        Caption(stringResource(R.string.net_cant_connect), color = scheme.primary)
                        Text(err, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleMedium)
                        Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            BlockButton(stringResource(R.string.net_retry), accent = true) { reload++ }
                            LineButton(stringResource(R.string.net_edit)) { actions.edit(conn.id) }
                        }
                    }
                }
                rows.isEmpty() && (entries != null || results != null) -> Text(
                    stringResource(if (results != null) R.string.net_no_results else R.string.empty_folder), Modifier.padding(20.dp),
                    style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant,
                )
                else -> {
                    fun tap(e: RemoteEntry) {
                        val sel = e.path in selection
                        when {
                            busy != null -> Unit
                            selection.isNotEmpty() -> selection = if (sel) selection - e.path else selection + e.path
                            results != null && e.isDir -> { searchOn = false; query = ""; path = e.path }
                            else -> open(e)
                        }
                    }
                    fun hold(e: RemoteEntry) { selection = if (e.path in selection) selection - e.path else selection + e.path }
                    // Network folders have no counted contents: keep folder rows to their date.
                    val rowDetails = LocalRowDetails.current.filter { it != RowDetail.CONTENTS }
                    val endDetails = LocalEndDetails.current
                    CompositionLocalProvider(LocalFolderInfo provides false) {
                        key(path, settings.gridView, results != null) {
                            if (settings.gridView) LazyVerticalGrid(
                                GridCells.Adaptive(108.dp * LocalIconScale.current), Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 24.dp),
                            ) {
                                gridItems(rows, key = { it.second.path }) { (item, e) ->
                                    FileCell(item, e.path in selection, thumbnails = false, { tap(e) }, { hold(e) })
                                }
                            } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                                items(rows, key = { it.second.path }) { (item, e) ->
                                    CompositionLocalProvider(
                                        LocalRowDetails provides if (item.isDir) rowDetails.filter { it != RowDetail.SIZE } else rowDetails,
                                        LocalEndDetails provides if (item.isDir) endDetails.filter { it != RowDetail.SIZE } else endDetails,
                                    ) {
                                        FileRow(
                                            item = item, selected = e.path in selection, compact = settings.compactRows, thumbnails = false,
                                            extraLine = if (results != null) Remote.parent(e.path) else null,
                                            onClick = { tap(e) }, onLongClick = { hold(e) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ---- bottom ----
        toast?.let { t ->
            Text(
                t, Modifier.fillMaxWidth().background(scheme.onBackground).clickable { toast = null }.padding(14.dp),
                color = scheme.background, style = MaterialTheme.typography.bodyMedium,
            )
        }
        val clip = state.clipboard
        when {
            selection.isNotEmpty() -> BlackBar {
                BarCell(stringResource(R.string.act_copy), Icons.Outlined.CopyAll) {
                    vm.setRemoteClipboard(RemoteClip(conn, path, selected), cut = false)
                    toast = ctx.getString(R.string.net_clip_hint, items(selected.size)); selection = emptySet()
                }
                BarCell(stringResource(R.string.act_cut), Icons.Outlined.ContentCut) {
                    vm.setRemoteClipboard(RemoteClip(conn, path, selected), cut = true)
                    toast = ctx.getString(R.string.net_clip_hint, items(selected.size)); selection = emptySet()
                }
                BarCell(stringResource(R.string.net_download), Icons.Outlined.Download, enabled = busy == null) { dialog = NetDialog.DownloadTo(selected) }
                BarCell(stringResource(R.string.act_share), Icons.Outlined.Share, enabled = busy == null && selected.any { !it.isDir }) {
                    val files = selected.filter { !it.isDir }
                    op(R.string.net_busy_downloading) { p ->
                        val local = Remote.use(ctx, conn) { fs -> files.map { Remote.cached(ctx, fs, conn.id, it, p) } }
                        withContext(Dispatchers.Main) { activity.share(local) }
                        null
                    }
                }
                BarCell(stringResource(R.string.rename), Icons.Outlined.DriveFileRenameOutline, enabled = busy == null && selected.size == 1) {
                    dialog = NetDialog.Rename(selected.first())
                }
                BarCell(stringResource(R.string.delete), Icons.Outlined.Delete, color = scheme.primary, enabled = busy == null) {
                    dialog = NetDialog.Delete(selected)
                }
            }
            clip != null && error == null -> Row(
                Modifier.fillMaxWidth().background(scheme.onBackground).navigationBarsPadding().padding(start = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(if (clip.cut) R.string.clip_move_here else R.string.clip_copy_here, itemsText(clip.count)),
                    Modifier.weight(1f), color = scheme.background,
                    style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                TextAction(stringResource(R.string.cancel), color = scheme.background, modifier = Modifier.padding(horizontal = 12.dp), onClick = vm::clearClipboard)
                BlockButton(stringResource(R.string.paste), accent = true, enabled = busy == null && !loading) { paste() }
            }
            else -> Box(Modifier.navigationBarsPadding())
        }
    }

    if (showSort) SortSheet(
        folderName = if (path == "/") conn.title else Remote.nameOf(path),
        initialChain = chain,
        initiallyFolderOnly = sortPath in settings.folderSorts,
        foldersFirst = settings.foldersFirst,
        onFoldersFirst = { v -> vm.updateSettings { it.copy(foldersFirst = v) } },
        onApply = { c, only -> vm.setSort(sortPath, c, only) },
        onDismiss = { showSort = false },
    )

    when (val d = dialog) {
        NetDialog.NewFolder -> NameDialog(stringResource(R.string.menu_new_folder), "", stringResource(R.string.create), { dialog = null }) { name ->
            dialog = null
            val here = path
            op(null) { Remote.use(ctx, conn) { it.mkdir(Remote.join(here, name.trim())) }; null }
        }
        is NetDialog.Rename -> NameDialog(stringResource(R.string.rename), d.entry.name, stringResource(R.string.rename), { dialog = null }) { name ->
            dialog = null
            op(null) { Remote.use(ctx, conn) { it.rename(d.entry.path, Remote.join(Remote.parent(d.entry.path), name.trim())) }; null }
        }
        is NetDialog.Delete -> SwissDialog(
            stringResource(R.string.net_delete_title, items(d.entries.size)), { dialog = null },
            stringResource(R.string.delete) to {
                dialog = null
                op(R.string.busy_deleting) {
                    Remote.use(ctx, conn) { fs -> d.entries.forEach { e -> Remote.deleteTree(fs, e) } }
                    ctx.getString(R.string.msg_deleted, items(d.entries.size))
                }
            },
            destructive = true,
        ) { Text(stringResource(R.string.net_delete_body)) }
        is NetDialog.DownloadTo -> FolderPickerDialog(
            stringResource(R.string.net_download_to), vm.state.value.dir, vm.rootDirs(), stringResource(R.string.net_download),
            onDismiss = { dialog = null },
        ) { dest ->
            dialog = null
            op(R.string.net_busy_downloading) { p ->
                val made = Remote.use(ctx, conn) { fs -> d.entries.map { Remote.download(fs, it, dest, p) } }
                FileOps.scan(ctx, made)
                ctx.getString(R.string.net_msg_downloaded, items(made.size), dest.name)
            }
        }
        null -> Unit
    }
}

@Composable
private fun NetMenuItem(text: String, onClick: () -> Unit) =
    DropdownMenuItem(text = { Text(text, style = MaterialTheme.typography.bodyLarge) }, onClick = onClick)

// ---------------------------------------------------------------------------------------------------------------
// Saved connections: rows for Home / side menu / Settings, and the editor.

/** Network locations listed under the phone's own storage on Home. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NetStorageRows(editing: Boolean, onEnterEdit: () -> Boolean) {
    val ctx = LocalContext.current
    val store = remember { NetStore.get(ctx) }
    val conns by store.conns.collectAsStateWithLifecycle()
    val actions = LocalNetActions.current
    if (conns.isNotEmpty()) {
        Hairline()
        // In Home's edit mode, hold and drag a volume to change the order (also used by the side menu and Settings).
        ReorderGrid(
            conns, key = { it.id }, editing = editing, onEnterEdit = onEnterEdit,
            onMove = { order -> store.move(order.map { it.id }) },
            onClick = { c -> if (!editing) actions.open(c.id) },
            columns = 1, rowHeight = 60.dp,
        ) { c ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Dns, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onBackground)
                HSpace(12.dp)
                Column(Modifier.weight(1f)) {
                    Text(c.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Caption(c.proto.label + " · " + c.host)
                }
                if (!editing) Text("→", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
    Hairline()
    Row(
        Modifier.fillMaxWidth().combinedClickable(onClick = { if (!editing) actions.add() }, onLongClick = { onEnterEdit() })
            .heightIn(min = 48.dp).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("+", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        HSpace(12.dp)
        Caption(stringResource(R.string.net_add), color = MaterialTheme.colorScheme.primary)
    }
}

/** Add ([id] null) or edit a network location. */
@Composable
fun NetConnDialog(id: String?, onDismiss: () -> Unit, onSaved: (String) -> Unit, onDeleted: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { NetStore.get(ctx) }
    val old = remember(id) { id?.let { store.get(it) } }
    val start = old ?: NetConn()
    var proto by rememberSaveable { mutableStateOf(start.proto) }
    var name by rememberSaveable { mutableStateOf(start.name) }
    var host by rememberSaveable { mutableStateOf(start.host) }
    var port by rememberSaveable { mutableStateOf(if (start.port > 0) start.port.toString() else "") }
    var path by rememberSaveable { mutableStateOf(start.path) }
    var user by rememberSaveable { mutableStateOf(start.user) }
    var password by rememberSaveable { mutableStateOf("") }
    var domain by rememberSaveable { mutableStateOf(start.domain) }
    var secure by rememberSaveable { mutableStateOf(start.secure) }
    var confirmRemove by remember { mutableStateOf(false) }
    LaunchedEffect(confirmRemove) { if (confirmRemove) { delay(3000); confirmRemove = false } }

    // People paste whole addresses: \\nas\share, smb://nas/share, nas/share. Split off the host; the rest is the share/path.
    val hostClean = host.trim().replace('\\', '/').replace(Regex("^[a-zA-Z]+://"), "").trimStart('/')
    val hostOnly = hostClean.substringBefore('/').trimEnd(':')
    val pathFromHost = hostClean.substringAfter('/', "").trim('/')
    val hostOk = hostOnly.isNotBlank() && !hostOnly.contains(' ')
    val portOk = port.isEmpty() || port.toIntOrNull()?.let { it in 1..65535 } == true
    val pathOk = proto != NetProto.SMB || path.trim('/', ' ').isNotEmpty() || pathFromHost.isNotEmpty()
    val valid = hostOk && portOk && pathOk

    fun save() {
        if (!valid) return
        var c = start.copy(
            name = name.trim(), proto = proto, host = hostOnly, port = port.toIntOrNull() ?: 0,
            path = path.trim().ifEmpty { pathFromHost }, user = user.trim(), domain = domain.trim(), secure = secure,
        )
        // A different server must prove itself again.
        if (old != null && (old.host != c.host || old.portOrDefault != c.portOrDefault || old.proto != c.proto)) c = c.copy(hostKey = "")
        store.put(c, if (old != null && password.isEmpty()) null else password)
        Remote.disconnect(c.id)
        onSaved(c.id)
    }

    SwissDialog(
        stringResource(if (old == null) R.string.net_new else R.string.net_edit), onDismiss,
        stringResource(R.string.net_save) to ::save, confirmEnabled = valid,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Caption(stringResource(R.string.net_protocol))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                NetProto.entries.forEach { p -> TextAction(p.label, selected = proto == p) { proto = p } }
            }
            Gap(4.dp)
            NetField(name, { name = it }, stringResource(R.string.net_name), stringResource(R.string.net_name_hint))
            NetField(host, { host = it }, stringResource(R.string.net_host), stringResource(R.string.net_host_hint), KeyboardType.Uri, isError = host.isNotEmpty() && !hostOk)
            NetField(
                path, { path = it },
                stringResource(if (proto == NetProto.SMB) R.string.net_share else R.string.net_folder),
                stringResource(when (proto) { NetProto.SMB -> R.string.net_share_hint; NetProto.SFTP -> R.string.net_folder_hint; NetProto.WEBDAV -> R.string.net_dav_hint }),
                KeyboardType.Uri,
            )
            NetField(user, { user = it }, stringResource(R.string.net_user), stringResource(if (proto == NetProto.SFTP) R.string.net_user_needed else R.string.net_user_guest))
            NetField(
                password, { password = it }, stringResource(R.string.net_password),
                if (old != null && store.hasPassword(old.id)) stringResource(R.string.net_password_keep) else null,
                KeyboardType.Password, password = true,
            )
            if (proto == NetProto.SMB) NetField(domain, { domain = it }, stringResource(R.string.net_domain), null)
            if (proto == NetProto.WEBDAV) Row(
                Modifier.fillMaxWidth().clickable { secure = !secure }.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.net_https), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                SquareCheck(secure)
            }
            val defPort = if (proto == NetProto.WEBDAV && !secure) 80 else proto.defaultPort
            NetField(port, { port = it.filter(Char::isDigit).take(5) }, stringResource(R.string.net_port, defPort), null, KeyboardType.Number, isError = !portOk)
            if (old != null) {
                Gap(12.dp)
                TextAction(
                    stringResource(if (confirmRemove) R.string.net_remove_confirm else R.string.net_remove),
                    color = MaterialTheme.colorScheme.primary,
                ) {
                    if (!confirmRemove) confirmRemove = true
                    else { Remote.disconnect(old.id); store.remove(old.id); onDeleted() }
                }
            }
        }
    }
}

@Composable
private fun NetField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    hint: String?,
    keyboard: KeyboardType = KeyboardType.Text,
    isError: Boolean = false,
    password: Boolean = false,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true, shape = RectangleShape,
        label = { Text(label) },
        supportingText = if (hint != null) ({ Text(hint) }) else null,
        isError = isError,
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    )
}
