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
import dev.litefiles.data.HomeSection
import dev.litefiles.data.Settings
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.Icon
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
    if (c == Category.DOWNLOADS) GlyphIcon(Icons.Outlined.Download, Icons.Filled.Download, categoryColor(c), 32.dp)
    else KindIcon(categoryKind(c), categoryColor(c), 32.dp)
}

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
) {
    var arranging by rememberSaveable { mutableStateOf(false) }
    if (arranging) {
        BackHandler { arranging = false }
        ArrangeHome(settings, update) { arranging = false }
        return
    }
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotion.current
    val thumbnails = settings.thumbnails
    val visible = settings.homeOrder.filter { section ->
        section !in settings.homeHidden && when (section) {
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
    val haptics = LocalHapticFeedback.current

    LazyColumn(Modifier.fillMaxSize().enterOnChange(Unit), listState) {
        items(order, key = { it.name }) { section ->
            val isDragged = dragging == section
            val lift by animateFloatAsState(if (isDragged) 1f else 0f, motionSpec(120), label = "lift")
            // Long-press a section's title bar and drag to move the whole section.
            val handle = Modifier.pointerInput(section, visible) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        dragging = section; drag = 0f
                    },
                    onDragEnd = {
                        dragging = null; drag = 0f
                        if (order != visible) {
                            val newOrder = order
                            update { s -> s.copy(homeOrder = newOrder + s.homeOrder.filter { it !in newOrder }) }
                        }
                    },
                    onDragCancel = { dragging = null; drag = 0f; order = visible },
                ) { change, amount ->
                    change.consume()
                    drag += amount.y
                    val i = order.indexOf(section)
                    val infos = listState.layoutInfo.visibleItemsInfo
                    if (drag > 0 && i in 0 until order.lastIndex) {
                        val next = infos.firstOrNull { it.key == order[i + 1].name }
                        if (next != null && drag > next.size / 2f) {
                            order = order.toMutableList().apply { add(i + 1, removeAt(i)) }
                            drag -= next.size
                        }
                    } else if (drag < 0 && i > 0) {
                        val prev = infos.firstOrNull { it.key == order[i - 1].name }
                        if (prev != null && -drag > prev.size / 2f) {
                            order = order.toMutableList().apply { add(i - 1, removeAt(i)) }
                            drag += prev.size
                        }
                    }
                }
            }
            Column(
                Modifier
                    .then(if (motion && !isDragged) Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = tween(MotionMs)) else Modifier)
                    .zIndex(if (isDragged) 1f else 0f)
                    .graphicsLayer { translationY = if (isDragged) drag else 0f; shadowElevation = 16f * lift }
                    .background(if (isDragged) scheme.surfaceContainer else scheme.background),
            ) {
                SectionHeader(stringResource(section.label), handle)
                when (section) {
                    HomeSection.PINNED -> ReorderGrid(
                        settings.bookmarks, key = { it },
                        onMove = { o -> update { it.copy(bookmarks = o) } },
                        onClick = onBookmark,
                    ) { p ->
                        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                            KindIcon(FileKind.FOLDER, settings.folderColors[p]?.let { Color(it) } ?: scheme.onBackground, 32.dp)
                            HSpace(12.dp)
                            Text(
                                File(p).name.ifEmpty { "/" }, style = MaterialTheme.typography.titleSmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    HomeSection.STORAGE -> state.roots.forEachIndexed { n, r ->
                        if (n > 0) Hairline()
                        Column(Modifier.fillMaxWidth().clickable { onRoot(r.dir) }.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp)) {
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
                                LaunchedEffect(target, motion) { if (motion) fill.animateTo(target, tween(600, easing = FastOutSlowInEasing)) else fill.snapTo(target) }
                                Box(Modifier.fillMaxWidth().height(6.dp).background(scheme.outlineVariant)) {
                                    Box(Modifier.fillMaxWidth(fill.value).fillMaxHeight().background(scheme.primary))
                                }
                            }
                        }
                    }

                    HomeSection.CATEGORIES -> ReorderGrid(
                        settings.categoryOrder, key = { it.name },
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
                                RecentTile(item, item.path in state.selection, thumbnails, { onRecent(item) }, { onRecentLongPress(item) })
                            }
                        }
                        Gap(16.dp)
                    }

                    HomeSection.TRASH -> ListRow(
                        stringResource(R.string.trash),
                        if (settings.trashDays > 0) stringResource(R.string.trash_auto, settings.trashDays) else stringResource(R.string.trash_never),
                        onClick = onTrash,
                    ) { Text("→", style = MaterialTheme.typography.titleLarge) }
                }
                Rule()
            }
        }
        item(key = "#arrange") {
            Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp)) {
                TextAction(stringResource(R.string.home_arrange)) { arranging = true }
            }
        }
    }
}

/** Section title bar: caption plus a grip. Long-press anywhere on it to drag the section. */
@Composable
private fun SectionHeader(title: String, handle: Modifier) {
    Row(
        handle.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Caption(title, Modifier.weight(1f))
        Icon(Icons.Filled.DragHandle, null, Modifier.size(36.dp).padding(8.dp), tint = MaterialTheme.colorScheme.outline)
    }
}
}

