package com.dockit.app.ui.theme

import android.app.Activity
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = Violet,
    onPrimary = Color.White,
    primaryContainer = VioletSoft,
    onPrimaryContainer = Color(0xFF21175F),
    secondary = Color(0xFF625B75),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0ECF8),
    onSecondaryContainer = Color(0xFF211A33),
    tertiary = Success,
    onTertiary = Color.White,
    tertiaryContainer = SuccessSoft,
    onTertiaryContainer = Color(0xFF053B29),
    background = Paper,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF1EEF7),
    onSurfaceVariant = Muted,
    outline = Line,
    outlineVariant = Color(0xFFE9E4F0),
    error = Danger,
    onError = Color.White,
    errorContainer = Color(0xFFFCE9E6),
    onErrorContainer = Color(0xFF5B120C),
    inverseSurface = Color(0xFF2F2B38),
    inverseOnSurface = Color(0xFFF6F2FB),
    inversePrimary = Color(0xFFC9C0FF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB3A6FF),
    onPrimary = Color(0xFF241A66),
    primaryContainer = Color(0xFF382E75),
    onPrimaryContainer = Color(0xFFE9E4FF),
    secondary = Color(0xFFC9C1DE),
    onSecondary = Color(0xFF2C2739),
    secondaryContainer = Color(0xFF3A3448),
    onSecondaryContainer = Color(0xFFE9E2F7),
    tertiary = Color(0xFF57DBA8),
    onTertiary = Color(0xFF043825),
    tertiaryContainer = Color(0xFF0B5138),
    onTertiaryContainer = Color(0xFFB7F5DB),
    background = Color(0xFF0F0E13),
    onBackground = Color(0xFFF3F0F8),
    surface = Color(0xFF17161D),
    onSurface = Color(0xFFF3F0F8),
    surfaceVariant = Color(0xFF211F2A),
    onSurfaceVariant = Color(0xFFA8A1B7),
    outline = Color(0xFF3B3648),
    outlineVariant = Color(0xFF2A2734),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFE9E4F0),
    inverseOnSurface = Color(0xFF1B1822),
    inversePrimary = Violet,
)

val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}

@Composable
fun DocKitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    val reducedMotion = rememberReducedMotion()

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
