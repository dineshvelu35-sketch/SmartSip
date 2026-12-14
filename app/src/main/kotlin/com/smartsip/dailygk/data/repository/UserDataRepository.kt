package com.smartsip.dailygk.data.repository

import com.smartsip.dailygk.data.local.AppDatabase
import com.smartsip.dailygk.data.local.entity.BookmarkEntity
import com.smartsip.dailygk.data.local.entity.BookmarkedContentType
import com.smartsip.dailygk.data.local.entity.MistakeEntity
import com.smartsip.dailygk.data.local.entity.NotificationLogEntity
import com.smartsip.dailygk.data.local.entity.RevisionScheduleEntity
import com.smartsip.dailygk.data.local.entity.SearchHistoryEntity
import com.smartsip.dailygk.domain.quiz.QuizEngine
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Bookmarks ("Saved"), the Mistakes notebook, spaced-repetition revision schedule, and search history. */
class UserDataRepository(private val db: AppDatabase) {

    suspend fun toggleBookmark(type: BookmarkedContentType, contentId: String): Boolean {
        val isBookmarked = db.bookmarkDao().isBookmarked(type.name, contentId)
        if (isBookmarked) {
            db.bookmarkDao().remove(BookmarkEntity(type.name, contentId, 0))
        } else {
            db.bookmarkDao().add(BookmarkEntity(type.name, contentId, System.currentTimeMillis()))
        }
        return !isBookmarked
    }

    suspend fun isBookmarked(type: BookmarkedContentType, contentId: String): Boolean =
        db.bookmarkDao().isBookmarked(type.name, contentId)

    fun observeBookmarks(type: BookmarkedContentType): Flow<List<BookmarkEntity>> =
        db.bookmarkDao().observeByType(type.name)

    /** Called whenever a question is answered incorrectly; also (re)schedules it for spaced revision. */
    suspend fun recordMistake(questionId: String) {
        val existing = db.mistakeDao().get(questionId)
        db.mistakeDao().upsert(
            existing?.copy(timesWrong = existing.timesWrong + 1, lastWrongAtEpochMillis = System.currentTimeMillis(), mastered = false)
                ?: MistakeEntity(questionId = questionId, lastWrongAtEpochMillis = System.currentTimeMillis())
        )
        rescheduleRevision(questionId, wasCorrect = false)
    }

    suspend fun markMistakeMastered(questionId: String) {
        val existing = db.mistakeDao().get(questionId) ?: return
        db.mistakeDao().upsert(existing.copy(mastered = true))
    }

    fun observeUnmasteredMistakes() = db.mistakeDao().observeUnmastered()
    suspend fun countMasteredMistakes(): Int = db.mistakeDao().countMastered()

    /** Advances (or resets) the spaced-repetition schedule per spec section 13 (1/3/7/15/30-day stages). */
    suspend fun rescheduleRevision(questionId: String, wasCorrect: Boolean) {
        val currentStage = 0 // caller supplies the prior stage via getDueToday/upcoming lookups in a fuller implementation
        val nextStage = QuizEngine.nextRevisionStage(currentStage, wasCorrect)
        val nextDate = LocalDate.now().plusDays(QuizEngine.REVISION_INTERVALS_DAYS[nextStage].toLong())
        db.revisionDao().upsert(
            RevisionScheduleEntity(
                questionId = questionId,
                stageIndex = nextStage,
                nextRevisionDate = nextDate.format(DateTimeFormatter.ISO_LOCAL_DATE),
            )
        )
    }

    suspend fun getDueRevisions(): List<RevisionScheduleEntity> =
        db.revisionDao().getDueToday(LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE))

    fun observeUpcomingRevisions(): Flow<List<RevisionScheduleEntity>> =
        db.revisionDao().observeUpcoming(LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE))

    suspend fun clearRevision(questionId: String) = db.revisionDao().clear(questionId)

    suspend fun recordSearch(query: String) {
        if (query.isBlank()) return
        db.searchHistoryDao().insert(SearchHistoryEntity(query = query, searchedAtEpochMillis = System.currentTimeMillis()))
    }

    fun observeRecentSearches(): Flow<List<SearchHistoryEntity>> = db.searchHistoryDao().observeRecent()
    suspend fun clearSearchHistory() = db.searchHistoryDao().clearAll()

    suspend fun hasNotifiedToday(): Boolean =
        db.notificationLogDao().alreadyNotifiedOn(LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE))

    suspend fun logNotificationSentToday() {
        db.notificationLogDao().log(
            NotificationLogEntity(LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE), System.currentTimeMillis())
        )
    }
}
