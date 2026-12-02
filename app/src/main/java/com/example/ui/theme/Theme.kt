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

private val ChromeDarkColorScheme = darkColorScheme(
    primary = ChromeDarkPrimary,
    onPrimary = Color(0xFF062E6F),
    primaryContainer = ChromeDarkPrimaryContainer,
    onPrimaryContainer = ChromeDarkOnPrimaryContainer,
    secondary = ChromeDarkSecondary,
    onSecondary = Color(0xFF062E6F),
    secondaryContainer = ChromeDarkSurfaceElevated,
    onSecondaryContainer = ChromeDarkTextPrimary,
    tertiary = Color(0xFF6DD58C),
    onTertiary = Color(0xFF0A3818),
    background = ChromeDarkBackground,
    onBackground = ChromeDarkTextPrimary,
    surface = ChromeDarkSurface,
    onSurface = ChromeDarkTextPrimary,
    surfaceVariant = ChromeDarkSurfaceElevated,
    onSurfaceVariant = ChromeDarkTextSecondary,
    surfaceContainerLowest = ChromeDarkBackground,
    surfaceContainerLow = ChromeDarkSurface,
    surfaceContainer = ChromeDarkSurfaceElevated,
    surfaceContainerHigh = ChromeDarkSurfaceHighest,
    outline = ChromeDarkOutline,
    outlineVariant = ChromeDarkOutlineSubtle,
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
)

private val ChromeIncognitoColorScheme = darkColorScheme(
    primary = IncognitoAccent,
    onPrimary = IncognitoBackground,
    primaryContainer = Color(0xFF3C4043),
    onPrimaryContainer = Color(0xFFE8EAED),
    secondary = IncognitoSecondary,
    onSecondary = IncognitoBackground,
    secondaryContainer = IncognitoSurfaceElevated,
    onSecondaryContainer = Color(0xFFE8EAED),
    tertiary = Color(0xFF81C995),
    onTertiary = IncognitoBackground,
    background = IncognitoBackground,
    onBackground = Color(0xFFE8EAED),
    surface = IncognitoSurface,
    onSurface = Color(0xFFE8EAED),
    surfaceVariant = IncognitoSurfaceElevated,
    onSurfaceVariant = Color(0xFFBDC1C6),
    surfaceContainerLowest = IncognitoBackground,
    surfaceContainerLow = IncognitoSurface,
    surfaceContainer = IncognitoSurfaceElevated,
    surfaceContainerHigh = Color(0xFF3C4043),
    outline = Color(0xFF5F6368),
    outlineVariant = Color(0xFF3C4043),
    error = Color(0xFFF28B82),
    onError = IncognitoBackground,
)

private val ChromeLightColorScheme = lightColorScheme(
    primary = ChromeLightPrimary,
    onPrimary = Color.White,
    primaryContainer = ChromeLightPrimaryContainer,
    onPrimaryContainer = ChromeLightOnPrimaryContainer,
    secondary = ChromeLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = ChromeLightSurfaceElevated,
    onSecondaryContainer = ChromeLightTextPrimary,
    tertiary = SecureGreen,
    onTertiary = Color.White,
    background = ChromeLightBackground,
    onBackground = ChromeLightTextPrimary,
    surface = ChromeLightSurface,
    onSurface = ChromeLightTextPrimary,
    surfaceVariant = ChromeLightSurfaceElevated,
    onSurfaceVariant = ChromeLightTextSecondary,
    surfaceContainerLowest = ChromeLightBackground,
    surfaceContainerLow = ChromeLightSurface,
    surfaceContainer = ChromeLightSurfaceElevated,
    surfaceContainerHigh = ChromeLightSurfaceHighest,
    outline = ChromeLightOutline,
    outlineVariant = ChromeLightOutlineSubtle,
    error = DangerRed,
    onError = Color.White,
)

val BlackBrowserShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun BlackBrowserTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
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
        isIncognito -> ChromeIncognitoColorScheme
        useDark -> ChromeDarkColorScheme
        else -> ChromeLightColorScheme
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
