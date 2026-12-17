package com.smartsip.dailygk.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "quiz_attempts")
data class QuizAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mode: String,
    val categoryId: String? = null,
    val difficulty: String? = null,
    val startedAtEpochMillis: Long,
    val completedAtEpochMillis: Long? = null,
    val totalQuestions: Int,
    val correctCount: Int = 0,
    val timeTakenSeconds: Int = 0,
    val score: Int = 0,
    /** Reserved for a future kill-and-relaunch quiz-resume feature; nothing writes to this column
     *  today (in-session pause/resume and configuration-change survival don't need it -- they
     *  live entirely in QuizPlayViewModel's StateFlow). Kept rather than dropped to avoid a
     *  schema migration for an unused column; always null. */
    val inProgressStateJson: String? = null,
    val player2Score: Int? = null, // Two-Player Battle only
)

@Entity(
    tableName = "quiz_attempt_answers",
    foreignKeys = [
        ForeignKey(
            entity = QuizAttemptEntity::class,
            parentColumns = ["id"],
            childColumns = ["attemptId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("attemptId"), Index("questionId")]
)
data class QuizAttemptAnswerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val attemptId: Long,
    val questionId: String,
    val selectedOptionIndex: Int?,
    val isCorrect: Boolean,
    val timeSpentSeconds: Int,
)
