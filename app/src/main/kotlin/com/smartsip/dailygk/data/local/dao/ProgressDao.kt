package com.smartsip.dailygk.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.smartsip.dailygk.data.local.entity.AchievementUnlockedEntity
import com.smartsip.dailygk.data.local.entity.DailyActivityEntity
import com.smartsip.dailygk.data.local.entity.FlashcardProgressEntity
import com.smartsip.dailygk.data.local.entity.LearningStreakEntity
import com.smartsip.dailygk.data.local.entity.PassportStampEntity
import com.smartsip.dailygk.data.local.entity.XpTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StreakDao {
    @Query("SELECT * FROM learning_streak WHERE id = ${LearningStreakEntity.SINGLETON_ID}")
    fun observe(): Flow<LearningStreakEntity?>

    @Query("SELECT * FROM learning_streak WHERE id = ${LearningStreakEntity.SINGLETON_ID}")
    suspend fun get(): LearningStreakEntity?

    @Upsert
    suspend fun upsert(streak: LearningStreakEntity)
}

@Dao
interface XpDao {
    @Insert
    suspend fun insert(transaction: XpTransactionEntity)

    @Query("SELECT COALESCE(SUM(amount), 0) FROM xp_transactions")
    fun observeTotalXp(): Flow<Int>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM xp_transactions")
    suspend fun getTotalXp(): Int

    @Query("SELECT COUNT(*) FROM xp_transactions WHERE reason = :reason AND relatedContentId = :relatedContentId")
    suspend fun countByReasonAndContent(reason: String, relatedContentId: String): Int

    @Query("SELECT COUNT(*) FROM xp_transactions WHERE reason = :reason AND date(timestampEpochMillis / 1000, 'unixepoch', 'localtime') = :date")
    suspend fun countByReasonOnDate(reason: String, date: String): Int
}

@Dao
interface DailyActivityDao {
    @Upsert
    suspend fun upsert(activity: DailyActivityEntity)

    @Query("SELECT * FROM daily_activity WHERE date = :date")
    suspend fun getForDate(date: String): DailyActivityEntity?

    @Query("SELECT * FROM daily_activity ORDER BY date ASC")
    fun observeAll(): Flow<List<DailyActivityEntity>>

    @Query("SELECT * FROM daily_activity WHERE date BETWEEN :start AND :end ORDER BY date ASC")
    suspend fun getRange(start: String, end: String): List<DailyActivityEntity>

    @Query("SELECT COUNT(*) FROM daily_activity WHERE factRead = 1 OR quizCompleted = 1")
    suspend fun countLearningDays(): Int
}

@Dao
interface AchievementDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun unlock(entity: AchievementUnlockedEntity)

    @Query("SELECT * FROM achievements_unlocked")
    fun observeUnlocked(): Flow<List<AchievementUnlockedEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM achievements_unlocked WHERE achievementId = :id)")
    suspend fun isUnlocked(id: String): Boolean
}

@Dao
interface FlashcardDao {
    @Upsert
    suspend fun upsert(progress: FlashcardProgressEntity)

    @Query("SELECT * FROM flashcard_progress WHERE contentId = :contentId")
    suspend fun get(contentId: String): FlashcardProgressEntity?

    @Query("SELECT * FROM flashcard_progress")
    fun observeAll(): Flow<List<FlashcardProgressEntity>>

    @Query("SELECT * FROM flashcard_progress")
    suspend fun getAll(): List<FlashcardProgressEntity>
}

@Dao
interface PassportDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun earnStamp(stamp: PassportStampEntity)

    @Query("SELECT * FROM knowledge_passport_stamps")
    fun observeAll(): Flow<List<PassportStampEntity>>

    @Query("SELECT * FROM knowledge_passport_stamps")
    suspend fun getAll(): List<PassportStampEntity>
}
