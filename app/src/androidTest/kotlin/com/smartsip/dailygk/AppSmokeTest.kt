package com.smartsip.dailygk

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.rules.RuleChain
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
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
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val chain: RuleChain = RuleChain.outerRule(PrefsRule()).around(compose).around(FailureScreenshotRule())
    private val en = Language.ENGLISH

    @Test fun allBottomTabsOpen() {
        run {
            for (t in listOf(R.string.nav_quiz, R.string.nav_explore, R.string.nav_saved, R.string.nav_profile, R.string.nav_home)) compose.tab(en, t)
        }
    }

    @Test fun backgroundAndForegroundKeepsAppAlive() {
        run {
            compose.tab(en, R.string.nav_quiz)
            compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED); compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            compose.tab(en, R.string.nav_home)
        }
    }

    /** Plays every direct quiz mode through to the result screen (answers are clicked, Next pressed). */
    @Test fun quizModesCompleteAndShowResult() {
        run {
            val direct = listOf(R.string.quiz_mode_daily, R.string.quiz_mode_true_false, R.string.quiz_mode_picture, R.string.quiz_mode_weekly,
                R.string.brain_workout_title, R.string.fact_or_myth_title)
            for (mode in direct) {
                compose.tab(en, R.string.nav_quiz)
                val title = TestSupport.str(en, mode)
                compose.onNode(androidx.compose.ui.test.hasScrollAction()).performScrollToNode(hasText(title))
                compose.clickableText(title).performClick()
                android.util.Log.w("AppSmokeTest", "quiz mode: $title")
                finishQuiz()
                compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
                compose.waitForIdle()
            }
        }
    }

    private fun finishQuiz() {
        val done = TestSupport.str(en, R.string.quiz_result_title)
        val next = TestSupport.str(en, R.string.common_next)
        val deadline = System.currentTimeMillis() + 90_000
        while (System.currentTimeMillis() < deadline) {
            Thread.sleep(150)
            if (compose.onAllNodes(androidx.compose.ui.test.hasText(done)).fetchSemanticsNodes().isNotEmpty()) return
            val opts = compose.onAllNodesWithTag("answer_option").fetchSemanticsNodes()
            // Long questions push the options and Next below the fold: scroll to them first.
            if (opts.isNotEmpty()) { compose.onAllNodesWithTag("answer_option")[0].performScrollTo().performClick(); compose.waitForIdle() }
            if (compose.onAllNodes(androidx.compose.ui.test.hasText(next)).fetchSemanticsNodes().isNotEmpty()) {
                compose.clickableText(next).performScrollTo().performClick(); compose.waitForIdle()
            }
        }
        val roots = compose.onAllNodes(androidx.compose.ui.test.isRoot()).fetchSemanticsNodes().size
        val tree = runCatching { compose.onRoot(useUnmergedTree = true).printToString(maxDepth = 12) }.getOrElse { it.toString() }
        tree.chunked(3500).forEach { android.util.Log.w("AppSmokeTest", it) }
        error("quiz did not reach the result screen ($roots roots). UI tree:\n" + tree.take(3000))
    }

    @Test fun rapidFireTimerPauseAndResume() {
        run {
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
        assertTrue("questions must be seeded", before >= 500)
    }
}

