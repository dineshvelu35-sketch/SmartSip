package com.smartsip.dailygk.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "learning_streak")
data class LearningStreakEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    /** ISO-8601 local date (yyyy-MM-dd) of the last day that counted toward the streak. */
    val lastLearningDate: String? = null,
) {
    companion object { const val SINGLETON_ID = 1 }
}

/**
 * Every XP award is an immutable ledger row. Total XP and level are derived by summing
 * this table rather than stored redundantly, so they can never drift out of sync.
 */
@Entity(tableName = "xp_transactions")
data class XpTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampEpochMillis: Long,
    val amount: Int,
    val reason: String,
    val relatedContentId: String? = null,
)

@Entity(tableName = "daily_activity")
data class DailyActivityEntity(
    /** ISO-8601 local date (yyyy-MM-dd). */
    @PrimaryKey val date: String,
    val factRead: Boolean = false,
    val quizCompleted: Boolean = false,
    val xpEarned: Int = 0,
    val minutesActive: Int = 0,
)

@Entity(tableName = "achievements_unlocked")
data class AchievementUnlockedEntity(
    @PrimaryKey val achievementId: String,
    val unlockedAtEpochMillis: Long,
)

@Entity(tableName = "flashcard_progress")
data class FlashcardProgressEntity(
    @PrimaryKey val contentId: String,
    val mark: String,
    val lastReviewedAtEpochMillis: Long,
)

@Entity(tableName = "knowledge_passport_stamps")
data class PassportStampEntity(
    @PrimaryKey val categoryId: String,
    val earnedAtEpochMillis: Long,
)
