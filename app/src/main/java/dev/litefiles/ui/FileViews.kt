package dev.litefiles.ui

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.litefiles.data.FileItem
import dev.litefiles.data.FileKind
import dev.litefiles.data.FileOps
import dev.litefiles.data.Thumbnails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun iconFor(kind: FileKind): ImageVector = when (kind) {
    FileKind.FOLDER -> Icons.Filled.Folder
    FileKind.IMAGE -> Icons.Outlined.Image
    FileKind.VIDEO -> Icons.Outlined.Movie
    FileKind.AUDIO -> Icons.Outlined.MusicNote
    FileKind.PDF -> Icons.Outlined.PictureAsPdf
    FileKind.ARCHIVE -> Icons.Outlined.FolderZip
    FileKind.APK -> Icons.Outlined.Android
    FileKind.TEXT -> Icons.Outlined.Description
    FileKind.DOC -> Icons.AutoMirrored.Outlined.Article
    FileKind.OTHER -> Icons.AutoMirrored.Outlined.InsertDriveFile
}

private fun tintFor(kind: FileKind): Color? = when (kind) {
    FileKind.IMAGE -> Color(0xFF43A047)
    FileKind.VIDEO -> Color(0xFFE53935)
    FileKind.AUDIO -> Color(0xFF8E24AA)
    FileKind.PDF -> Color(0xFFD84315)
    FileKind.ARCHIVE -> Color(0xFF6D4C41)
    FileKind.APK -> Color(0xFF7CB342)
    FileKind.DOC -> Color(0xFF1E88E5)
    else -> null
}

@Composable
fun rememberThumbnail(item: FileItem, px: Int, enabled: Boolean): Bitmap? {
    val kind = FileOps.kindOf(item)
    val thumb: Bitmap? by produceState(
        initialValue = if (enabled) Thumbnails.cached(item.file) else null,
        item.path, item.lastModified, enabled,
    ) {
        if (enabled && (kind == FileKind.IMAGE || kind == FileKind.VIDEO) && value == null) {
            value = withContext(Dispatchers.IO) { Thumbnails.load(item.file, kind, px) }
        }
    }
    return thumb
}

fun kindIcon(item: FileItem): ImageVector = iconFor(FileOps.kindOf(item))
fun kindTint(item: FileItem): Color? = tintFor(FileOps.kindOf(item))

@Composable
fun FileIcon(item: FileItem, size: Dp, thumbnails: Boolean, selected: Boolean) {
    val kind = FileOps.kindOf(item)
    val shape = RoundedCornerShape(size / 4)
    val px = with(LocalDensity.current) { size.roundToPx() } * 2
    val thumb = rememberThumbnail(item, px, thumbnails)
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(size).clip(shape).background(
            if (kind == FileKind.FOLDER) scheme.primaryContainer else scheme.surfaceContainerHighest
        ),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = thumb
        if (bmp != null) {
            Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(
                iconFor(kind), null, Modifier.size(size * 0.55f),
                tint = if (kind == FileKind.FOLDER) scheme.primary else tintFor(kind) ?: scheme.onSurfaceVariant,
            )
        }
        if (selected) {
            Box(Modifier.fillMaxSize().background(scheme.primary.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.CheckCircle, null, Modifier.size(size * 0.55f), tint = scheme.onPrimary)
            }
        }
    }
}

fun subtitle(item: FileItem): String =
    if (item.isDir) "${plural(item.childCount, "item")} · ${formatDate(item.lastModified)}"
    else "${formatSize(item.size)} · ${formatDate(item.lastModified)}"

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileRow(
    item: FileItem,
    selected: Boolean,
    compact: Boolean,
    thumbnails: Boolean,
    extraLine: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) scheme.secondaryContainer else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = if (compact) 6.dp else 10.dp)
            .alpha(if (item.hidden) 0.6f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FileIcon(item, if (compact) 36.dp else 44.dp, thumbnails, selected)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Text(
                subtitle(item), style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant, maxLines = 1,
            )
            if (extraLine != null) Text(
                extraLine, style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.StartEllipsis,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileCell(
    item: FileItem,
    selected: Boolean,
    thumbnails: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .padding(4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) scheme.secondaryContainer else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(8.dp)
            .alpha(if (item.hidden) 0.6f else 1f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            FileIcon(item, 72.dp, thumbnails, selected)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            item.name, style = MaterialTheme.typography.bodySmall, maxLines = 2,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
    }
}
