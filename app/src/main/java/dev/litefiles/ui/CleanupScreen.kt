@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package dev.litefiles.ui

import android.content.Intent
import android.os.Build
import android.os.storage.StorageManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.litefiles.MainActivity
import dev.litefiles.R
import dev.litefiles.data.CleanGroup
import dev.litefiles.data.CleanItem
import dev.litefiles.data.CleanKind
import dev.litefiles.data.CleanReport
import dev.litefiles.data.CleanTier
import dev.litefiles.data.Cleanup
import dev.litefiles.data.FileOps
import dev.litefiles.data.Settings
import dev.litefiles.data.Trash
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** What the last clean did, for the Undo bar. */
private class Undoable(val kind: CleanKind, val items: List<CleanItem>, val paths: Set<String>, val since: Long, val bytes: Long)

/**
 * Clean up ("Sweep" layout): one button clears the safe group (caches, temp files, old trash), and everything that
 * needs a decision waits below as cards. A card opens a review list; what goes from there is moved to PFM's trash.
 */
@Composable
fun CleanupScreen(vm: BrowserViewModel, activity: MainActivity, settings: Settings, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf(Cleanup.last) }
    var scanning by remember { mutableStateOf(false) }
    var scanned by remember { mutableIntStateOf(0) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var swept by remember { mutableStateOf<Cleanup.SweepResult?>(null) }
    var sweeping by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var moving by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var toast by remember { mutableStateOf<String?>(null) }
    var undo by remember { mutableStateOf<Undoable?>(null) }
    var undoLeft by remember { mutableIntStateOf(0) }
    var undoJob by remember { mutableStateOf<Job?>(null) }
    val roots = vm.rootDirs()

    fun rescan() {
        if (scanning) return
        scanning = true; scanned = 0; swept = null
        scope.launch {
            val r = withContext(Dispatchers.IO) { Cleanup.scan(ctx, roots) { n -> scope.launch { scanned = n } } }
            report = r; scanning = false
        }
    }
    LaunchedEffect(Unit) { if (report == null || System.currentTimeMillis() - (report?.at ?: 0) > 10 * 60_000) rescan() }
    LaunchedEffect(toast) { if (toast != null) { delay(3500); toast = null } }

    fun startUndo(u: Undoable) {
        undoJob?.cancel()
        undo = u; undoLeft = 10
        undoJob = scope.launch { while (undoLeft > 0) { delay(1000); undoLeft-- }; undo = null }
    }

    val group = open?.let { k -> report?.groups?.firstOrNull { it.kind.name == k } }
    if (open != null) BackHandler { open = null } else BackHandler(onBack = onClose)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (group != null) {
            ReviewList(
                group = group, toTrash = settings.trashEnabled, trashDays = settings.trashDays, moving = moving,
                onOpenFile = { activity.openFile(it) },
                onBack = { open = null },
            ) { chosen ->
                val since = System.currentTimeMillis()
                val files = chosen.flatMap { it.files }
                if (moving == null) scope.launch {
                    moving = 0 to files.size
                    val failed = withContext(Dispatchers.IO) {
                        var done = 0
                        // In batches, so the bar moves and the trash index isn't rewritten for every file.
                        files.chunked(25).forEach { batch ->
                            if (settings.trashEnabled) runCatching { Trash.moveToTrash(batch, roots) } else batch.forEach { it.deleteRecursively() }
                            done += batch.size
                            val d = done
                            scope.launch { moving = d to files.size }
                        }
                        files.count { it.exists() }
                    }
                    moving = null
                    val gone = chosen.filter { it.files.none { f -> f.exists() } }
                    Cleanup.drop(gone.map { it.key }.toSet())
                    report = Cleanup.last
                    vm.refreshRoots()
                    if (failed > 0) toast = ctx.getString(R.string.clean_failed, failed)
                    if (settings.trashEnabled && gone.isNotEmpty())
                        startUndo(Undoable(group.kind, gone, gone.flatMap { it.files }.map { it.absolutePath }.toSet(), since, gone.sumOf { it.bytes }))
                    if (Cleanup.last?.group(group.kind) == null) open = null
                }
            }
        } else {
            Overview(
                report = report, scanning = scanning, scanned = scanned, swept = swept, sweeping = sweeping,
                free = vm.state.value.roots.firstOrNull()?.free ?: 0L,
                onBack = onClose, onRescan = ::rescan,
                onSweep = { chosen ->
                    if (sweeping == null) scope.launch {
                        sweeping = 0 to chosen.size
                        swept = null
                        val res = withContext(Dispatchers.IO) {
                            Cleanup.deleteForever(chosen, roots) { d, t -> scope.launch { sweeping = d to t } }
                        }
                        Cleanup.drop(res.goneKeys)
                        report = Cleanup.last
                        swept = res
                        sweeping = null
                        vm.refreshRoots()
                    }
                },
                onOpen = { open = it.name },
                onAppCaches = {
                    val ok = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                        runCatching { activity.startActivity(Intent(StorageManager.ACTION_CLEAR_APP_CACHE)) }.isSuccess
                    if (!ok) runCatching { activity.startActivity(Intent(AndroidSettings.ACTION_INTERNAL_STORAGE_SETTINGS)) }
                        .onFailure { toast = ctx.getString(R.string.clean_caches_unavailable) }
                },
            )
        }

        val u = undo
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = if (group != null) 76.dp else 12.dp)) {
            if (u != null) Row(
                Modifier.fillMaxWidth().height(52.dp).background(MaterialTheme.colorScheme.onBackground).padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.clean_moved, formatSize(u.bytes), undoLeft), Modifier.weight(1f), color = MaterialTheme.colorScheme.background, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Box(Modifier.heightIn(min = 52.dp).clickable(role = Role.Button) {
                    undoJob?.cancel(); undo = null
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            val back = Trash.list(roots).filter { it.originalPath in u.paths && it.deletedAt >= u.since - 1000 }.map { it.file }
                            Trash.restore(back, roots)
                        }
                        Cleanup.restore(u.kind, u.items)
                        report = Cleanup.last
                        vm.refreshRoots()
                        toast = ctx.getString(R.string.clean_restored)
                    }
                }.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.clean_undo).uppercase(), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
            toast?.let { t ->
                Text(t, Modifier.fillMaxWidth().padding(top = 8.dp).background(MaterialTheme.colorScheme.onBackground).padding(Space.l),
                    color = MaterialTheme.colorScheme.background, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Overview(
    report: CleanReport?,
    scanning: Boolean,
    scanned: Int,
    swept: Cleanup.SweepResult?,
    sweeping: Pair<Int, Int>?,
    free: Long,
    onBack: () -> Unit,
    onRescan: () -> Unit,
    onSweep: (List<CleanItem>) -> Unit,
    onOpen: (CleanKind) -> Unit,
    onAppCaches: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val off = remember { mutableStateOf(setOf<CleanKind>()) }
    var armed by remember { mutableStateOf(false) }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(armed) { if (armed) { delay(3000); armed = false } }
    val safeGroups = report?.groups?.filter { it.kind.tier == CleanTier.SAFE }.orEmpty()
    val chosen = safeGroups.filter { it.kind !in off.value }
    val safeBytes = chosen.sumOf { it.bytes }
    val looks = report?.groups?.filter { it.kind.tier != CleanTier.SAFE }?.sortedWith(compareBy<CleanGroup> { it.kind.tier }.thenByDescending { it.bytes }).orEmpty()

    LazyColumn(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        item {
            Row(Modifier.padding(start = 4.dp, top = 8.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                SquareIcon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onClick = onBack)
                Box(Modifier.weight(1f))
                if (free > 0) Caption(stringResource(R.string.storage_free, formatSize(free)), Modifier.padding(end = 4.dp))
                SquareIcon(Icons.Filled.Refresh, stringResource(R.string.clean_rescan), onClick = onRescan)
            }
            Text(stringResource(R.string.clean_title), style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(horizontal = Space.edge))
            Gap(16.dp)
        }
        if (scanning) item {
            Column(Modifier.padding(horizontal = Space.edge)) {
                Caption(stringResource(R.string.clean_scanning, scanned))
                Gap(8.dp)
                LinearProgressIndicator(Modifier.fillMaxWidth().height(6.dp), color = scheme.primary, trackColor = scheme.outlineVariant, strokeCap = androidx.compose.ui.graphics.StrokeCap.Butt)
                Gap(20.dp)
            }
        }
        if (report != null) {
            item {
                if (swept != null) {
                    Row(Modifier.padding(horizontal = Space.edge).padding(bottom = 12.dp).fillMaxWidth().border(2.dp, scheme.onBackground).padding(Space.l), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Check, null, Modifier.size(34.dp), tint = scheme.primary)
                        HSpace(Space.iconGap)
                        Column {
                            Text(stringResource(R.string.clean_freed, formatSize(swept.freed)), style = MaterialTheme.typography.headlineSmall)
                            Text(filesText(swept.files) + " · " + stringResource(R.string.clean_freed_checked), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                            if (swept.failed > 0) Text(stringResource(R.string.clean_failed, swept.failed), style = MaterialTheme.typography.bodySmall, color = scheme.error)
                            Text(stringResource(R.string.clean_freed_body), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                        }
                    }
                }
                if (safeGroups.isEmpty() && swept != null) Unit
                else if (safeGroups.isEmpty()) {
                    Column(Modifier.padding(horizontal = Space.edge).fillMaxWidth().border(2.dp, scheme.outlineVariant).padding(Space.l)) {
                        Caption(stringResource(R.string.clean_safe_now))
                        Gap(Space.s)
                        Text(stringResource(R.string.clean_nothing_safe), style = MaterialTheme.typography.titleMedium)
                    }
                } else {
                    val onAccent = scheme.onPrimary
                    Column(Modifier.padding(horizontal = Space.edge).fillMaxWidth().background(scheme.primary).padding(Space.l)) {
                        Caption(stringResource(R.string.clean_safe_now), color = onAccent)
                        Text(formatSize(safeBytes), color = onAccent, fontSize = 60.sp, lineHeight = 62.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-2.5).sp, fontFamily = MaterialTheme.typography.displaySmall.fontFamily)
                        Gap(Space.m)
                        safeGroups.forEach { g ->
                            val on = g.kind !in off.value
                            Box(Modifier.fillMaxWidth().height(1.dp).background(onAccent.copy(alpha = 0.35f)))
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Checkbox) {
                                    off.value = if (on) off.value + g.kind else off.value - g.kind; armed = false
                                },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(20.dp).background(if (on) onAccent else Color.Transparent).border(2.dp, onAccent), contentAlignment = Alignment.Center) {
                                    if (on) Icon(Icons.Filled.Check, null, Modifier.size(14.dp), tint = scheme.primary)
                                }
                                HSpace(Space.iconGap)
                                Text(stringResource(g.kind.label), Modifier.weight(1f), color = onAccent, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (g.kind == CleanKind.EMPTY) g.count.toString() else formatSize(g.bytes), color = onAccent, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                        Gap(12.dp)
                        if (sweeping != null) {
                            Column(Modifier.fillMaxWidth().height(56.dp).background(Color.Black).padding(horizontal = 16.dp), verticalArrangement = Arrangement.Center) {
                                Text(stringResource(R.string.clean_sweeping, sweeping.first, sweeping.second), color = Color.White, style = MaterialTheme.typography.titleSmall)
                                Gap(8.dp)
                                LinearProgressIndicator(
                                    progress = { if (sweeping.second == 0) 0f else sweeping.first.toFloat() / sweeping.second },
                                    modifier = Modifier.fillMaxWidth().height(4.dp), color = scheme.primary, trackColor = Color(0xFF3A3A3A),
                                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Butt, gapSize = 0.dp, drawStopIndicator = {},
                                )
                            }
                        } else Box(
                            Modifier.fillMaxWidth().height(56.dp).background(if (armed) Color.White else Color.Black)
                                .clickable(enabled = chosen.isNotEmpty(), role = Role.Button) {
                                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                    if (!armed) armed = true else { armed = false; onSweep(chosen.flatMap { it.items }) }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                stringResource(if (armed) R.string.clean_sweep_confirm else R.string.clean_sweep, formatSize(safeBytes)),
                                color = if (armed) Color.Black else Color.White, style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        Gap(8.dp)
                        Text(stringResource(R.string.clean_sweep_note), color = onAccent.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                Row(Modifier.padding(start = Space.edge, end = Space.edge, top = Space.xl, bottom = Space.m), verticalAlignment = Alignment.CenterVertically) {
                    Caption(stringResource(R.string.clean_worth_a_look), Modifier.weight(1f))
                    Text(formatSize(looks.sumOf { it.bytes }), style = MaterialTheme.typography.labelLarge)
                }
            }
            val cards: List<CleanGroup?> = looks + listOf(null)
            items(cards.chunked(2)) { pair ->
                Row(Modifier.padding(horizontal = Space.edge).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { g ->
                        if (g == null) CacheCard(Modifier.weight(1f), onAppCaches) else GroupCard(g, Modifier.weight(1f)) { onOpen(g.kind) }
                    }
                    if (pair.size == 1) Box(Modifier.weight(1f))
                }
            }
            if (looks.isEmpty() && !scanning) item {
                Text(stringResource(R.string.clean_all_clear), Modifier.padding(horizontal = Space.edge, vertical = 8.dp), color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            item { Gap(96.dp) }
        }
    }
}

@Composable
private fun GroupCard(g: CleanGroup, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier.heightIn(min = 120.dp)
            .background(if (g.kind.tier == CleanTier.PERSONAL) scheme.surfaceContainerLow else scheme.surfaceContainerHigh)
            .clickable(role = Role.Button, onClick = onClick).padding(Space.l),
    ) {
        Text(formatSize(g.bytes), style = MaterialTheme.typography.headlineSmall, maxLines = 1)
        Gap(Space.s)
        Text(stringResource(g.kind.label), style = MaterialTheme.typography.titleSmall, maxLines = 2)
        Text(filesText(g.count), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun CacheCard(modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.heightIn(min = 120.dp).border(1.dp, scheme.outline.copy(alpha = 0.4f)).clickable(role = Role.Button, onClick = onClick).padding(Space.l)) {
        Text(stringResource(R.string.clean_caches), style = MaterialTheme.typography.titleSmall)
        Gap(4.dp)
        Text(stringResource(R.string.clean_caches_hint), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
    }
}

private enum class CleanSort(val label: Int) { SIZE(R.string.clean_sort_size), DATE(R.string.clean_sort_date), NAME(R.string.clean_sort_name) }

@Composable
private fun ReviewList(
    group: CleanGroup,
    toTrash: Boolean,
    trashDays: Int,
    moving: Pair<Int, Int>?,
    onOpenFile: (File) -> Unit,
    onBack: () -> Unit,
    onRemove: (List<CleanItem>) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var sel by remember(group.kind) { mutableStateOf(group.items.filter { it.preselected }.map { it.key }.toSet()) }
    var sort by rememberSaveable { mutableStateOf(CleanSort.SIZE) }
    var desc by rememberSaveable { mutableStateOf(true) }
    var query by rememberSaveable { mutableStateOf("") }
    var grid by rememberSaveable { mutableStateOf(false) }
    val shown = remember(group.items, sort, desc, query) {
        val q = query.trim().lowercase()
        val base = if (q.isEmpty()) group.items else group.items.filter { q in it.title.lowercase() || q in it.detail.lowercase() }
        val cmp: Comparator<CleanItem> = when (sort) {
            CleanSort.SIZE -> compareBy<CleanItem> { it.bytes }
            CleanSort.DATE -> compareBy<CleanItem> { it.modified }
            CleanSort.NAME -> Comparator<CleanItem> { a, b -> a.title.compareTo(b.title, ignoreCase = true) }
        }
        base.sortedWith(if (desc) cmp.reversed() else cmp)
    }
    // Rows that left the list (after a clean) drop out of the selection.
    val keys = group.items.map { it.key }.toSet()
    val live = sel intersect keys
    val chosen = group.items.filter { it.key in live }
    val shownKeys = shown.map { it.key }.toSet()
    val allOn = shown.isNotEmpty() && shownKeys.all { it in live }
    var confirm by remember { mutableStateOf(false) }
    val busy = moving != null
    fun toggle(item: CleanItem) { if (!busy) sel = if (item.key in live) sel - item.key else sel + item.key }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.padding(start = 4.dp, top = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            SquareIcon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onClick = onBack)
            Box(Modifier.weight(1f))
            SquareIcon(
                if (grid) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                stringResource(if (grid) R.string.clean_view_list else R.string.clean_view_grid),
            ) { grid = !grid }
        }
        Text(stringResource(group.kind.label), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = Space.edge))
        Text(
            stringResource(group.kind.hint) + " · " + formatSize(group.bytes),
            Modifier.padding(horizontal = Space.edge, vertical = Space.s), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
        )
        // Search.
        Row(Modifier.fillMaxWidth().padding(start = Space.edge, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Search, null, Modifier.size(20.dp), tint = scheme.onSurfaceVariant)
            HSpace(Space.iconGap)
            Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
                if (query.isEmpty()) Text(stringResource(R.string.clean_search), style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    textStyle = MaterialTheme.typography.titleSmall.copy(color = scheme.onBackground),
                    cursorBrush = SolidColor(scheme.primary), modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) SquareIcon(Icons.Filled.Close, stringResource(R.string.close)) { query = "" }
        }
        // Sort: tap a choice, tap it again to flip the direction.
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.edge).padding(bottom = Space.m), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Caption(stringResource(R.string.label_sort))
            HSpace(4.dp)
            CleanSort.entries.forEach { o ->
                val on = o == sort
                Box(
                    Modifier.height(34.dp).border(2.dp, if (on) scheme.onBackground else scheme.outlineVariant)
                        .background(if (on) scheme.onBackground else Color.Transparent)
                        .clickable(role = Role.Button) { if (on) desc = !desc else { sort = o; desc = o != CleanSort.NAME } }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(o.label) + if (on) (if (desc) " ↓" else " ↑") else "", style = MaterialTheme.typography.labelLarge, color = if (on) scheme.background else scheme.onBackground)
                }
            }
        }
        Hairline()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(enabled = !busy, role = Role.Checkbox) { sel = if (allOn) sel - shownKeys else sel + shownKeys }
                .padding(horizontal = Space.edge),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SquareCheck(allOn)
            HSpace(Space.iconGap)
            Caption(stringResource(R.string.select_all), Modifier.weight(1f), color = scheme.onBackground)
            Text(itemsText(shown.size), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        }
        Hairline()
        if (grid) LazyVerticalGrid(GridCells.Adaptive(108.dp), Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            gridItems(shown, key = { it.key }) { item ->
                val on = item.key in live
                Column(Modifier.combinedClickable(
                    role = Role.Checkbox,
                    onLongClick = { item.files.singleOrNull()?.takeIf { it.isFile }?.let(onOpenFile) },
                ) { toggle(item) }) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1f).background(scheme.surfaceContainerHigh)
                        .then(if (on) Modifier.border(3.dp, scheme.primary) else Modifier), contentAlignment = Alignment.Center) {
                        val p = item.preview
                        if (p != null && p.isFile) FileMarker(FileOps.toItem(p), 72.dp, thumbnails = true)
                        else Text(item.tag, style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant)
                        Box(Modifier.align(Alignment.TopStart).padding(6.dp)) { SquareCheck(on, 20.dp) }
                    }
                    Gap(4.dp)
                    Text(item.title, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(formatSize(item.bytes), style = MaterialTheme.typography.labelLarge)
                }
            }
        } else LazyColumn(Modifier.weight(1f)) {
            items(shown, key = { it.key }) { item ->
                val on = item.key in live
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp)
                        .combinedClickable(
                            role = Role.Checkbox,
                            onLongClick = { item.files.singleOrNull()?.takeIf { it.isFile }?.let(onOpenFile) },
                        ) { toggle(item) }
                        .padding(horizontal = Space.edge, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SquareCheck(on)
                    HSpace(Space.iconGap)
                    val p = item.preview
                    if (p != null && p.isFile) FileMarker(FileOps.toItem(p), 44.dp, thumbnails = true)
                    else Box(Modifier.size(44.dp).background(scheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                        Text(item.tag, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                    }
                    HSpace(Space.iconGap)
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            item.detail + (if (item.modified > 0) " · " + formatDate(item.modified) else ""),
                            style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    HSpace(Space.iconGap)
                    Text(formatSize(item.bytes), style = MaterialTheme.typography.labelLarge)
                }
                Hairline(Modifier.padding(start = Space.edge))
            }
        }
        // White bar: what will go and the button; while moving, the progress instead.
        if (moving != null) Column(Modifier.fillMaxWidth().height(64.dp).background(scheme.onBackground).padding(horizontal = Space.edge), verticalArrangement = Arrangement.Center) {
            Text(
                stringResource(if (toTrash) R.string.clean_moving else R.string.clean_deleting, moving.first, moving.second),
                style = MaterialTheme.typography.titleSmall, color = scheme.background,
            )
            Gap(8.dp)
            LinearProgressIndicator(
                progress = { if (moving.second == 0) 0f else moving.first.toFloat() / moving.second },
                modifier = Modifier.fillMaxWidth().height(4.dp), color = scheme.primary, trackColor = scheme.background.copy(alpha = 0.2f),
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Butt, gapSize = 0.dp, drawStopIndicator = {},
            )
        } else Row(Modifier.fillMaxWidth().height(64.dp).background(scheme.onBackground), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start = Space.edge)) {
                Caption(
                    if (chosen.isEmpty()) stringResource(R.string.clean_none_selected) else stringResource(R.string.clean_selected, chosen.size),
                    color = scheme.background.copy(alpha = 0.6f),
                )
                Text(formatSize(chosen.sumOf { it.bytes }), style = MaterialTheme.typography.headlineSmall, color = scheme.background)
            }
            Box(
                Modifier.height(64.dp).background(if (chosen.isEmpty()) scheme.onSurfaceVariant else scheme.primary)
                    .clickable(enabled = chosen.isNotEmpty(), role = Role.Button) { confirm = true }.padding(horizontal = Space.xl),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(if (toTrash) R.string.move_to_trash else R.string.delete), style = MaterialTheme.typography.titleMedium, color = scheme.onPrimary)
            }
        }
    }
    if (confirm) {
        val n = chosen.sumOf { it.files.size }
        SwissDialog(
            title = stringResource(if (toTrash) R.string.clean_confirm_trash else R.string.clean_confirm_delete, filesText(n), formatSize(chosen.sumOf { it.bytes })),
            onDismiss = { confirm = false },
            confirm = stringResource(if (toTrash) R.string.move_to_trash else R.string.delete) to { confirm = false; onRemove(chosen) },
            destructive = true,
        ) {
            Text(
                if (!toTrash) stringResource(R.string.del_forever_body)
                else if (trashDays > 0) stringResource(R.string.clean_trash_body, trashDays)
                else stringResource(R.string.clean_trash_body_manual),
            )
        }
    }
}
