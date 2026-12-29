package com.smartsip.dailygk.domain

import com.google.common.truth.Truth.assertThat
import com.smartsip.dailygk.domain.quiz.QuestionAllocator
import com.smartsip.dailygk.domain.quiz.QuestionAllocator.Slot
import com.smartsip.dailygk.domain.quiz.QuestionRef
import kotlin.random.Random
import org.junit.Test

class QuestionAllocatorTest {

    private fun pool(difficulty: String, n: Int, category: String = "science") = (1..n).map {
        QuestionRef(id = "${category}_${difficulty}_$it", categoryId = category, type = "STANDARD_MCQ", difficulty = difficulty)
    }

    /** One session against the shared history, recorded the way QuestionPicker does it. */
    private fun session(eligible: List<QuestionRef>, count: Int, used: MutableSet<String>, slot: Slot = Slot.OPEN, seed: Int = 0): QuestionAllocator.Result {
        val r = QuestionAllocator.pick(eligible, count, slot, used, Random(seed))
        used += r.picked.map { it.id }
        return r
    }

    @Test
    fun every_question_is_asked_once_then_the_pool_reports_used_up() {
        val medium = pool("MEDIUM", 100)
        val used = HashSet<String>()
        val asked = (1..5).flatMap { session(medium, 20, used, seed = it).picked.map { q -> q.id } }
        assertThat(asked).hasSize(100)
        assertThat(asked.toSet()).hasSize(100)
        val sixth = session(medium, 20, used, seed = 6)
        assertThat(sixth.picked).isEmpty()
        assertThat(sixth.usedUp).isTrue()
    }

    @Test
    fun a_short_pool_gives_a_shorter_quiz_instead_of_repeating() {
        val hard = pool("HARD", 30)
        val used = HashSet<String>()
        val first = session(hard, 20, used, seed = 1).picked.map { it.id }
        val second = session(hard, 20, used, seed = 2)
        assertThat(second.picked).hasSize(10)
        assertThat(second.picked.map { it.id }).containsNoneIn(first)
        assertThat(second.usedUp).isFalse()
        assertThat(session(hard, 20, used, seed = 3).usedUp).isTrue()
    }

    @Test
    fun history_is_shared_by_every_mode_and_daily_quizzes_never_replay() {
        // A month of heavy use: the daily quizzes opened twice a day, plus topic and mixed play.
        val bank = listOf("science", "history", "geography").flatMap { c ->
            pool("EASY", 300, c) + pool("MEDIUM", 600, c) + pool("HARD", 300, c)
        }
        val medium = bank.filter { it.difficulty == "MEDIUM" }
        val used = HashSet<String>()
        val asked = ArrayList<String>()
        var seed = 0
        repeat(30) {
            repeat(2) {
                asked += session(medium, 10, used, Slot.HOME_DAILY, seed++).picked.map { it.id }
                asked += session(medium, 10, used, Slot.DAILY, seed++).picked.map { it.id }
            }
            asked += session(bank.filter { it.categoryId == "history" && it.difficulty == "HARD" }, 20, used, seed = seed++).picked.map { it.id }
            asked += session(bank.filter { it.difficulty != "EASY" }, 15, used, Slot.WEEKLY, seed++).picked.map { it.id }
            asked += session(bank, 20, used, seed = seed++).picked.map { it.id }
        }
        assertThat(asked.toSet()).hasSize(asked.size)
    }

    @Test
    fun difficulty_pools_never_mix() {
        val used = HashSet<String>()
        val easy = pool("EASY", 50)
        val picked = session(easy, 20, used).picked
        assertThat(picked.all { it.difficulty == "EASY" }).isTrue()
    }

    @Test
    fun preferred_slot_is_stable_and_only_splits_intermediate_questions() {
        val q = pool("MEDIUM", 1).first()
        assertThat(QuestionAllocator.preferredSlot(q)).isEqualTo(QuestionAllocator.preferredSlot(q.copy()))
        assertThat(pool("EASY", 20).map { QuestionAllocator.preferredSlot(it) }.toSet()).containsExactly(Slot.OPEN)
    }
}
