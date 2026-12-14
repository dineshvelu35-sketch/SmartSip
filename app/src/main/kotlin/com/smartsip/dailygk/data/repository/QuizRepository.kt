package com.smartsip.dailygk.data.repository

import com.smartsip.dailygk.data.local.AppDatabase
import com.smartsip.dailygk.data.local.dao.CategoryAccuracy
import com.smartsip.dailygk.data.local.entity.QuizAttemptAnswerEntity
import com.smartsip.dailygk.data.local.entity.QuizAttemptEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Quiz attempt history, in-progress-session resume, and analytics aggregates (spec sections 7 & 11). */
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
    ) {
        val existing = db.quizDao().getAttempt(attemptId) ?: return
        db.quizDao().updateAttempt(
            existing.copy(
                completedAtEpochMillis = System.currentTimeMillis(),
                correctCount = correctCount,
                timeTakenSeconds = timeTakenSeconds,
                score = score,
                inProgressStateJson = null,
                player2Score = player2Score,
            )
        )
    }

    suspend fun saveInProgressState(attemptId: Long, stateJson: String) {
        val existing = db.quizDao().getAttempt(attemptId) ?: return
        db.quizDao().updateAttempt(existing.copy(inProgressStateJson = stateJson))
    }

    suspend fun getResumableAttempt(): QuizAttemptEntity? = db.quizDao().getResumableAttempt()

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
