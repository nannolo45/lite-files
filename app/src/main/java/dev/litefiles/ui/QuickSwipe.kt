package dev.litefiles.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import dev.litefiles.data.GestureBack
import dev.litefiles.data.GestureSensitivity
import dev.litefiles.data.GestureTrigger
import kotlin.math.abs

enum class SwipeDir { UP, DOWN, LEFT, RIGHT }

/** The gestures a swipe in this direction counts as. */
fun SwipeDir.triggers(): Set<GestureTrigger> = when (this) {
    SwipeDir.UP -> setOf(GestureTrigger.TITLE_SWIPE_UP)
    SwipeDir.DOWN -> setOf(GestureTrigger.PULL_DOWN)
    SwipeDir.LEFT -> setOf(GestureTrigger.TITLE_SWIPE_LEFT, GestureTrigger.BROWSE_SWIPE_LEFT)
    SwipeDir.RIGHT -> setOf(GestureTrigger.TITLE_SWIPE_RIGHT, GestureTrigger.BROWSE_SWIPE_RIGHT)
}

/** The gestures that take you back from where [opened] took you, per the "Going back" setting. */
fun backTriggers(opened: GestureTrigger, mode: GestureBack): Set<GestureTrigger> = when (mode) {
    GestureBack.SAME -> setOf(opened)
    GestureBack.OPPOSITE -> setOf(opened.opposite())
    GestureBack.BOTH -> setOf(opened, opened.opposite())
    GestureBack.OFF -> emptySet()
}

/**
 * Watches (never consumes) for quick, long, straight swipes anywhere inside, before children see them,
 * so it works over scrolling lists and buttons. [startOk] can refuse a swipe based on where things were when it began.
 */
@Composable
fun Modifier.quickSwipes(
    sens: GestureSensitivity,
    enabled: Boolean = true,
    startOk: (SwipeDir) -> Boolean = { true },
    onSwipe: (SwipeDir) -> Unit,
): Modifier {
    // Read the latest callbacks without restarting the watcher on every recomposition.
    val ok by rememberUpdatedState(startOk)
    val act by rememberUpdatedState(onSwipe)
    return if (!enabled) this else pointerInput(sens) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val edge = 24.dp.toPx()
        val fromEdge = down.position.x < edge || down.position.x > size.width - edge
        val okUp = ok(SwipeDir.UP); val okDown = ok(SwipeDir.DOWN)
        val okLeft = ok(SwipeDir.LEFT); val okRight = ok(SwipeDir.RIGHT)
        var last = down.position
        var lastTime = down.uptimeMillis
        while (true) {
            val ev = awaitPointerEvent(PointerEventPass.Initial)
            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
            last = c.position; lastTime = c.uptimeMillis
            if (!c.pressed) break
        }
        if (lastTime - down.uptimeMillis > 700) return@awaitEachGesture
        val d = last - down.position
        val min = sens.swipeDp.dp.toPx()
        val k = sens.straightness
        val dir = when {
            abs(d.y) > min && abs(d.y) > abs(d.x) * k -> if (d.y < 0) SwipeDir.UP else SwipeDir.DOWN
            !fromEdge && abs(d.x) > min && abs(d.x) > abs(d.y) * k -> if (d.x < 0) SwipeDir.LEFT else SwipeDir.RIGHT
            else -> null
        } ?: return@awaitEachGesture
        val allowed = when (dir) { SwipeDir.UP -> okUp; SwipeDir.DOWN -> okDown; SwipeDir.LEFT -> okLeft; SwipeDir.RIGHT -> okRight }
        if (allowed) act(dir)
    }
    }
}
