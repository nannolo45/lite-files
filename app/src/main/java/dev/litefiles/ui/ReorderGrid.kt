package dev.litefiles.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt

/**
 * A grid of equal tiles. Tap opens a tile; long-press picks it up so it can be dragged to a new
 * place, launcher style. The other tiles slide out of the way. [onMove] runs once, on drop.
 */
@Composable
fun <T> ReorderGrid(
    items: List<T>,
    key: (T) -> Any,
    onMove: (List<T>) -> Unit,
    onClick: (T) -> Unit,
    columns: Int = 2,
    rowHeight: Dp = 56.dp,
    cell: @Composable (T) -> Unit,
) {
    var list by remember(items) { mutableStateOf(items) }
    var dragKey by remember { mutableStateOf<Any?>(null) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    var droppedAt by remember { mutableLongStateOf(0L) }
    val move by rememberUpdatedState(onMove)
    val click by rememberUpdatedState(onClick)
    val haptics = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val rows = (list.size + columns - 1) / columns
    BoxWithConstraints(Modifier.fillMaxWidth().height(rowHeight * rows)) {
        val density = LocalDensity.current
        val cellW = maxWidth / columns
        val cellWpx = with(density) { cellW.toPx() }
        val rowPx = with(density) { rowHeight.toPx() }
        fun base(i: Int) = Offset((i % columns) * cellWpx, (i / columns) * rowPx)

        list.forEachIndexed { index, item ->
            val k = key(item)
            key(k) {
                val dragging = dragKey == k
                val target = base(index)
                val slid by animateIntOffsetAsState(IntOffset(target.x.roundToInt(), target.y.roundToInt()), motionSpec(), label = "tile")
                val lift by animateFloatAsState(if (dragging) 1f else 0f, motionSpec(120), label = "lift")
                Box(
                    Modifier
                        .offset { if (dragging) IntOffset((target.x + drag.x).roundToInt(), (target.y + drag.y).roundToInt()) else slid }
                        .size(cellW, rowHeight)
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer { scaleX = 1f + 0.04f * lift; scaleY = 1f + 0.04f * lift; shadowElevation = 8f * lift }
                        .background(if (dragging) scheme.surfaceContainer else scheme.background)
                        .pointerInput(k, items) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    dragKey = k; drag = Offset.Zero
                                },
                                onDragEnd = {
                                    dragKey = null; drag = Offset.Zero
                                    droppedAt = System.currentTimeMillis()
                                    if (list != items) move(list)
                                },
                                onDragCancel = { dragKey = null; drag = Offset.Zero; list = items },
                            ) { change, amount ->
                                change.consume()
                                drag += amount
                                val i = list.indexOfFirst { key(it) == k }
                                if (i < 0) return@detectDragGesturesAfterLongPress
                                val center = base(i) + drag + Offset(cellWpx / 2, rowPx / 2)
                                val col = (center.x / cellWpx).toInt().coerceIn(0, columns - 1)
                                val row = (center.y / rowPx).toInt().coerceIn(0, rows - 1)
                                val t = (row * columns + col).coerceIn(0, list.lastIndex)
                                if (t != i) {
                                    list = list.toMutableList().apply { add(t, removeAt(i)) }
                                    drag += base(i) - base(t)
                                }
                            }
                        }
                        .clickable {
                            // A long-press that ended without moving still releases as a tap: ignore it.
                            if (System.currentTimeMillis() - droppedAt > 300) click(item)
                        },
                ) {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) { cell(item) }
                        Hairline()
                    }
                }
            }
        }
    }
}
