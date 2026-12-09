package dev.litefiles.ui

import androidx.compose.foundation.relocation.bringIntoViewRequester
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.litefiles.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextOverflow
import dev.litefiles.data.ButtonStyle
import dev.litefiles.data.TopItem
import dev.litefiles.data.DateStyle
import dev.litefiles.data.TimeFormat
import dev.litefiles.data.TypeLabel
import dev.litefiles.data.RowDetail
import dev.litefiles.data.SelAction
import dev.litefiles.data.IconSize
import androidx.compose.material.icons.outlined.SwipeDown
import androidx.compose.material.icons.outlined.SwipeUp
import androidx.compose.material.icons.outlined.SwipeLeft
import androidx.compose.material.icons.outlined.SwipeRight
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.AdsClick
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import dev.litefiles.data.GestureAction
import dev.litefiles.data.GestureTrigger
import dev.litefiles.data.GestureSensitivity
import dev.litefiles.data.GestureBack
import dev.litefiles.data.opens
import dev.litefiles.data.DefaultGestures
import dev.litefiles.data.DefaultHomeGestures
import dev.litefiles.data.gestureKey
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.ui.graphics.vector.ImageVector
import dev.litefiles.data.FileKind
import dev.litefiles.data.IconStyle
import dev.litefiles.data.HomeSection
import dev.litefiles.data.MotionLevel
import dev.litefiles.data.Settings
import dev.litefiles.data.ThemeMode
import dev.litefiles.ui.theme.AccentChoices

