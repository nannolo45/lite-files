package dev.litefiles.data

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import dev.litefiles.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** How file and folder icons are drawn. */
enum class IconStyle(@StringRes val label: Int) {
    MINIMAL(R.string.icons_minimal),
    DETAILED(R.string.icons_detailed),
    SOLID(R.string.icons_solid),
}

/** How much motion the app uses. */
enum class MotionLevel(@StringRes val label: Int) {
    NORMAL(R.string.motion_normal),
    SUBTLE(R.string.motion_subtle),
    OFF(R.string.motion_off),
}

/** Actions for selected items. Those before [DIVIDER] sit in the bottom bar, the rest in the ⋮ menu. */
/** SAVE_LOCAL only shows for network items: it copies them into the "Save locally to" folder. */
enum class SelAction { COPY_TO, MOVE_TO, FAVORITE, SHARE, DELETE, DIVIDER, LOCATE, ZIP, CUT, COPY, RENAME, OPEN_WITH, COLOR, PROPERTIES, SAVE_LOCAL }

/** How bottom-bar buttons are drawn. */
enum class ButtonStyle(@StringRes val label: Int) {
    ICONS(R.string.buttons_icons),
    BOTH(R.string.buttons_both),
    LABELS(R.string.buttons_labels),
}

/** Icon size: scales file icons in lists, grids and on Home. */
enum class IconSize(@StringRes val label: Int, val scale: Float) {
    SMALL(R.string.size_small, 0.8f),
    MEDIUM(R.string.size_medium, 1f),
    LARGE(R.string.size_large, 1.25f),
}

/** Buttons in the top bar, in the user's order. Those before [GAP] sit on the left, the rest on the right. */
enum class TopItem { MENU, GAP, SETTINGS, NEW, MORE }

/** Parses "A,B,C", drops unknown names and appends items that are missing. */
fun decodeTop(s: String?): List<TopItem> {
    val known = s?.split(',')?.mapNotNull { n -> TopItem.entries.firstOrNull { it.name == n } }?.distinct().orEmpty()
    return known + TopItem.entries.filter { it !in known }
}

/** How dates are written in lists. */
enum class DateStyle(@StringRes val label: Int) {
    SYSTEM(R.string.df_system),
    NUMERIC(R.string.df_numeric),
    DAY_MONTH(R.string.df_day_month),
    ISO(R.string.df_iso),
}

/** 12- or 24-hour clock. */
enum class TimeFormat(@StringRes val label: Int) {
    SYSTEM(R.string.tf_system),
    H24(R.string.tf_24),
    H12(R.string.tf_12),
}

/** Details a file or folder row can show. */
enum class RowDetail(@StringRes val label: Int) {
    DATE(R.string.rd_date), CONTENTS(R.string.rd_contents), SIZE(R.string.rd_size), TYPE(R.string.rd_type);
}

/** Where a row detail goes: on the line under the name, at the end of the row, or nowhere. */
enum class DetailPlace(@StringRes val label: Int) { LINE(R.string.dp_line), END(R.string.dp_end), OFF(R.string.dp_off) }

val DefaultDetailPlaces = mapOf(
    RowDetail.DATE to DetailPlace.LINE, RowDetail.CONTENTS to DetailPlace.LINE,
    RowDetail.SIZE to DetailPlace.END, RowDetail.TYPE to DetailPlace.OFF,
)

/** Splits a list into the parts between its markers, e.g. bar | menu. */
fun <T> List<T>.splitAt(marker: T): List<List<T>> {
    val cut = indexOf(marker)
    return if (cut < 0) listOf(this, emptyList()) else listOf(take(cut), drop(cut + 1))
}

/** Whether a file's type (PDF, JPG…) is written in or under its icon. */
enum class TypeLabel(@StringRes val label: Int) {
    LINE(R.string.tl_line),
    IN_ICON(R.string.tl_in_icon),
    UNDER_ICON(R.string.tl_under_icon),
}

