package dev.litefiles.ui

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.vector.ImageVector
import dev.litefiles.data.IconStyle
import dev.litefiles.data.TypeLabel
import dev.litefiles.data.RowDetail
import dev.litefiles.data.FolderStat
import dev.litefiles.data.FolderStats
import androidx.compose.ui.platform.LocalContext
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

/** Icon style and folder colour tags, provided once at the top of the app. */
val LocalIconStyle = staticCompositionLocalOf { IconStyle.DETAILED }
val LocalFolderColors = compositionLocalOf { emptyMap<String, Long>() }

/** Icon size multiplier from Settings (Small 0.8, Medium 1, Large 1.25). */
val LocalIconScale = staticCompositionLocalOf { 1f }

@Suppress("DEPRECATION")
fun kindIcon(kind: FileKind, filled: Boolean): ImageVector = when (kind) {
    FileKind.FOLDER -> Icons.Filled.Folder
    FileKind.IMAGE -> if (filled) Icons.Filled.Image else Icons.Outlined.Image
    FileKind.VIDEO -> if (filled) Icons.Filled.Movie else Icons.Outlined.Movie
    FileKind.AUDIO -> if (filled) Icons.Filled.AudioFile else Icons.Outlined.AudioFile
    FileKind.PDF -> if (filled) Icons.Filled.PictureAsPdf else Icons.Outlined.PictureAsPdf
    FileKind.ARCHIVE -> if (filled) Icons.Filled.FolderZip else Icons.Outlined.FolderZip
    FileKind.APK -> Icons.Filled.Android
    FileKind.TEXT -> if (filled) Icons.Filled.TextSnippet else Icons.Outlined.TextSnippet
    FileKind.DOC -> if (filled) Icons.Filled.Description else Icons.Outlined.Description
    FileKind.OTHER -> if (filled) Icons.Filled.InsertDriveFile else Icons.Outlined.InsertDriveFile
}

/** The colour of an item: its folder tag if it has one, otherwise its kind colour. */
@Composable
fun itemColor(item: FileItem): Color {
    if (item.isDir) LocalFolderColors.current[item.path]?.let { return Color(it) }
    return kindColor(FileOps.kindOf(item))
}

/**
 * Icon for a file or folder in a [box]-sized square, drawn in the user's [IconStyle].
 * [color] overrides the item colour (used for places that are not real items).
 */
@Composable
fun KindIcon(kind: FileKind, color: Color, box: Dp, style: IconStyle = LocalIconStyle.current) =
    GlyphIcon(kindIcon(kind, filled = kind == FileKind.FOLDER), kindIcon(kind, filled = true), color, box, style)

