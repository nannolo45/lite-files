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
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextOverflow
import dev.litefiles.data.ButtonStyle
import dev.litefiles.data.TopItem
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ViewList
import dev.litefiles.data.DefaultDetailPlaces
import dev.litefiles.data.DetailPlace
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
    /** Setup or tips; null for the guided look around the main screen. */
    onTour: (TourMode?) -> Unit,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(scroll)) {
        Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SquareIcon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onClick = onBack)
        }
        Text(stringResource(R.string.nav_settings), style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(horizontal = Space.edge))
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
                stringResource(R.string.settings_no_match), Modifier.padding(Space.edge),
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
            Toggle(stringResource(R.string.amoled), stringResource(R.string.amoled_sub), s.amoled) { v -> update { it.copy(amoled = v) } }
            if (!s.dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                Column(Modifier.findMark(stringResource(R.string.accent)).padding(horizontal = Space.edge, vertical = 12.dp)) {
                    Text(stringResource(R.string.accent), style = MaterialTheme.typography.bodyLarge)
                    FlowRow(
                        Modifier.padding(top = Space.m),
                        horizontalArrangement = Arrangement.spacedBy(Space.m),
                        verticalArrangement = Arrangement.spacedBy(Space.m),
                    ) {
                        AccentChoices.forEach { c ->
                            val selected = s.accent == c
                            Box(
                                Modifier.size(44.dp)
                                    .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onBackground) else Modifier)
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
                sub = stringResource(R.string.animations_sub),
            ) { v -> update { it.copy(motion = v) } }
        }
        Group(10, Icons.Outlined.ViewList, stringResource(R.string.sec_lists), stringResource(R.string.sum_lists), open) {
            Toggle(stringResource(R.string.grid_view), stringResource(R.string.grid_view_sub), s.gridView) { v -> update { it.copy(gridView = v) } }
            Toggle(stringResource(R.string.compact), stringResource(R.string.compact_sub), s.compactRows) { v -> update { it.copy(compactRows = v) } }
            Toggle(stringResource(R.string.show_hidden), stringResource(R.string.show_hidden_sub), s.showHidden) { v -> update { it.copy(showHidden = v) } }
            Toggle(stringResource(R.string.folders_first), null, s.foldersFirst) { v -> update { it.copy(foldersFirst = v) } }
            Toggle(stringResource(R.string.thumbs), stringResource(R.string.thumbs_sub), s.thumbnails) { v -> update { it.copy(thumbnails = v) } }
            Section(stringResource(R.string.row_details), stringResource(R.string.row_details_hint))
            PlacementList(
                s.rowDetails, key = { it.name },
                placeOf = { (s.detailPlaces[it] ?: DetailPlace.OFF).ordinal },
                places = DetailPlace.entries.map { stringResource(it.label) },
                label = { stringResource(it.label) },
                onMove = { o -> update { it.copy(rowDetails = o) } },
                onPlace = { d, p -> update { it.copy(detailPlaces = it.detailPlaces + (d to DetailPlace.entries[p])) } },
                onReset = { update { it.copy(rowDetails = RowDetail.entries, detailPlaces = DefaultDetailPlaces) } },
            )
            Toggle(stringResource(R.string.folder_info), stringResource(R.string.folder_info_sub), s.folderInfo) { v -> update { it.copy(folderInfo = v) } }
            Section(stringResource(R.string.date_time))
            Choice(
                stringResource(R.string.date_format),
                DateStyle.entries.map { it to it.label },
                s.dateStyle,
                labelFor = { d -> if (d == DateStyle.SYSTEM) stringResource(d.label) else DateFormats.build(d, TimeFormat.H24, true).format(System.currentTimeMillis(), false) },
            ) { v -> update { it.copy(dateStyle = v) } }
            Toggle(stringResource(R.string.show_time), stringResource(R.string.show_time_sub), s.showTime) { v -> update { it.copy(showTime = v) } }
            if (s.showTime) Choice(
                stringResource(R.string.time_format),
                TimeFormat.entries.map { it to it.label },
                s.timeFormat,
            ) { v -> update { it.copy(timeFormat = v) } }
        }
        Group(1, Icons.Outlined.Apps, stringResource(R.string.sec_icons), stringResource(R.string.sum_icons), open) {
            Choice(
                stringResource(R.string.file_icons),
                IconStyle.entries.map { it to it.label },
                s.iconStyle,
                preview = {
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(FileKind.FOLDER, FileKind.IMAGE, FileKind.VIDEO, FileKind.AUDIO, FileKind.PDF, FileKind.ARCHIVE, FileKind.APK, FileKind.DOC)
                            .forEach { k -> KindIcon(k, kindColor(k), 32.dp * s.iconSize.scale, s.iconStyle) }
                    }
                },
            ) { v -> update { it.copy(iconStyle = v) } }
            Choice(
                stringResource(R.string.type_label),
                TypeLabel.entries.map { it to it.label },
                s.typeLabel,
            ) { v -> update { it.copy(typeLabel = v) } }
            Choice(
                stringResource(R.string.icon_size),
                IconSize.entries.map { it to it.label },
                s.iconSize,
            ) { v -> update { it.copy(iconSize = v) } }
            Section(stringResource(R.string.top_bar), stringResource(R.string.top_bar_hint))
            PlacementList(
                s.topBar.filter { it != TopItem.GAP }, key = { it.name },
                placeOf = { if (s.topBar.indexOf(it) < s.topBar.indexOf(TopItem.GAP)) 0 else 1 },
                places = listOf(stringResource(R.string.place_left), stringResource(R.string.place_right)),
                label = { stringResource(it.labelRes()) }, icon = { it.iconVector() },
                onMove = { o -> update { st -> st.copy(topBar = regroup(o, TopItem.GAP) { t -> if (st.topBar.indexOf(t) < st.topBar.indexOf(TopItem.GAP)) 0 else 1 }) } },
                onPlace = { t, p -> update { st -> st.copy(topBar = regroup(st.topBar.filter { it != TopItem.GAP }, TopItem.GAP) { x -> if (x == t) p else if (st.topBar.indexOf(x) < st.topBar.indexOf(TopItem.GAP)) 0 else 1 }) } },
                onReset = { update { it.copy(topBar = TopItem.entries) } },
            )
            Section(stringResource(R.string.bottom_bar))
            Choice(
                stringResource(R.string.buttons),
                ButtonStyle.entries.map { it to it.label },
                s.buttonStyle,
            ) { v -> update { it.copy(buttonStyle = v) } }
        }
        Group(2, Icons.Outlined.Home, stringResource(R.string.sec_home), stringResource(R.string.sum_home), open) {
            Toggle(stringResource(R.string.lp_edit), stringResource(R.string.lp_edit_sub), s.longPressEdit) { v -> update { it.copy(longPressEdit = v) } }
            Choice(
                stringResource(R.string.lp_time),
                listOf(300 to null, 500 to null, 800 to null, 1200 to null),
                s.longPressMs,
                labelFor = { ms -> stringResource(R.string.seconds_n, ms / 1000f) },
            ) { v -> update { it.copy(longPressMs = v) } }
            Section(stringResource(R.string.home_sections), stringResource(R.string.home_show_hint))
            HomeSection.entries.forEach { section ->
                val shown = section !in s.homeHidden
                Toggle(stringResource(section.label), null, shown) { v ->
                    update { it.copy(homeHidden = if (v) it.homeHidden - section else it.homeHidden + section) }
                }
            }
            Section(stringResource(R.string.section_recent))
            Choice(
                stringResource(R.string.recent_count),
                listOf(6 to null, 12 to null, 24 to null, 48 to null),
                s.recentCount,
            ) { v -> update { it.copy(recentCount = v) } }
            Choice(
                stringResource(R.string.recent_size),
                listOf(84 to R.string.size_small, 112 to R.string.size_medium, 148 to R.string.size_large),
                s.recentSize,
            ) { v -> update { it.copy(recentSize = v) } }
            Toggle(stringResource(R.string.recent_thumbs), stringResource(R.string.recent_thumbs_sub), s.recentThumbs) { v -> update { it.copy(recentThumbs = v) } }
            Choice(
                stringResource(R.string.recent_all),
                listOf(100 to null, 250 to null, 500 to null, 1000 to null, 2000 to null),
                s.recentAll,
            ) { v -> update { it.copy(recentAll = v) } }
        }
        Group(9, Icons.Outlined.Swipe, stringResource(R.string.sec_gestures), stringResource(R.string.sum_gestures), open) {
            Text(
                stringResource(R.string.gestures_hint), Modifier.padding(horizontal = Space.edge, vertical = 8.dp),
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
                Modifier.padding(horizontal = Space.edge, vertical = Space.m),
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
                            Caption(stringResource(R.string.gb_title), Modifier.padding(horizontal = 12.dp, vertical = Space.s), color = MaterialTheme.colorScheme.primary)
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
            TextAction(stringResource(R.string.reset), modifier = Modifier.padding(horizontal = Space.l, vertical = 4.dp)) {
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
            if (s.dragSelect) Choice(
                stringResource(R.string.drag_select_sens),
                GestureSensitivity.entries.map { it to it.label },
                s.dragSelectSensitivity,
            ) { v -> update { it.copy(dragSelectSensitivity = v) } }
            Section(stringResource(R.string.sel_actions), stringResource(R.string.sel_hint))
            val inBar = { st: Settings, a: SelAction -> if (st.selActions.indexOf(a) < st.selActions.indexOf(SelAction.DIVIDER)) 0 else 1 }
            PlacementList(
                s.selActions.filter { it != SelAction.DIVIDER }, key = { it.name },
                placeOf = { inBar(s, it) },
                places = listOf(stringResource(R.string.sel_bar), stringResource(R.string.sel_menu)),
                label = { it.label() }, icon = { it.icon() },
                onMove = { o -> update { st -> st.copy(selActions = regroup(o, SelAction.DIVIDER) { inBar(st, it) }) } },
                onPlace = { a, p -> update { st -> st.copy(selActions = regroup(st.selActions.filter { it != SelAction.DIVIDER }, SelAction.DIVIDER) { x -> if (x == a) p else inBar(st, x) }) } },
                onReset = { update { it.copy(selActions = SelAction.entries) } },
            )
        }
        Group(4, Icons.Outlined.Delete, stringResource(R.string.sec_files), stringResource(R.string.sum_files), open) {
            Toggle(stringResource(R.string.confirm_delete), null, s.confirmDelete) { v -> update { it.copy(confirmDelete = v) } }
            Toggle(stringResource(R.string.use_trash), stringResource(R.string.use_trash_sub), s.trashEnabled) { v -> update { it.copy(trashEnabled = v) } }
            if (s.trashEnabled) Choice(
                stringResource(R.string.trash_after),
                listOf(7 to null, 14 to null, 30 to null, 90 to null, 0 to null),
                s.trashDays,
                labelFor = { d -> if (d == 0) stringResource(R.string.never) else stringResource(R.string.days_n, d) },
            ) { d -> update { it.copy(trashDays = d) } }
        }
        Group(11, Icons.Outlined.Dns, stringResource(R.string.net_section), stringResource(R.string.net_sum), open) {
            val netActions = LocalNetActions.current
            val conns by remember { dev.litefiles.data.net.NetStore.get(ctx) }.conns.collectAsStateWithLifecycle()
            Section(stringResource(R.string.net_saved), stringResource(R.string.net_saved_hint))
            conns.forEach { c ->
                ListRow(c.title, c.address, onClick = { netActions.edit(c.id) }) { Text("→", style = MaterialTheme.typography.titleLarge) }
                Hairline()
            }
            val addTitle = stringResource(R.string.net_add)
            Box(Modifier.findMark(addTitle)) {
                ListRow(addTitle, stringResource(R.string.net_add_sub), onClick = netActions.add) { Text("+", style = MaterialTheme.typography.titleLarge) }
            }
            Hairline()
            // Where "Save locally" puts network files.
            var pickSaveDir by remember { mutableStateOf(false) }
            val downloads = remember { android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS).absolutePath }
            val saveTitle = stringResource(R.string.save_dir)
            Box(Modifier.findMark(saveTitle)) {
                ListRow(saveTitle, s.saveLocalDir.ifEmpty { downloads }, onClick = { pickSaveDir = true }) { Text("→", style = MaterialTheme.typography.titleLarge) }
            }
            Hairline()
            if (pickSaveDir) GestureTargetDialog(
                initial = s.saveLocalDir.ifEmpty { downloads },
                currentDir = currentDir,
                favorites = s.bookmarks.filterNot { it.startsWith(dev.litefiles.data.net.NetPath.ROOT + "/") },
                onDismiss = { pickSaveDir = false },
                foldersOnly = true,
            ) { path ->
                pickSaveDir = false
                update { it.copy(saveLocalDir = if (path == downloads) "" else path) }
            }
            var cache by remember { androidx.compose.runtime.mutableLongStateOf(-1L) }
            LaunchedEffect(Unit) { cache = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { dev.litefiles.data.net.Remote.cacheSize(ctx) } }
            val cacheTitle = stringResource(R.string.net_cache)
            Box(Modifier.findMark(cacheTitle)) {
                ListRow(cacheTitle, stringResource(R.string.net_cache_sub, formatSize(cache.coerceAtLeast(0))), onClick = {
                    Thread { dev.litefiles.data.net.Remote.clearCache(ctx) }.start()
                    cache = 0
                }) { Text(stringResource(R.string.net_cache_clear), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
            }
            Hairline()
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
                Modifier.padding(horizontal = Space.edge, vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Hairline()
            // Updates straight from the GitHub releases (see data/Updater).
            val upd by dev.litefiles.data.Updater.state.collectAsStateWithLifecycle()
            val checkTitle = stringResource(R.string.upd_check)
            Box(Modifier.findMark(checkTitle)) {
                ListRow(checkTitle, updateRowText(upd, version), onClick = {
                    when (val u = upd) {
                        is dev.litefiles.data.Updater.State.Available -> dev.litefiles.data.Updater.update(ctx, u.release)
                        else -> dev.litefiles.data.Updater.check(ctx, manual = true)
                    }
                }) {
                    Text(
                        if (upd is dev.litefiles.data.Updater.State.Available) stringResource(R.string.upd_now) else "↻",
                        style = if (upd is dev.litefiles.data.Updater.State.Available) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Hairline()
            Toggle(stringResource(R.string.upd_auto), stringResource(R.string.upd_auto_sub), s.autoUpdateCheck) { v -> update { it.copy(autoUpdateCheck = v) } }
            // Android's own switch decides ("Display over other apps"), so both ways lead there.
            val reopen = reopenAllowed()
            Toggle(stringResource(R.string.upd_reopen), stringResource(if (reopen) R.string.upd_reopen_on else R.string.upd_reopen_off), reopen) {
                dev.litefiles.data.Reopen.openPermission(ctx)
            }
            Box(Modifier.findMark(stringResource(R.string.ob_replay))) {
                ListRow(stringResource(R.string.ob_replay), stringResource(R.string.ob_replay_sub), onClick = { onTour(TourMode.SETUP) }) { Text("→", style = MaterialTheme.typography.titleLarge) }
            }
            Hairline()
            Box(Modifier.findMark(stringResource(R.string.gd_replay))) {
                ListRow(stringResource(R.string.gd_replay), stringResource(R.string.gd_replay_sub), onClick = { onTour(null) }) { Text("→", style = MaterialTheme.typography.titleLarge) }
            }
            Hairline()
            Box(Modifier.findMark(stringResource(R.string.ob_tips))) {
                ListRow(stringResource(R.string.ob_tips), stringResource(R.string.ob_tips_sub), onClick = { onTour(TourMode.TIPS) }) { Text("→", style = MaterialTheme.typography.titleLarge) }
            }
            Hairline()
            // Opens in the browser.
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
            Modifier.fillMaxWidth().clickable { open.value = if (expanded) null else id }.padding(start = Space.edge, end = 12.dp, top = 16.dp, bottom = 16.dp),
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
    sub: String? = null,
    preview: (@Composable () -> Unit)? = null,
    onPick: (T) -> Unit,
) {
    Column(Modifier.findMark(title).fillMaxWidth().padding(start = Space.edge, end = Space.edge, top = 12.dp, bottom = Space.s)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        preview?.invoke()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
            options.forEach { (value, _) ->
                TextAction(labelFor(value), selected = value == selected) { onPick(value) }
            }
        }
    }
    Hairline()
}

/** Choose what an "open a folder or file" gesture opens: the folder you were in, a favorite, or any path. */
@Composable
private fun GestureTargetDialog(
    initial: String, currentDir: String, favorites: List<String>, onDismiss: () -> Unit,
    foldersOnly: Boolean = false, onPick: (String) -> Unit,
) {
    var path by remember { mutableStateOf(initial) }
    val valid = path.isNotBlank() && java.io.File(path).let { if (foldersOnly) it.isDirectory else it.exists() }
    SwissDialog(stringResource(if (foldersOnly) R.string.save_dir_title else R.string.target_title), onDismiss, stringResource(R.string.target_use) to { if (valid) onPick(path.trimEnd('/').ifEmpty { "/" }) }, confirmEnabled = valid) {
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
            Caption(stringResource(if (foldersOnly) R.string.target_path_folder else R.string.target_path), Modifier.padding(top = 12.dp, bottom = 4.dp))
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
        Modifier.fillMaxWidth().padding(horizontal = Space.edge, vertical = Space.m).height(androidx.compose.foundation.layout.IntrinsicSize.Min)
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
            Icon(icon, null, Modifier.padding(start = Space.edge).size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
        0 to R.string.sec_appearance, 10 to R.string.sec_lists, 1 to R.string.sec_icons, 2 to R.string.sec_home, 9 to R.string.sec_gestures,
        3 to R.string.sec_selection, 4 to R.string.sec_files, 11 to R.string.net_section, 5 to R.string.sec_language, 6 to R.string.sec_default, 7 to R.string.sec_about,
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
    add(0, R.string.animations, R.string.animations_sub)
    add(10, R.string.grid_view, R.string.grid_view_sub); add(10, R.string.compact, R.string.compact_sub)
    add(10, R.string.show_hidden, R.string.show_hidden_sub); add(10, R.string.folders_first); add(10, R.string.thumbs, R.string.thumbs_sub)
    add(10, R.string.row_details, R.string.row_details_hint); add(10, R.string.folder_info, R.string.folder_info_sub)
    add(10, R.string.date_format); add(10, R.string.show_time, R.string.show_time_sub); add(10, R.string.time_format)
    add(1, R.string.file_icons); add(1, R.string.type_label); add(1, R.string.icon_size)
    add(1, R.string.top_bar, R.string.top_bar_hint); add(1, R.string.buttons)
    add(2, R.string.lp_edit, R.string.lp_edit_sub); add(2, R.string.lp_time); add(2, R.string.recent_count); add(2, R.string.recent_all)
    add(2, R.string.recent_thumbs, R.string.recent_thumbs_sub); add(2, R.string.recent_size)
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
    add(3, R.string.drag_select, R.string.drag_select_sub); add(3, R.string.drag_select_sens); add(3, R.string.sel_actions, R.string.sel_hint)
    add(4, R.string.confirm_delete); add(4, R.string.use_trash, R.string.use_trash_sub); add(4, R.string.trash_after)
    add(11, R.string.net_add, R.string.net_add_sub); add(11, R.string.net_cache, R.string.net_cache_hint); add(11, R.string.save_dir, R.string.save_dir_hint)
    add(5, R.string.sec_language); add(6, R.string.make_default); add(7, R.string.tutorial); add(7, R.string.upd_check); add(7, R.string.upd_auto, R.string.upd_auto_sub); add(7, R.string.upd_reopen, R.string.upd_reopen_off); add(7, R.string.ob_replay, R.string.ob_replay_sub); add(7, R.string.gd_replay, R.string.gd_replay_sub); add(7, R.string.ob_tips, R.string.ob_tips_sub)
    return out
}

/** The search field at the top of Settings. */
@Composable
private fun SettingsSearchField(query: String, onQuery: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = Space.edge, end = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Search, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        HSpace(Space.iconGap)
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

/** A sub-heading inside a group, with an optional hint under it. The same everywhere in Settings. */
@Composable
private fun Section(title: String, hint: String? = null) {
    Column(Modifier.findMark(title).fillMaxWidth().padding(start = Space.edge, end = Space.edge, top = Space.xl, bottom = Space.s)) {
        Caption(title, color = MaterialTheme.colorScheme.primary)
        if (hint != null) Text(
            hint, Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Hairline()
}

/**
 * An ordered list where every item says where it goes (for example Left / Right, or Bar / Menu).
 * Tap a place to move an item there; drag ≡ to change the order. Used for every such list in Settings.
 */
@Composable
private fun <T> PlacementList(
    items: List<T>,
    key: (T) -> Any,
    placeOf: (T) -> Int,
    places: List<String>,
    label: @Composable (T) -> String,
    icon: ((T) -> ImageVector)? = null,
    onMove: (List<T>) -> Unit,
    onPlace: (T, Int) -> Unit,
    onReset: () -> Unit,
) {
    ReorderList(items, key = key, onMove = onMove, rowHeight = 72.dp) { t, handle ->
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.weight(1f).padding(start = Space.edge), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon(t), null, Modifier.size(22.dp))
                    HSpace(Space.iconGap)
                }
                Column(Modifier.weight(1f)) {
                    Text(label(t), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        val now = placeOf(t)
                        places.forEachIndexed { i, p ->
                            Text(
                                p, Modifier.clickable { if (i != now) onPlace(t, i) }.padding(vertical = 2.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (i == now) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (i == now) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
                Box(handle.size(56.dp), contentAlignment = Alignment.Center) { Icon(Icons.Filled.DragHandle, stringResource(R.string.reorder)) }
            }
            Hairline()
        }
    }
    TextAction(stringResource(R.string.reset), modifier = Modifier.padding(horizontal = Space.l)) { onReset() }
    Hairline()
}

/** Rebuilds a list kept as "first group, marker, second group" after a reorder or a move. */
private fun <T> regroup(order: List<T>, marker: T, placeOf: (T) -> Int): List<T> =
    order.filter { placeOf(it) == 0 } + marker + order.filter { placeOf(it) != 0 }

private fun TopItem.labelRes(): Int = when (this) {
    TopItem.MENU -> R.string.menu
    TopItem.SETTINGS -> R.string.nav_settings
    TopItem.NEW -> R.string.new_item
    else -> R.string.more
}

private fun TopItem.iconVector(): ImageVector = when (this) {
    TopItem.MENU -> Icons.Filled.Menu
    TopItem.SETTINGS -> Icons.Outlined.Settings
    TopItem.NEW -> Icons.Filled.Add
    else -> Icons.Filled.MoreVert
}