const val TUTORIAL_URL = "https://github.com/nannolo45/lite-files/blob/main/docs/TUTORIAL.md"
const val TUTORIAL_URL_IT = "https://github.com/nannolo45/lite-files/blob/main/docs/TUTORIAL.it.md"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    s: Settings,
    update: ((Settings) -> Settings) -> Unit,
    onSetDefault: () -> Unit,
    onLanguage: (String) -> Unit,
    currentDir: String,
    scroll: androidx.compose.foundation.ScrollState,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(scroll)) {
        Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SquareIcon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onClick = onBack)
        }
        Text(stringResource(R.string.nav_settings), style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(horizontal = 20.dp))
        Gap(12.dp)
        val open = rememberSaveable { mutableStateOf<Int?>(null) }
        // Gesture tab, hoisted so a search result can switch to it.
        var tab by rememberSaveable { mutableStateOf(1) }
        // Search: finds single settings inside the groups; picking one opens its group and points at it.
        var query by rememberSaveable { mutableStateOf("") }
        var findTarget by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(findTarget) { if (findTarget != null) { kotlinx.coroutines.delay(3000); findTarget = null } }
        SettingsSearchField(query) { query = it }
        Rule()
        if (query.isNotBlank()) {
            val hits = settingsIndex().filter { h -> query.trim().lowercase().let { q -> h.title.lowercase().contains(q) || h.where.lowercase().contains(q) || (h.sub?.lowercase()?.contains(q) == true) } }
            if (hits.isEmpty()) Text(
                stringResource(R.string.settings_no_match), Modifier.padding(20.dp),
                style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            hits.forEach { h ->
                ListRow(h.title, h.where, onClick = {
                    query = ""
                    open.value = h.group
                    h.tab?.let { tab = it }
                    findTarget = h.title
                }) { Text("→", style = MaterialTheme.typography.titleLarge) }
                Hairline()
            }
            return@Column
        }
        CompositionLocalProvider(LocalFindTarget provides findTarget) {
        Group(0, Icons.Outlined.Palette, stringResource(R.string.sec_appearance), stringResource(R.string.sum_appearance), open) {
            Choice(
                stringResource(R.string.theme),
                listOf(ThemeMode.SYSTEM to R.string.theme_system, ThemeMode.LIGHT to R.string.theme_light, ThemeMode.DARK to R.string.theme_dark),
                s.themeMode,
            ) { m -> update { it.copy(themeMode = m) } }
            Hairline()
            Toggle(stringResource(R.string.amoled), stringResource(R.string.amoled_sub), s.amoled) { v -> update { it.copy(amoled = v) } }
            if (!s.dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                Column(Modifier.findMark(stringResource(R.string.accent)).padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Text(stringResource(R.string.accent), style = MaterialTheme.typography.bodyLarge)
                    FlowRow(
                        Modifier.padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AccentChoices.forEach { c ->
                            val selected = s.accent == c
                            Box(
                                Modifier.size(44.dp)
                                    .border(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.onBackground)
                                    .padding(if (selected) 6.dp else 0.dp)
                                    .background(Color(c).let { if (it == Color.Black) MaterialTheme.colorScheme.onBackground else it })
                                    .clickable { update { it.copy(accent = c) } },
                            )
                        }
                    }
                }
                Hairline()
            }
            Toggle(stringResource(R.string.icon_accent), stringResource(R.string.icon_accent_sub), s.iconFollowsAccent) { v -> update { it.copy(iconFollowsAccent = v) } }
            Choice(
                stringResource(R.string.animations),
                MotionLevel.entries.map { it to it.label },
                s.motion,
            ) { v -> update { it.copy(motion = v) } }
            Text(
                stringResource(R.string.animations_sub), Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Hairline()
            Toggle(stringResource(R.string.compact), stringResource(R.string.compact_sub), s.compactRows) { v -> update { it.copy(compactRows = v) } }
            Caption(stringResource(R.string.row_details), Modifier.findMark(stringResource(R.string.row_details)).padding(start = 20.dp, top = 16.dp, bottom = 4.dp), color = MaterialTheme.colorScheme.primary)
            Text(
                stringResource(R.string.row_details_hint), Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ReorderList(s.rowDetails, key = { it.name }, onMove = { o -> update { it.copy(rowDetails = o) } }) { d, handle ->
                val dark = d == RowDetail.DIVIDER
                Row(
                    Modifier.fillMaxSize().then(if (dark) Modifier.background(MaterialTheme.colorScheme.onBackground) else Modifier).padding(start = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val c = if (dark) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground
                    if (dark) Text(stringResource(d.label).uppercase(), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = c)
                    else Text(stringResource(d.label), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = c)
                    Box(handle.size(56.dp), contentAlignment = Alignment.Center) { Icon(Icons.Filled.DragHandle, null, tint = c) }
                }
            }
            TextAction(stringResource(R.string.reset), modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) { update { it.copy(rowDetails = RowDetail.entries) } }
            Hairline()
            Choice(
                stringResource(R.string.date_format),
                DateStyle.entries.map { it to it.label },
                s.dateStyle,
                labelFor = { d -> if (d == DateStyle.SYSTEM) stringResource(d.label) else DateFormats.build(d, TimeFormat.H24, true).format(System.currentTimeMillis(), false) },
            ) { v -> update { it.copy(dateStyle = v) } }
            Hairline()
            Toggle(stringResource(R.string.show_time), stringResource(R.string.show_time_sub), s.showTime) { v -> update { it.copy(showTime = v) } }
            if (s.showTime) {
                Choice(
                    stringResource(R.string.time_format),
                    TimeFormat.entries.map { it to it.label },
                    s.timeFormat,
                ) { v -> update { it.copy(timeFormat = v) } }
                Hairline()
            }
            Toggle(stringResource(R.string.grid_view), stringResource(R.string.grid_view_sub), s.gridView) { v -> update { it.copy(gridView = v) } }
            Caption(stringResource(R.string.top_bar), Modifier.findMark(stringResource(R.string.top_bar)).padding(start = 20.dp, top = 16.dp, bottom = 4.dp), color = MaterialTheme.colorScheme.primary)
            Text(
                stringResource(R.string.top_bar_hint), Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ReorderList(s.topBar, key = { it.name }, onMove = { o -> update { it.copy(topBar = o) } }) { t, handle ->
                if (t == TopItem.GAP) {
                    Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.onBackground).padding(start = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.top_gap).uppercase(), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.background)
                        Box(handle.size(56.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.DragHandle, null, tint = MaterialTheme.colorScheme.background)
                        }
                    }
                } else {
                    val (icon, label) = when (t) {
                        TopItem.MENU -> Icons.Filled.Menu to R.string.menu
                        TopItem.SETTINGS -> Icons.Outlined.Settings to R.string.nav_settings
                        TopItem.NEW -> Icons.Filled.Add to R.string.new_item
                        else -> Icons.Filled.MoreVert to R.string.more
                    }
                    Row(Modifier.fillMaxSize().padding(start = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, Modifier.size(22.dp))
                        HSpace(14.dp)
                        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Box(handle.size(56.dp), contentAlignment = Alignment.Center) { Icon(Icons.Filled.DragHandle, null) }
                    }
                }
            }
            TextAction(stringResource(R.string.reset), modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) { update { it.copy(topBar = TopItem.entries) } }
        }
        Group(1, Icons.Outlined.Apps, stringResource(R.string.sec_icons), stringResource(R.string.sum_icons), open) {
            Choice(
                stringResource(R.string.file_icons),
                IconStyle.entries.map { it to it.label },
                s.iconStyle,
            ) { v -> update { it.copy(iconStyle = v) } }
            Row(Modifier.padding(start = 20.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(FileKind.FOLDER, FileKind.IMAGE, FileKind.VIDEO, FileKind.AUDIO, FileKind.PDF, FileKind.ARCHIVE, FileKind.APK, FileKind.DOC)
                    .forEach { k -> KindIcon(k, kindColor(k), 32.dp * s.iconSize.scale, s.iconStyle) }
            }
            Choice(
                stringResource(R.string.type_label),
                TypeLabel.entries.map { it to it.label },
                s.typeLabel,
            ) { v -> update { it.copy(typeLabel = v) } }
            Hairline()
            Choice(
                stringResource(R.string.icon_size),
                IconSize.entries.map { it to it.label },
                s.iconSize,
            ) { v -> update { it.copy(iconSize = v) } }
            Hairline()
            Choice(
                stringResource(R.string.buttons),
                ButtonStyle.entries.map { it to it.label },
                s.buttonStyle,
            ) { v -> update { it.copy(buttonStyle = v) } }
            Hairline()
            Caption(stringResource(R.string.thumbnails_caption), Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp))
                Toggle(stringResource(R.string.thumbs), stringResource(R.string.thumbs_sub), s.thumbnails) { v -> update { it.copy(thumbnails = v) } }
            Toggle(stringResource(R.string.recent_thumbs), stringResource(R.string.recent_thumbs_sub), s.recentThumbs) { v -> update { it.copy(recentThumbs = v) } }
            Choice(
                stringResource(R.string.recent_size),
                listOf(84 to R.string.size_small, 112 to R.string.size_medium, 148 to R.string.size_large),
                s.recentSize,
            ) { v -> update { it.copy(recentSize = v) } }
            Hairline()
        }
        Group(2, Icons.Outlined.Home, stringResource(R.string.sec_home), stringResource(R.string.sum_home), open) {
            Text(
                stringResource(R.string.home_show_hint), Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Toggle(stringResource(R.string.lp_edit), stringResource(R.string.lp_edit_sub), s.longPressEdit) { v -> update { it.copy(longPressEdit = v) } }
            Choice(
                stringResource(R.string.lp_time),
                listOf(300 to null, 500 to null, 800 to null, 1200 to null),
                s.longPressMs,
                labelFor = { ms -> stringResource(R.string.seconds_n, ms / 1000f) },
            ) { v -> update { it.copy(longPressMs = v) } }
            Hairline()
            HomeSection.entries.forEach { section ->
                val shown = section !in s.homeHidden
                Toggle(stringResource(section.label), null, shown) { v ->
                    update { it.copy(homeHidden = if (v) it.homeHidden - section else it.homeHidden + section) }
                }
            }
            Caption(stringResource(R.string.section_recent), Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp))
            Choice(
                stringResource(R.string.recent_count),
                listOf(6 to null, 12 to null, 24 to null, 48 to null),
                s.recentCount,
            ) { v -> update { it.copy(recentCount = v) } }
            Choice(
                stringResource(R.string.recent_all),
                listOf(100 to null, 250 to null, 500 to null, 1000 to null, 2000 to null),
                s.recentAll,
            ) { v -> update { it.copy(recentAll = v) } }
            Hairline()
        }
        Group(9, Icons.Outlined.Swipe, stringResource(R.string.sec_gestures), stringResource(R.string.sum_gestures), open) {
            Text(
                stringResource(R.string.gestures_hint), Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Four tabs: Home, folders and lists, the Browse tab, swiping a file. Each has its own sensitivity.
            val onHome = tab == 0
            // Shown as Home, Folders, Files, Browse tab (the indices stay 0 home, 1 folders, 2 browse, 3 files).
            GestureTabs(
                listOf(0 to R.string.gt_home, 1 to R.string.gt_lists, 3 to R.string.gt_file, 2 to R.string.gt_browse).map { (i, r) -> i to stringResource(r) },
                tab,
            ) { tab = it }
            Text(
                stringResource(listOf(R.string.gt_home_sub, R.string.gt_lists_sub, R.string.gt_browse_sub, R.string.gt_file_sub)[tab]),
                Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val sensNow = when (tab) { 0 -> s.homeGestureSensitivity; 1 -> s.gestureSensitivity; 2 -> s.browseSensitivity; else -> s.fileSwipeSensitivity }
            @Composable
            fun SensitivityChoice() {
                Choice(stringResource(R.string.sensitivity), GestureSensitivity.entries.map { it to it.label }, sensNow) { v ->
                    update {
                        when (tab) {
                            0 -> it.copy(homeGestureSensitivity = v)
                            1 -> it.copy(gestureSensitivity = v)
                            2 -> it.copy(browseSensitivity = v)
                            else -> it.copy(fileSwipeSensitivity = v)
                        }
                    }
                }
                Hairline()
            }
            // Same place on every tab: right under the tab's description.
            SensitivityChoice()
            // "Open a folder or file" asks for its target right away.
            var pickTarget by remember { mutableStateOf<Pair<GestureTrigger, Boolean>?>(null) }
            @Composable
            fun GestureRow(t: GestureTrigger, home: Boolean) {
                var menu by remember(t, home) { mutableStateOf(false) }
                val current = (if (home) s.homeGestures else s.gestures)[t] ?: GestureAction.NONE
                val target = s.gestureTargets[gestureKey(t, home)]
                val what = if (current == GestureAction.OPEN_PATH && target != null) stringResource(R.string.ga_open_named, java.io.File(target).name.ifEmpty { target }) else stringResource(current.label)
                // Gestures that take you somewhere also show how you get back, right in the row.
                val back = s.backFor(t, home)
                val sub = if (current.opens) stringResource(R.string.gb_row, what, stringResource(back.short)) else what
                Box {
                    IconListRow(t.icon(), stringResource(t.label), sub) { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RectangleShape) {
                        GestureAction.entries.filter { !home || it.onHome }.forEach { a ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        stringResource(a.label), style = MaterialTheme.typography.bodyLarge,
                                        color = if (a == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                                    )
                                },
                                onClick = {
                                    menu = false
                                    update { if (home) it.copy(homeGestures = it.homeGestures + (t to a)) else it.copy(gestures = it.gestures + (t to a)) }
                                    if (a == GestureAction.OPEN_PATH) pickTarget = t to home
                                },
                            )
                        }
                        if (current.opens) {
                            androidx.compose.material3.HorizontalDivider()
                            Caption(stringResource(R.string.gb_title), Modifier.padding(horizontal = 12.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.primary)
                            GestureBack.entries.forEach { b ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(b.label), style = MaterialTheme.typography.bodyLarge,
                                            color = if (b == back) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                                        )
                                    },
                                    onClick = { menu = false; update { it.copy(gestureBacks = it.gestureBacks + (gestureKey(t, home) to b)) } },
                                )
                            }
                        }
                    }
                }
                Hairline()
            }
            if (tab < 2) GestureTrigger.entries.filter { !it.onBrowseTab }.forEach { t -> GestureRow(t, onHome) }
            if (tab == 2) GestureTrigger.entries.filter { it.onBrowseTab }.forEach { t -> GestureRow(t, false) }
            pickTarget?.let { (t, home) ->
                GestureTargetDialog(
                    initial = s.gestureTargets[gestureKey(t, home)] ?: currentDir,
                    currentDir = currentDir,
                    favorites = s.bookmarks,
                    onDismiss = { pickTarget = null },
                ) { path ->
                    pickTarget = null
                    update { it.copy(gestureTargets = it.gestureTargets + (gestureKey(t, home) to path)) }
                }
            }
            // Files: long-press and swipes on a file or folder in a list.
            if (tab == 3) {
                @Composable
                fun FileGestureRow(icon: ImageVector, title: String, current: dev.litefiles.data.FileAction?, set: (dev.litefiles.data.FileAction?) -> Unit) {
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        IconListRow(icon, title, current?.label() ?: stringResource(R.string.ga_none)) { menu = true }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RectangleShape) {
                            (listOf(null) + dev.litefiles.data.FileAction.entries).forEach { a ->
                                DropdownMenuItem(
                                    leadingIcon = if (a != null) ({ Icon(a.icon(), null, Modifier.size(20.dp)) }) else null,
                                    text = {
                                        Text(
                                            a?.label() ?: stringResource(R.string.ga_none), style = MaterialTheme.typography.bodyLarge,
                                            color = if (a == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                                        )
                                    },
                                    onClick = { menu = false; set(a) },
                                )
                            }
                        }
                    }
                    Hairline()
                }
                FileGestureRow(Icons.Outlined.PanTool, stringResource(R.string.fa_long_press), s.fileLongPress) { a -> update { it.copy(fileLongPress = a) } }
                Toggle(stringResource(R.string.fs_on), stringResource(R.string.fs_on_sub), s.fileSwipe) { v -> update { it.copy(fileSwipe = v) } }
                if (s.fileSwipe) {
                    FileGestureRow(Icons.Outlined.SwipeLeft, stringResource(R.string.fs_left), s.fileSwipeLeft) { a -> update { it.copy(fileSwipeLeft = a) } }
                    FileGestureRow(Icons.Outlined.SwipeRight, stringResource(R.string.fs_right), s.fileSwipeRight) { a -> update { it.copy(fileSwipeRight = a) } }
                }
                // What the selection shows, and where, lives with the selection settings.
                IconListRow(Icons.Outlined.CheckBox, stringResource(R.string.fa_sel_link), stringResource(R.string.fa_sel_link_sub)) { open.value = 3 }
                Hairline()
            }
            Rule()
            TextAction(stringResource(R.string.reset), modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
                update {
                    val d = Settings()
                    it.copy(
                        gestures = DefaultGestures, homeGestures = DefaultHomeGestures, fileSwipe = d.fileSwipe,
                        gestureSensitivity = d.gestureSensitivity, gestureBacks = d.gestureBacks, homeGestureSensitivity = d.homeGestureSensitivity, browseSensitivity = d.browseSensitivity,
                        fileSwipeLeft = d.fileSwipeLeft, fileSwipeRight = d.fileSwipeRight, fileSwipeSensitivity = d.fileSwipeSensitivity,
                        fileLongPress = d.fileLongPress,
                    )
                }
            }
        }
        Group(3, Icons.Outlined.CheckBox, stringResource(R.string.sec_selection), stringResource(R.string.sum_selection), open) {
            Toggle(stringResource(R.string.drag_select), stringResource(R.string.drag_select_sub), s.dragSelect) { v -> update { it.copy(dragSelect = v) } }
            if (s.dragSelect) {
                Choice(
                    stringResource(R.string.drag_select_sens),
                    GestureSensitivity.entries.map { it to it.label },
                    s.dragSelectSensitivity,
                ) { v -> update { it.copy(dragSelectSensitivity = v) } }
                Hairline()
            }
            Text(
                stringResource(R.string.sel_hint), Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Caption(stringResource(R.string.sel_bar), Modifier.padding(start = 20.dp, top = 8.dp, bottom = 4.dp), color = MaterialTheme.colorScheme.primary)
            ReorderList(s.selActions, key = { it.name }, onMove = { o -> update { it.copy(selActions = o) } }) { a, handle ->
                if (a == SelAction.DIVIDER) {
                    Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.onBackground).padding(start = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.sel_menu).uppercase(), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.background)
                        Box(handle.size(56.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.DragHandle, null, tint = MaterialTheme.colorScheme.background)
                        }
                    }
                } else {
                    Row(Modifier.fillMaxSize().padding(start = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(a.icon(), null, Modifier.size(22.dp))
                        HSpace(14.dp)
                        Text(a.label(), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Box(handle.size(56.dp), contentAlignment = Alignment.Center) { Icon(Icons.Filled.DragHandle, null) }
                    }
                }
            }
            TextAction(stringResource(R.string.reset), modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) { update { it.copy(selActions = SelAction.entries) } }
        }
        Group(4, Icons.Outlined.Folder, stringResource(R.string.sec_files), stringResource(R.string.sum_files), open) {
            Toggle(stringResource(R.string.show_hidden), stringResource(R.string.show_hidden_sub), s.showHidden) { v -> update { it.copy(showHidden = v) } }
            Toggle(stringResource(R.string.folders_first), null, s.foldersFirst) { v -> update { it.copy(foldersFirst = v) } }
            Toggle(stringResource(R.string.folder_info), stringResource(R.string.folder_info_sub), s.folderInfo) { v -> update { it.copy(folderInfo = v) } }
            Toggle(stringResource(R.string.confirm_delete), null, s.confirmDelete) { v -> update { it.copy(confirmDelete = v) } }
            Toggle(stringResource(R.string.use_trash), stringResource(R.string.use_trash_sub), s.trashEnabled) { v -> update { it.copy(trashEnabled = v) } }
            if (s.trashEnabled) {
                Choice(
                    stringResource(R.string.trash_after),
                    listOf(7 to null, 14 to null, 30 to null, 90 to null, 0 to null),
                    s.trashDays,
                    labelFor = { d -> if (d == 0) stringResource(R.string.never) else stringResource(R.string.days_n, d) },
                ) { d -> update { it.copy(trashDays = d) } }
                Hairline()
            }
        }
        Group(5, Icons.Outlined.Language, stringResource(R.string.sec_language), stringResource(R.string.sum_language), open) {
            Choice(
                stringResource(R.string.sec_language),
                listOf("" to null, "en" to null, "it" to null),
                s.language,
                labelFor = { tag -> when (tag) { "en" -> "English"; "it" -> "Italiano"; else -> stringResource(R.string.lang_system) } },
            ) { tag ->
                update { it.copy(language = tag) }
                onLanguage(tag)
            }
            Hairline()
        }
        Group(6, Icons.Outlined.PushPin, stringResource(R.string.sec_default), stringResource(R.string.sum_default), open) {
            ListRow(stringResource(R.string.make_default), stringResource(R.string.make_default_sub), onClick = onSetDefault) {
                Text("→", style = MaterialTheme.typography.titleLarge)
            }
            Hairline()
        }
        Group(7, Icons.Outlined.Info, stringResource(R.string.sec_about), stringResource(R.string.sum_about), open) {
            Text(
                "PFM $version · Plain Files Manager\n" + stringResource(R.string.about_body),
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Hairline()
            // Opens in the browser: PFM itself has no internet permission.
            // The guide matches the language PFM is showing (Italian strings -> Italian guide).
            val tutorialUrl = if (androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "it") TUTORIAL_URL_IT else TUTORIAL_URL
            ListRow(stringResource(R.string.tutorial), stringResource(R.string.tutorial_sub), onClick = {
                runCatching {
                    ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(tutorialUrl)))
                }
            }) { Text("→", style = MaterialTheme.typography.titleLarge) }
        }
        }
        Gap(32.dp)
    }
}

