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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import dev.litefiles.data.Settings
import dev.litefiles.data.ThemeMode
import dev.litefiles.ui.theme.AccentChoices

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(s: Settings, update: ((Settings) -> Settings) -> Unit, onSetDefault: () -> Unit, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        val ctx = LocalContext.current
        val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState())) {
            Section("Appearance")
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Theme", style = MaterialTheme.typography.bodyLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    ThemeMode.entries.forEachIndexed { i, m ->
                        SegmentedButton(
                            selected = s.themeMode == m,
                            onClick = { update { it.copy(themeMode = m) } },
                            shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                        ) { Text(m.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    }
                }
            }
            Toggle("Pure black dark theme", "Saves battery on OLED screens", s.amoled) { v -> update { it.copy(amoled = v) } }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Toggle("Use wallpaper colors", "Material You colors from your wallpaper", s.dynamicColor) { v -> update { it.copy(dynamicColor = v) } }
            }
            if (!s.dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text("Accent color", style = MaterialTheme.typography.bodyLarge)
                    FlowRow(
                        Modifier.padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AccentChoices.forEach { c ->
                            val color = Color(c)
                            Box(
                                Modifier.size(40.dp).clip(CircleShape).background(color)
                                    .border(if (s.accent == c) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    .clickable { update { it.copy(accent = c) } },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (s.accent == c) Icon(
                                    Icons.Filled.Check, null,
                                    tint = if (color.luminance() > 0.5f) Color.Black else Color.White,
                                )
                            }
                        }
                    }
                }
            }
            Toggle("Compact rows", "Fit more files on screen", s.compactRows) { v -> update { it.copy(compactRows = v) } }
            Toggle("Grid view", "Show files as a grid instead of a list", s.gridView) { v -> update { it.copy(gridView = v) } }
            Toggle("Thumbnails", "Previews for photos and videos", s.thumbnails) { v -> update { it.copy(thumbnails = v) } }

            Section("Files")
            Toggle("Show hidden files", "Files and folders starting with a dot", s.showHidden) { v -> update { it.copy(showHidden = v) } }
            Toggle("Folders first", null, s.foldersFirst) { v -> update { it.copy(foldersFirst = v) } }
            Toggle("Confirm before deleting", null, s.confirmDelete) { v -> update { it.copy(confirmDelete = v) } }
            Toggle("Use trash", "Deleted files go to Trash first, so you can restore them", s.trashEnabled) { v -> update { it.copy(trashEnabled = v) } }
            if (s.trashEnabled) Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Empty trash automatically after", style = MaterialTheme.typography.bodyLarge)
                val opts = listOf(7 to "7 days", 14 to "14 days", 30 to "30 days", 90 to "90 days", 0 to "Never")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    opts.forEachIndexed { i, (d, label) ->
                        SegmentedButton(
                            selected = s.trashDays == d,
                            onClick = { update { it.copy(trashDays = d) } },
                            shape = SegmentedButtonDefaults.itemShape(i, opts.size),
                            icon = {},
                        ) { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }

            Section("Default app")
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onSetDefault).padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Column {
                    Text("Make Lite Files the default", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Opens a folder so you can pick Lite Files and tap \"Always\". It then handles folder links, " +
                            "\"View downloads\" and zip files. ColorOS keeps its own Files app; you can hide or disable it in its app info.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Section("About")
            Text(
                "Lite Files $version\nNo ads, no trackers, no internet permission.",
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title, Modifier.padding(start = 16.dp, top = 24.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun Toggle(title: String, sub: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