/** Where a gesture is made. */
enum class GestureTrigger(@StringRes val label: Int) {
    PULL_DOWN(R.string.g_pull_down),
    TITLE_SWIPE_UP(R.string.g_title_up),
    TITLE_SWIPE_LEFT(R.string.g_swipe_left),
    TITLE_SWIPE_RIGHT(R.string.g_swipe_right),
    TITLE_DOUBLE_TAP(R.string.g_title_double),
    BROWSE_LONG_PRESS(R.string.g_browse_long),
    BROWSE_TAP(R.string.g_browse_tap),
    BROWSE_SWIPE_LEFT(R.string.g_browse_left),
    BROWSE_SWIPE_RIGHT(R.string.g_browse_right);

    /** Made on the Browse tab: the same on every screen. */
    val onBrowseTab: Boolean get() = name.startsWith("BROWSE_")
}

/** What a long-press or swipe on a file does (null = nothing). SELECT starts or extends a selection. */
enum class FileAction(val sel: SelAction?) {
    SELECT(null),
    SHARE(SelAction.SHARE), DELETE(SelAction.DELETE), FAVORITE(SelAction.FAVORITE), COPY_TO(SelAction.COPY_TO),
    MOVE_TO(SelAction.MOVE_TO), RENAME(SelAction.RENAME), OPEN_WITH(SelAction.OPEN_WITH), ZIP(SelAction.ZIP),
    COLOR(SelAction.COLOR), PROPERTIES(SelAction.PROPERTIES), LOCATE(SelAction.LOCATE),
}

/** How easily gestures fire: swipe distance (dp), how straight it must be, pull distance (dp). */
enum class GestureSensitivity(
    @StringRes val label: Int, val swipeDp: Int, val straightness: Float, val pullDp: Int,
    /** Swipe-to-select: how far (dp) and how sideways a drag must be before it starts selecting. */
    val selectDp: Int, val selectRatio: Float,
) {
    LOW(R.string.sens_low, 160, 2.5f, 200, 40, 3f),
    MEDIUM(R.string.sens_medium, 120, 2f, 150, 24, 2.5f),
    HIGH(R.string.sens_high, 80, 1.5f, 100, 14, 1.8f),
}

/** After a gesture takes you somewhere, which gesture takes you back. */
enum class GestureBack(@StringRes val label: Int, @StringRes val short: Int) {
    SAME(R.string.gb_same, R.string.gbs_same),
    OPPOSITE(R.string.gb_opposite, R.string.gbs_opposite),
    BOTH(R.string.gb_both, R.string.gbs_both),
    OFF(R.string.gb_off, R.string.gbs_off),
}

/** What a gesture does. onHome: whether it makes sense on the Home screen. */
enum class GestureAction(@StringRes val label: Int, val onHome: Boolean = true) {
    NONE(R.string.ga_none),
    SEARCH(R.string.search),
    UP(R.string.ga_up, onHome = false),
    DOWN(R.string.ga_down, onHome = false),
    HOME(R.string.nav_home, onHome = false),
    BROWSE(R.string.ga_browse),
    NEXT_TAB(R.string.ga_next_tab),
    PREV_TAB(R.string.ga_prev_tab),
    NEW_FOLDER(R.string.menu_new_folder, onHome = false),
    SORT(R.string.label_sort, onHome = false),
    TOGGLE_VIEW(R.string.ga_toggle_view, onHome = false),
    SHOW_HIDDEN(R.string.ga_show_hidden),
    REFRESH(R.string.menu_refresh),
    SELECT_ALL(R.string.select_all, onHome = false),
    TRASH(R.string.trash),
    FAVORITE(R.string.ga_favorite),
    OPEN_PATH(R.string.ga_open_path),
    MENU(R.string.ga_menu),
    SETTINGS(R.string.nav_settings),
    CLEANUP(R.string.clean_title),
}

