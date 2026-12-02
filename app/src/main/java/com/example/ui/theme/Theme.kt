package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.blackbrowser.data.preferences.AppThemeMode

private val BlackBrowserDarkColorScheme = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = ObsidianBackground,
    primaryContainer = CyanContainer,
    onPrimaryContainer = OnCyanContainer,
    secondary = CyanSecondary,
    onSecondary = ObsidianBackground,
    secondaryContainer = ObsidianSurfaceElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = SecureGreen,
    onTertiary = ObsidianBackground,
    background = ObsidianBackground,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = DangerRed,
    onError = Color.White,
)

private val BlackBrowserIncognitoColorScheme = darkColorScheme(
    primary = IncognitoAccent,
    onPrimary = IncognitoBackground,
    primaryContainer = Color(0xFF2B1D54),
    onPrimaryContainer = Color(0xFFEBDFFF),
    secondary = IncognitoSecondary,
    onSecondary = IncognitoBackground,
    secondaryContainer = IncognitoSurfaceElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = CyanPrimary,
    onTertiary = IncognitoBackground,
    background = IncognitoBackground,
    onBackground = TextPrimary,
    surface = IncognitoSurface,
    onSurface = TextPrimary,
    surfaceVariant = IncognitoSurfaceElevated,
    onSurfaceVariant = Color(0xFFC2B7DF),
    surfaceContainerLowest = IncognitoBackground,
    surfaceContainerLow = IncognitoSurface,
    surfaceContainer = IncognitoSurfaceElevated,
    surfaceContainerHigh = Color(0xFF261D42),
    outline = Color(0xFF3E3163),
    outlineVariant = Color(0xFF241C3D),
    error = DangerRed,
    onError = Color.White,
)

private val BlackBrowserLightColorScheme = lightColorScheme(
    primary = LightCyanPrimary,
    onPrimary = Color.White,
    primaryContainer = LightCyanContainer,
    onPrimaryContainer = Color(0xFF001F28),
    secondary = LightCyanSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceElevated,
    onSecondaryContainer = LightTextPrimary,
    tertiary = Color(0xFF0B8A5C),
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightSurfaceElevated,
    surfaceContainerHigh = Color(0xFFD9E3EE),
    outline = LightOutline,
    outlineVariant = Color(0xFFE2E9F2),
    error = Color(0xFFD32F2F),
    onError = Color.White,
)

val BlackBrowserShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun BlackBrowserTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    isIncognito: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when {
        isIncognito -> true
        themeMode == AppThemeMode.DARK -> true
        themeMode == AppThemeMode.LIGHT -> false
        else -> systemDark
    }

    val colorScheme = when {
        isIncognito -> BlackBrowserIncognitoColorScheme
        useDark -> BlackBrowserDarkColorScheme
        else -> BlackBrowserLightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = BlackBrowserShapes,
        content = content,
    )
}
