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
    surfaceVariant = LightBackground,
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

/**
 * The ONLY place in this app allowed to call [isSystemInDarkTheme], and only when [themeMode]
 * is [AppThemeMode.SYSTEM] — i.e. the user explicitly asked to follow the OS. When the user has
 * picked LIGHT or DARK explicitly, the OS dark-mode setting is never consulted, so toggling the
 * phone's system dark mode cannot silently flip SmartSip's appearance (spec section 17: "the
 * in-app theme setting must be fully independent of the Android system theme").
 *
 * This deliberately does NOT use Android 12+ dynamic color (`dynamicLightColorScheme` /
 * `dynamicDarkColorScheme`) — the brand palette in spec section 16 is fixed and must render
 * identically on every device, not be tinted by the user's wallpaper.
 */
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
