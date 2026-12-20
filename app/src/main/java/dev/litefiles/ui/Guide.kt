package dev.litefiles.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import dev.litefiles.R
import kotlinx.coroutines.delay

/**
 * The guided look around after setup: the real main screen, dimmed, with one part of it lit at a time and a
 * card that says what it is and how to use it. Gestures are acted out by a touch dot over the real control.
 *
 * Screens mark the parts worth showing with [guideSpot]; steps whose part isn't on screen (a top bar button
 * the user removed, say) are left out.
 */
enum class GuideSpot { HOME, STORAGE, BROWSE, SEARCH, MENU, SETTINGS }

/** Where each marked part is, in root coordinates. Always provided; only read while the guide runs. */
class GuideState {
    val spots = mutableStateMapOf<GuideSpot, Rect>()
}

val LocalGuide = staticCompositionLocalOf { GuideState() }

fun Modifier.guideSpot(spot: GuideSpot): Modifier = composed {
    val g = LocalGuide.current
    DisposableEffect(g, spot) { onDispose { g.spots.remove(spot) } }
    onGloballyPositioned { c ->
        if (c.isAttached) {
            val r = c.boundsInRoot()
            if (g.spots[spot] != r) g.spots[spot] = r
        }
    }
}

/** What the touch dot acts out over the lit part. */
private enum class GMotion { NONE, TAP, HOLD, PULL, SWIPE_SIDE }

private enum class GuideStep(val spot: GuideSpot, val title: Int, val body: Int, val motion: GMotion) {
    HOME(GuideSpot.HOME, R.string.gd_home_title, R.string.gd_home_body, GMotion.HOLD),
    STORAGE(GuideSpot.STORAGE, R.string.gd_storage_title, R.string.gd_storage_body, GMotion.TAP),
    BROWSE(GuideSpot.BROWSE, R.string.gd_browse_title, R.string.gd_browse_body, GMotion.SWIPE_SIDE),
    SEARCH(GuideSpot.SEARCH, R.string.gd_search_title, R.string.gd_search_body, GMotion.PULL),
    MENU(GuideSpot.MENU, R.string.gd_menu_title, R.string.gd_menu_body, GMotion.TAP),
    SETTINGS(GuideSpot.SETTINGS, R.string.gd_settings_title, R.string.gd_settings_body, GMotion.TAP),
}

@Composable
fun GuideOverlay(onMoreTips: () -> Unit, onDone: () -> Unit) {
    val g = LocalGuide.current
    val density = LocalDensity.current
    val motionOn = LocalMotion.current
    // Give the screen a moment to lay out, then keep the steps whose part is showing.
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(300); ready = true }
    val steps = remember(ready) { if (ready) GuideStep.entries.filter { it.spot in g.spots } else emptyList() }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val step = steps.getOrNull(index.coerceAtMost(steps.lastIndex))
    BackHandler { if (index > 0) index-- else onDone() }

    // The lit rectangle, a little larger than the part itself; it glides from one part to the next.
    val pad = with(density) { 6.dp.toPx() }
    val target = step?.let { g.spots[it.spot] }?.translate(-origin)?.let {
        if (step.spot == GuideSpot.HOME) it else it.inflate(pad)
    }
    val spec = if (motionOn) tween<Float>(320) else snap()
    val l by animateFloatAsState(target?.left ?: 0f, spec, label = "l")
    val t by animateFloatAsState(target?.top ?: 0f, spec, label = "t")
    val r by animateFloatAsState(target?.right ?: 0f, spec, label = "r")
    val b by animateFloatAsState(target?.bottom ?: 0f, spec, label = "b")
    val hole = Rect(l, t, r, b)
    val accent = MaterialTheme.colorScheme.primary

    // The dot's clock: one loop per gesture, still (half way) when motion is off.
    val p = if (motionOn && step != null && step.motion != GMotion.NONE) {
        rememberInfiniteTransition(label = "guide").animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "p").value
    } else 0.5f

    Box(
        Modifier.fillMaxSize()
            .onGloballyPositioned { origin = it.positionInRoot() }
            // The app underneath stays still while the guide talks: every touch outside the card stops here.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
    ) {
        if (step == null || target == null) return@Box
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            drawRect(Color.Black.copy(alpha = 0.72f))
            drawRect(Color.Transparent, hole.topLeft, hole.size, blendMode = BlendMode.Clear)
            val w = 3.dp.toPx()
            drawRect(accent, Offset(hole.left - w / 2, hole.top - w / 2), Size(hole.width + w, hole.height + w), style = Stroke(w))
            drawTouch(step.motion, hole, p, accent)
        }
        val insets = WindowInsets.safeDrawing
        val topInset = insets.getTop(density)
        val bottomInset = insets.getBottom(density)
        val gap = with(density) { 16.dp.roundToPx() }
        val side = with(density) { 12.dp.roundToPx() }
        // The card goes on the roomier side of the lit part, or inside its bottom when neither side fits.
        Layout(content = {
            GuideCard(step, index.coerceAtMost(steps.lastIndex), steps.size,
                onBack = { if (index > 0) index-- },
                onNext = { if (index < steps.lastIndex) index++ else onDone() },
                onEnd = onDone, onMoreTips = onMoreTips,
            )
        }) { measurables, c ->
            val cw = (c.maxWidth - 2 * side).coerceAtLeast(0)
            val card = measurables.first().measure(Constraints(minWidth = cw, maxWidth = cw))
            val h = c.maxHeight
            val above = target.top.toInt() - gap - card.height
            val below = target.bottom.toInt() + gap
            val fitsAbove = above >= topInset
            val fitsBelow = below + card.height <= h - bottomInset
            val preferBelow = target.center.y < h / 2f
            val y = when {
                preferBelow && fitsBelow -> below
                fitsAbove -> above
                fitsBelow -> below
                else -> (target.bottom.toInt() - gap - card.height).coerceIn(topInset, (h - bottomInset - card.height).coerceAtLeast(topInset))
            }
            layout(c.maxWidth, h) { card.place(side, y) }
        }
    }
}