/** A glyph in the user's [IconStyle]: a flat square, a tinted tile, or a solid tile. */
@Composable
fun GlyphIcon(outlined: ImageVector, filled: ImageVector, color: Color, box: Dp, style: IconStyle = LocalIconStyle.current) {
    val scheme = MaterialTheme.colorScheme
    when (style) {
        IconStyle.MINIMAL -> Box(Modifier.size(box), contentAlignment = Alignment.Center) {
            Box(Modifier.size(minOf(10.dp, box * 0.4f)).background(color))
        }
        IconStyle.DETAILED -> Box(Modifier.size(box).background(color.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
            Icon(outlined, null, Modifier.size(box * 0.62f), tint = color)
        }
        IconStyle.SOLID -> Box(Modifier.size(box).background(color), contentAlignment = Alignment.Center) {
            val onColor = if (color == scheme.onBackground) scheme.background else Color.White
            Icon(filled, null, Modifier.size(box * 0.58f), tint = onColor)
        }
    }
}

/** Large placeholder for grid cells and recent tiles when there is no thumbnail. */
@Composable
fun BigKindIcon(item: FileItem) {
    val kind = FileOps.kindOf(item)
    val color = itemColor(item)
    if (LocalIconStyle.current == IconStyle.MINIMAL) {
        Text(typeTag(item), color = color, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
    } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(kindIcon(kind, filled = kind == FileKind.FOLDER || LocalIconStyle.current == IconStyle.SOLID), null, Modifier.size(48.dp * LocalIconScale.current), tint = color)
        if (!item.isDir) Text(typeTag(item), color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

/** Where thumbnails of network files come from (the browser provides one). */
interface ThumbSource {
    fun cached(item: FileItem, px: Int): Bitmap?
    suspend fun load(item: FileItem, kind: FileKind, px: Int): Bitmap?
}
val LocalThumbSource = staticCompositionLocalOf<ThumbSource?> { null }

@Composable
fun rememberThumbnail(item: FileItem, px: Int, enabled: Boolean): Bitmap? {
    val kind = FileOps.kindOf(item)
    val net = dev.litefiles.data.net.NetPath.isNet(item.file)
    val source = if (net) LocalThumbSource.current else null
    val on = enabled && (!net || source != null)
    val thumb: Bitmap? by produceState(
        initialValue = if (!on) null else if (net) source!!.cached(item, px) else Thumbnails.cached(item.file, px),
        item.path, item.lastModified, on,
    ) {
        if (on && (kind == FileKind.IMAGE || kind == FileKind.VIDEO) && value == null) {
            value = if (net) source!!.load(item, kind, px) else withContext(Dispatchers.IO) { Thumbnails.load(item.file, kind, px) }
        }
    }
    return thumb
}

/** Short type tag: DIR, PDF, JPG… */
fun typeTag(item: FileItem): String = if (item.isDir) "DIR" else item.extension.uppercase().take(4).ifEmpty { "FILE" }

/** Where list rows show a file's type, and whether folder rows show their size (Settings). */
val LocalTypeLabel = staticCompositionLocalOf { TypeLabel.LINE }
val LocalFolderInfo = staticCompositionLocalOf { true }

/** Square marker: a thumbnail when available, otherwise the kind icon. The type can sit in it or under it. */
@Composable
fun FileMarker(item: FileItem, box: Dp, thumbnails: Boolean) {
    val px = with(LocalDensity.current) { box.roundToPx() } * 2
    val thumb = rememberThumbnail(item, px, thumbnails)
    val label = if (item.isDir) TypeLabel.LINE else LocalTypeLabel.current
    val color = itemColor(item)
    val tag = typeTag(item)
    // Everything stays inside the [box] square, so icons line up with the text whatever the setting.
    Box(Modifier.size(box), contentAlignment = Alignment.Center) {
        when {
            thumb != null -> {
                Image(thumb.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                if (label != TypeLabel.LINE) Text(
                    tag, Modifier.align(Alignment.BottomStart).background(Color.Black).padding(horizontal = 2.dp),
                    color = Color.White, fontSize = 8.sp, lineHeight = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                )
            }
            label == TypeLabel.IN_ICON -> TypeTile(tag, color, box)
            label == TypeLabel.UNDER_ICON -> GlyphAndTag(FileOps.kindOf(item), tag, color, box)
            else -> KindIcon(FileOps.kindOf(item), color, box)
        }
    }
}

/** A smaller glyph with the type written under it, both inside the icon square. */
@Composable
private fun GlyphAndTag(kind: FileKind, tag: String, color: Color, box: Dp) {
    val scheme = MaterialTheme.colorScheme
    val style = LocalIconStyle.current
    val (bg, fg) = when (style) {
        IconStyle.MINIMAL -> Color.Transparent to color
        IconStyle.DETAILED -> color.copy(alpha = 0.13f) to color
        IconStyle.SOLID -> color to (if (color == scheme.onBackground) scheme.background else Color.White)
    }
    val size = (box.value * 0.2f).sp
    Column(Modifier.size(box).background(bg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
        Icon(kindIcon(kind, filled = style == IconStyle.SOLID), null, Modifier.size(box * 0.46f), tint = fg)
        Text(tag, color = fg, fontSize = size, lineHeight = size, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

/** The type written inside the icon, drawn in the user's icon style. */
@Composable
private fun TypeTile(tag: String, color: Color, box: Dp) {
    val scheme = MaterialTheme.colorScheme
    val size = (box.value * (if (tag.length > 3) 0.24f else 0.3f)).sp
    val (bg, fg) = when (LocalIconStyle.current) {
        IconStyle.MINIMAL -> Color.Transparent to color
        IconStyle.DETAILED -> color.copy(alpha = 0.13f) to color
        IconStyle.SOLID -> color to (if (color == scheme.onBackground) scheme.background else Color.White)
    }
    Box(Modifier.size(box).background(bg), contentAlignment = Alignment.Center) {
        Text(tag, color = fg, fontSize = size, lineHeight = size, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
    }
}

/** A folder's size and contents, worked out in the background. The last known size shows while it is counted again (null the first time, or when turned off). */
@Composable
fun folderStat(item: FileItem): FolderStat? {
    if (!item.isDir || !LocalFolderInfo.current) return null
    val gen = FolderStats.generation.intValue
    val stat by produceState(FolderStats.last(item.file), item.path, item.lastModified, gen) {
        value = FolderStats.get(item.file)
    }
    return stat
}

/** The details shown on every row, in order (Settings > Icons > Row details). */
val LocalRowDetails = staticCompositionLocalOf { listOf(RowDetail.DATE, RowDetail.CONTENTS) }
val LocalEndDetails = staticCompositionLocalOf { listOf(RowDetail.SIZE) }

/** One line of details, the same pieces in the same order on every row. */
@Composable
fun metaLine(item: FileItem, stat: FolderStat? = null, details: List<RowDetail> = LocalRowDetails.current): String {
    val res = LocalContext.current.resources
    val parts = details.mapNotNull { d ->
        when (d) {
            RowDetail.SIZE -> when {
                !item.isDir -> formatSize(item.size)
                stat != null -> formatSize(stat.bytes)
                LocalFolderInfo.current -> "…"
                // Unknown (network folders): leave it out.
                item.childCount < 0 -> null
                else -> res.getQuantityString(R.plurals.items, item.childCount, item.childCount)
            }
            RowDetail.DATE -> listDate(item.lastModified)
            RowDetail.CONTENTS -> if (!item.isDir || stat == null) null else buildList {
                if (stat.folders > 0) add(res.getQuantityString(R.plurals.folders, stat.folders, stat.folders))
                if (stat.files > 0) add(res.getQuantityString(R.plurals.files, stat.files, stat.files))
            }.joinToString(", ").ifEmpty { stringResource(R.string.folder_empty) }
            RowDetail.TYPE -> if (item.isDir) stringResource(R.string.folder_label) else typeTag(item)
        }
    }
    return parts.joinToString(" · ")
}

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
    stat: FolderStat? = folderStat(item),
) {
    val scheme = MaterialTheme.colorScheme
    val fg by animateColorAsState(if (selected) scheme.background else scheme.onBackground, motionSpec(), label = "fg")
    val sub by animateColorAsState(if (selected) scheme.background.copy(alpha = 0.7f) else scheme.onSurfaceVariant, motionSpec(), label = "sub")
    val bg by animateColorAsState(if (selected) scheme.onBackground else scheme.background, motionSpec(), label = "bg")
    Column(
        Modifier.fillMaxWidth()
            .background(bg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Space.edge, vertical = if (compact) 6.dp else 9.dp)
                .alpha(if (item.hidden) 0.55f else 1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val box = (if (compact) 28.dp else 36.dp) * LocalIconScale.current
            if (selected) Box(Modifier.size(box), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, null, Modifier.size(20.dp), tint = scheme.primary)
            } else FileMarker(item, box, thumbnails)
            Box(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.name, color = fg, maxLines = 1, overflow = TextOverflow.MiddleEllipsis,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (item.isDir) FontWeight.Bold else FontWeight.Normal,
                )
                val line = extraLine ?: metaLine(item, stat)
                if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodySmall, color = sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val end = LocalEndDetails.current
            if (end.isNotEmpty()) {
                Box(Modifier.width(12.dp))
                Text(
                    metaLine(item, stat, end), color = fg, maxLines = 1, textAlign = TextAlign.End,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                )
            }
        }
        // Hidden, not removed, when selected: the rows below must not move.
        Hairline(Modifier.padding(start = Space.edge).alpha(if (selected) 0f else 1f))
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
            else BigKindIcon(item)
            if (selected) Box(Modifier.fillMaxSize().background(scheme.primary.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Check, null, Modifier.size(32.dp), tint = scheme.onPrimary)
            }
        }
        Text(
            item.name, maxLines = 2, overflow = TextOverflow.Ellipsis,
            color = if (selected) scheme.background else scheme.onBackground,
            fontSize = 12.sp, lineHeight = 15.sp,
            fontWeight = if (item.isDir) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = Space.s).height(32.dp),
        )
    }
}
