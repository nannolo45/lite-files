package dev.litefiles.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.litefiles.data.MotionLevel
import kotlin.math.roundToInt
import kotlin.math.sin

/** How long to hold an item in edit mode before it lifts. */
const val EditHoldMs = 220L

/**
 * Launcher-style drag: outside edit mode a long-press enters edit mode and picks the item up in the
 * same touch; in edit mode a plain drag moves it. Returns normally after each gesture.
 */
suspend fun PointerInputScope.editDrag(
    editing: () -> Boolean,
    /** Called on a long-press outside edit mode; return false to refuse (long-press editing is off). */
    onEnterEdit: () -> Boolean,
    onStart: () -> Unit,
    onMove: (Offset) -> Unit,
    onEnd: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val start: PointerInputChange? = if (editing()) {
        // In edit mode an item lifts only after a short hold without moving, so scrolling and
        // quick swipes never move things by accident.
        val interrupted = withTimeoutOrNull(EditHoldMs) {
            while (true) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!c.pressed || c.isConsumed || (c.position - down.position).getDistance() > viewConfiguration.touchSlop) break
            }
        }
        if (interrupted != null) null else down
    } else {
        awaitLongPressOrCancellation(down.id)?.takeIf { onEnterEdit() }
    }
    if (start == null) return@awaitEachGesture
    onStart()
    drag(start.id) { change ->
        onMove(change.positionChange())
        change.consume()
    }
    onEnd()
}

/** Gentle rotation wobble for items in edit mode (Normal motion only). */
@Composable
fun jiggle(active: Boolean, seed: Int): Float {
    if (!active || LocalMotionLevel.current != MotionLevel.NORMAL) return 0f
    val t by rememberInfiniteTransition(label = "jiggle").animateFloat(
        0f, (2 * Math.PI).toFloat(),
        infiniteRepeatable(tween(420 + (seed % 3) * 40, easing = LinearEasing), RepeatMode.Restart), label = "t",
    )
    return sin(t + seed) * 1.4f
}

/**
 * A grid of equal tiles. Tap opens a tile. Long-press enters edit mode (see [editing]) and picks the
 * tile up; in edit mode tiles can be dragged with a fresh touch and the others slide out of the way.
 * [onMove] runs once, on drop.
 */
@Composable
fun <T> ReorderGrid(
    items: List<T>,
    key: (T) -> Any,
    editing: Boolean,
    onEnterEdit: () -> Boolean,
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
    val isEditing by rememberUpdatedState(editing)
    val enterEdit by rememberUpdatedState(onEnterEdit)
    val haptics = LocalHapticFeedback.current
    val scheme = MaterialTheme.colorScheme
    val level = LocalMotionLevel.current
    val rows = (list.size + columns - 1) / columns
    BoxWithConstraints(Modifier.fillMaxWidth().height(rowHeight * rows)) {
        val density = LocalDensity.current
        val cellW = maxWidth / columns
        val cellWpx = with(density) { cellW.toPx() }
        val rowPx = with(density) { rowHeight.toPx() }
        fun base(i: Int) = Offset((i % columns) * cellWpx, (i / columns) * rowPx)

        // Full-width lines between rows (none after the last: the section's rule follows).
        if (!editing) for (r in 1 until rows) {
            Box(Modifier.offset(y = rowHeight * r - 1.dp).fillMaxWidth().height(1.dp).background(scheme.outlineVariant))
        }
        list.forEachIndexed { index, item ->
            val k = key(item)
            key(k) {
                val dragging = dragKey == k
                val target = base(index)
                val slid by animateIntOffsetAsState(IntOffset(target.x.roundToInt(), target.y.roundToInt()), moveSpec(), label = "tile")
                val lift by animateFloatAsState(if (dragging) 1f else 0f, motionSpec(120), label = "lift")
                val edit by animateFloatAsState(if (editing) 1f else 0f, motionSpec(), label = "edit")
                val wobble = jiggle(editing && !dragging, index)
                val maxScale = if (level == MotionLevel.NORMAL) 0.10f else 0.04f
                Box(
                    Modifier
                        .offset { if (dragging) IntOffset((target.x + drag.x).roundToInt(), (target.y + drag.y).roundToInt()) else slid }
                        .size(cellW, rowHeight)
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            val sc = 1f + maxScale * lift - 0.03f * edit * (1f - lift)
                            scaleX = sc; scaleY = sc
                            rotationZ = wobble
                            shadowElevation = (if (level == MotionLevel.NORMAL) 28f else 10f) * lift
                        }
                        .background(if (dragging) scheme.surfaceContainerHigh else scheme.background)
                        .then(if (editing) Modifier.padding(3.dp).border(if (dragging) 2.dp else 1.dp, if (dragging) scheme.primary else scheme.outline) else Modifier)
                        .pointerInput(k, items) {
                            editDrag(
                                editing = { isEditing },
                                onEnterEdit = { enterEdit() },
                                onStart = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    dragKey = k; drag = Offset.Zero
                                },
                                onMove = { amount ->
                                    drag += amount
                                    val i = list.indexOfFirst { key(it) == k }
                                    if (i >= 0) {
                                        val center = base(i) + drag + Offset(cellWpx / 2, rowPx / 2)
                                        val col = (center.x / cellWpx).toInt().coerceIn(0, columns - 1)
                                        val row = (center.y / rowPx).toInt().coerceIn(0, rows - 1)
                                        val t = (row * columns + col).coerceIn(0, list.lastIndex)
                                        if (t != i) {
                                            list = list.toMutableList().apply { add(t, removeAt(i)) }
                                            drag += base(i) - base(t)
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                },
                                onEnd = {
                                    dragKey = null; drag = Offset.Zero
                                    droppedAt = System.currentTimeMillis()
                                    if (list != items) move(list)
                                },
                            )
                        }
                        .then(
                            if (editing) Modifier
                            // A long-press that ended without moving still releases as a tap: ignore it.
                            else Modifier.clickable { if (System.currentTimeMillis() - droppedAt > 400) click(item) },
                        ),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) { cell(item) }
                }
            }
        }
    }
}

