package com.smartsip.dailygk

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.smartsip.dailygk.TestSupport.clickableText
import com.smartsip.dailygk.TestSupport.tab
import com.smartsip.dailygk.TestSupport.waitForText
import com.smartsip.dailygk.TestSupport.waitUntilSafe
import com.smartsip.dailygk.data.model.FlashcardMark
import com.smartsip.dailygk.data.model.Language
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/** Easy / Difficult / Mastered: each saves the mark, highlights and moves to the next card. */
@RunWith(AndroidJUnit4::class)
class FlashcardActionsTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val chain: RuleChain = RuleChain.outerRule(PrefsRule()).around(compose).around(FailureScreenshotRule())
    private val en = Language.ENGLISH

    @Test fun markingCardsSavesAdvancesAndCountsMastered() {
        val category = runBlocking { TestSupport.container.contentRepository.getCategory("india_gk") }!!
        compose.tab(en, R.string.nav_explore)
        compose.waitUntilSafe { compose.onAllNodes(hasText(category.nameEn) and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.clickableText(category.nameEn).performClick()
        val flashcards = TestSupport.str(en, R.string.flashcard_title)
        compose.waitUntilSafe { compose.onAllNodes(hasContentDescription(flashcards)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasContentDescription(flashcards)).performClick()

        compose.waitUntilSafe { compose.onAllNodes(hasText("1 / ", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        val total = compose.onAllNodes(hasText("1 / ", substring = true)).fetchSemanticsNodes().first()
            .config.getOrNull(SemanticsProperties.Text)!!.first().text.substringAfter("/ ").trim().toInt()

        compose.clickableText(TestSupport.str(en, R.string.flashcard_mark_difficult)).performClick()
        compose.waitForText("2 / $total")
        compose.clickableText(TestSupport.str(en, R.string.flashcard_mark_mastered)).performClick()
        compose.waitForText("3 / $total")
        compose.waitForText(TestSupport.str(en, R.string.flashcard_mastered_count, 1, total))
        compose.clickableText(TestSupport.str(en, R.string.flashcard_mark_easy)).performClick()
        compose.waitForText("4 / $total")

        val marks = runBlocking { TestSupport.container.progressRepository.flashcardMarks() }.values.groupingBy { it }.eachCount()
        assertEquals(1, marks[FlashcardMark.DIFFICULT.name])
        assertEquals(1, marks[FlashcardMark.MASTERED.name])
        assertEquals(1, marks[FlashcardMark.EASY.name])
    }
}
