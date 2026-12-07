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
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/** False when the user turned animations off in Lite Files or in the phone's settings. */
val LocalMotion = staticCompositionLocalOf { true }

const val MotionMs = 180

/** True when the phone's "Remove animations" (animator duration scale 0) is on. */
fun systemReducedMotion(ctx: Context): Boolean =
    runCatching { SystemSettings.Global.getFloat(ctx.contentResolver, SystemSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
        .getOrDefault(false)

@Composable
fun <T> motionSpec(ms: Int = MotionMs): FiniteAnimationSpec<T> =
    if (LocalMotion.current) tween(ms, easing = FastOutSlowInEasing) else snap()

/** Cross-fade for AnimatedContent, or an instant swap when motion is off. */
fun <S> AnimatedContentTransitionScope<S>.fadeSwap(motion: Boolean): ContentTransform =
    if (motion) (fadeIn(tween(MotionMs)) togetherWith fadeOut(tween(MotionMs / 2))).using(SizeTransform(clip = false))
    else EnterTransition.None togetherWith ExitTransition.None

/** Fades content in and lifts it slightly each time [key] changes (a new folder, a new screen). */
@Composable
fun Modifier.enterOnChange(key: Any?): Modifier {
    val motion = LocalMotion.current
    val a = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(key, motion) {
        if (!motion) { a.snapTo(1f); return@LaunchedEffect }
        a.snapTo(0f)
        a.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
    }
    val dy = with(LocalDensity.current) { 12.dp.toPx() }
    return this.graphicsLayer {
        alpha = a.value
        translationY = (1f - a.value) * dy
    }
}
