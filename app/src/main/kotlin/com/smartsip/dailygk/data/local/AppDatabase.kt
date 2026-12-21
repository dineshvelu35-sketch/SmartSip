package com.smartsip.dailygk.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.smartsip.dailygk.data.local.dao.AchievementDao
import com.smartsip.dailygk.data.local.dao.BookmarkDao
import com.smartsip.dailygk.data.local.dao.CategoryDao
import com.smartsip.dailygk.data.local.dao.ContentVersionDao
import com.smartsip.dailygk.data.local.dao.DailyActivityDao
import com.smartsip.dailygk.data.local.dao.FactDao
import com.smartsip.dailygk.data.local.dao.FlashcardDao
import com.smartsip.dailygk.data.local.dao.HistoricalEventDao
import com.smartsip.dailygk.data.local.dao.MistakeDao
import com.smartsip.dailygk.data.local.dao.MockTestDao
import com.smartsip.dailygk.data.local.dao.NotificationLogDao
import com.smartsip.dailygk.data.local.dao.PassportDao
import com.smartsip.dailygk.data.local.dao.QuestionDao
import com.smartsip.dailygk.data.local.dao.QuizDao
import com.smartsip.dailygk.data.local.dao.RevisionDao
import com.smartsip.dailygk.data.local.dao.SearchHistoryDao
import com.smartsip.dailygk.data.local.dao.StreakDao
import com.smartsip.dailygk.data.local.dao.WordOfDayDao
import com.smartsip.dailygk.data.local.dao.XpDao
import com.smartsip.dailygk.data.local.entity.AchievementUnlockedEntity
import com.smartsip.dailygk.data.local.entity.BookmarkEntity
import com.smartsip.dailygk.data.local.entity.CategoryEntity
import com.smartsip.dailygk.data.local.entity.ContentVersionEntity
import com.smartsip.dailygk.data.local.entity.DailyActivityEntity
import com.smartsip.dailygk.data.local.entity.FactEntity
import com.smartsip.dailygk.data.local.entity.FlashcardProgressEntity
import com.smartsip.dailygk.data.local.entity.HistoricalEventEntity
import com.smartsip.dailygk.data.local.entity.LearningStreakEntity
import com.smartsip.dailygk.data.local.entity.MistakeEntity
import com.smartsip.dailygk.data.local.entity.MockTestDefinitionEntity
import com.smartsip.dailygk.data.local.entity.MockTestQuestionCrossRef
import com.smartsip.dailygk.data.local.entity.NotificationLogEntity
import com.smartsip.dailygk.data.local.entity.PassportStampEntity
import com.smartsip.dailygk.data.local.entity.QuestionEntity
import com.smartsip.dailygk.data.local.entity.QuizAttemptAnswerEntity
import com.smartsip.dailygk.data.local.entity.QuizAttemptEntity
import com.smartsip.dailygk.data.local.entity.RevisionScheduleEntity
import com.smartsip.dailygk.data.local.entity.SearchHistoryEntity
import com.smartsip.dailygk.data.local.entity.WordOfDayEntity
import com.smartsip.dailygk.data.local.entity.XpTransactionEntity

@Database(
    entities = [
        CategoryEntity::class, FactEntity::class, QuestionEntity::class,
        HistoricalEventEntity::class, WordOfDayEntity::class,
        MockTestDefinitionEntity::class, MockTestQuestionCrossRef::class,
        LearningStreakEntity::class, XpTransactionEntity::class, DailyActivityEntity::class,
        AchievementUnlockedEntity::class, FlashcardProgressEntity::class, PassportStampEntity::class,
        QuizAttemptEntity::class, QuizAttemptAnswerEntity::class,
        BookmarkEntity::class, MistakeEntity::class, RevisionScheduleEntity::class,
        SearchHistoryEntity::class, NotificationLogEntity::class, ContentVersionEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun factDao(): FactDao
    abstract fun questionDao(): QuestionDao
    abstract fun historicalEventDao(): HistoricalEventDao
    abstract fun wordOfDayDao(): WordOfDayDao
    abstract fun mockTestDao(): MockTestDao

    abstract fun streakDao(): StreakDao
    abstract fun xpDao(): XpDao
    abstract fun dailyActivityDao(): DailyActivityDao
    abstract fun achievementDao(): AchievementDao
    abstract fun flashcardDao(): FlashcardDao
    abstract fun passportDao(): PassportDao

    abstract fun quizDao(): QuizDao

    abstract fun bookmarkDao(): BookmarkDao
    abstract fun mistakeDao(): MistakeDao
    abstract fun revisionDao(): RevisionDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun notificationLogDao(): NotificationLogDao
    abstract fun contentVersionDao(): ContentVersionDao

    companion object {
        private const val DB_NAME = "smartsip.db"

        @Volatile private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, DB_NAME)
                    .fallbackToDestructiveMigration() // acceptable pre-1.0; replace with real Migration objects before changing the schema post-release
                    .build()
                    .also { instance = it }
            }
    }
}
