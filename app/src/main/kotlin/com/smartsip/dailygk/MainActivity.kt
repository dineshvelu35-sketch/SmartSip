package com.smartsip.dailygk

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import android.content.res.Configuration
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartsip.dailygk.data.model.AppThemeMode
import com.smartsip.dailygk.data.model.Language
import com.smartsip.dailygk.data.model.FontScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.LaunchedEffect
import com.smartsip.dailygk.ui.navigation.SmartSipNavGraph
import com.smartsip.dailygk.ui.theme.SmartSipTheme
import kotlinx.coroutines.flow.combine

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }

    private fun requestNotificationPermissionIfNeeded() {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Keep the native (static, always-light) splash on screen until the saved theme/
        // language preference has actually loaded, instead of letting Compose draw its own
        // LoadingScreen frame first. This removes the only other window in the cold-start path
        // where a system-dependent frame could have been visible before the fix above.
        var preferencesLoaded = false
        splashScreen.setKeepOnScreenCondition { !preferencesLoaded }

        val container = (application as SmartSipApplication).container

        setContent {
            val bootstrapState by combine(
                container.userPreferencesRepository.themeMode,
                container.userPreferencesRepository.onboardingComplete,
                container.userPreferencesRepository.language,
                container.userPreferencesRepository.fontScale,
            ) { theme, onboardingDone, lang, font -> BootstrapState(theme, onboardingDone, lang, font) }
                .collectAsStateWithLifecycle(initialValue = null)

            val state = bootstrapState
            LaunchedEffect(state) { if (state != null) preferencesLoaded = true }
            if (state == null) {
                // Bug fix (critical theme-inversion report): this used to force
                // AppThemeMode.SYSTEM for the one or two frames before the saved preference
                // loads from DataStore. If the user had explicitly chosen Light but the phone's
                // system setting was Dark (or vice-versa), every cold start flashed the WRONG
                // theme for a frame before snapping to the user's real choice -- visible as
                // "colour inversion when the device is in Dark Mode". LIGHT matches both the
                // static splash screen theme and the documented app default, so there is nothing
                // left in the cold-start path that can flip based on the system setting (the
                // setKeepOnScreenCondition above means this normally never gets a visible frame
                // at all; this is the defense-in-depth fallback for the rare case it does).
                SmartSipTheme(themeMode = AppThemeMode.LIGHT) { LoadingScreen() }
            } else {
                // In-app language switch: wrap the context so stringResource() follows the user's
                // chosen language immediately, independent of the device locale, with no restart.
                val base = LocalContext.current
                // IMPORTANT: this must stay a ContextWrapper around the Activity. A bare
                // createConfigurationContext() result is not an Activity, which crashed Settings
                // (no ActivityResultRegistryOwner, dialogs without a window token, startActivity without NEW_TASK).
                val localized = remember(state.language, base) {
                    val config = Configuration(base.resources.configuration)
                    config.setLocale(Locale.forLanguageTag(state.language.code))
                    LocalizedActivityContext(base, base.createConfigurationContext(config).resources)
                }
                val baseDensity = LocalDensity.current
                LaunchedEffect(state.onboardingComplete) {
                    if (state.onboardingComplete) requestNotificationPermissionIfNeeded()
                }
                CompositionLocalProvider(
                    LocalContext provides localized,
                    androidx.activity.compose.LocalActivityResultRegistryOwner provides this@MainActivity,
                    LocalConfiguration provides localized.resources.configuration,
                    // User font-size setting scales text only (spec: adjustable font sizes).
                    LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * state.fontScale.multiplier),
                ) {
                    SmartSipTheme(themeMode = state.themeMode) {
                        SmartSipNavGraph(
                            container = container,
                            startAtOnboarding = !state.onboardingComplete,
                        )
                    }
                }
            }
        }
    }
}

/** Activity-aware context whose resources follow the in-app language. */
internal class LocalizedActivityContext(base: android.content.Context, private val localizedResources: android.content.res.Resources) :
    android.content.ContextWrapper(base) {
    override fun getResources(): android.content.res.Resources = localizedResources
}

private data class BootstrapState(val themeMode: AppThemeMode, val onboardingComplete: Boolean, val language: Language, val fontScale: FontScale)

@Composable
private fun LoadingScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}
