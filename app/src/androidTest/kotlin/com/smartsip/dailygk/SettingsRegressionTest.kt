package com.smartsip.dailygk

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.smartsip.dailygk.TestSupport.clickableText
import com.smartsip.dailygk.TestSupport.tab
import com.smartsip.dailygk.TestSupport.waitForText
import com.smartsip.dailygk.TestSupport.waitUntilSafe
import com.smartsip.dailygk.data.model.AppThemeMode
import com.smartsip.dailygk.data.model.Language
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * Regression for the crash when tapping Settings: MainActivity used to replace LocalContext with a
 * non-Activity context, so rememberLauncherForActivityResult threw as soon as Settings was composed.
 * Opens Settings in every language x theme combination (settings apply live, no relaunch needed).
 */
@RunWith(AndroidJUnit4::class)
class SettingsRegressionTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val chain: RuleChain = RuleChain.outerRule(PrefsRule()).around(compose).around(FailureScreenshotRule())

    private fun openSettings(lang: Language) {
        compose.tab(lang, R.string.nav_profile)
        val desc = TestSupport.str(lang, R.string.settings_title)
        compose.waitUntilSafe(20_000) { compose.onAllNodes(hasContentDescription(desc)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription(desc).performClick()
        compose.waitForText(TestSupport.str(lang, R.string.settings_section_general))
    }

    private fun back() { compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }; compose.waitForIdle() }

    @Test fun settingsOpensInEveryLanguageAndTheme() {
        for (lang in Language.entries) for (theme in AppThemeMode.entries) {
            TestSupport.configure(lang, theme)
            openSettings(lang)
            compose.onNodeWithText(TestSupport.str(lang, R.string.settings_section_general)).assertExists("Settings not shown for $lang/$theme")
            back()
        }
    }

    @Test fun everySettingsOptionIsClickableWithoutCrashing() {
        val en = Language.ENGLISH
        openSettings(en)
        fun click(resId: Int) { compose.clickableText(TestSupport.str(en, resId)).performScrollTo().performClick(); compose.waitForIdle() }
        click(R.string.settings_theme_dark); click(R.string.settings_theme_system); click(R.string.settings_theme_light)
        for (l in listOf(R.string.language_name_ta, R.string.language_name_te, R.string.language_name_hi, R.string.language_name_en)) click(l)
        for (label in listOf("A−", "A+", "A++", "A")) { compose.onNodeWithText(label).performScrollTo().performClick(); compose.waitForIdle() }
        for (label in listOf("0.75×", "1.25×", "1×")) { compose.onNodeWithText(label).performScrollTo().performClick(); compose.waitForIdle() }
        click(R.string.settings_bilingual_learning); click(R.string.settings_bilingual_learning)
        click(R.string.settings_daily_notifications); click(R.string.settings_daily_notifications)
        click(R.string.settings_tts); click(R.string.settings_tts)
        click(R.string.settings_quiz_sound_effects); click(R.string.settings_quiz_sound_effects)
        click(R.string.settings_vibration); click(R.string.settings_vibration)
        click(R.string.settings_test_notification)
        click(R.string.settings_clear_search_history)
        click(R.string.settings_reset_progress)
        compose.clickableText(TestSupport.str(en, R.string.common_cancel)).performClick()
        // Refer a Friend launches Android's own share sheet -- an external, out-of-process
        // intent this in-process Compose test can't safely drive or assert on, so it is
        // deliberately not clicked here. Explore More Apps stays hidden until a verified Play
        // Store link is configured (util/SiblingApps.kt); confirm it does NOT appear.
        compose.onAllNodesWithText(TestSupport.str(en, R.string.settings_explore_more_apps)).assertCountEquals(0)
        click(R.string.privacy_policy_title)
        compose.waitForText(TestSupport.str(en, R.string.privacy_policy_intro))
    }
}