/** A collapsible settings group. Only one is open at a time, so the list stays short. */
@Composable
private fun Group(id: Int, icon: ImageVector, title: String, summary: String, open: MutableState<Int?>, content: @Composable () -> Unit) {
    val expanded = open.value == id
    val motion = LocalMotion.current
    val ms = motionMs()
    Column {
        Row(
            Modifier.fillMaxWidth().clickable { open.value = if (expanded) null else id }.padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Icons follow the "bottom bar buttons" choice: hidden when set to labels only.
            if (LocalButtonStyle.current != ButtonStyle.LABELS) {
                Icon(icon, null, Modifier.size(26.dp), tint = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground)
                HSpace(16.dp)
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground)
                Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(if (expanded) "−" else "+", style = MaterialTheme.typography.headlineMedium)
        }
        AnimatedVisibility(
            expanded,
            enter = if (motion) expandVertically(tween(ms)) + fadeIn(tween(ms)) else EnterTransition.None,
            exit = if (motion) shrinkVertically(tween(ms)) + fadeOut(tween(ms / 2)) else ExitTransition.None,
        ) {
            Column(Modifier.fillMaxWidth()) { content() }
        }
        Rule()
    }
}

@Composable
private fun Toggle(title: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Box(Modifier.findMark(title)) { ListRow(title, sub, onClick = { onChange(!checked) }) { SquareCheck(checked) } }
    Hairline()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choice(
    title: String,
    options: List<Pair<T, Int?>>,
    selected: T,
    labelFor: @Composable (T) -> String = { t -> options.first { it.first == t }.second?.let { stringResource(it) } ?: t.toString() },
    onPick: (T) -> Unit,
) {
    Column(Modifier.findMark(title).padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            options.forEach { (value, _) ->
                TextAction(labelFor(value), selected = value == selected) { onPick(value) }
            }
        }
    }
}

