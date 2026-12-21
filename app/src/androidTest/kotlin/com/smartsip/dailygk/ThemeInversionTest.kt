package com.smartsip.dailygk

import android.graphics.Color
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.smartsip.dailygk.data.model.AppThemeMode
import com.smartsip.dailygk.data.model.Language
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Light must stay light and Dark stay dark whatever the phone is set to; only Follow System
 * follows it. Checked on real pixels: the screen is captured and the background sampled.
 */
@RunWith(AndroidJUnit4::class)
class ThemeInversionTest {
    private val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation

    private fun shell(cmd: String): String =
        android.os.ParcelFileDescriptor.AutoCloseInputStream(uiAutomation.executeShellCommand(cmd))
            .bufferedReader().use { it.readText().trim() }

    private fun setPhoneDark(dark: Boolean) {
        shell("cmd uimode night ${if (dark) "yes" else "no"}")
        Thread.sleep(800)
    }

    /** Brightness (0..1) of the background strip along the left edge, mid-screen. */
    private fun backgroundBrightness(): Double {
        val shot = uiAutomation.takeScreenshot() ?: error("no screenshot")
        val samples = (0 until 20).map { i ->
            val p = shot.getPixel(6, shot.height * 3 / 10 + i * shot.height / 50)
            (0.299 * Color.red(p) + 0.587 * Color.green(p) + 0.114 * Color.blue(p)) / 255.0
        }
        return samples.sorted()[samples.size / 2]
    }

    private fun brightnessWith(theme: AppThemeMode, phoneDark: Boolean, name: String): Double {
        setPhoneDark(phoneDark)
        runCatching { uiAutomation.grantRuntimePermission(TestSupport.app.packageName, "android.permission.POST_NOTIFICATIONS") }
        TestSupport.configure(Language.ENGLISH, theme)
        ActivityScenario.launch(MainActivity::class.java).use {
            Thread.sleep(3000) // splash, first composition and the theme preference
            Screens.capture(name)
            return backgroundBrightness()
        }
    }

    @After fun restorePhone() = setPhoneDark(false)

    @Test fun appThemeIsIndependentOfPhoneDarkMode() {
        for (phoneDark in listOf(false, true)) for (theme in AppThemeMode.entries) {
            val expectDark = theme == AppThemeMode.DARK || (theme == AppThemeMode.SYSTEM && phoneDark)
            val phone = if (phoneDark) "dark" else "light"
            val b = brightnessWith(theme, phoneDark, "theme_${theme.name.lowercase()}_phone_$phone")
            assertTrue("App ${theme.name} on a $phone phone: background brightness $b", if (expectDark) b < 0.35 else b > 0.65)
        }
    }

    /**
     * Phone makers' "dark mode for third-party apps" (ColorOS, OxygenOS, MIUI...) can't be run on
     * an emulator. What they and Android's force dark have in common is that they only touch apps
     * whose theme says it is light, so check that ours doesn't.
     */
    @Test fun platformThemeIsNotMarkedLight() {
        TestSupport.configure(Language.ENGLISH, AppThemeMode.LIGHT)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val a = activity.theme.obtainStyledAttributes(intArrayOf(android.R.attr.isLightTheme))
                val light = a.getBoolean(0, true)
                a.recycle()
                assertTrue("activity theme must have isLightTheme=false", !light)
            }
        }
    }

    /**
     * Android's own force-dark ("Override force-dark" in developer options) is read when the app
     * process starts, so scripts/run_emulator_tests.sh runs this again in a second pass with it
     * switched on. Skipped in the normal pass.
     */
    @Test fun lightThemeSurvivesForcedDark() {
        assumeTrue("force-dark not enabled for this run", shell("getprop debug.hwui.force_dark") == "true")
        val b = brightnessWith(AppThemeMode.LIGHT, phoneDark = true, name = "theme_light_forced_dark")
        assertTrue("Light theme under forced dark: background brightness $b", b > 0.65)
    }
}
