package com.smartsip.dailygk.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class BookmarkedContentType { FACT, QUESTION }

@Entity(tableName = "bookmarks", primaryKeys = ["contentType", "contentId"])
data class BookmarkEntity(
    val contentType: String, // BookmarkedContentType.name
    val contentId: String,
    val createdAtEpochMillis: Long,
)

@Entity(tableName = "mistakes")
data class MistakeEntity(
    @PrimaryKey val questionId: String,
    val timesWrong: Int = 1,
    val lastWrongAtEpochMillis: Long,
    val mastered: Boolean = false,
)

/** Spaced-repetition schedule, stage indexes into [1, 3, 7, 15, 30] days (spec section 13). */
@Entity(tableName = "revision_schedule")
data class RevisionScheduleEntity(
    @PrimaryKey val questionId: String,
    val stageIndex: Int = 0,
    val nextRevisionDate: String, // ISO-8601 local date
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val query: String,
    val searchedAtEpochMillis: Long,
)

@Entity(tableName = "notification_log")
data class NotificationLogEntity(
    /** ISO-8601 local date this notification was for — prevents duplicate daily sends. */
    @PrimaryKey val date: String,
    val notifiedAtEpochMillis: Long,
)

@Entity(tableName = "content_versions")
data class ContentVersionEntity(
    @PrimaryKey val packKey: String,
    val version: Int,
    val importedAtEpochMillis: Long,
)
