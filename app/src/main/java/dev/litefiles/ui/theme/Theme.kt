package dev.litefiles.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import dev.litefiles.R
import dev.litefiles.data.Settings
import dev.litefiles.data.ThemeMode

/** Swiss palette: a few strong, flat accents. */
val AccentChoices = listOf(
    0xFFE0400A, 0xFFD7191C, 0xFF1046D8, 0xFF0A7F5A, 0xFFF2B400, 0xFF7A3DD8, 0xFF000000, 0xFF6B6B6B,
)

val InterTight = FontFamily(
    Font(R.font.inter_tight_regular, FontWeight.Normal),
    Font(R.font.inter_tight_medium, FontWeight.Medium),
    Font(R.font.inter_tight_bold, FontWeight.Bold),
    Font(R.font.inter_tight_extrabold, FontWeight.ExtraBold),
)

private fun t(size: Int, weight: FontWeight, spacing: Float = 0f, line: Int = (size * 1.3).toInt()) =
    TextStyle(fontFamily = InterTight, fontWeight = weight, fontSize = size.sp, letterSpacing = spacing.sp, lineHeight = line.sp)

private val SwissType = Typography(
    displaySmall = t(40, FontWeight.ExtraBold, -1.5f, 42),
    headlineMedium = t(32, FontWeight.ExtraBold, -1f, 34),
    headlineSmall = t(26, FontWeight.ExtraBold, -0.8f, 30),
    titleLarge = t(20, FontWeight.Bold, -0.3f),
    titleMedium = t(16, FontWeight.Bold),
    titleSmall = t(14, FontWeight.Bold),
    bodyLarge = t(15, FontWeight.Normal),
    bodyMedium = t(14, FontWeight.Normal),
    bodySmall = t(12, FontWeight.Normal),
    labelLarge = t(14, FontWeight.Bold),
    labelMedium = t(12, FontWeight.Medium),
    labelSmall = t(10, FontWeight.Bold, 1f),
)

private val Sharp = RoundedCornerShape(0)
private val SwissShapes = Shapes(extraSmall = Sharp, small = Sharp, medium = Sharp, large = Sharp, extraLarge = Sharp)

private fun onColor(c: Color) = if (c.luminance() > 0.5f) Color.Black else Color.White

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
    val accent = if (settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).primary
    } else Color(settings.accent).let { if (dark && it == Color.Black) Color.White else it }
    val scheme = if (dark) {
        val bg = if (settings.amoled) Color.Black else Color(0xFF0E0E0E)
        darkColorScheme(
            primary = accent, onPrimary = onColor(accent),
            primaryContainer = accent, onPrimaryContainer = onColor(accent),
            secondary = Color.White, onSecondary = Color.Black,
            secondaryContainer = Color.White, onSecondaryContainer = Color.Black,
            tertiary = accent,
            background = bg, onBackground = Color.White,
            surface = bg, onSurface = Color.White,
            surfaceVariant = Color(0xFF1C1C1C), onSurfaceVariant = Color(0xFF9A9A9A),
            surfaceContainerLowest = bg, surfaceContainerLow = Color(0xFF141414),
            surfaceContainer = Color(0xFF171717), surfaceContainerHigh = Color(0xFF1C1C1C),
            surfaceContainerHighest = Color(0xFF242424),
            outline = Color.White, outlineVariant = Color(0xFF2A2A2A),
            error = Color(0xFFFF5A4A), surfaceTint = Color.Transparent,
            inverseSurface = Color.White, inverseOnSurface = Color.Black,
        )
    } else {
        lightColorScheme(
            primary = accent, onPrimary = onColor(accent),
            primaryContainer = accent, onPrimaryContainer = onColor(accent),
            secondary = Color.Black, onSecondary = Color.White,
            secondaryContainer = Color.Black, onSecondaryContainer = Color.White,
            tertiary = accent,
            background = Color.White, onBackground = Color.Black,
            surface = Color.White, onSurface = Color.Black,
            surfaceVariant = Color(0xFFF2F2F2), onSurfaceVariant = Color(0xFF555555),
            surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F7F7),
            surfaceContainer = Color(0xFFF2F2F2), surfaceContainerHigh = Color(0xFFEDEDED),
            surfaceContainerHighest = Color(0xFFE5E5E5),
            outline = Color.Black, outlineVariant = Color(0xFFE5E5E5),
            error = Color(0xFFD7191C), surfaceTint = Color.Transparent,
            inverseSurface = Color.Black, inverseOnSurface = Color.White,
        )
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val ctrl = WindowCompat.getInsetsController(window, view)
            ctrl.isAppearanceLightStatusBars = !dark
            ctrl.isAppearanceLightNavigationBars = false // the bottom bar is always black
        }
    }
    MaterialTheme(colorScheme = scheme, typography = SwissType, shapes = SwissShapes, content = content)
}