val DefaultGestures: Map<GestureTrigger, GestureAction> = mapOf(
    GestureTrigger.PULL_DOWN to GestureAction.SEARCH,
    GestureTrigger.TITLE_SWIPE_UP to GestureAction.SORT,
    GestureTrigger.TITLE_SWIPE_LEFT to GestureAction.NONE,
    GestureTrigger.TITLE_SWIPE_RIGHT to GestureAction.UP,
    GestureTrigger.TITLE_DOUBLE_TAP to GestureAction.TOGGLE_VIEW,
    GestureTrigger.BROWSE_LONG_PRESS to GestureAction.FAVORITE,
    GestureTrigger.BROWSE_TAP to GestureAction.NONE,
    GestureTrigger.BROWSE_SWIPE_LEFT to GestureAction.DOWN,
    GestureTrigger.BROWSE_SWIPE_RIGHT to GestureAction.UP,
)

/** Gestures on the Home screen (long-press Browse is shared and lives in [DefaultGestures]). */
val DefaultHomeGestures: Map<GestureTrigger, GestureAction> = mapOf(
    GestureTrigger.PULL_DOWN to GestureAction.SEARCH,
    GestureTrigger.TITLE_SWIPE_UP to GestureAction.NONE,
    GestureTrigger.TITLE_SWIPE_LEFT to GestureAction.NONE,
    GestureTrigger.TITLE_SWIPE_RIGHT to GestureAction.MENU,
    GestureTrigger.TITLE_DOUBLE_TAP to GestureAction.NONE,
)

/** Blocks on the Home screen, in the user's order. */
enum class HomeSection(@StringRes val label: Int) {
    PINNED(R.string.section_bookmarks),
    STORAGE(R.string.section_storage),
    CATEGORIES(R.string.section_categories),
    RECENT(R.string.section_recent),
    CLEANUP(R.string.clean_title),
    TRASH(R.string.trash),
}

/** Parses "A,B,C", drops unknown names and appends sections that are missing. */
fun decodeHome(s: String?): List<HomeSection> {
    val known = s?.split(',')?.mapNotNull { n -> HomeSection.entries.firstOrNull { it.name == n } }?.distinct().orEmpty()
    // A section added in a newer version goes where it sits by default: before the next section that follows it.
    val out = known.toMutableList()
    HomeSection.entries.filter { it !in known }.forEach { m ->
        val next = HomeSection.entries.drop(m.ordinal + 1).firstOrNull { it in out }
        if (next == null) out += m else out.add(out.indexOf(next), m)
    }
    return out
}

/** Colours a folder can be tagged with (Swiss palette). */
val FolderColorChoices: List<Long> = listOf(
    0xFFE0400A, 0xFFD7191C, 0xFFE6A100, 0xFF3C8A3C, 0xFF0E8C8C, 0xFF1046D8, 0xFF7A3DD8, 0xFFC2337A, 0xFF8A8A8A,
)

enum class SortBy(@StringRes val label: Int, @StringRes val ascLabel: Int, @StringRes val descLabel: Int) {
    NAME(R.string.sort_name, R.string.asc_name, R.string.desc_name),
    DATE(R.string.sort_date, R.string.asc_date, R.string.desc_date),
    SIZE(R.string.sort_size, R.string.asc_size, R.string.desc_size),
    TYPE(R.string.sort_type, R.string.asc_name, R.string.desc_name),
}

data class SortRule(val by: SortBy, val asc: Boolean)

/** Serialized as "DATE:d,NAME:a". */
fun List<SortRule>.encode(): String = joinToString(",") { "${it.by.name}:${if (it.asc) "a" else "d"}" }

fun decodeSort(s: String?): List<SortRule>? = s?.split(',')?.mapNotNull { part ->
    val by = SortBy.entries.firstOrNull { it.name == part.substringBefore(':') } ?: return@mapNotNull null
    SortRule(by, part.substringAfter(':', "a") != "d")
}?.distinctBy { it.by }?.takeIf { it.isNotEmpty() }