/** Choose what an "open a folder or file" gesture opens: the folder you were in, a favorite, or any path. */
@Composable
private fun GestureTargetDialog(initial: String, currentDir: String, favorites: List<String>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var path by remember { mutableStateOf(initial) }
    val valid = path.isNotBlank() && java.io.File(path).exists()
    SwissDialog(stringResource(R.string.target_title), onDismiss, stringResource(R.string.target_use) to { if (valid) onPick(path.trimEnd('/').ifEmpty { "/" }) }, confirmEnabled = valid) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            @Composable
            fun Option(label: String, p: String) {
                ListRow(label, p, onClick = { path = p }) {
                    if (path == p) Text("●", color = MaterialTheme.colorScheme.primary)
                }
                Hairline()
            }
            Caption(stringResource(R.string.target_quick), Modifier.padding(bottom = 4.dp))
            Option(stringResource(R.string.target_current), currentDir)
            favorites.forEach { f -> Option(java.io.File(f).name.ifEmpty { f }, f) }
            Caption(stringResource(R.string.target_path), Modifier.padding(top = 12.dp, bottom = 4.dp))
            androidx.compose.material3.OutlinedTextField(
                value = path, onValueChange = { path = it }, singleLine = true, shape = RectangleShape,
                modifier = Modifier.fillMaxWidth(), isError = path.isNotBlank() && !valid,
                supportingText = { Text(stringResource(R.string.target_path_hint), style = MaterialTheme.typography.bodySmall) },
            )
        }
    }
}

