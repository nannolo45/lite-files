package dev.litefiles.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.litefiles.data.Category
import dev.litefiles.data.FileItem
import java.io.File

private fun categoryIcon(c: Category): Pair<ImageVector, Color> = when (c) {
    Category.IMAGES -> Icons.Outlined.Image to Color(0xFF43A047)
    Category.VIDEOS -> Icons.Outlined.Movie to Color(0xFFE53935)
    Category.AUDIO -> Icons.Outlined.MusicNote to Color(0xFF8E24AA)
    Category.DOCS -> Icons.Outlined.Description to Color(0xFF1E88E5)
    Category.DOWNLOADS -> Icons.Outlined.Download to Color(0xFF00897B)
    Category.ARCHIVES -> Icons.Outlined.FolderZip to Color(0xFF8D6E63)
    Category.APKS -> Icons.Outlined.Android to Color(0xFF7CB342)
    Category.LARGE -> Icons.Outlined.BarChart to Color(0xFFEF6C00)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeContent(
    state: UiState,
    thumbnails: Boolean,
    bookmarks: List<String>,
    onRoot: (File) -> Unit,
    onCategory: (Category) -> Unit,
    onRecent: (FileItem) -> Unit,
    onRecentLongPress: (FileItem) -> Unit,
    onBookmark: (String) -> Unit,
    trashDays: Int?,
    onTrash: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        state.roots.forEach { r ->
            Surface(
                color = scheme.primary, contentColor = scheme.onPrimary, shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(20.dp)).clickable { onRoot(r.dir) },
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(r.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        if (r.total > 0) Text("${formatSize(r.free)} free", style = MaterialTheme.typography.bodySmall)
                    }
                    if (r.total > 0) {
                        Text(
                            "${formatSize(r.total - r.free)} / ${formatSize(r.total)}",
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { (1f - r.free.toFloat() / r.total).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = scheme.onPrimary, trackColor = scheme.onPrimary.copy(alpha = 0.3f),
                            drawStopIndicator = {},
                        )
                    }
                }
            }
        }

        FlowRow(
            Modifier.fillMaxWidth().padding(top = 16.dp),
            maxItemsInEachRow = 4,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Category.entries.forEach { c ->
                val (icon, tint) = categoryIcon(c)
                Column(
                    Modifier.weight(1f).height(80.dp).clip(RoundedCornerShape(16.dp))
                        .background(scheme.surfaceContainerHigh).clickable { onCategory(c) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(icon, null, tint = tint)
                    Spacer(Modifier.height(6.dp))
                    Text(c.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if (state.recents.isNotEmpty()) {
            SectionTitle("Recent")
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.recents, key = { it.path }) { item ->
                    RecentTile(item, item.path in state.selection, thumbnails, { onRecent(item) }, { onRecentLongPress(item) })
                }
            }
        }

        TrashRow(trashDays, onTrash)

        if (bookmarks.isNotEmpty()) {
            SectionTitle("Bookmarks")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                bookmarks.forEach { p ->
                    AssistChip(
                        onClick = { onBookmark(p) },
                        label = { Text(File(p).name.ifEmpty { "/" }) },
                        leadingIcon = { Icon(Icons.Outlined.Folder, null, Modifier.size(18.dp)) },
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, Modifier.padding(top = 20.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentTile(item: FileItem, selected: Boolean, thumbnails: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val px = with(LocalDensity.current) { 104.dp.roundToPx() }
    val thumb = rememberThumbnail(item, px, thumbnails)
    Column(Modifier.width(104.dp).combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Box(
            Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(8.dp)).background(scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            if (thumb != null) {
                Image(thumb.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(kindIcon(item), null, Modifier.size(32.dp), tint = kindTint(item) ?: scheme.onSurfaceVariant)
                    if (item.extension.isNotEmpty()) Text(
                        item.extension.uppercase().take(5), style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            if (selected) Box(
                Modifier.fillMaxSize().background(scheme.primary.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.CheckCircle, null, Modifier.size(32.dp), tint = scheme.onPrimary) }
        }
        Text(
            item.name, style = MaterialTheme.typography.bodySmall, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            "${item.file.parentFile?.name ?: ""} · ${formatDate(item.lastModified)}",
            style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TrashRow(days: Int?, onClick: () -> Unit) {
    if (days == null) return
    Row(
        Modifier.fillMaxWidth().padding(top = 20.dp).clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Delete, null)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Trash", style = MaterialTheme.typography.bodyLarge)
            Text(
                if (days > 0) "Items are deleted for good after $days days" else "Items stay until you empty it",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