data class Settings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoled: Boolean = false,
    val dynamicColor: Boolean = false,
    val accent: Long = 0xFFE0400A,
    val showHidden: Boolean = false,
    val foldersFirst: Boolean = true,
    val sortChain: List<SortRule> = listOf(SortRule(SortBy.NAME, true)),
    /** Folder path -> its own sort chain, overriding [sortChain]. */
    val folderSorts: Map<String, List<SortRule>> = emptyMap(),
    val gridView: Boolean = false,
    val thumbnails: Boolean = true,
    val confirmDelete: Boolean = true,
    val compactRows: Boolean = false,
    val bookmarks: List<String> = emptyList(),
    val trashEnabled: Boolean = true,
    /** Days to keep trashed items; 0 = keep until emptied by hand. */
    val trashDays: Int = 30,
    /** Where "Save locally" puts network files; empty = Download. */
    val saveLocalDir: String = "",
    /** Look for a new PFM release on GitHub when the app opens (at most hourly). */
    val autoUpdateCheck: Boolean = true,
    /** "" = follow the phone, otherwise a language tag like "it". */
    val language: String = "",
    val iconStyle: IconStyle = IconStyle.DETAILED,
    /** Folder path -> ARGB colour tag. */
    val folderColors: Map<String, Long> = emptyMap(),
    val homeOrder: List<HomeSection> = HomeSection.entries,
    val homeHidden: Set<HomeSection> = emptySet(),
    val categoryOrder: List<Category> = Category.entries,
    val motion: MotionLevel = MotionLevel.NORMAL,
    /** Switch the launcher icon to the accent colour. */
    val iconFollowsAccent: Boolean = true,
    /** Long-press on Home enters rearrange mode. */
    val longPressEdit: Boolean = true,
    /** How long a long-press on Home takes, in ms. */
    val longPressMs: Int = 500,
    val selActions: List<SelAction> = SelAction.entries,
    val buttonStyle: ButtonStyle = ButtonStyle.BOTH,
    /** Recent files on Home: picture thumbnails (else type icons), tile size in dp, how many. */
    val recentThumbs: Boolean = true,
    val recentSize: Int = 112,
    val recentCount: Int = 12,
    /** How many files the full Recent list shows. */
    val recentAll: Int = 500,
    val iconSize: IconSize = IconSize.MEDIUM,
    val gestures: Map<GestureTrigger, GestureAction> = DefaultGestures,
    val gestureSensitivity: GestureSensitivity = GestureSensitivity.MEDIUM,
    val homeGestures: Map<GestureTrigger, GestureAction> = DefaultHomeGestures,
    val homeGestureSensitivity: GestureSensitivity = GestureSensitivity.MEDIUM,
    val gestureBack: GestureBack = GestureBack.OPPOSITE,
    /** Show the time of the last change next to the date in lists. */
    val showTime: Boolean = false,
    /** Going back, per gesture (keyed by [gestureKey]); [gestureBack] when not set. */
    val gestureBacks: Map<String, GestureBack> = emptyMap(),
    /** Swipes on the Browse tab. */
    val browseSensitivity: GestureSensitivity = GestureSensitivity.MEDIUM,
    /** Swipe-to-select after a long-press (and sideways sweeps while selecting). */
    val dragSelect: Boolean = true,
    val dragSelectSensitivity: GestureSensitivity = GestureSensitivity.MEDIUM,
    /** Swipe a file in a list to run an action (null = nothing). */
    val fileSwipeLeft: FileAction? = FileAction.SHARE,
    val fileSwipeRight: FileAction? = null,
    /** Long-press on a file: select (and drag to select more) by default. */
    val fileLongPress: FileAction? = FileAction.SELECT,
    val fileSwipeSensitivity: GestureSensitivity = GestureSensitivity.MEDIUM,
    /** Folder or file opened by an "open a folder or file" gesture, keyed by [gestureKey]. */
    val gestureTargets: Map<String, String> = emptyMap(),
    val topBar: List<TopItem> = TopItem.entries,
    val dateStyle: DateStyle = DateStyle.SYSTEM,
    val timeFormat: TimeFormat = TimeFormat.SYSTEM,
    /** Folder rows show the total size of everything inside and how many files and folders sit directly in it. */
    val folderInfo: Boolean = true,
    val typeLabel: TypeLabel = TypeLabel.LINE,
    /** Order of the row details, and where each one goes. */
    val rowDetails: List<RowDetail> = RowDetail.entries,
    val detailPlaces: Map<RowDetail, DetailPlace> = DefaultDetailPlaces,
    /** The first-run setup and tour has been finished or skipped. */
    val onboarded: Boolean = false,
) {
    fun backFor(t: GestureTrigger, home: Boolean): GestureBack = gestureBacks[gestureKey(t, home)] ?: gestureBack

    fun sortFor(path: String): List<SortRule> =
        folderSorts[path] ?: when (path) {
            "#recent" -> listOf(SortRule(SortBy.DATE, false))
            "#cleanup" -> listOf(SortRule(SortBy.SIZE, false))
            else -> sortChain
        }
}

