package dev.litefiles.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.alpha
import dev.litefiles.data.MotionLevel
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import dev.litefiles.data.HomeSection
import dev.litefiles.data.Settings
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Icon
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.litefiles.R
import dev.litefiles.data.Category
import dev.litefiles.data.FileItem
import dev.litefiles.data.FileKind
import dev.litefiles.data.FileOps
import java.io.File

@Composable
private fun categoryColor(c: Category): Color = when (c) {
    Category.IMAGES -> kindColor(FileKind.IMAGE)
    Category.VIDEOS -> kindColor(FileKind.VIDEO)
    Category.AUDIO -> kindColor(FileKind.AUDIO)
    Category.DOCS -> kindColor(FileKind.DOC)
    Category.DOWNLOADS -> MaterialTheme.colorScheme.onBackground
    Category.ARCHIVES -> kindColor(FileKind.ARCHIVE)
    Category.APKS -> kindColor(FileKind.APK)
    Category.LARGE -> kindColor(FileKind.PDF)
}

@Suppress("DEPRECATION")
private fun categoryKind(c: Category): FileKind = when (c) {
    Category.IMAGES -> FileKind.IMAGE
    Category.VIDEOS -> FileKind.VIDEO
    Category.AUDIO -> FileKind.AUDIO
    Category.DOCS -> FileKind.DOC
    Category.DOWNLOADS -> FileKind.FOLDER
    Category.ARCHIVES -> FileKind.ARCHIVE
    Category.APKS -> FileKind.APK
    Category.LARGE -> FileKind.OTHER
}

