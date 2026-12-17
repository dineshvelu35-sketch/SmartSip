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
    fun selectQuestions_never_mixes_difficulties() {
        val mixed = pool("EASY", 10) + pool("HARD", 10)
        val picked = QuizEngine.selectQuestions(mixed, count = 20, difficulty = "HARD")
        assertThat(picked).hasSize(10)
        assertThat(picked.map { it.difficulty }.toSet()).containsExactly("HARD")
    }
}