/**
 * Tiny SharedPreferences-backed settings store (no DataStore dependency).
 * Writes are committed synchronously so nothing is lost if ColorOS kills the app right after a change.
 */
class SettingsStore private constructor(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<Settings> = _state.asStateFlow()

    private fun load(): Settings {
        val d = Settings()
        // Migrate the v0.1 single sort setting.
        val legacy = prefs.getString("sortBy", null)?.let { name ->
            SortBy.entries.firstOrNull { it.name == name }?.let { listOf(SortRule(it, prefs.getBoolean("sortAsc", true))) }
        }
        return Settings(
            themeMode = enumOr(prefs.getString("themeMode", null), d.themeMode),
            amoled = prefs.getBoolean("amoled", d.amoled),
            dynamicColor = prefs.getBoolean("dynamicColor2", d.dynamicColor),
            accent = prefs.getLong("accent2", d.accent),
            showHidden = prefs.getBoolean("showHidden", d.showHidden),
            foldersFirst = prefs.getBoolean("foldersFirst", d.foldersFirst),
            sortChain = decodeSort(prefs.getString("sortChain", null)) ?: legacy ?: d.sortChain,
            folderSorts = prefs.getString("folderSorts", null)?.split('\n')?.mapNotNull { line ->
                val path = line.substringBefore('\t')
                decodeSort(line.substringAfter('\t', ""))?.let { path to it }
            }?.toMap() ?: d.folderSorts,
            gridView = prefs.getBoolean("gridView", d.gridView),
            thumbnails = prefs.getBoolean("thumbnails", d.thumbnails),
            confirmDelete = prefs.getBoolean("confirmDelete", d.confirmDelete),
            compactRows = prefs.getBoolean("compactRows", d.compactRows),
            bookmarks = prefs.getString("bookmarks", null)
                ?.split('\n')?.filter { it.isNotBlank() } ?: d.bookmarks,
            trashEnabled = prefs.getBoolean("trashEnabled", d.trashEnabled),
            trashDays = prefs.getInt("trashDays", d.trashDays),
            saveLocalDir = prefs.getString("saveLocalDir", null) ?: d.saveLocalDir,
            autoUpdateCheck = prefs.getBoolean("autoUpdateCheck", d.autoUpdateCheck),
            language = prefs.getString("language", d.language) ?: "",
            iconStyle = enumOr(prefs.getString("iconStyle", null), d.iconStyle),
            folderColors = prefs.getString("folderColors", null)?.split('\n')?.mapNotNull { line ->
                val path = line.substringBefore('\t')
                line.substringAfter('\t', "").toLongOrNull(16)?.let { path to it }
            }?.toMap() ?: d.folderColors,
            homeOrder = decodeHome(prefs.getString("homeOrder", null)),
            homeHidden = prefs.getString("homeHidden", null)?.split(',')
                ?.mapNotNull { n -> HomeSection.entries.firstOrNull { it.name == n } }?.toSet() ?: d.homeHidden,
            categoryOrder = prefs.getString("categoryOrder", null).let { str ->
                val known = str?.split(',')?.mapNotNull { n -> Category.entries.firstOrNull { it.name == n } }?.distinct().orEmpty()
                known + Category.entries.filter { it !in known }
            },
            motion = prefs.getString("motion", null)?.let { enumOr(it, d.motion) }
                ?: if (prefs.getBoolean("animations", true)) d.motion else MotionLevel.OFF,
            iconFollowsAccent = prefs.getBoolean("iconFollowsAccent", d.iconFollowsAccent),
            longPressEdit = prefs.getBoolean("longPressEdit", d.longPressEdit),
            longPressMs = prefs.getInt("longPressMs", d.longPressMs),
            selActions = prefs.getString("selActions", null).let { str ->
                val known = str?.split(',')?.mapNotNull { n -> SelAction.entries.firstOrNull { it.name == n } }?.distinct().orEmpty()
                if (known.isEmpty()) d.selActions else {
                    // New actions go first in the ⋮ menu (right after the divider).
                    val missing = SelAction.entries.filter { it !in known }
                    val cut = known.indexOf(SelAction.DIVIDER).let { if (it < 0) known.size else it + 1 }
                    known.take(cut) + missing + known.drop(cut)
                }
            },
            buttonStyle = enumOr(prefs.getString("buttonStyle", null), d.buttonStyle),
            recentThumbs = prefs.getBoolean("recentThumbs", d.recentThumbs),
            recentSize = prefs.getInt("recentSize", d.recentSize),
            recentCount = prefs.getInt("recentCount", d.recentCount),
            recentAll = prefs.getInt("recentAll", d.recentAll),
            iconSize = enumOr(prefs.getString("iconSize", null), d.iconSize),
            gestureSensitivity = enumOr(prefs.getString("gestureSensitivity", null), d.gestureSensitivity),
            gestures = d.gestures + parseGestures(prefs.getString("gestures", null)),
            homeGestures = d.homeGestures + parseGestures(prefs.getString("homeGestures", null)).filterValues { it.onHome },
            dragSelect = prefs.getBoolean("dragSelect", d.dragSelect),
            homeGestureSensitivity = enumOr(prefs.getString("homeGestureSensitivity", null), d.homeGestureSensitivity),
            gestureBack = enumOr(prefs.getString("gestureBack", null), d.gestureBack),
            showTime = prefs.getBoolean("showTime", d.showTime),
            gestureBacks = prefs.getString("gestureBacks", null).orEmpty().lines().mapNotNull { l ->
                val k = l.substringBefore('\t', ""); val v = GestureBack.entries.firstOrNull { it.name == l.substringAfter('\t', "") }
                if (k.isEmpty() || v == null) null else k to v
            }.toMap(),
            browseSensitivity = enumOr(prefs.getString("browseSensitivity", null), d.browseSensitivity),
            gestureTargets = prefs.getString("gestureTargets", null).orEmpty().lines().mapNotNull { l ->
                val k = l.substringBefore('\t', ""); val v = l.substringAfter('\t', "")
                if (k.isEmpty() || v.isEmpty()) null else k to v
            }.toMap(),
            // "fileSwipe" was an on/off switch for both swipes; where it was off, they now do nothing.
            fileSwipeLeft = prefs.getString("fileSwipeLeft", null).let { v -> if (!prefs.getBoolean("fileSwipe", true)) null else if (v == null) d.fileSwipeLeft else FileAction.entries.firstOrNull { it.name == v } },
            fileSwipeRight = prefs.getString("fileSwipeRight", null).let { v -> if (!prefs.getBoolean("fileSwipe", true)) null else if (v == null) d.fileSwipeRight else FileAction.entries.firstOrNull { it.name == v } },
            fileLongPress = prefs.getString("fileLongPress", null).let { v -> if (v == null) d.fileLongPress else FileAction.entries.firstOrNull { it.name == v } },
            fileSwipeSensitivity = enumOr(prefs.getString("fileSwipeSensitivity", null), d.fileSwipeSensitivity),
            dragSelectSensitivity = enumOr(prefs.getString("dragSelectSensitivity", null), d.dragSelectSensitivity),
            topBar = decodeTop(prefs.getString("topBar", null)),
            dateStyle = enumOr(prefs.getString("dateStyle", null), d.dateStyle),
            timeFormat = enumOr(prefs.getString("timeFormat", null), d.timeFormat),
            folderInfo = prefs.getBoolean("folderInfo", d.folderInfo),
            typeLabel = enumOr(prefs.getString("typeLabel", null), d.typeLabel),
            rowDetails = prefs.getString("rowDetails2", null).orEmpty().split(',').mapNotNull { p ->
                RowDetail.entries.firstOrNull { it.name == p.substringBefore(':') }
            }.distinct().let { k -> k + RowDetail.entries.filter { it !in k } },
            detailPlaces = d.detailPlaces + prefs.getString("rowDetails2", null).orEmpty().split(',').mapNotNull { p ->
                val r = RowDetail.entries.firstOrNull { it.name == p.substringBefore(':') }
                val pl = DetailPlace.entries.firstOrNull { it.name == p.substringAfter(':', "") }
                if (r == null || pl == null) null else r to pl
            }.toMap(),
            // Installs from before the setup existed already have saved settings: they skip it (it can be replayed from Settings).
            onboarded = prefs.getBoolean("onboarded", prefs.contains("themeMode")),
        )
    }

    @Synchronized
    fun update(transform: (Settings) -> Settings) {
        val s = transform(_state.value)
        if (s == _state.value) return
        _state.value = s
        prefs.edit()
            .putString("themeMode", s.themeMode.name)
            .putBoolean("amoled", s.amoled)
            .putBoolean("dynamicColor2", s.dynamicColor)
            .putLong("accent2", s.accent)
            .putBoolean("showHidden", s.showHidden)
            .putBoolean("foldersFirst", s.foldersFirst)
            .putString("sortChain", s.sortChain.encode())
            .putString("folderSorts", s.folderSorts.entries.joinToString("\n") { "${it.key}\t${it.value.encode()}" })
            .putBoolean("gridView", s.gridView)
            .putBoolean("thumbnails", s.thumbnails)
            .putBoolean("confirmDelete", s.confirmDelete)
            .putBoolean("compactRows", s.compactRows)
            .putString("bookmarks", s.bookmarks.joinToString("\n"))
            .putBoolean("trashEnabled", s.trashEnabled)
            .putInt("trashDays", s.trashDays)
            .putString("saveLocalDir", s.saveLocalDir)
            .putBoolean("autoUpdateCheck", s.autoUpdateCheck)
            .putString("language", s.language)
            .putString("iconStyle", s.iconStyle.name)
            .putString("homeOrder", s.homeOrder.joinToString(",") { it.name })
            .putString("homeHidden", s.homeHidden.joinToString(",") { it.name })
            .putString("categoryOrder", s.categoryOrder.joinToString(",") { it.name })
            .putString("motion", s.motion.name)
            .putBoolean("iconFollowsAccent", s.iconFollowsAccent)
            .putBoolean("longPressEdit", s.longPressEdit)
            .putInt("longPressMs", s.longPressMs)
            .putString("selActions", s.selActions.joinToString(",") { it.name })
            .putString("buttonStyle", s.buttonStyle.name)
            .putBoolean("recentThumbs", s.recentThumbs)
            .putInt("recentSize", s.recentSize)
            .putInt("recentCount", s.recentCount)
            .putInt("recentAll", s.recentAll)
            .putString("iconSize", s.iconSize.name)
            .putString("gestureSensitivity", s.gestureSensitivity.name)
            .putString("gestures", s.gestures.entries.joinToString(",") { "${it.key.name}:${it.value.name}" })
            .putString("homeGestures", s.homeGestures.entries.joinToString(",") { "${it.key.name}:${it.value.name}" })
            .putBoolean("dragSelect", s.dragSelect)
            .remove("fileSwipe")
            .putString("homeGestureSensitivity", s.homeGestureSensitivity.name)
            .putString("gestureBack", s.gestureBack.name)
            .putBoolean("showTime", s.showTime)
            .putString("gestureBacks", s.gestureBacks.entries.joinToString("\n") { "${it.key}\t${it.value.name}" })
            .putString("browseSensitivity", s.browseSensitivity.name)
            .putString("gestureTargets", s.gestureTargets.entries.joinToString("\n") { "${it.key}\t${it.value}" })
            .putString("fileSwipeLeft", s.fileSwipeLeft?.name ?: "NONE")
            .putString("fileSwipeRight", s.fileSwipeRight?.name ?: "NONE")
            .putString("fileLongPress", s.fileLongPress?.name ?: "NONE")
            .putString("fileSwipeSensitivity", s.fileSwipeSensitivity.name)
            .putString("dragSelectSensitivity", s.dragSelectSensitivity.name)
            .putString("folderColors", s.folderColors.entries.joinToString("\n") { "${it.key}\t${it.value.toString(16)}" })
            .putString("topBar", s.topBar.joinToString(",") { it.name })
            .putString("dateStyle", s.dateStyle.name)
            .putString("timeFormat", s.timeFormat.name)
            .putBoolean("folderInfo", s.folderInfo)
            .putString("typeLabel", s.typeLabel.name)
            .putString("rowDetails2", s.rowDetails.joinToString(",") { "${it.name}:${(s.detailPlaces[it] ?: DetailPlace.OFF).name}" })
            .putBoolean("onboarded", s.onboarded)
            .remove("sortBy").remove("sortAsc")
            .commit()
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, default: T): T =
        name?.let { n -> enumValues<T>().firstOrNull { it.name == n } } ?: default

    companion object {
        @Volatile private var instance: SettingsStore? = null
        fun get(context: Context): SettingsStore =
            instance ?: synchronized(this) {
                instance ?: SettingsStore(context.applicationContext).also { instance = it }
            }
    }
}

private fun parseGestures(raw: String?): Map<GestureTrigger, GestureAction> =
    raw?.split(',')?.mapNotNull { pair ->
        val t = GestureTrigger.entries.firstOrNull { it.name == pair.substringBefore(':') } ?: return@mapNotNull null
        val a = GestureAction.entries.firstOrNull { it.name == pair.substringAfter(':') } ?: return@mapNotNull null
        t to a
    }?.toMap() ?: emptyMap()

/** Key for a gesture's target: Home gestures and the others are separate (Browse-tab ones are shared). */
fun gestureKey(t: GestureTrigger, home: Boolean): String = if (home && !t.onBrowseTab) "H:${t.name}" else t.name

/** Actions that take you somewhere, so a gesture can take you back. */
val GestureAction.opens: Boolean get() = this in setOf(
    GestureAction.SEARCH, GestureAction.HOME, GestureAction.BROWSE, GestureAction.NEXT_TAB, GestureAction.PREV_TAB,
    GestureAction.TRASH, GestureAction.OPEN_PATH, GestureAction.MENU, GestureAction.SETTINGS,
)