/** A row of square tabs: the chosen one is a filled accent block, the rest outlined. */
@Composable
private fun GestureTabs(tabs: List<Pair<Int, String>>, selected: Int, onPick: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min)
            .border(2.dp, scheme.onBackground),
    ) {
        tabs.forEachIndexed { pos, (i, label) ->
            if (pos > 0) Box(Modifier.width(2.dp).fillMaxHeight().background(scheme.onBackground))
            Box(
                Modifier.weight(1f).fillMaxHeight()
                    .background(if (i == selected) scheme.primary else Color.Transparent)
                    .clickable { onPick(i) }
                    .padding(horizontal = 4.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, color = if (i == selected) scheme.onPrimary else scheme.onBackground,
                    style = MaterialTheme.typography.labelLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2,
                )
            }
        }
    }
}

/** A settings row with a leading icon (hidden when buttons are set to labels only) and a ▾ for its menu. */
@Composable
private fun IconListRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().findMark(title).clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        if (LocalButtonStyle.current != dev.litefiles.data.ButtonStyle.LABELS) {
            Icon(icon, null, Modifier.padding(start = 20.dp).size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(Modifier.weight(1f)) {
            ListRow(title, sub, onClick = onClick) { Text("▾", style = MaterialTheme.typography.titleLarge) }
        }
    }
}