/**
 * A column of fixed-height rows reordered by dragging their handle (hold briefly, then drag).
 * [row] gets the item and the Modifier to put on its handle. [onMove] runs once, on drop.
 */
@Composable
fun <T> ReorderList(
    items: List<T>,
    key: (T) -> Any,
    onMove: (List<T>) -> Unit,
    rowHeight: Dp = 56.dp,
    row: @Composable (T, Modifier) -> Unit,
) {
    var list by remember(items) { mutableStateOf(items) }
    var dragKey by remember { mutableStateOf<Any?>(null) }
    var drag by remember { mutableStateOf(0f) }
    val move by rememberUpdatedState(onMove)
    val haptics = LocalHapticFeedback.current
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    val scheme = MaterialTheme.colorScheme
    Column {
        list.forEachIndexed { index, item ->
            val k = key(item)
            key(k) {
                val dragging = dragKey == k
                val slid by animateFloatAsState(index * rowPx, moveSpec(), label = "row")
                val lift by animateFloatAsState(if (dragging) 1f else 0f, motionSpec(120), label = "lift")
                val handle = Modifier.pointerInput(k, items) {
                    editDrag(
                        editing = { true },
                        onEnterEdit = { true },
                        onStart = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); dragKey = k; drag = 0f },
                        onMove = { amount ->
                            drag += amount.y
                            val i = list.indexOfFirst { key(it) == k }
                            if (drag > rowPx / 2 && i in 0 until list.lastIndex) {
                                list = list.toMutableList().apply { add(i + 1, removeAt(i)) }; drag -= rowPx
                            } else if (drag < -rowPx / 2 && i > 0) {
                                list = list.toMutableList().apply { add(i - 1, removeAt(i)) }; drag += rowPx
                            }
                        },
                        onEnd = {
                            dragKey = null; drag = 0f
                            if (list != items) move(list)
                        },
                    )
                }
                Box(
                    Modifier.fillMaxWidth().height(rowHeight)
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = (if (dragging) index * rowPx + drag else slid) - index * rowPx
                            shadowElevation = 16f * lift
                            val sc = 1f + 0.02f * lift; scaleX = sc; scaleY = sc
                        }
                        .background(if (dragging) scheme.surfaceContainerHigh else scheme.background),
                ) {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxWidth()) { row(item, handle) }
                        Hairline()
                    }
                }
            }
        }
    }
}
