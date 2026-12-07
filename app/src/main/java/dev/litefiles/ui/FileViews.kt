package dev.litefiles.ui

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.litefiles.R
import dev.litefiles.data.FileItem
import dev.litefiles.data.FileKind
import dev.litefiles.data.FileOps
import dev.litefiles.data.Thumbnails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One flat colour per kind; folders use the text colour. */
@Composable
fun kindColor(kind: FileKind): Color = when (kind) {
    FileKind.FOLDER -> MaterialTheme.colorScheme.onBackground
    FileKind.IMAGE -> Color(0xFF3C8A3C)
    FileKind.VIDEO -> Color(0xFFD7191C)
    FileKind.AUDIO -> Color(0xFF7A3DD8)
    FileKind.PDF -> Color(0xFFE0400A)
    FileKind.ARCHIVE -> Color(0xFFA0703C)
    FileKind.APK -> Color(0xFF7A9A28)
    FileKind.TEXT -> Color(0xFF8A8A8A)
    FileKind.DOC -> Color(0xFF1046D8)
    FileKind.OTHER -> Color(0xFF8A8A8A)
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

/** Short type tag: DIR, PDF, JPG… */
fun typeTag(item: FileItem): String = if (item.isDir) "DIR" else item.extension.uppercase().take(4).ifEmpty { "FILE" }

/** Square marker: a thumbnail when available, otherwise a small flat colour square. */
@Composable
fun FileMarker(item: FileItem, box: Dp, thumbnails: Boolean) {
    val px = with(LocalDensity.current) { box.roundToPx() } * 2
    val thumb = rememberThumbnail(item, px, thumbnails)
    Box(Modifier.size(box), contentAlignment = Alignment.Center) {
        if (thumb != null) Image(thumb.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Box(Modifier.size(10.dp).background(kindColor(FileOps.kindOf(item))))
    }
}

@Composable
fun metaLine(item: FileItem): String =
    if (item.isDir) stringResource(R.string.folder_label) + " · " + formatDate(item.lastModified)
    else typeTag(item) + " · " + formatDate(item.lastModified)

@Composable
fun sizeText(item: FileItem): String = if (item.isDir) item.childCount.toString() else formatSize(item.size)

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
    val fg = if (selected) scheme.background else scheme.onBackground
    val sub = if (selected) scheme.background.copy(alpha = 0.7f) else scheme.onSurfaceVariant
    Column(
        Modifier.fillMaxWidth()
            .background(if (selected) scheme.onBackground else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = if (compact) 6.dp else 9.dp)
                .alpha(if (item.hidden) 0.55f else 1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) Box(Modifier.size(if (compact) 28.dp else 36.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, null, Modifier.size(20.dp), tint = scheme.primary)
            } else FileMarker(item, if (compact) 28.dp else 36.dp, thumbnails)
            Box(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.name, color = fg, maxLines = 1, overflow = TextOverflow.MiddleEllipsis,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (item.isDir) FontWeight.Bold else FontWeight.Normal,
                )
                Text(extraLine ?: metaLine(item), style = MaterialTheme.typography.bodySmall, color = sub, maxLines = 1, overflow = TextOverflow.StartEllipsis)
            }
            Box(Modifier.width(12.dp))
            Text(
                sizeText(item), color = fg, maxLines = 1, textAlign = TextAlign.End,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            )
        }
        if (!selected) Hairline(Modifier.padding(start = 20.dp))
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
    val px = with(LocalDensity.current) { 120.dp.roundToPx() }
    val thumb = rememberThumbnail(item, px, thumbnails)
    Column(
        Modifier.padding(4.dp)
            .background(if (selected) scheme.onBackground else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .alpha(if (item.hidden) 0.55f else 1f),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).background(scheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (thumb != null) Image(thumb.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Text(
                typeTag(item), color = kindColor(FileOps.kindOf(item)),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold,
            )
            if (selected) Box(Modifier.fillMaxSize().background(scheme.primary.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, null, Modifier.size(32.dp), tint = scheme.onPrimary)
            }
        }
        Text(
            item.name, maxLines = 2, overflow = TextOverflow.Ellipsis,
            color = if (selected) scheme.background else scheme.onBackground,
            fontSize = 12.sp, lineHeight = 15.sp,
            fontWeight = if (item.isDir) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp).height(32.dp),
        )
    }
}
