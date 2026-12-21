package com.smartsip.dailygk

import android.graphics.Bitmap
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.smartsip.dailygk.TestSupport.clickableText
import com.smartsip.dailygk.TestSupport.tab
import com.smartsip.dailygk.TestSupport.waitForText
import com.smartsip.dailygk.TestSupport.waitUntilSafe
import com.smartsip.dailygk.data.model.AppThemeMode
import com.smartsip.dailygk.data.model.FontScale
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
        Screens.capture(name)
    }

    private fun openCalendar(lang: Language) {
        val label = TestSupport.str(lang, R.string.home_on_this_day)
        compose.waitUntilSafe { compose.onAllNodes(androidx.compose.ui.test.hasText(label) and androidx.compose.ui.test.hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.clickableText(label).performScrollTo().performClick()
        compose.waitForText(TestSupport.str(lang, R.string.knowledge_calendar_title))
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
            openCalendar(lang); shot("07_calendar_$tag")
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.tab(lang, R.string.nav_quiz); shot("02_quiz_modes_$tag")
            compose.tab(lang, R.string.nav_explore); shot("03_explore_$tag")
            compose.tab(lang, R.string.nav_profile); shot("04_profile_$tag")
            if (tag == "en_light") {
                // Knowledge Passport details open from a stamp.
                val name = kotlinx.coroutines.runBlocking { TestSupport.container.contentRepository.getCategory("india_gk") }!!.nameEn
                val stamp = androidx.compose.ui.test.hasContentDescription("$name, ", substring = true)
                compose.onNode(stamp).performScrollTo().performClick()
                compose.waitForText(TestSupport.str(lang, R.string.common_close)); shot("04b_passport_details_$tag")
                compose.clickableText(TestSupport.str(lang, R.string.common_close)).performClick()
            }
            val desc = TestSupport.str(lang, R.string.settings_title)
            compose.waitUntilSafe(20_000) { compose.onAllNodes(hasContentDescription(desc)).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription(desc).performClick()
            compose.waitForText(TestSupport.str(lang, R.string.settings_section_general)); shot("05_settings_$tag")
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        }
        // The calendar at the largest font size, in Tamil (longest month and weekday names).
        TestSupport.configure(Language.TAMIL, AppThemeMode.LIGHT)
        kotlinx.coroutines.runBlocking { TestSupport.container.userPreferencesRepository.setFontScale(FontScale.EXTRA_LARGE) }
        compose.tab(Language.TAMIL, R.string.nav_home)
        openCalendar(Language.TAMIL); shot("08_calendar_ta_largest_font")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        kotlinx.coroutines.runBlocking { TestSupport.container.userPreferencesRepository.setFontScale(FontScale.DEFAULT) }

        // a question screen in Tamil (long translated text)
        TestSupport.configure(Language.TAMIL, AppThemeMode.LIGHT)
        compose.tab(Language.TAMIL, R.string.nav_quiz)
        compose.clickableText(TestSupport.str(Language.TAMIL, R.string.quiz_mode_quick)).performClick()
        compose.clickableText(TestSupport.str(Language.TAMIL, R.string.difficulty_mixed)).performClick()
        compose.waitUntilSafe(20_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("answer_option")).fetchSemanticsNodes().isNotEmpty() }
        shot("06_quiz_question_ta")
    }
}
