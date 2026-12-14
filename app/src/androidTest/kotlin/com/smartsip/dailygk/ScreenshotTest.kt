package com.smartsip.dailygk

import android.graphics.Bitmap
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.smartsip.dailygk.TestSupport.clickableText
import com.smartsip.dailygk.TestSupport.tab
import com.smartsip.dailygk.TestSupport.waitForText
import com.smartsip.dailygk.TestSupport.waitUntilSafe
import com.smartsip.dailygk.data.model.AppThemeMode
import com.smartsip.dailygk.data.model.Language
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.io.File

/** Captures real emulator screenshots (all four languages, light + dark) that CI attaches to the debug-latest release. */
@RunWith(AndroidJUnit4::class)
class ScreenshotTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val chain: RuleChain = RuleChain.outerRule(PrefsRule()).around(compose).around(FailureScreenshotRule())

    private fun shot(name: String) {
        compose.waitForIdle(); Thread.sleep(700)
        val bmp = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val dir = File(TestSupport.app.getExternalFilesDir(null), "screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
    }

    @Test fun captureScreens() {
        val combos = listOf(
            Triple(Language.ENGLISH, AppThemeMode.LIGHT, "en_light"), Triple(Language.ENGLISH, AppThemeMode.DARK, "en_dark"),
            Triple(Language.TAMIL, AppThemeMode.LIGHT, "ta_light"), Triple(Language.TELUGU, AppThemeMode.LIGHT, "te_light"),
            Triple(Language.HINDI, AppThemeMode.LIGHT, "hi_light"),
        )
        for ((lang, theme, tag) in combos) {
            TestSupport.configure(lang, theme)
            compose.tab(lang, R.string.nav_home); shot("01_home_$tag")
            compose.tab(lang, R.string.nav_quiz); shot("02_quiz_modes_$tag")
            compose.tab(lang, R.string.nav_explore); shot("03_explore_$tag")
            compose.tab(lang, R.string.nav_profile); shot("04_profile_$tag")
            val desc = TestSupport.str(lang, R.string.settings_title)
            compose.waitUntilSafe(20_000) { compose.onAllNodes(hasContentDescription(desc)).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription(desc).performClick()
            compose.waitForText(TestSupport.str(lang, R.string.settings_section_general)); shot("05_settings_$tag")
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        }
        // a question screen in Tamil (long translated text)
        TestSupport.configure(Language.TAMIL, AppThemeMode.LIGHT)
        compose.tab(Language.TAMIL, R.string.nav_quiz)
        compose.clickableText(TestSupport.str(Language.TAMIL, R.string.quiz_mode_quick)).performClick()
        compose.clickableText(TestSupport.str(Language.TAMIL, R.string.difficulty_mixed)).performClick()
        compose.waitUntilSafe(20_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("answer_option")).fetchSemanticsNodes().isNotEmpty() }
        shot("06_quiz_question_ta")
    }
}