@Composable
private fun GuideCard(step: GuideStep, n: Int, total: Int, onBack: () -> Unit, onNext: () -> Unit, onEnd: () -> Unit, onMoreTips: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val last = n == total - 1
    Column(
        Modifier.fillMaxWidth().background(scheme.background).border(2.dp, scheme.onBackground)
            .padding(start = Space.l, end = Space.l, top = Space.l, bottom = Space.m)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            Caption(stringResource(R.string.ob_step, stringResource(R.string.gd_label), n + 1, total), Modifier.weight(1f))
            if (!last) TextAction(stringResource(R.string.gd_end), onClick = onEnd)
        }
        Text(stringResource(step.title), style = MaterialTheme.typography.headlineSmall)
        Gap(Space.s)
        Text(stringResource(step.body), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        Gap(Space.l)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically) {
            if (last) LineButton(stringResource(R.string.gd_more_tips), Modifier.weight(1f), onClick = onMoreTips)
            else if (n > 0) LineButton(stringResource(R.string.back), Modifier.weight(1f), onClick = onBack)
            else Spacer(Modifier.weight(1f))
            BlockButton(stringResource(if (last) R.string.done else R.string.ob_next), Modifier.weight(1f), accent = true, onClick = onNext)
        }
    }
}

/** A touch point: accent dot in a white ring (seen on light and dark alike), acting out [motion] over [hole]. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTouch(motion: GMotion, hole: Rect, p: Float, accent: Color) {
    if (motion == GMotion.NONE) return
    fun ease(a: Float, b: Float) = androidx.compose.animation.core.FastOutSlowInEasing.transform(((p - a) / (b - a)).coerceIn(0f, 1f))
    val c = hole.center
    var x = c.x
    var y = c.y
    var alpha = 1f
    var press = 0f
    when (motion) {
        GMotion.TAP -> { press = ease(0.3f, 0.4f) - ease(0.5f, 0.6f); alpha = ease(0.05f, 0.2f) - ease(0.75f, 0.9f) }
        GMotion.HOLD -> {
            // Lands near the top of Home, stays down while a ring fills (that's the long-press), lifts.
            y = hole.top + minOf(hole.height * 0.25f, 120.dp.toPx())
            press = ease(0.15f, 0.25f) - ease(0.75f, 0.85f)
            alpha = ease(0.05f, 0.15f) - ease(0.85f, 0.95f)
            val fill = ease(0.25f, 0.7f) * (1f - ease(0.75f, 0.8f))
            if (fill > 0f) drawArc(accent, -90f, 360f * fill, false, Offset(x - 40.dp.toPx(), y - 40.dp.toPx()), Size(80.dp.toPx(), 80.dp.toPx()), style = Stroke(4.dp.toPx()))
        }
        GMotion.PULL -> {
            // Search is a tap here, or a pull down on any list: the dot taps, then shows the pull above the bar.
            if (p < 0.45f) { press = ease(0.12f, 0.2f) - ease(0.28f, 0.36f); alpha = ease(0.02f, 0.1f) - ease(0.36f, 0.44f) }
            else {
                x = hole.center.x
                y = hole.top - 260.dp.toPx() + 160.dp.toPx() * ease(0.55f, 0.85f)
                press = ease(0.5f, 0.55f) - ease(0.85f, 0.9f)
                alpha = ease(0.47f, 0.55f) - ease(0.88f, 0.97f)
            }
        }
        GMotion.SWIPE_SIDE -> {
            // Right (up a folder), back to the middle, left (back down).
            val reach = hole.width * 0.3f
            x = c.x + reach * ease(0.1f, 0.35f) - reach * ease(0.45f, 0.55f) - reach * ease(0.6f, 0.85f) + reach * ease(0.9f, 1f)
            press = ease(0.05f, 0.1f) - ease(0.35f, 0.4f) + ease(0.55f, 0.6f) - ease(0.85f, 0.9f)
            alpha = (ease(0.02f, 0.08f) - ease(0.38f, 0.44f)) + (ease(0.53f, 0.58f) - ease(0.88f, 0.94f))
        }
        GMotion.NONE -> Unit
    }
    alpha = alpha.coerceIn(0f, 1f)
    if (alpha <= 0.01f) return
    val radius = 26.dp.toPx() * (1f - 0.18f * press)
    val o = Offset(x, y)
    drawCircle(accent.copy(alpha = (0.35f + 0.3f * press) * alpha), radius, o)
    drawCircle(Color.White.copy(alpha = alpha), radius, o, style = Stroke(3.dp.toPx()))
    drawCircle(Color.Black.copy(alpha = 0.6f * alpha), radius + 2.dp.toPx(), o, style = Stroke(1.dp.toPx()))
}