@Composable
private fun CategoryIcon(c: Category) {
    if (c == Category.DOWNLOADS) GlyphIcon(Icons.Outlined.Download, Icons.Filled.Download, categoryColor(c), 32.dp * LocalIconScale.current)
    else KindIcon(categoryKind(c), categoryColor(c), 32.dp * LocalIconScale.current)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeContent(
    state: UiState,
    settings: Settings,
    update: ((Settings) -> Settings) -> Unit,
    onRoot: (File) -> Unit,
    onCategory: (Category) -> Unit,
    onRecent: (FileItem) -> Unit,
    onRecentLongPress: (FileItem) -> Unit,
    onBookmark: (String) -> Unit,
    onTrash: () -> Unit,
    onCleanup: () -> Unit = {},
    onAllRecent: () -> Unit,
    onEditingChange: (Boolean) -> Unit = {},
) {
    // Launcher-style edit mode: entered by a long-press, left with Done or Back.
    var editing by rememberSaveable { mutableStateOf(false) }
    if (editing) BackHandler { editing = false }
    LaunchedEffect(editing) { onEditingChange(editing) }
    DisposableEffect(Unit) { onDispose { onEditingChange(false) } }
    val isEditing by rememberUpdatedState(editing)
    val scheme = MaterialTheme.colorScheme
    val level = LocalMotionLevel.current
    val motion = level != MotionLevel.OFF
    val thumbnails = settings.thumbnails
    val haptics = LocalHapticFeedback.current
    val canLongPress = settings.longPressEdit
    val enterEdit: () -> Boolean = {
        if (canLongPress) {
            if (!editing) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            editing = true
        }
        canLongPress
    }
    val visible = settings.homeOrder.filter { section ->
        (editing || section !in settings.homeHidden) && when (section) {
            HomeSection.PINNED -> settings.bookmarks.isNotEmpty()
            HomeSection.RECENT -> state.recents.isNotEmpty()
            HomeSection.TRASH -> settings.trashEnabled
            else -> true
        }
    }
    var order by remember(visible) { mutableStateOf(visible) }
    var dragging by remember { mutableStateOf<HomeSection?>(null) }
    var drag by remember { mutableFloatStateOf(0f) }
    val listState = rememberLazyListState()
    val ms = motionMs()

    val baseConfig = LocalViewConfiguration.current
    val homeConfig = remember(baseConfig, settings.longPressMs) {
        object : ViewConfiguration by baseConfig {
            override val longPressTimeoutMillis: Long = settings.longPressMs.toLong()
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides homeConfig) {
    Column(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            editing,
            enter = if (motion) expandVertically(tween(ms)) + fadeIn(tween(ms)) else EnterTransition.None,
            exit = if (motion) shrinkVertically(tween(ms)) + fadeOut(tween(ms)) else ExitTransition.None,
        ) {
            Row(Modifier.fillMaxWidth().background(scheme.onBackground).padding(start = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                    Text(stringResource(R.string.home_editing), color = scheme.background, style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.home_editing_hint), color = scheme.background.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                }
                BlockButton(stringResource(R.string.done), accent = true) { editing = false }
            }
        }

        LazyColumn(Modifier.weight(1f).enterOnChange(Unit), listState) {
            items(order, key = { it.name }) { section ->
                val isDragged = dragging == section
                val hidden = section in settings.homeHidden
                val lift by animateFloatAsState(if (isDragged) 1f else 0f, motionSpec(120), label = "lift")
                val edit by animateFloatAsState(if (editing) 1f else 0f, motionSpec(), label = "edit")
                val liftScale = if (level == MotionLevel.NORMAL) 0.05f else 0.02f
                // Long-press a section's title to enter edit mode and move it; in edit mode just drag the title.
                val handle = Modifier.pointerInput(section, visible, canLongPress) {
                    editDrag(
                        editing = { isEditing },
                        onEnterEdit = enterEdit,
                        onStart = { dragging = section; drag = 0f },
                        onMove = { amount ->
                            drag += amount.y
                            val i = order.indexOf(section)
                            val infos = listState.layoutInfo.visibleItemsInfo
                            if (drag > 0 && i in 0 until order.lastIndex) {
                                val next = infos.firstOrNull { it.key == order[i + 1].name }
                                if (next != null && drag > next.size / 2f) {
                                    order = order.toMutableList().apply { add(i + 1, removeAt(i)) }
                                    drag -= next.size
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            } else if (drag < 0 && i > 0) {
                                val prev = infos.firstOrNull { it.key == order[i - 1].name }
                                if (prev != null && -drag > prev.size / 2f) {
                                    order = order.toMutableList().apply { add(i - 1, removeAt(i)) }
                                    drag += prev.size
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        },
                        onEnd = {
                            dragging = null; drag = 0f
                            if (order != visible) {
                                val newOrder = order
                                update { s -> s.copy(homeOrder = newOrder + s.homeOrder.filter { it !in newOrder }) }
                            }
                        },
                    )
                }
                Column(
                    Modifier
                        .then(if (motion && !isDragged) Modifier.animateItem(fadeInSpec = tween(ms), fadeOutSpec = tween(ms / 2), placementSpec = moveSpec()) else Modifier)
                        .zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer {
                            val sc = 1f - 0.03f * edit * (1f - lift) + liftScale * lift
                            scaleX = sc; scaleY = sc
                            translationY = if (isDragged) drag else 0f
                            shadowElevation = (if (level == MotionLevel.NORMAL) 32f else 12f) * lift
                        }
                        .padding(vertical = (4f * edit).dp)
                        .background(if (isDragged) scheme.surfaceContainerHigh else scheme.background)
                        .then(if (editing) Modifier.border(if (isDragged) 2.dp else 1.dp, if (isDragged) scheme.primary else scheme.outline) else Modifier),
                ) {
                    SectionHeader(
                        stringResource(section.label), handle, editing, hidden,
                        action = if (section == HomeSection.RECENT) stringResource(R.string.see_all) else null,
                        onAction = onAllRecent,
                    ) { update { it.copy(homeHidden = if (hidden) it.homeHidden - section else it.homeHidden + section) } }
                    if (!hidden) Box(Modifier.alpha(1f)) {
                        Column {
                            when (section) {
                                HomeSection.PINNED -> ReorderGrid(
                                    settings.bookmarks, key = { it }, editing = editing, onEnterEdit = enterEdit,
                                    onMove = { o -> update { it.copy(bookmarks = o) } },
                                    onClick = onBookmark,
                                ) { p ->
                                    Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                                        KindIcon(FileKind.FOLDER, settings.folderColors[p]?.let { Color(it) } ?: scheme.onBackground, 32.dp * LocalIconScale.current)
                                        HSpace(12.dp)
                                        Text(
                                            File(p).name.ifEmpty { "/" }, style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                HomeSection.STORAGE -> { state.roots.forEachIndexed { n, r ->
                                    if (n > 0) Hairline()
                                    Column(
                                        Modifier.fillMaxWidth()
                                            .combinedClickable(onClick = { if (!editing) onRoot(r.dir) }, onLongClick = { enterEdit() })
                                            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(r.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                            if (r.total > 0) Caption(stringResource(R.string.storage_free, formatSize(r.free)))
                                        }
                                        if (r.total > 0) {
                                            Text(
                                                stringResource(R.string.storage_used, formatSize(r.total - r.free), formatSize(r.total)),
                                                style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 4.dp),
                                            )
                                            Gap(10.dp)
                                            val target = (1f - r.free.toFloat() / r.total).coerceIn(0f, 1f)
                                            val fill = remember { Animatable(if (motion) 0f else target) }
                                            LaunchedEffect(target, motion) {
                                                if (motion) fill.animateTo(target, tween(if (level == MotionLevel.NORMAL) 900 else 500, easing = FastOutSlowInEasing))
                                                else fill.snapTo(target)
                                            }
                                            Box(Modifier.fillMaxWidth().height(6.dp).background(scheme.outlineVariant)) {
                                                Box(Modifier.fillMaxWidth(fill.value).fillMaxHeight().background(scheme.primary))
                                            }
                                        }
                                        if (n == 0) CleanupEntry(enabled = !editing, onClick = onCleanup)
                                    }
                                }
                                NetStorageRows(editing) { enterEdit() }
                                }

                                HomeSection.CATEGORIES -> ReorderGrid(
                                    settings.categoryOrder, key = { it.name }, editing = editing, onEnterEdit = enterEdit,
                                    onMove = { o -> update { it.copy(categoryOrder = o) } },
                                    onClick = onCategory,
                                ) { c ->
                                    Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                                        CategoryIcon(c)
                                        HSpace(12.dp)
                                        Text(stringResource(c.label), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                HomeSection.RECENT -> {
                                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(state.recents, key = { it.path }) { item ->
                                            RecentTile(item, item.path in state.selection, thumbnails && settings.recentThumbs, settings.recentSize.dp, { if (!editing) onRecent(item) }, { onRecentLongPress(item) })
                                        }
                                    }
                                    Gap(16.dp)
                                }

                                HomeSection.TRASH -> Row(
                                    Modifier.fillMaxWidth()
                                        .combinedClickable(onClick = { if (!editing) onTrash() }, onLongClick = { enterEdit() })
                                        .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        if (settings.trashDays > 0) stringResource(R.string.trash_auto, settings.trashDays) else stringResource(R.string.trash_never),
                                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                                    )
                                    Text("→", style = MaterialTheme.typography.titleLarge)
                                }
                            }
                        }
                    }
                    if (!editing) Rule()
                }
            }
            item(key = "#end") {
                if (!canLongPress && !editing) Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
                    TextAction(stringResource(R.string.home_edit)) { editing = true }
                }
                Gap(120.dp)
            }
        }
    }
    }
}

/**
 * Section title bar. Outside edit mode it is just the caption (long-press it to start rearranging).
 * In edit mode it shows a grip to drag the section and a Hide / Show switch.
 */
@Composable
private fun SectionHeader(
    title: String, handle: Modifier, editing: Boolean, hidden: Boolean,
    action: String? = null, onAction: () -> Unit = {}, onToggleHidden: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        handle.fillMaxWidth().heightIn(min = 40.dp).padding(start = 20.dp, end = 4.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Caption(title, Modifier.weight(1f), color = if (editing && !hidden) scheme.onBackground else scheme.onSurfaceVariant)
        if (!editing && action != null) TextAction(action, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 12.dp), onClick = onAction)
        if (editing) {
            TextAction(stringResource(if (hidden) R.string.show else R.string.hide), color = scheme.primary, onClick = onToggleHidden)
            Icon(Icons.Filled.DragHandle, null, Modifier.size(44.dp).padding(10.dp), tint = scheme.onBackground)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentTile(item: FileItem, selected: Boolean, thumbnails: Boolean, tile: Dp, onClick: () -> Unit, onLongClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val px = with(LocalDensity.current) { tile.roundToPx() }
    val thumb = rememberThumbnail(item, px, thumbnails)
    Column(Modifier.width(tile).combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Box(Modifier.size(tile).background(scheme.surfaceContainer), contentAlignment = Alignment.Center) {
            if (thumb != null) Image(thumb.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else BigKindIcon(item)
            if (selected) Box(Modifier.fillMaxSize().background(scheme.primary.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, null, Modifier.size(32.dp), tint = scheme.onPrimary)
            }
        }
        Text(item.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        Text(
            "${item.file.parentFile?.name ?: ""} · ${listDate(item.lastModified)}",
            style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "Clean up" under the first storage bar: the last scan's numbers when there is one. */
@Composable
private fun CleanupEntry(enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val last = dev.litefiles.data.Cleanup.last
    val sub = if (last == null) stringResource(R.string.clean_entry_hint) else stringResource(
        R.string.clean_entry_numbers,
        formatSize(last.bytes(dev.litefiles.data.CleanTier.SAFE)),
        formatSize(last.bytes(dev.litefiles.data.CleanTier.REVIEW) + last.bytes(dev.litefiles.data.CleanTier.PERSONAL)),
    )
    Gap(14.dp)
    Row(
        Modifier.fillMaxWidth().height(60.dp).border(2.dp, scheme.onBackground)
            .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(stringResource(R.string.clean_title), style = MaterialTheme.typography.titleMedium)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(56.dp).background(scheme.primary), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(22.dp), tint = scheme.onPrimary)
        }
    }
}
