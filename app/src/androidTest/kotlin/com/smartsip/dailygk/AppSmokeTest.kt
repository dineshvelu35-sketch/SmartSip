package com.smartsip.dailygk

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.smartsip.dailygk.TestSupport.clickableText
import com.smartsip.dailygk.TestSupport.tab
import com.smartsip.dailygk.TestSupport.waitForText
import com.smartsip.dailygk.TestSupport.waitUntilSafe
import com.smartsip.dailygk.data.model.AppThemeMode
import com.smartsip.dailygk.data.model.Language
import com.smartsip.dailygk.notifications.DailyReminderReceiver
import com.smartsip.dailygk.notifications.DailyReminderScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppSmokeTest {
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val shots = FailureScreenshotRule()
    private val en = Language.ENGLISH

    @Test fun freshLaunchShowsOnboardingWithoutCrashing() {
        TestSupport.configure(en, AppThemeMode.LIGHT, onboardingDone = false)
        TestSupport.launch().use { s ->
            compose.waitForText(TestSupport.str(en, R.string.onboarding_get_started))
            assertTrue(s.state.isAtLeast(Lifecycle.State.STARTED))
        }
    }

    @Test fun allBottomTabsOpen() {
        TestSupport.configure(en)
        TestSupport.launch().use {
            for (t in listOf(R.string.nav_quiz, R.string.nav_explore, R.string.nav_saved, R.string.nav_profile, R.string.nav_home)) compose.tab(en, t)
        }
    }

    @Test fun backgroundAndForegroundKeepsAppAlive() {
        TestSupport.configure(en)
        TestSupport.launch().use { s ->
            compose.tab(en, R.string.nav_quiz)
            s.moveToState(Lifecycle.State.CREATED); s.moveToState(Lifecycle.State.RESUMED)
            compose.tab(en, R.string.nav_home)
        }
    }

    /** Plays every direct quiz mode through to the result screen (answers are clicked, Next pressed). */
    @Test fun quizModesCompleteAndShowResult() {
        TestSupport.configure(en)
        TestSupport.launch().use {
            val direct = listOf(R.string.quiz_mode_daily, R.string.quiz_mode_true_false, R.string.quiz_mode_picture, R.string.quiz_mode_weekly)
            for (mode in direct) {
                compose.tab(en, R.string.nav_quiz)
                compose.clickableText(TestSupport.str(en, mode)).performClick()
                finishQuiz()
                androidx.test.espresso.Espresso.pressBackUnconditionally()
                compose.waitForIdle()
            }
        }
    }

    private fun finishQuiz() {
        val done = TestSupport.str(en, R.string.quiz_result_title)
        val next = TestSupport.str(en, R.string.common_next)
        var guard = 0
        while (guard++ < 60) {
            if (compose.onAllNodes(androidx.compose.ui.test.hasText(done)).fetchSemanticsNodes().isNotEmpty()) return
            val opts = compose.onAllNodesWithTag("answer_option").fetchSemanticsNodes()
            if (opts.isNotEmpty()) { compose.onAllNodesWithTag("answer_option")[0].performClick(); compose.waitForIdle() }
            if (compose.onAllNodes(androidx.compose.ui.test.hasText(next)).fetchSemanticsNodes().isNotEmpty()) {
                compose.clickableText(next).performClick(); compose.waitForIdle()
            }
        }
        error("quiz did not reach the result screen")
    }

    @Test fun rapidFireTimerPauseAndResume() {
        TestSupport.configure(en)
        TestSupport.launch().use {
            compose.tab(en, R.string.nav_quiz)
            compose.clickableText(TestSupport.str(en, R.string.quiz_mode_rapid_fire)).performClick()
            compose.clickableText(TestSupport.str(en, R.string.difficulty_mixed)).performClick()
            val pause = TestSupport.str(en, R.string.quiz_pause)
            compose.waitUntilSafe(20_000) { compose.onAllNodes(hasContentDescription(pause)).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription(pause).performClick()
            compose.waitForText(TestSupport.str(en, R.string.quiz_paused_title))
            compose.clickableText(TestSupport.str(en, R.string.quiz_resume)).performClick()
            compose.waitUntilSafe(10_000) { compose.onAllNodes(hasContentDescription(pause)).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    @Test fun backupRoundTripPreservesPreferences() = runBlocking {
        TestSupport.configure(en, AppThemeMode.DARK)
        val c = TestSupport.container
        val json = c.backupManager.export()
        c.userPreferencesRepository.setThemeMode(AppThemeMode.LIGHT)
        c.backupManager.restore(json)
        assertEquals(AppThemeMode.DARK, c.userPreferencesRepository.themeMode.first())
    }

    @Test fun notificationSchedulingAndTestNotificationDoNotCrash() {
        val ctx = TestSupport.app
        DailyReminderScheduler.schedule(ctx, 7, 0)
        DailyReminderScheduler.schedule(ctx, 7, 30)   // rescheduling replaces, never duplicates
        for (l in Language.entries) DailyReminderReceiver.sendTest(ctx, l)   // permission may be denied: must degrade silently
        DailyReminderScheduler.cancel(ctx)
        DailyReminderScheduler.schedule(ctx, 7, 0)
    }

    @Test fun bundledContentIsSeeded() = runBlocking {
        TestSupport.configure(en)
        val before = TestSupport.container.database.questionDao().count()
        assertTrue("questions must be seeded", before >= 485)
    }
}

