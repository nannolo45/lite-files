package dev.litefiles.ui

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
import dev.litefiles.data.FileKind
import dev.litefiles.data.IconStyle
import dev.litefiles.data.HomeSection
import dev.litefiles.data.MotionLevel
import dev.litefiles.data.Settings
import dev.litefiles.data.ThemeMode
import dev.litefiles.ui.theme.AccentChoices

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    s: Settings,
    update: ((Settings) -> Settings) -> Unit,
    onSetDefault: () -> Unit,
    onLanguage: (String) -> Unit,
    onBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())) {
        Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SquareIcon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onClick = onBack)
        }
        Text(stringResource(R.string.nav_settings), style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(horizontal = 20.dp))
        Gap(16.dp)
        Rule()

        Section(stringResource(R.string.sec_appearance))
        Choice(
            stringResource(R.string.theme),
            listOf(ThemeMode.SYSTEM to R.string.theme_system, ThemeMode.LIGHT to R.string.theme_light, ThemeMode.DARK to R.string.theme_dark),
            s.themeMode,
        ) { m -> update { it.copy(themeMode = m) } }
        Hairline()
        Toggle(stringResource(R.string.amoled), stringResource(R.string.amoled_sub), s.amoled) { v -> update { it.copy(amoled = v) } }
        if (!s.dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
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
            stringResource(R.string.icons),
            IconStyle.entries.map { it to it.label },
            s.iconStyle,
        ) { v -> update { it.copy(iconStyle = v) } }
        Row(Modifier.padding(start = 20.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(FileKind.FOLDER, FileKind.IMAGE, FileKind.VIDEO, FileKind.AUDIO, FileKind.PDF, FileKind.ARCHIVE, FileKind.APK, FileKind.DOC)
                .forEach { k -> KindIcon(k, kindColor(k), 32.dp, s.iconStyle) }
        }
        Hairline()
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
        Toggle(stringResource(R.string.grid_view), stringResource(R.string.grid_view_sub), s.gridView) { v -> update { it.copy(gridView = v) } }
        Toggle(stringResource(R.string.thumbs), stringResource(R.string.thumbs_sub), s.thumbnails) { v -> update { it.copy(thumbnails = v) } }

        Section(stringResource(R.string.sec_home))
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

        Section(stringResource(R.string.sec_language))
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

        Section(stringResource(R.string.sec_files))
        Toggle(stringResource(R.string.show_hidden), stringResource(R.string.show_hidden_sub), s.showHidden) { v -> update { it.copy(showHidden = v) } }
        Toggle(stringResource(R.string.folders_first), null, s.foldersFirst) { v -> update { it.copy(foldersFirst = v) } }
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

        Section(stringResource(R.string.sec_default))
        ListRow(stringResource(R.string.make_default), stringResource(R.string.make_default_sub), onClick = onSetDefault) {
            Text("→", style = MaterialTheme.typography.titleLarge)
        }
        Hairline()

        Section(stringResource(R.string.sec_about))
        Text(
            "Lite Files $version\n" + stringResource(R.string.about_body),
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Gap(32.dp)
    }
}

@Composable
private fun Section(title: String) {
    Caption(title, Modifier.padding(start = 20.dp, top = 28.dp, bottom = 4.dp), color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Toggle(title: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListRow(title, sub, onClick = { onChange(!checked) }) { SquareCheck(checked) }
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
    Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            options.forEach { (value, _) ->
                TextAction(labelFor(value), selected = value == selected) { onPick(value) }
            }
        }
    }
}
