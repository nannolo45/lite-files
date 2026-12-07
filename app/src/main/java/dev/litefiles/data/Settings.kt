package dev.litefiles.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class SortBy { NAME, DATE, SIZE, TYPE }

data class Settings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoled: Boolean = false,
    val dynamicColor: Boolean = true,
    val accent: Long = 0xFF1E5BD8,
    val showHidden: Boolean = false,
    val foldersFirst: Boolean = true,
    val sortBy: SortBy = SortBy.NAME,
    val sortAsc: Boolean = true,
    val gridView: Boolean = false,
    val thumbnails: Boolean = true,
    val confirmDelete: Boolean = true,
    val compactRows: Boolean = false,
    val bookmarks: List<String> = emptyList(),
)

/** Tiny SharedPreferences-backed settings store (no DataStore dependency). */
class SettingsStore private constructor(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<Settings> = _state.asStateFlow()

    private fun load(): Settings {
        val d = Settings()
        return Settings(
            themeMode = enumOr(prefs.getString("themeMode", null), d.themeMode),
            amoled = prefs.getBoolean("amoled", d.amoled),
            dynamicColor = prefs.getBoolean("dynamicColor", d.dynamicColor),
            accent = prefs.getLong("accent", d.accent),
            showHidden = prefs.getBoolean("showHidden", d.showHidden),
            foldersFirst = prefs.getBoolean("foldersFirst", d.foldersFirst),
            sortBy = enumOr(prefs.getString("sortBy", null), d.sortBy),
            sortAsc = prefs.getBoolean("sortAsc", d.sortAsc),
            gridView = prefs.getBoolean("gridView", d.gridView),
            thumbnails = prefs.getBoolean("thumbnails", d.thumbnails),
            confirmDelete = prefs.getBoolean("confirmDelete", d.confirmDelete),
            compactRows = prefs.getBoolean("compactRows", d.compactRows),
            bookmarks = prefs.getString("bookmarks", null)
                ?.split('\n')?.filter { it.isNotBlank() } ?: d.bookmarks,
        )
    }

    fun update(transform: (Settings) -> Settings) {
        val s = transform(_state.value)
        _state.value = s
        prefs.edit()
            .putString("themeMode", s.themeMode.name)
            .putBoolean("amoled", s.amoled)
            .putBoolean("dynamicColor", s.dynamicColor)
            .putLong("accent", s.accent)
            .putBoolean("showHidden", s.showHidden)
            .putBoolean("foldersFirst", s.foldersFirst)
            .putString("sortBy", s.sortBy.name)
            .putBoolean("sortAsc", s.sortAsc)
            .putBoolean("gridView", s.gridView)
            .putBoolean("thumbnails", s.thumbnails)
            .putBoolean("confirmDelete", s.confirmDelete)
            .putBoolean("compactRows", s.compactRows)
            .putString("bookmarks", s.bookmarks.joinToString("\n"))
            .apply()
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
