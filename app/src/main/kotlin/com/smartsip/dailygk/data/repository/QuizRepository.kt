package com.smartsip.dailygk.data.repository

import com.smartsip.dailygk.data.local.AppDatabase
import com.smartsip.dailygk.data.local.dao.CategoryAccuracy
import com.smartsip.dailygk.data.local.entity.QuizAttemptAnswerEntity
import com.smartsip.dailygk.data.local.entity.QuizAttemptEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Quiz attempt history and analytics aggregates (spec sections 7 & 11). */
class QuizRepository(private val db: AppDatabase) {

    suspend fun startAttempt(
        mode: String,
        categoryId: String?,
        difficulty: String?,
        totalQuestions: Int,
    ): Long = db.quizDao().insertAttempt(
        QuizAttemptEntity(
            mode = mode,
            categoryId = categoryId,
            difficulty = difficulty,
            startedAtEpochMillis = System.currentTimeMillis(),
            totalQuestions = totalQuestions,
        )
    )

    suspend fun completeAttempt(
        attemptId: Long,
        correctCount: Int,
        timeTakenSeconds: Int,
        score: Int,
        player2Score: Int? = null,
        /** Two-Player Battle only: the combined (both players) question count, since it differs
         *  from the per-player count recorded at [startAttempt] time. Null leaves totalQuestions
         *  as originally inserted. */
        totalQuestionsOverride: Int? = null,
    ) {
        val existing = db.quizDao().getAttempt(attemptId) ?: return
        db.quizDao().updateAttempt(
            existing.copy(
                completedAtEpochMillis = System.currentTimeMillis(),
                correctCount = correctCount,
                timeTakenSeconds = timeTakenSeconds,
                score = score,
                player2Score = player2Score,
                totalQuestions = totalQuestionsOverride ?: existing.totalQuestions,
            )
        )
    }

    suspend fun recordAnswer(
        attemptId: Long,
        questionId: String,
        selectedOptionIndex: Int?,
        isCorrect: Boolean,
        timeSpentSeconds: Int,
    ) {
        db.quizDao().insertAnswers(
            listOf(
                QuizAttemptAnswerEntity(
                    attemptId = attemptId,
                    questionId = questionId,
                    selectedOptionIndex = selectedOptionIndex,
                    isCorrect = isCorrect,
                    timeSpentSeconds = timeSpentSeconds,
                )
            )
        )
    }

    fun observeHistory(): Flow<List<QuizAttemptEntity>> = db.quizDao().observeHistory()

    suspend fun hasCompletedModeToday(mode: String): Boolean =
        db.quizDao().countCompletedOfModeOnDate(mode, LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)) > 0

    suspend fun totalCorrectAnswers(): Int = db.quizDao().countTotalCorrectAnswers()
    suspend fun totalAnswers(): Int = db.quizDao().countTotalAnswers()
    suspend fun categoryAccuracyRanking(): List<CategoryAccuracy> = db.quizDao().categoryAccuracyRanking()
    suspend fun highestScore(): Int? = db.quizDao().highestScore()
    suspend fun fastestPerfectCompletionSeconds(): Int? = db.quizDao().fastestPerfectCompletionSeconds()
}
