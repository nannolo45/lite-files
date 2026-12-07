package dev.litefiles.ui

import android.content.Context
import android.provider.Settings as SystemSettings
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.litefiles.data.MotionLevel

/** The motion level in effect (the user's choice, forced to OFF when the phone's animations are off). */
val LocalMotionLevel = staticCompositionLocalOf { MotionLevel.NORMAL }

/** True unless motion is off. */
val LocalMotion = staticCompositionLocalOf { true }

const val MotionMs = 180

/** True when the phone's "Remove animations" (animator duration scale 0) is on. */
fun systemReducedMotion(ctx: Context): Boolean =
    runCatching { SystemSettings.Global.getFloat(ctx.contentResolver, SystemSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
        .getOrDefault(false)

/** Base duration for the current level: longer and more visible at Normal. */
@Composable
fun motionMs(base: Int = MotionMs): Int = when (LocalMotionLevel.current) {
    MotionLevel.NORMAL -> (base * 1.6f).toInt()
    MotionLevel.SUBTLE -> base
    MotionLevel.OFF -> 0
}

@Composable
fun <T> motionSpec(ms: Int = MotionMs): FiniteAnimationSpec<T> = when (LocalMotionLevel.current) {
    MotionLevel.NORMAL -> tween((ms * 1.6f).toInt(), easing = FastOutSlowInEasing)
    MotionLevel.SUBTLE -> tween(ms, easing = FastOutSlowInEasing)
    MotionLevel.OFF -> snap()
}

/** Springy movement for things being rearranged: a visible overshoot at Normal, a plain glide at Subtle. */
@Composable
fun <T> moveSpec(): FiniteAnimationSpec<T> = when (LocalMotionLevel.current) {
    MotionLevel.NORMAL -> spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)
    MotionLevel.SUBTLE -> tween(MotionMs, easing = FastOutSlowInEasing)
    MotionLevel.OFF -> snap()
}

/** Transition for AnimatedContent: fade (plus a small rise at Normal), or an instant swap when off. */
fun <S> AnimatedContentTransitionScope<S>.fadeSwap(level: MotionLevel): ContentTransform = when (level) {
    MotionLevel.NORMAL -> ((fadeIn(tween(280)) + slideInVertically(tween(280)) { it / 6 }) togetherWith fadeOut(tween(140)))
        .using(SizeTransform(clip = false))
    MotionLevel.SUBTLE -> (fadeIn(tween(MotionMs)) togetherWith fadeOut(tween(MotionMs / 2))).using(SizeTransform(clip = false))
    MotionLevel.OFF -> EnterTransition.None togetherWith ExitTransition.None
}

/** Fades content in and lifts it each time [key] changes (a new folder, a new screen). */
@Composable
fun Modifier.enterOnChange(key: Any?): Modifier {
    val level = LocalMotionLevel.current
    val a = remember { Animatable(if (level == MotionLevel.OFF) 1f else 0f) }
    LaunchedEffect(key, level) {
        if (level == MotionLevel.OFF) { a.snapTo(1f); return@LaunchedEffect }
        a.snapTo(0f)
        a.animateTo(1f, tween(if (level == MotionLevel.NORMAL) 340 else 200, easing = FastOutSlowInEasing))
    }
    val dy = with(LocalDensity.current) { (if (level == MotionLevel.NORMAL) 28.dp else 10.dp).toPx() }
    return this.graphicsLayer {
        alpha = a.value
        translationY = (1f - a.value) * dy
    }
}