/** Edit mode for Home: drag sections and favorites into order, hide sections. Saved on every drop. */
@Composable
private fun ArrangeHome(settings: Settings, update: ((Settings) -> Settings) -> Unit, onDone: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Caption(stringResource(R.string.arrange_sections), Modifier.weight(1f), color = scheme.primary)
            TextAction(stringResource(R.string.done), color = scheme.onBackground, onClick = onDone)
        }
        Text(
            stringResource(R.string.arrange_hint), Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
        )
        ReorderList(settings.homeOrder, key = { it.name }, onMove = { order -> update { it.copy(homeOrder = order) } }) { section, handle ->
            val shown = section !in settings.homeHidden
            Row(
                Modifier.fillMaxSize().clickable {
                    update { it.copy(homeHidden = if (shown) it.homeHidden + section else it.homeHidden - section) }
                }.padding(start = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SquareCheck(shown)
                HSpace(14.dp)
                Text(stringResource(section.label), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                DragHandle(handle)
            }
        }
        Rule()
        Caption(stringResource(R.string.arrange_pins), Modifier.padding(start = 20.dp, top = 24.dp, bottom = 4.dp), color = scheme.primary)
        if (settings.bookmarks.isEmpty()) Text(
            stringResource(R.string.arrange_no_pins), Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
        )
        ReorderList(settings.bookmarks, key = { it }, onMove = { order -> update { it.copy(bookmarks = order) } }) { p, handle ->
            Row(Modifier.fillMaxSize().padding(start = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                KindIcon(FileKind.FOLDER, settings.folderColors[p]?.let { Color(it) } ?: scheme.onBackground, 32.dp)
                HSpace(12.dp)
                Text(File(p).name.ifEmpty { "/" }, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                SquareIcon(Icons.Filled.Close, stringResource(R.string.menu_unbookmark), tint = scheme.onSurfaceVariant) {
                    update { it.copy(bookmarks = it.bookmarks - p) }
                }
                DragHandle(handle)
            }
        }
        Gap(32.dp)
    }
}

@Composable
private fun DragHandle(handle: Modifier) {
    Box(handle.size(56.dp), contentAlignment = Alignment.Center) {
        Icon(Icons.Filled.DragHandle, null, tint = MaterialTheme.colorScheme.onBackground)
    }
}

private val ReorderRowHeight = 56.dp

/**
 * A column of fixed-height rows that can be dragged into a new order by their handle.
 * [row] gets the item and the Modifier to put on its drag handle. [onMove] runs once, on drop.
 */
@Composable
fun <T> ReorderList(
    items: List<T>,
    key: (T) -> Any,
    onMove: (List<T>) -> Unit,
    row: @Composable (T, Modifier) -> Unit,
) {
    var list by remember(items) { mutableStateOf(items) }
    var dragKey by remember { mutableStateOf<Any?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val rowPx = with(LocalDensity.current) { ReorderRowHeight.toPx() }
    val move by rememberUpdatedState(onMove)
    val scheme = MaterialTheme.colorScheme
    Column {
        list.forEach { item ->
            val k = key(item)
            androidx.compose.runtime.key(k) {
                val dragging = dragKey == k
                val handle = Modifier.pointerInput(k, items) {
                    detectDragGestures(
                        onDragStart = { dragKey = k; offset = 0f },
                        onDragEnd = {
                            dragKey = null; offset = 0f
                            if (list != items) move(list)
                        },
                        onDragCancel = { dragKey = null; offset = 0f; list = items },
                    ) { change, amount ->
                        change.consume()
                        offset += amount.y
                        val i = list.indexOfFirst { key(it) == k }
                        if (offset > rowPx / 2 && i in 0 until list.lastIndex) {
                            list = list.toMutableList().apply { add(i + 1, removeAt(i)) }
                            offset -= rowPx
                        } else if (offset < -rowPx / 2 && i > 0) {
                            list = list.toMutableList().apply { add(i - 1, removeAt(i)) }
                            offset += rowPx
                        }
                    }
                }
                Column(
                    Modifier.fillMaxWidth()
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer { translationY = if (dragging) offset else 0f }
                        .background(if (dragging) scheme.surfaceContainer else scheme.background),
                ) {
                    Box(Modifier.fillMaxWidth().height(ReorderRowHeight - 1.dp)) { row(item, handle) }
                    Hairline()
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentTile(item: FileItem, selected: Boolean, thumbnails: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val px = with(LocalDensity.current) { 112.dp.roundToPx() }
    val thumb = rememberThumbnail(item, px, thumbnails)
    Column(Modifier.width(112.dp).combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Box(Modifier.size(112.dp).background(scheme.surfaceContainer), contentAlignment = Alignment.Center) {
            if (thumb != null) Image(thumb.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else BigKindIcon(item)
            if (selected) Box(Modifier.fillMaxSize().background(scheme.primary.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, null, Modifier.size(32.dp), tint = scheme.onPrimary)
            }
        }
        Text(item.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        Text(
            "${item.file.parentFile?.name ?: ""} · ${formatDate(item.lastModified)}",
            style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}
