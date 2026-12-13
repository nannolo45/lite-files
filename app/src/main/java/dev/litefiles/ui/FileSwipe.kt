package dev.litefiles.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import dev.litefiles.data.GestureSensitivity
import dev.litefiles.data.SelAction
import dev.litefiles.data.FileAction
import dev.litefiles.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Whether a file action makes sense for this item (Share needs a file, Color a folder, ...). */
fun FileAction.fits(isDir: Boolean): Boolean = when (sel) {
    SelAction.SHARE, SelAction.OPEN_WITH -> !isDir
    SelAction.FAVORITE, SelAction.COLOR -> isDir
    else -> true
}

fun FileAction.icon(): ImageVector = sel?.icon() ?: Icons.Outlined.CheckBox

@Composable
fun FileAction.label(): String = sel?.label() ?: stringResource(R.string.fa_select)

/**
 * A list row that can be swiped sideways to run an action. [left] runs when the row is swiped to the
 * left, [right] when swiped to the right; null means that side does nothing. The action shows under the row.
 */
@Composable
fun SwipeToAct(
    left: FileAction?,
    right: FileAction?,
    sensitivity: GestureSensitivity,
    onAct: (FileAction) -> Unit,
    content: @Composable () -> Unit,
) {
    if (left == null && right == null) { content(); return }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val act by rememberUpdatedState(onAct)
    Box {
        val pull = offset.value
        val shown = if (pull < 0) left else if (pull > 0) right else null
        if (shown != null) {
            Box(
                Modifier.matchParentSize().background(
                    if (shown == FileAction.DELETE) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                ),
            ) {
                val fg = if (shown == FileAction.DELETE) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.background
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    horizontalArrangement = if (pull < 0) Arrangement.End else Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(shown.icon(), null, Modifier.size(22.dp), tint = fg)
                    HSpace(Space.iconGap)
                    Text(shown.label(), color = fg, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        Box(
            Modifier
                .graphicsLayer { translationX = pull }
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(left, right, sensitivity) {
                    val trigger = (sensitivity.swipeDp * 0.7f).dp.toPx()
                    val edge = 28.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // Leave the screen edges to the system Back gesture.
                        if (down.position.x < edge || down.position.x > size.width - edge) return@awaitEachGesture
                        var total = 0f
                        // Decide the direction as soon as the finger passes the touch slop: mostly sideways
                        // claims the swipe right away (no long-press needed), anything else is left to scrolling.
                        val slop = viewConfiguration.touchSlop
                        var drag: androidx.compose.ui.input.pointer.PointerInputChange? = null
                        while (drag == null) {
                            val ev = awaitPointerEvent()
                            val c = ev.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                            if (!c.pressed || c.isConsumed) return@awaitEachGesture
                            val d = c.position - down.position
                            if (abs(d.x) > slop || abs(d.y) > slop) {
                                if (abs(d.x) <= abs(d.y) * 1.2f) return@awaitEachGesture
                                if ((d.x < 0 && left == null) || (d.x > 0 && right == null)) return@awaitEachGesture
                                c.consume(); total = d.x; drag = c
                            }
                        }
                        val max = size.width * 0.6f
                        horizontalDrag(drag!!.id) { c ->
                            total += c.positionChange().x
                            c.consume()
                            val lo = if (left != null) -max else 0f
                            val hi = if (right != null) max else 0f
                            scope.launch { offset.snapTo(total.coerceIn(lo, hi)) }
                        }
                        val fired = when {
                            total <= -trigger -> left
                            total >= trigger -> right
                            else -> null
                        }
                        if (fired != null) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch { offset.animateTo(0f, spring(dampingRatio = 0.8f)) }
                        if (fired != null) act(fired)
                    }
                },
        ) { content() }
    }
}
