package dev.litefiles.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import dev.litefiles.data.Settings
import dev.litefiles.data.ThemeMode

val AccentChoices = listOf(
    0xFF1E5BD8, 0xFF0B8A7A, 0xFF2E7D32, 0xFF7CB342, 0xFFF9A825, 0xFFEF6C00,
    0xFFD32F2F, 0xFFC2185B, 0xFF8E24AA, 0xFF5E35B1, 0xFF546E7A, 0xFF6D4C41,
)

private fun onColor(c: Color) = if (c.luminance() > 0.5f) Color(0xFF111111) else Color.White

private fun schemeFromAccent(accent: Color, dark: Boolean): ColorScheme {
    return if (dark) {
        val primary = lerp(accent, Color.White, 0.35f)
        val container = lerp(accent, Color.Black, 0.55f)
        darkColorScheme(
            primary = primary,
            onPrimary = onColor(primary),
            primaryContainer = container,
            onPrimaryContainer = lerp(accent, Color.White, 0.85f),
            secondary = primary,
            onSecondary = onColor(primary),
            secondaryContainer = lerp(accent, Color(0xFF1A1A1A), 0.75f),
            onSecondaryContainer = lerp(accent, Color.White, 0.85f),
            tertiary = primary,
            surfaceTint = primary,
        )
    } else {
        val container = lerp(accent, Color.White, 0.82f)
        lightColorScheme(
            primary = accent,
            onPrimary = onColor(accent),
            primaryContainer = container,
            onPrimaryContainer = lerp(accent, Color.Black, 0.6f),
            secondary = accent,
            onSecondary = onColor(accent),
            secondaryContainer = lerp(accent, Color.White, 0.88f),
            onSecondaryContainer = lerp(accent, Color.Black, 0.6f),
            tertiary = accent,
            surfaceTint = accent,
        )
    }
}

@Composable
fun isDark(settings: Settings): Boolean = when (settings.themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun LiteFilesTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = isDark(settings)
    val context = LocalContext.current
    var scheme = if (settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        schemeFromAccent(Color(settings.accent), dark)
    }
    if (dark && settings.amoled) {
        scheme = scheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0A0A0A),
            surfaceContainer = Color(0xFF111111),
            surfaceContainerHigh = Color(0xFF181818),
            surfaceContainerHighest = Color(0xFF202020),
        )
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val ctrl = WindowCompat.getInsetsController(window, view)
            ctrl.isAppearanceLightStatusBars = !dark
            ctrl.isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
