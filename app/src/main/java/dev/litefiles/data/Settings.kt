package dev.litefiles.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class SortBy(val label: String, val ascLabel: String, val descLabel: String) {
    NAME("Name", "A to Z", "Z to A"),
    DATE("Date modified", "Oldest first", "Newest first"),
    SIZE("Size", "Smallest first", "Largest first"),
    TYPE("Type", "A to Z", "Z to A"),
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
    val dynamicColor: Boolean = true,
    val accent: Long = 0xFF1E5BD8,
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
) {
    fun sortFor(path: String): List<SortRule> = folderSorts[path] ?: sortChain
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
            dynamicColor = prefs.getBoolean("dynamicColor", d.dynamicColor),
            accent = prefs.getLong("accent", d.accent),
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
            .putBoolean("dynamicColor", s.dynamicColor)
            .putLong("accent", s.accent)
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
