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
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.foundation.layout.wrapContentHeight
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
    if (c == Category.DOWNLOADS) GlyphIcon(Icons.Outlined.Download, Icons.Filled.Download, categoryColor(c), homeIconSize())
    else KindIcon(categoryKind(c), categoryColor(c), homeIconSize())
}

/** Size of the icon tiles on Home (favorites, categories, trash, clean up, network volumes). */
@Composable
fun homeIconSize(): Dp = 32.dp * LocalIconScale.current

/** Height of one tile row on Home: the icon plus the same padding above and below it. */
@Composable
fun homeRowHeight(): Dp = homeIconSize() + Space.m * 2

/**
 * One tile row on Home, drawn like a favorite: icon tile, bold title, optional line under it, arrow.
 * Used for Trash and Clean up so they read as clearly as the folder tiles.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeTileRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String?,
    showArrow: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = homeRowHeight())
            .combinedClickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = Space.edge, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        HSpace(Space.iconGap)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (showArrow) {
            HSpace(Space.iconGap)
            Text("→", style = MaterialTheme.typography.titleLarge)
        }
    }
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
    // Items waiting in the trash, read from its small index file (cheap) whenever the screen state changes.
    val trashRoots = state.roots.map { it.dir }
    val trashCount by androidx.compose.runtime.produceState(-1, state, settings.trashEnabled) {
        value = if (!settings.trashEnabled || trashRoots.isEmpty()) 0
        else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { dev.litefiles.data.Trash.list(trashRoots).size }.getOrDefault(0) }
    }
    // Its total size, counted after the item count (folders are walked, so this can take a moment).
    val trashBytes by androidx.compose.runtime.produceState<Long?>(null, trashCount, dev.litefiles.data.FolderStats.generation.intValue) {
        value = if (trashCount <= 0) null
        else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { dev.litefiles.data.Trash.totalBytes(trashRoots) }.getOrNull() }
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
            Row(Modifier.fillMaxWidth().background(scheme.onBackground).padding(start = Space.edge), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = Space.m)) {
                    Text(stringResource(R.string.home_editing), color = scheme.background, style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.home_editing_hint), color = scheme.background.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                }
                BlockButton(stringResource(R.string.done), accent = true) { editing = false }
            }
        }

        LazyColumn(Modifier.weight(1f).guideSpot(GuideSpot.HOME).enterOnChange(Unit), listState) {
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
                                    onClick = onBookmark, rowHeight = homeRowHeight(),
                                ) { p ->
                                    Row(Modifier.padding(horizontal = Space.edge), verticalAlignment = Alignment.CenterVertically) {
                                        KindIcon(FileKind.FOLDER, settings.folderColors[p]?.let { Color(it) } ?: scheme.onBackground, homeIconSize())
                                        HSpace(Space.iconGap)
                                        Text(
                                            placeName(p), style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                HomeSection.STORAGE -> { state.roots.forEachIndexed { n, r ->
                                    if (n > 0) Hairline()
                                    Column(
                                        Modifier.fillMaxWidth()
                                            .then(if (n == 0) Modifier.guideSpot(GuideSpot.STORAGE) else Modifier)
                                            .combinedClickable(onClick = { if (!editing) onRoot(r.dir) }, onLongClick = { enterEdit() })
                                            .padding(horizontal = Space.edge, vertical = Space.m),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(r.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                            if (r.total > 0) Caption(stringResource(R.string.storage_free, formatSize(r.free)))
                                        }
                                        if (r.total > 0) {
                                            Text(
                                                stringResource(R.string.storage_used, formatSize(r.total - r.free), formatSize(r.total)),
                                                style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = Space.xs),
                                            )
                                            Gap(Space.s)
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
                                    }
                                }
                                NetStorageRows(editing, enterEdit)
                                }

                                HomeSection.CATEGORIES -> ReorderGrid(
                                    settings.categoryOrder, key = { it.name }, editing = editing, onEnterEdit = enterEdit,
                                    onMove = { o -> update { it.copy(categoryOrder = o) } },
                                    onClick = onCategory, rowHeight = homeRowHeight(),
                                ) { c ->
                                    Row(Modifier.padding(horizontal = Space.edge), verticalAlignment = Alignment.CenterVertically) {
                                        CategoryIcon(c)
                                        HSpace(Space.iconGap)
                                        Text(stringResource(c.label), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                HomeSection.RECENT -> {
                                    LazyRow(contentPadding = PaddingValues(horizontal = Space.edge, vertical = Space.m), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                                        items(state.recents, key = { it.path }) { item ->
                                            RecentTile(item, item.path in state.selection, thumbnails && settings.recentThumbs, settings.recentSize.dp, { if (!editing) onRecent(item) }, { onRecentLongPress(item) })
                                        }
                                    }
                                }

                                HomeSection.CLEANUP -> CleanupEntry(onClick = { if (!editing) onCleanup() }, onLongClick = { enterEdit() }, showArrow = !editing)
                                HomeSection.TRASH -> HomeTileRow(
                                    icon = { GlyphIcon(Icons.Outlined.Delete, Icons.Filled.Delete, scheme.onBackground, homeIconSize()) },
                                    title = trashCount.let { n -> if (n == 0) stringResource(R.string.trash_empty) else itemsText(n) + (trashBytes?.let { " · " + formatSize(it) } ?: "") },
                                    subtitle = if (settings.trashDays > 0) stringResource(R.string.trash_auto, settings.trashDays) else stringResource(R.string.trash_never),
                                    showArrow = !editing,
                                    onClick = { if (!editing) onTrash() }, onLongClick = { enterEdit() },
                                )
                            }
                        }
                    }
                    if (!hidden) Gap(Space.xs)
                    if (!editing) Rule()
                }
            }
            item(key = "#end") {
                if (!canLongPress && !editing) Box(Modifier.fillMaxWidth().padding(horizontal = Space.edge, vertical = Space.l)) {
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
    // Same rhythm for every section: Space.section above the caption, a short caption line, then the content,
    // whose rows carry their own Space.m padding. Actions keep a 44 dp touch target that overhangs the line.
    Row(
        handle.fillMaxWidth().padding(top = Space.section).height(Space.xl).padding(start = Space.edge, end = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Caption(title, Modifier.weight(1f), color = if (editing && !hidden) scheme.onBackground else scheme.onSurfaceVariant)
        val tall = Modifier.wrapContentHeight(unbounded = true)
        if (!editing && action != null) TextAction(action, color = MaterialTheme.colorScheme.primary, modifier = tall.padding(end = Space.l), onClick = onAction)
        if (editing) {
            TextAction(stringResource(if (hidden) R.string.show else R.string.hide), color = scheme.primary, modifier = tall, onClick = onToggleHidden)
            Icon(Icons.Filled.DragHandle, null, tall.size(44.dp).padding(Space.m), tint = scheme.onBackground)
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
        Text(item.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = Space.s))
        Text(
            "${item.file.parentFile?.name ?: ""} · ${listDate(item.lastModified)}",
            style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The Clean up section: a tile row like Trash, with the last scan's numbers when there is one. */
@Composable
private fun CleanupEntry(onClick: () -> Unit, onLongClick: () -> Unit, showArrow: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val last = dev.litefiles.data.Cleanup.last
    HomeTileRow(
        icon = { GlyphIcon(Icons.Outlined.CleaningServices, Icons.Filled.CleaningServices, scheme.primary, homeIconSize()) },
        title = if (last == null) stringResource(R.string.clean_entry_hint)
            else stringResource(R.string.clean_entry_safe, formatSize(last.bytes(dev.litefiles.data.CleanTier.SAFE))),
        subtitle = last?.let {
            stringResource(R.string.clean_entry_review, formatSize(it.bytes(dev.litefiles.data.CleanTier.REVIEW) + it.bytes(dev.litefiles.data.CleanTier.PERSONAL)))
        },
        showArrow = showArrow,
        onClick = onClick, onLongClick = onLongClick,
    )
}
