@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package dev.litefiles.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.outlined.Folder
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Swiss building blocks: flat, square, type-led. */

/**
 * The one spacing scale for the whole app, on a 4 dp grid. Use these instead of raw numbers so every
 * screen lines up: [edge] is the left/right margin of every screen, [iconGap] sits between an icon and its label.
 */
object Space {
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    /** Left and right margin of every screen. */
    val edge = 20.dp
    /** Between an icon (or tile) and the text next to it. */
    val iconGap = 12.dp
    /** Space above a section caption and below a section's last line, before its rule. */
    val section = 16.dp
    /** Between a section caption and the section's first line. */
    val caption = 8.dp
}

/** Small uppercase caption, e.g. SORT, VIEW, RECENT. */
@Composable
fun Caption(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text.uppercase(), modifier, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
}

/** Thick rule under a header block. */
@Composable
fun Rule(modifier: Modifier = Modifier) = HorizontalDivider(modifier, thickness = 2.dp, color = MaterialTheme.colorScheme.onBackground)

/** Hairline between rows. */
@Composable
fun Hairline(modifier: Modifier = Modifier) = HorizontalDivider(modifier, thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

/** Text-only action: bold + accent when selected. */
@Composable
fun TextAction(
    text: String,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    color: Color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
) {
    Box(
        modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 2.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text, style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, color = color, maxLines = 1,
        )
    }
}

/** Solid, square primary button (black in light theme, white in dark). */
@Composable
fun BlockButton(text: String, modifier: Modifier = Modifier, accent: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val bg = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
    val fg = if (accent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.background
    Box(
        modifier.heightIn(min = 48.dp).background(if (enabled) bg else bg.copy(alpha = 0.3f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = Space.l),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1) }
}

/** Outlined square button. */
@Composable
fun LineButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 48.dp).border(2.dp, MaterialTheme.colorScheme.onBackground)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = Space.l),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
}

/** Square checkbox used instead of Material switches. */
@Composable
fun SquareCheck(checked: Boolean, size: Dp = 22.dp) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.size(size)
            .background(if (checked) scheme.primary else Color.Transparent)
            .border(2.dp, if (checked) scheme.primary else scheme.onBackground),
        contentAlignment = Alignment.Center,
    ) { if (checked) Icon(Icons.Filled.Check, null, Modifier.size(size - 6.dp), tint = scheme.onPrimary) }
}

/** A settings-style row: title, optional subtitle, trailing content. Whole row is the touch target. */
@Composable
fun ListRow(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 56.dp).padding(horizontal = Space.edge, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailing != null) { Spacer(Modifier.width(16.dp)); trailing() }
    }
}

/** Black bottom bar container (always black, like the mockup), extends under the nav bar. */
@Composable
fun BlackBar(insets: Boolean = true, content: @Composable RowScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.Black)) {
        HorizontalDivider(thickness = 1.dp, color = Color(0xFF2A2A2A))
        Row(Modifier.fillMaxWidth().then(if (insets) Modifier.navigationBarsPadding() else Modifier).height(56.dp), content = content)
    }
}

/** How bottom-bar buttons are drawn, provided at the top of the app. */
val LocalButtonStyle = androidx.compose.runtime.staticCompositionLocalOf { dev.litefiles.data.ButtonStyle.BOTH }

/** One cell of the black bar: icon and/or label (see [LocalButtonStyle]), accent block when selected. */
@Composable
fun RowScope.BarCell(
    text: String,
    icon: ImageVector? = null,
    selected: Boolean = false,
    color: Color = Color.White,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val style = LocalButtonStyle.current
    val tint = when {
        selected -> MaterialTheme.colorScheme.onPrimary
        color == Color.White -> Color(0xFFBDBDBD)
        else -> color
    }.let { if (enabled) it else it.copy(alpha = 0.3f) }
    val showIcon = icon != null && style != dev.litefiles.data.ButtonStyle.LABELS
    val showText = icon == null || style != dev.litefiles.data.ButtonStyle.ICONS
    Box(
        modifier.weight(1f).fillMaxHeight()
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .combinedClickable(enabled = enabled, role = Role.Button, onClickLabel = text, onLongClick = onLongClick, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (showIcon) androidx.compose.material3.Icon(icon!!, if (showText) null else text, Modifier.size(if (showText) 20.dp else 24.dp), tint = tint)
            if (showText) Text(
                text, maxLines = 1, overflow = TextOverflow.Ellipsis, color = tint,
                style = if (showIcon) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = if (showIcon) 2.dp else 0.dp),
            )
        }
    }
}

/** Icon-only square button for headers. */
@Composable
fun SquareIcon(icon: ImageVector, description: String, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onBackground, onClick: () -> Unit) {
    Box(
        modifier.size(48.dp).clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, Modifier.size(24.dp), tint = tint) }
}

@Composable
fun Gap(h: Dp) = Spacer(Modifier.height(h))

@Composable
fun HSpace(w: Dp) = Spacer(Modifier.width(w))

val SwissRowArrangement = Arrangement.spacedBy(12.dp)

@Suppress("unused")
private fun Modifier.minTouch() = this.widthIn(min = 48.dp)

/**
 * The Browse cell: shows the open folder's name, with ‹ › hints when you can walk up or back down.
 * A sideways swipe on it runs [onSwipe] (true = swiped right); the label follows the finger.
 */
@Composable
fun RowScope.BrowseCell(
    text: String,
    selected: Boolean,
    canUp: Boolean,
    canDown: Boolean,
    sensitivity: dev.litefiles.data.GestureSensitivity,
    swipes: Boolean,
    onSwipe: (Boolean) -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val style = LocalButtonStyle.current
    val tint = if (selected) MaterialTheme.colorScheme.onPrimary else Color(0xFFBDBDBD)
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val swipe by androidx.compose.runtime.rememberUpdatedState(onSwipe)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val triggerPx = with(density) { (sensitivity.swipeDp / 3).dp.toPx() }
    val showIcon = style != dev.litefiles.data.ButtonStyle.LABELS
    val showText = style != dev.litefiles.data.ButtonStyle.ICONS
    Box(
        modifier.weight(1f).fillMaxHeight()
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .then(if (!swipes) Modifier else Modifier.pointerInput(triggerPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var total = 0f
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { c, over -> c.consume(); total += over } ?: return@awaitEachGesture
                    horizontalDrag(drag.id) { c ->
                        total += c.positionChange().x
                        c.consume()
                    }
                    if (kotlin.math.abs(total) > triggerPx) {
                        haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        swipe(total > 0)
                    }
                }
            })
            .combinedClickable(role = Role.Button, onClickLabel = text, onLongClick = onLongClick, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.s), verticalAlignment = Alignment.CenterVertically) {
            // ‹ = swipe right to go up, › = swipe left to go back down.
            Text("‹", color = tint.copy(alpha = if (!canUp) 0f else 0.45f), style = MaterialTheme.typography.titleLarge)
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (showIcon) Icon(androidx.compose.material.icons.Icons.Outlined.Folder, if (showText) null else text, Modifier.size(if (showText) 20.dp else 24.dp), tint = tint)
                if (showText) Text(
                    text, maxLines = 1, overflow = TextOverflow.Ellipsis, color = tint,
                    style = if (showIcon) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = if (showIcon) 2.dp else 0.dp),
                )
            }
            Text("›", color = tint.copy(alpha = if (!canDown) 0f else 0.45f), style = MaterialTheme.typography.titleLarge)
        }
    }
}
