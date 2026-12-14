package com.smartsip.dailygk.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.smartsip.dailygk.data.local.entity.BookmarkEntity
import com.smartsip.dailygk.data.local.entity.ContentVersionEntity
import com.smartsip.dailygk.data.local.entity.MistakeEntity
import com.smartsip.dailygk.data.local.entity.NotificationLogEntity
import com.smartsip.dailygk.data.local.entity.RevisionScheduleEntity
import com.smartsip.dailygk.data.local.entity.SearchHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookmarkDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(bookmark: BookmarkEntity)

    @Delete
    suspend fun remove(bookmark: BookmarkEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE contentType = :type AND contentId = :contentId)")
    suspend fun isBookmarked(type: String, contentId: String): Boolean

    @Query("SELECT * FROM bookmarks WHERE contentType = :type ORDER BY createdAtEpochMillis DESC")
    fun observeByType(type: String): Flow<List<BookmarkEntity>>
}

@Dao
interface MistakeDao {
    @Upsert
    suspend fun upsert(mistake: MistakeEntity)

    @Query("SELECT * FROM mistakes WHERE mastered = 0 ORDER BY lastWrongAtEpochMillis DESC")
    fun observeUnmastered(): Flow<List<MistakeEntity>>

    @Query("SELECT * FROM mistakes WHERE questionId = :questionId")
    suspend fun get(questionId: String): MistakeEntity?

    @Query("SELECT COUNT(*) FROM mistakes WHERE mastered = 1")
    suspend fun countMastered(): Int
}

@Dao
interface RevisionDao {
    @Upsert
    suspend fun upsert(schedule: RevisionScheduleEntity)

    @Query("SELECT * FROM revision_schedule WHERE nextRevisionDate <= :today ORDER BY nextRevisionDate ASC")
    suspend fun getDueToday(today: String): List<RevisionScheduleEntity>

    @Query("SELECT * FROM revision_schedule WHERE nextRevisionDate > :today ORDER BY nextRevisionDate ASC")
    fun observeUpcoming(today: String): Flow<List<RevisionScheduleEntity>>

    @Query("DELETE FROM revision_schedule WHERE questionId = :questionId")
    suspend fun clear(questionId: String)
}

@Dao
interface SearchHistoryDao {
    @Insert
    suspend fun insert(entry: SearchHistoryEntity)

    @Query("SELECT * FROM search_history ORDER BY searchedAtEpochMillis DESC LIMIT 15")
    fun observeRecent(): Flow<List<SearchHistoryEntity>>

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface NotificationLogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun log(entry: NotificationLogEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM notification_log WHERE date = :date)")
    suspend fun alreadyNotifiedOn(date: String): Boolean
}

@Dao
interface ContentVersionDao {
    @Query("SELECT * FROM content_versions WHERE packKey = :key")
    suspend fun get(key: String): ContentVersionEntity?

    @Upsert
    suspend fun upsert(entity: ContentVersionEntity)
}
