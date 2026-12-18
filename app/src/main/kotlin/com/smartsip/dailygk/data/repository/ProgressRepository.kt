package com.smartsip.dailygk.data.repository

import com.smartsip.dailygk.data.local.AppDatabase
import com.smartsip.dailygk.data.local.entity.AchievementUnlockedEntity
import com.smartsip.dailygk.data.local.entity.DailyActivityEntity
import com.smartsip.dailygk.data.local.entity.FlashcardProgressEntity
import com.smartsip.dailygk.data.local.entity.LearningStreakEntity
import com.smartsip.dailygk.data.local.entity.PassportStampEntity
import com.smartsip.dailygk.data.local.entity.XpTransactionEntity
import com.smartsip.dailygk.domain.gamification.GamificationEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Everything related to XP, levels, streaks, achievements, flashcard SRS marks and passport stamps. */
class ProgressRepository(private val db: AppDatabase) {

    private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun observeTotalXp(): Flow<Int> = db.xpDao().observeTotalXp()
    fun observeLevelProgress(): Flow<GamificationEngine.LevelProgress> =
        observeTotalXp().map { GamificationEngine.levelProgress(it) }

    suspend fun getTotalXp(): Int = db.xpDao().getTotalXp()

    /** Awards XP, but is idempotent for reasons that should only ever fire once per day/content item. */
    suspend fun awardXp(amount: Int, reason: String, relatedContentId: String? = null) {
        db.xpDao().insert(
            XpTransactionEntity(
                timestampEpochMillis = System.currentTimeMillis(),
                amount = amount,
                reason = reason,
                relatedContentId = relatedContentId,
            )
        )
    }

    suspend fun hasAlreadyAwardedToday(reason: String): Boolean =
        db.xpDao().countByReasonOnDate(reason, LocalDate.now().format(dateFormatter)) > 0

    suspend fun hasAlreadyAwardedForContent(reason: String, contentId: String): Boolean =
        db.xpDao().countByReasonAndContent(reason, contentId) > 0

    fun observeStreak(): Flow<LearningStreakEntity?> = db.streakDao().observe()

    /** Call once per day the user does ANY learning activity (read a fact, completed a quiz). */
    suspend fun recordLearningActivityToday() {
        val today = LocalDate.now()
        val todayStr = today.format(dateFormatter)
        val current = db.streakDao().get() ?: LearningStreakEntity()
        if (current.lastLearningDate == todayStr) return // already recorded today

        val yesterday = today.minusDays(1).format(dateFormatter)
        val newStreak = if (current.lastLearningDate == yesterday) current.currentStreak + 1 else 1
        db.streakDao().upsert(
            current.copy(
                currentStreak = newStreak,
                longestStreak = maxOf(current.longestStreak, newStreak),
                lastLearningDate = todayStr,
            )
        )

        val activity = db.dailyActivityDao().getForDate(todayStr) ?: DailyActivityEntity(date = todayStr)
        db.dailyActivityDao().upsert(activity)
    }

    suspend fun markFactReadToday() {
        val todayStr = LocalDate.now().format(dateFormatter)
        val activity = db.dailyActivityDao().getForDate(todayStr) ?: DailyActivityEntity(date = todayStr)
        db.dailyActivityDao().upsert(activity.copy(factRead = true))
    }

    suspend fun markQuizCompletedToday(xpEarned: Int) {
        val todayStr = LocalDate.now().format(dateFormatter)
        val activity = db.dailyActivityDao().getForDate(todayStr) ?: DailyActivityEntity(date = todayStr)
        db.dailyActivityDao().upsert(activity.copy(quizCompleted = true, xpEarned = activity.xpEarned + xpEarned))
    }

    fun observeUnlockedAchievements(): Flow<List<AchievementUnlockedEntity>> = db.achievementDao().observeUnlocked()

    suspend fun unlockAchievement(id: String) {
        db.achievementDao().unlock(AchievementUnlockedEntity(id, System.currentTimeMillis()))
    }

    suspend fun getUnlockedAchievementIds(): Set<String> =
        db.achievementDao().observeUnlocked().first().map { it.achievementId }.toSet()

    fun observeFlashcardProgress(): Flow<List<FlashcardProgressEntity>> = db.flashcardDao().observeAll()
    suspend fun flashcardMarks(): Map<String, String> =
        db.flashcardDao().getAll().associate { it.contentId to it.mark }

    suspend fun setFlashcardMark(contentId: String, mark: String) {
        db.flashcardDao().upsert(FlashcardProgressEntity(contentId, mark, System.currentTimeMillis()))
    }

    fun observePassportStamps(): Flow<List<PassportStampEntity>> = db.passportDao().observeAll()

    /** One Knowledge Passport stamp per topic that has questions in [language]. */
    suspend fun passport(language: com.smartsip.dailygk.data.model.Language): List<com.smartsip.dailygk.domain.gamification.PassportEngine.Stamp> {
        val counts = db.questionDao().countByCategoryAvailableIn(language.code).associate { it.categoryId to it.count }
        val correct = db.quizDao().correctQuestionsByCategory().associate { it.categoryId to it.count }
        val legacy = db.passportDao().getAll().map { it.categoryId }.toSet()
        return db.categoryDao().getAll().map { c ->
            com.smartsip.dailygk.domain.gamification.PassportEngine.stamp(c.id, counts[c.id] ?: 0, correct[c.id] ?: 0, c.id in legacy)
        }
    }
    suspend fun earnPassportStamp(categoryId: String) {
        db.passportDao().earnStamp(PassportStampEntity(categoryId, System.currentTimeMillis()))
    }

    suspend fun countLearningDays(): Int = db.dailyActivityDao().countLearningDays()
}
