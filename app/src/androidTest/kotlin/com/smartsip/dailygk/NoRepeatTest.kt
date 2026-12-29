package com.smartsip.dailygk

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.smartsip.dailygk.data.model.Language
import com.smartsip.dailygk.domain.quiz.QuestionAllocator.Slot
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Against the real question bank and the real usage history: nothing is asked twice. */
@RunWith(AndroidJUnit4::class)
class NoRepeatTest {
    @get:Rule val prefs = PrefsRule()

    @Test fun repeatedSessionsInEveryModeNeverRepeatAQuestion() = runBlocking {
        TestSupport.container.databaseSeeder.seedIfNeeded()
        TestSupport.container.userPreferencesRepository.clearQuestionHistory(Slot.entries.map { it.name })
        val pool = TestSupport.container.contentRepository.getQuestionRefsAvailableIn(Language.ENGLISH)
        val picker = TestSupport.container.questionPicker
        val medium = pool.filter { it.difficulty == "MEDIUM" && it.type != "PICTURE_MCQ" }
        val asked = ArrayList<String>()
        repeat(3) {
            asked += picker.pick(Slot.HOME_DAILY, listOf(medium to 10)).questions.map { it.id }
            asked += picker.pick(Slot.DAILY, listOf(medium to 10)).questions.map { it.id }
            asked += picker.pick(Slot.WEEKLY, listOf(pool.filter { it.difficulty != "EASY" } to 15)).questions.map { it.id }
            asked += picker.pick(Slot.OPEN, listOf(pool.filter { it.type == "TRUE_FALSE" } to 20)).questions.map { it.id }
            asked += picker.pick(Slot.OPEN, listOf(pool to 20)).questions.map { it.id }
        }
        assertTrue("nothing was picked", asked.size > 100)
        assertEquals("a question was asked twice", asked.size, asked.toSet().size)
    }

    @Test fun aUsedUpPoolOffersStartAgainInsteadOfRepeating() = runBlocking {
        TestSupport.container.databaseSeeder.seedIfNeeded()
        TestSupport.container.userPreferencesRepository.clearQuestionHistory(Slot.entries.map { it.name })
        val pool = TestSupport.container.contentRepository.getQuestionRefsAvailableIn(Language.ENGLISH)
        val picture = pool.filter { it.type == "PICTURE_MCQ" }
        val picker = TestSupport.container.questionPicker
        val first = picker.pick(Slot.OPEN, listOf(picture to picture.size)).questions
        assertEquals(picture.distinctBy { it.id }.size, first.size)
        val second = picker.pick(Slot.OPEN, listOf(picture to 20))
        assertTrue(second.questions.isEmpty())
        assertEquals(1, second.usedUp.size)
        picker.startOver(second.usedUp)
        assertEquals(picture.size.coerceAtMost(20), picker.pick(Slot.OPEN, listOf(picture to 20)).questions.size)
    }
}
