package com.smartsip.dailygk.domain.quiz

import com.smartsip.dailygk.data.local.entity.QuestionEntity
import com.smartsip.dailygk.data.model.Language
import kotlin.random.Random

/**
 * Pure quiz-session logic shared by every quiz mode (spec section 7: 12 modes). Kept free of
 * Room/Android/ViewModel dependencies so it is trivially unit-testable.
 */
object QuizEngine {

    /** A question with its options resolved into the selected language and shuffled for display. */
    data class RenderedQuestion(
        val question: QuestionEntity,
        val promptText: String,
        val options: List<String>,
        val correctDisplayIndex: Int,
        val explanationText: String?,
        val isTranslatedIntoSelectedLanguage: Boolean,
        /** For each on-screen position, the index of that option in the stored (unshuffled) order. */
        val originalIndices: List<Int> = emptyList(),
    )

    /**
     * Resolves [question] into [language], falling back to English text only for the prompt/
     * explanation display label (never silently for the ANSWER OPTIONS, which must exist in the
     * selected language or the question should not have been included in the pool to begin with
     * — see QuestionDao.getAllAvailableIn). Shuffles on-screen answer order using [random] and
     * remaps [QuestionEntity.correctOptionIndex] so the stored answer key never has to move.
     */
    fun render(question: QuestionEntity, language: Language, random: Random = Random.Default): RenderedQuestion {
        val isTrueFalse = question.type == "TRUE_FALSE"

        val (promptText, optionsRaw, explanationText, isTranslated) = resolveLanguageFields(question, language)

        val optionCount = if (isTrueFalse) 2 else 4
        val indices = (0 until optionCount).toMutableList().apply { shuffle(random) }
        val shuffledOptions = indices.map { optionsRaw[it] }
        val newCorrectIndex = indices.indexOf(question.correctOptionIndex)

        return RenderedQuestion(
            question = question,
            promptText = promptText,
            options = shuffledOptions,
            correctDisplayIndex = newCorrectIndex,
            explanationText = explanationText,
            isTranslatedIntoSelectedLanguage = isTranslated,
            originalIndices = indices.toList(),
        )
    }

    private data class LangFields(
        val prompt: String,
        val options: List<String>,
        val explanation: String?,
        val isTranslated: Boolean,
    )

    private fun resolveLanguageFields(q: QuestionEntity, language: Language): LangFields = when (language) {
        Language.ENGLISH -> LangFields(q.questionEn, listOf(q.optionAEn, q.optionBEn, q.optionCEn, q.optionDEn), q.explanationEn, true)
        Language.TAMIL -> if (q.questionTa != null) LangFields(
            q.questionTa, listOf(q.optionATa, q.optionBTa, q.optionCTa, q.optionDTa).map { it ?: "" }, q.explanationTa, true
        ) else LangFields(q.questionEn, listOf(q.optionAEn, q.optionBEn, q.optionCEn, q.optionDEn), q.explanationEn, false)
        Language.TELUGU -> if (q.questionTe != null) LangFields(
            q.questionTe, listOf(q.optionATe, q.optionBTe, q.optionCTe, q.optionDTe).map { it ?: "" }, q.explanationTe, true
        ) else LangFields(q.questionEn, listOf(q.optionAEn, q.optionBEn, q.optionCEn, q.optionDEn), q.explanationEn, false)
        Language.HINDI -> if (q.questionHi != null) LangFields(
            q.questionHi, listOf(q.optionAHi, q.optionBHi, q.optionCHi, q.optionDHi).map { it ?: "" }, q.explanationHi, true
        ) else LangFields(q.questionEn, listOf(q.optionAEn, q.optionBEn, q.optionCEn, q.optionDEn), q.explanationEn, false)
    }

    /** Picks [count] questions for a session, preferring the given category/difficulty/type filters when present. */
    fun selectQuestions(
        pool: List<QuestionEntity>,
        count: Int,
        categoryId: String? = null,
        difficulty: String? = null,
        type: String? = null,
        random: Random = Random.Default,
    ): List<QuestionEntity> {
        var filtered = pool
        if (categoryId != null) filtered = filtered.filter { it.categoryId == categoryId }
        if (difficulty != null) filtered = filtered.filter { it.difficulty == difficulty }
        if (type != null) filtered = filtered.filter { it.type == type }
        if (filtered.size <= count) return filtered.shuffled(random)
        return filtered.shuffled(random).take(count)
    }

    /** Per-question score: base points by difficulty, with a speed bonus for fast correct answers. */
    fun scoreForAnswer(isCorrect: Boolean, timeSpentSeconds: Int, difficulty: String): Int {
        if (!isCorrect) return 0
        val base = when (difficulty) {
            "HARD" -> 15
            "MEDIUM" -> 10
            else -> 5
        }
        val speedBonus = if (timeSpentSeconds in 0..5) 5 else 0
        return base + speedBonus
    }

    /** Next spaced-repetition stage index into the [1, 3, 7, 15, 30]-day schedule (spec section 13). */
    val REVISION_INTERVALS_DAYS = intArrayOf(1, 3, 7, 15, 30)

    fun nextRevisionStage(currentStageIndex: Int, wasCorrect: Boolean): Int = when {
        !wasCorrect -> 0 // wrong answer resets to the first (shortest) interval
        currentStageIndex >= REVISION_INTERVALS_DAYS.lastIndex -> currentStageIndex // stay at the longest interval
        else -> currentStageIndex + 1
    }
}
