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
import com.smartsip.dailygk.ui.navigation.SmartSipNavGraph
import com.smartsip.dailygk.ui.theme.SmartSipTheme
import kotlinx.coroutines.flow.combine

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as SmartSipApplication).container

        setContent {
            val bootstrapState by combine(
                container.userPreferencesRepository.themeMode,
                container.userPreferencesRepository.onboardingComplete,
                container.userPreferencesRepository.language,
            ) { theme, onboardingDone, lang -> BootstrapState(theme, onboardingDone, lang) }
                .collectAsStateWithLifecycle(initialValue = null)

            val state = bootstrapState
            if (state == null) {
                SmartSipTheme(themeMode = AppThemeMode.SYSTEM) { LoadingScreen() }
            } else {
                // In-app language switch: wrap the context so stringResource() follows the user's
                // chosen language immediately, independent of the device locale, with no restart.
                val base = LocalContext.current
                val localized = remember(state.language, base) {
                    val config = Configuration(base.resources.configuration)
                    config.setLocale(Locale.forLanguageTag(state.language.code))
                    base.createConfigurationContext(config)
                }
                CompositionLocalProvider(
                    LocalContext provides localized,
                    LocalConfiguration provides localized.resources.configuration,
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

private data class BootstrapState(val themeMode: AppThemeMode, val onboardingComplete: Boolean, val language: Language)

@Composable
private fun LoadingScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}
