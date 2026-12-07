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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        state.roots.forEach { r ->
            Column(Modifier.fillMaxWidth().clickable { onRoot(r.dir) }.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Caption(r.label, Modifier.weight(1f))
                    if (r.total > 0) Caption(stringResource(R.string.storage_free, formatSize(r.free)))
                }
                if (r.total > 0) {
                    Text(
                        stringResource(R.string.storage_used, formatSize(r.total - r.free), formatSize(r.total)),
                        style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 4.dp),
                    )
                    Gap(10.dp)
                    val used = (1f - r.free.toFloat() / r.total).coerceIn(0f, 1f)
                    Box(Modifier.fillMaxWidth().height(6.dp).background(scheme.outlineVariant)) {
                        Box(Modifier.fillMaxWidth(used).fillMaxHeight().background(scheme.primary))
                    }
                }
            }
            Rule()
        }

        Caption(stringResource(R.string.section_categories), Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp))
        Category.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth()) {
                pair.forEach { c ->
                    Row(
                        Modifier.weight(1f).clickable { onCategory(c) }.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryIcon(c)
                        HSpace(12.dp)
                        Text(stringResource(c.label), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Hairline()
        }

        if (state.recents.isNotEmpty()) {
            Caption(stringResource(R.string.section_recent), Modifier.padding(start = 20.dp, top = 24.dp, bottom = 10.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.recents, key = { it.path }) { item ->
                    RecentTile(item, item.path in state.selection, thumbnails, { onRecent(item) }, { onRecentLongPress(item) })
                }
            }
        }

        if (bookmarks.isNotEmpty()) {
            Caption(stringResource(R.string.section_bookmarks), Modifier.padding(start = 20.dp, top = 24.dp, bottom = 4.dp))
            bookmarks.forEach { p ->
                Row(
                    Modifier.fillMaxWidth().clickable { onBookmark(p) }.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KindIcon(FileKind.FOLDER, LocalFolderColors.current[p]?.let { Color(it) } ?: scheme.onBackground, 36.dp)
                    HSpace(12.dp)
                    Column(Modifier.weight(1f)) {
                        Text(File(p).name.ifEmpty { "/" }, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                        Text(p, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.StartEllipsis)
                    }
                }
                Hairline()
            }
        }

        if (trashDays != null) {
            Gap(24.dp)
            Rule()
            ListRow(
                stringResource(R.string.trash),
                if (trashDays > 0) stringResource(R.string.trash_auto, trashDays) else stringResource(R.string.trash_never),
                onClick = onTrash,
            ) { Text("→", style = MaterialTheme.typography.titleLarge) }
        }
        Gap(24.dp)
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
