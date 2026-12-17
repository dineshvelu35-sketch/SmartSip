package com.smartsip.dailygk.domain

import com.google.common.truth.Truth.assertThat
import com.smartsip.dailygk.data.local.entity.QuestionEntity
import com.smartsip.dailygk.data.model.Language
import com.smartsip.dailygk.domain.quiz.QuizEngine
import kotlin.random.Random
import org.junit.Test

class QuizEngineTest {

    private fun question(correct: Int = 2, type: String = "STANDARD_MCQ") = QuestionEntity(
        id = "q1", categoryId = "science", type = type, difficulty = "EASY", correctOptionIndex = correct,
        questionEn = "Q?", optionAEn = "A", optionBEn = "B", optionCEn = "C", optionDEn = "D",
        questionTa = "கே?", optionATa = "அ", optionBTa = "ஆ", optionCTa = "இ", optionDTa = "ஈ",
    )

    @Test
    fun shuffling_preserves_correct_answer_for_every_seed() {
        val q = question(correct = 2) // "C"
        repeat(500) { seed ->
            val r = QuizEngine.render(q, Language.ENGLISH, Random(seed))
            assertThat(r.options).containsExactly("A", "B", "C", "D")
            assertThat(r.options[r.correctDisplayIndex]).isEqualTo("C")
        }
    }

    @Test
    fun tamil_rendering_keeps_same_answer_key() {
        val q = question(correct = 1) // "ஆ"
        repeat(200) { seed ->
            val r = QuizEngine.render(q, Language.TAMIL, Random(seed))
            assertThat(r.options[r.correctDisplayIndex]).isEqualTo("ஆ")
            assertThat(r.promptText).isEqualTo("கே?")
        }
    }

    @Test
    fun true_false_has_two_options_and_correct_mapping() {
        val q = QuestionEntity(
            id = "tf", categoryId = "science", type = "TRUE_FALSE", difficulty = "EASY", correctOptionIndex = 0,
            questionEn = "Water is wet.", optionAEn = "True", optionBEn = "False", optionCEn = "", optionDEn = "",
        )
        repeat(50) { seed ->
            val r = QuizEngine.render(q, Language.ENGLISH, Random(seed))
            assertThat(r.options).hasSize(2)
            assertThat(r.options[r.correctDisplayIndex]).isEqualTo("True")
        }
    }

    @Test
    fun spaced_repetition_stages_follow_1_3_7_15_30() {
        assertThat(QuizEngine.REVISION_INTERVALS_DAYS.toList()).containsExactly(1, 3, 7, 15, 30).inOrder()
        assertThat(QuizEngine.nextRevisionStage(0, true)).isEqualTo(1)
        assertThat(QuizEngine.nextRevisionStage(3, true)).isEqualTo(4)
        assertThat(QuizEngine.nextRevisionStage(4, true)).isEqualTo(4)
        assertThat(QuizEngine.nextRevisionStage(3, false)).isEqualTo(0)
    }

    @Test
    fun wrong_answer_scores_zero() {
        assertThat(QuizEngine.scoreForAnswer(false, 3, "HARD")).isEqualTo(0)
        assertThat(QuizEngine.scoreForAnswer(true, 3, "HARD")).isGreaterThan(0)
    }

    private fun pool(difficulty: String, n: Int) = (1..n).map {
        question(correct = 2).copy(id = "${difficulty}_$it", difficulty = difficulty)
    }

    @Test
    fun selectQuestions_prefers_unseen_questions_over_seen_ones() {
        val easyPool = pool("EASY", 10)
        val seen = easyPool.take(8).map { it.id }.toSet() // only 2 unseen remain
        val picked = QuizEngine.selectQuestions(easyPool, count = 2, difficulty = "EASY", excludeIds = seen)
        assertThat(picked).hasSize(2)
        assertThat(picked.map { it.id }).containsNoneIn(seen)
    }

    @Test
    fun selectQuestions_falls_back_to_full_pool_when_not_enough_unseen_remain() {
        val easyPool = pool("EASY", 10)
        // Only 1 unseen question left, but the quiz needs 5 -- must not come back short.
        val seen = easyPool.take(9).map { it.id }.toSet()
        val picked = QuizEngine.selectQuestions(easyPool, count = 5, difficulty = "EASY", excludeIds = seen)
        assertThat(picked).hasSize(5)
    }

    @Test
    fun isDifficultyPoolExhausted_true_when_fewer_unseen_than_requested() {
        val easyPool = pool("EASY", 10)
        val seen = easyPool.take(9).map { it.id }.toSet() // 1 unseen left
        assertThat(QuizEngine.isDifficultyPoolExhausted(easyPool, "EASY", count = 5, seenIds = seen)).isTrue()
        assertThat(QuizEngine.isDifficultyPoolExhausted(easyPool, "EASY", count = 1, seenIds = seen)).isFalse()
    }

    @Test
    fun isDifficultyPoolExhausted_false_for_a_difficulty_with_no_questions() {
        val easyPool = pool("EASY", 10)
        assertThat(QuizEngine.isDifficultyPoolExhausted(easyPool, "HARD", count = 5, seenIds = emptySet())).isFalse()
    }
}