/** A picture of each gesture, so the rows are easy to tell apart. */
private fun GestureTrigger.icon(): ImageVector = when (this) {
    GestureTrigger.PULL_DOWN -> Icons.Outlined.SwipeDown
    GestureTrigger.TITLE_SWIPE_UP -> Icons.Outlined.SwipeUp
    GestureTrigger.TITLE_SWIPE_LEFT, GestureTrigger.BROWSE_SWIPE_LEFT -> Icons.Outlined.SwipeLeft
    GestureTrigger.TITLE_SWIPE_RIGHT, GestureTrigger.BROWSE_SWIPE_RIGHT -> Icons.Outlined.SwipeRight
    GestureTrigger.TITLE_DOUBLE_TAP -> Icons.Outlined.AdsClick
    GestureTrigger.BROWSE_TAP -> Icons.Outlined.TouchApp
    GestureTrigger.BROWSE_LONG_PRESS -> Icons.Outlined.PanTool
}

/** The setting a search result points at: its row flashes and scrolls into view. */
private val LocalFindTarget = androidx.compose.runtime.compositionLocalOf<String?> { null }

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Modifier.findMark(title: String): Modifier {
    if (LocalFindTarget.current != title) return this
    val requester = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val ms = motionMs()
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(ms + 150L) // let the group finish opening
        requester.bringIntoView()
    }
    val tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    return this.bringIntoViewRequester(requester).background(tint)
}

