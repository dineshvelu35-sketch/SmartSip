package com.smartsip.dailygk.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.smartsip.dailygk.data.model.AppThemeMode

private val LightColors = lightColorScheme(
    primary = PrimaryIndigo,
    onPrimary = OnPrimaryWhite,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryPurple,
    onSecondary = OnPrimaryWhite,
    tertiary = AccentAmber,
    // tertiaryContainer is repurposed app-wide as the "correct / unlocked / learned" state
    // (quiz answers, achievements, calendar), so it is pinned to brand green, not amber.
    tertiaryContainer = SuccessContainerLight,
    onTertiaryContainer = OnSuccessContainerLight,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightCard,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    error = ErrorRed,
    onError = OnPrimaryWhite,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
)

private val DarkColors = darkColorScheme(
    primary = SecondaryPurple,
    onPrimary = OnPrimaryWhite,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = AccentAmber,
    onSecondary = DarkBackground,
    tertiary = AccentAmber,
    tertiaryContainer = SuccessContainerDark,
    onTertiaryContainer = OnSuccessContainerDark,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkCard,
    onSurfaceVariant = DarkTextSecondary,
    error = ErrorRed,
    onError = OnPrimaryWhite,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
)

/** Extra brand colors Material3's ColorScheme has no slot for, exposed via a CompositionLocal-free helper. */
object SmartSipExtraColors {
    val success = SuccessGreen
}

// The only caller of isSystemInDarkTheme(), and only for Follow System. No dynamic colour:
// the brand palette should look the same on every phone, whatever the wallpaper.
/** Light and Dark ignore the phone setting; only Follow System reads it. Unit tested for all six combinations. */
inline fun resolveDarkTheme(themeMode: AppThemeMode, systemIsDark: () -> Boolean): Boolean = when (themeMode) {
    AppThemeMode.LIGHT -> false
    AppThemeMode.DARK -> true
    AppThemeMode.SYSTEM -> systemIsDark()
}

@Composable
fun SmartSipTheme(
    themeMode: AppThemeMode,
    content: @Composable () -> Unit,
) {
    // isSystemInDarkTheme() is evaluated only for SYSTEM, so a Light or Dark choice never
    // recomposes when the phone's dark mode changes.
    val useDarkTheme = resolveDarkTheme(themeMode) { isSystemInDarkTheme() }
    val colorScheme = if (useDarkTheme) DarkColors else LightColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            com.smartsip.dailygk.disableForcedDark(view)
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !useDarkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !useDarkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SmartSipTypography,
        content = content,
    )
}
