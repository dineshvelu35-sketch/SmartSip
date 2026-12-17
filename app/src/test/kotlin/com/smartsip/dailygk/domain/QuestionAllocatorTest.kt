package com.smartsip.dailygk.domain

import com.google.common.truth.Truth.assertThat
import com.smartsip.dailygk.data.local.entity.QuestionEntity
import com.smartsip.dailygk.domain.quiz.QuestionAllocator
import com.smartsip.dailygk.domain.quiz.QuestionAllocator.Slot
import kotlin.random.Random
import org.junit.Test

class QuestionAllocatorTest {

    private fun pool(difficulty: String, n: Int) = (1..n).map {
        QuestionEntity(
            id = "${difficulty}_$it", categoryId = "science", type = "STANDARD_MCQ", difficulty = difficulty,
            correctOptionIndex = 0, questionEn = "Q$it?", optionAEn = "A", optionBEn = "B", optionCEn = "C", optionDEn = "D",
        )
    }

    /** Plays sessions back to back against one shared history, like the app does. */
    private fun play(eligible: List<QuestionEntity>, sessions: Int, count: Int, used: MutableSet<String>, random: Random): List<List<String>> =
        (1..sessions).map {
            val r = QuestionAllocator.pick(eligible, count, Slot.OPEN, used, random = random)
            used -= r.released
            used += r.picked.map { it.id }
            r.picked.map { it.id }
        }

    @Test
    fun no_question_repeats_until_the_whole_pool_is_used() {
        val medium = pool("MEDIUM", 100)
        val sessions = play(medium, sessions = 5, count = 20, used = HashSet(), random = Random(1))
        val all = sessions.flatten()
        assertThat(all).hasSize(100)
        assertThat(all.toSet()).hasSize(100)
    }

    @Test
    fun exhausted_pool_starts_a_new_cycle_without_repeating_inside_a_session() {
        val hard = pool("HARD", 30)
        val used = HashSet<String>()
        val sessions = play(hard, sessions = 2, count = 20, used = used, random = Random(2))
        // Session 2 gets the 10 unused questions first, then 10 from the new cycle.
        assertThat(sessions[1].toSet()).hasSize(20)
        assertThat(sessions[1].toSet()).containsAtLeastElementsIn(hard.map { it.id } - sessions[0].toSet())
    }

    @Test
    fun locked_questions_of_another_scheduled_quiz_are_never_picked() {
        val medium = pool("MEDIUM", 40)
        val locked = medium.take(30).map { it.id }.toSet()
        val r = QuestionAllocator.pick(medium, 20, Slot.DAILY, used = medium.map { it.id }.toSet(), locked = locked, random = Random(3))
        assertThat(r.picked.map { it.id }).containsNoneIn(locked)
        assertThat(r.released).containsNoneIn(locked)
    }

    @Test
    fun history_is_shared_across_modes_and_difficulties_never_mix() {
        val used = HashSet<String>()
        val easy = pool("EASY", 50)
        val medium = pool("MEDIUM", 50)
        val a = play(medium, 1, 20, used, Random(4)).flatten()
        val dailyPick = QuestionAllocator.pick(medium, 10, Slot.DAILY, used, random = Random(5)).picked.map { it.id }
        assertThat(dailyPick).containsNoneIn(a)
        val e = play(easy, 1, 20, used, Random(6)).flatten()
        assertThat(e.all { it.startsWith("EASY_") }).isTrue()
    }

    @Test
    fun preferred_slot_is_stable_and_only_splits_intermediate_questions() {
        val q = pool("MEDIUM", 1).first()
        assertThat(QuestionAllocator.preferredSlot(q)).isEqualTo(QuestionAllocator.preferredSlot(q.copy()))
        assertThat(pool("EASY", 20).map { QuestionAllocator.preferredSlot(it) }.toSet()).containsExactly(Slot.OPEN)
    }
}
