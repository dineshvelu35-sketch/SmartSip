package com.smartsip.dailygk.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.smartsip.dailygk.data.local.entity.QuizAttemptAnswerEntity
import com.smartsip.dailygk.data.local.entity.QuizAttemptEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuizDao {
    @Insert
    suspend fun insertAttempt(attempt: QuizAttemptEntity): Long

    @Update
    suspend fun updateAttempt(attempt: QuizAttemptEntity)

    @Insert
    suspend fun insertAnswers(answers: List<QuizAttemptAnswerEntity>)

    @Query("SELECT * FROM quiz_attempts WHERE id = :id")
    suspend fun getAttempt(id: Long): QuizAttemptEntity?

    @Query("SELECT * FROM quiz_attempts WHERE completedAtEpochMillis IS NOT NULL ORDER BY completedAtEpochMillis DESC")
    fun observeHistory(): Flow<List<QuizAttemptEntity>>

    @Query("SELECT * FROM quiz_attempt_answers WHERE attemptId = :attemptId")
    suspend fun getAnswers(attemptId: Long): List<QuizAttemptAnswerEntity>

    @Query("SELECT COUNT(*) FROM quiz_attempts WHERE mode = :mode AND date(startedAtEpochMillis / 1000, 'unixepoch', 'localtime') = :date AND completedAtEpochMillis IS NOT NULL")
    suspend fun countCompletedOfModeOnDate(mode: String, date: String): Int

    @Query("SELECT COUNT(*) FROM quiz_attempt_answers WHERE isCorrect = 1")
    suspend fun countTotalCorrectAnswers(): Int

    @Query("SELECT COUNT(*) FROM quiz_attempt_answers")
    suspend fun countTotalAnswers(): Int

    @Query(
        """SELECT categoryId, AVG(CAST(correctCount AS FLOAT) / totalQuestions) as accuracy
           FROM quiz_attempts WHERE completedAtEpochMillis IS NOT NULL AND categoryId IS NOT NULL
           GROUP BY categoryId ORDER BY accuracy DESC"""
    )
    suspend fun categoryAccuracyRanking(): List<CategoryAccuracy>

    @Query("SELECT MAX(score) FROM quiz_attempts WHERE completedAtEpochMillis IS NOT NULL")
    suspend fun highestScore(): Int?

    @Query("SELECT MIN(timeTakenSeconds) FROM quiz_attempts WHERE completedAtEpochMillis IS NOT NULL AND totalQuestions > 0 AND correctCount = totalQuestions")
    suspend fun fastestPerfectCompletionSeconds(): Int?

    /** Distinct questions answered correctly per topic (Knowledge Passport). */
    @Query(
        """SELECT q.categoryId AS categoryId, COUNT(DISTINCT a.questionId) AS count
           FROM quiz_attempt_answers a JOIN questions q ON q.id = a.questionId
           WHERE a.isCorrect = 1 GROUP BY q.categoryId"""
    )
    suspend fun correctQuestionsByCategory(): List<CategoryCount>
}

data class CategoryCount(val categoryId: String, val count: Int)

data class CategoryAccuracy(val categoryId: String, val accuracy: Double)