private class SettingHit(val title: String, val sub: String?, val where: String, val group: Int, val tab: Int? = null)

/** Every setting that search can find: its name, a line of help, and where it lives. */
@Composable
private fun settingsIndex(): List<SettingHit> {
    val g = mapOf(
        0 to R.string.sec_appearance, 1 to R.string.sec_icons, 2 to R.string.sec_home, 9 to R.string.sec_gestures,
        3 to R.string.sec_selection, 4 to R.string.sec_files, 5 to R.string.sec_language, 6 to R.string.sec_default, 7 to R.string.sec_about,
    ).mapValues { stringResource(it.value) }
    val tabs = listOf(R.string.gt_home, R.string.gt_lists, R.string.gt_browse, R.string.gt_file).map { stringResource(it) }
    val out = ArrayList<SettingHit>()
    @Composable fun add(group: Int, title: Int, sub: Int? = null, tab: Int? = null) {
        out += SettingHit(
            stringResource(title), sub?.let { stringResource(it) },
            g.getValue(group) + (tab?.let { " › " + tabs[it] } ?: ""), group, tab,
        )
    }
    add(0, R.string.theme); add(0, R.string.amoled, R.string.amoled_sub); add(0, R.string.accent); add(0, R.string.icon_accent)
    add(0, R.string.animations); add(0, R.string.compact, R.string.compact_sub); add(0, R.string.show_time, R.string.show_time_sub)
    add(0, R.string.row_details, R.string.row_details_hint); add(0, R.string.date_format); add(0, R.string.time_format); add(0, R.string.top_bar, R.string.top_bar_hint)
    add(0, R.string.grid_view, R.string.grid_view_sub)
    add(1, R.string.file_icons); add(1, R.string.type_label); add(1, R.string.icon_size); add(1, R.string.buttons); add(1, R.string.thumbs)
    add(1, R.string.recent_thumbs, R.string.recent_thumbs_sub); add(1, R.string.recent_size)
    add(2, R.string.lp_edit, R.string.lp_edit_sub); add(2, R.string.lp_time); add(2, R.string.recent_count); add(2, R.string.recent_all)
    dev.litefiles.data.HomeSection.entries.forEach { add(2, it.label, R.string.home_show_hint) }
    listOf(0, 1).forEach { t ->
        add(9, R.string.sensitivity, tab = t)
        listOf(R.string.g_pull_down, R.string.g_title_up, R.string.g_swipe_left, R.string.g_swipe_right, R.string.g_title_double).forEach { add(9, it, tab = t) }
    }
    add(9, R.string.sensitivity, tab = 2)
    listOf(R.string.g_browse_long, R.string.g_browse_tap, R.string.g_browse_left, R.string.g_browse_right).forEach { add(9, it, tab = 2) }
    add(9, R.string.sensitivity, tab = 3)
    add(9, R.string.fa_long_press, tab = 3); add(9, R.string.fs_on, R.string.fs_on_sub, tab = 3)
    add(9, R.string.fs_left, tab = 3); add(9, R.string.fs_right, tab = 3); add(9, R.string.fa_sel_link, R.string.fa_sel_link_sub, tab = 3)
    add(9, R.string.gb_title, R.string.gb_sub)
    add(3, R.string.drag_select, R.string.drag_select_sub); add(3, R.string.drag_select_sens); add(3, R.string.sel_bar)
    add(4, R.string.show_hidden); add(4, R.string.folders_first); add(4, R.string.folder_info, R.string.folder_info_sub); add(4, R.string.confirm_delete); add(4, R.string.use_trash); add(4, R.string.trash_after)
    add(5, R.string.sec_language); add(6, R.string.make_default); add(7, R.string.tutorial)
    return out
}

/** The search field at the top of Settings. */
@Composable
private fun SettingsSearchField(query: String, onQuery: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Search, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        HSpace(12.dp)
        Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
            if (query.isEmpty()) Text(stringResource(R.string.settings_search), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            androidx.compose.foundation.text.BasicTextField(
                value = query, onValueChange = onQuery, singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onBackground),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) SquareIcon(Icons.Filled.Close, stringResource(R.string.close)) { onQuery("") }
    }
}
