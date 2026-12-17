package com.smartsip.dailygk.data.repository

import com.smartsip.dailygk.data.datastore.UserPreferencesRepository
import com.smartsip.dailygk.data.local.AppDatabase
import com.smartsip.dailygk.data.local.entity.CategoryEntity
import com.smartsip.dailygk.data.local.entity.FactEntity
import com.smartsip.dailygk.data.local.entity.HistoricalEventEntity
import com.smartsip.dailygk.data.local.entity.MockTestDefinitionEntity
import com.smartsip.dailygk.data.local.entity.QuestionEntity
import com.smartsip.dailygk.data.local.entity.WordOfDayEntity
import com.smartsip.dailygk.data.model.Language
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Read-side facade over all bundled/imported GK content. Every method that returns
 * language-filtered content uses the DAOs' `*AvailableIn(lang)` queries, which return rows
 * where that language column is actually populated — this is the mechanism that keeps a
 * non-English quiz session from silently showing untranslated English text (see
 * [com.smartsip.dailygk.data.model.Language] KDoc for the rationale).
 */
class ContentRepository(private val db: AppDatabase) {

    companion object {
        /** Day 0 of the daily rotations (Did You Know, Word of the Day). */
        val ROTATION_START: LocalDate = LocalDate.of(2026, 12, 18)
        const val SURPRISE_VIEWS_PER_FACT = 3

        fun rotationIndex(date: LocalDate, size: Int): Int =
            Math.floorMod(date.toEpochDay() - ROTATION_START.toEpochDay(), size.toLong()).toInt()
    }

    fun observeCategories(): Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    suspend fun observeCategoriesOnce(): List<CategoryEntity> = db.categoryDao().getAll()
    suspend fun searchHistoricalEvents(query: String): List<HistoricalEventEntity> = db.historicalEventDao().search(query)

    suspend fun getCategory(id: String): CategoryEntity? = db.categoryDao().getById(id)

    fun observeDailyFacts(): Flow<List<FactEntity>> = db.factDao().observeAllDailyFacts()
    fun observeFactsForCategory(categoryId: String): Flow<List<FactEntity>> = db.factDao().observeByCategory(categoryId)

    /**
     * Did You Know: one fact per calendar day, the same all day, and no fact repeats until the
     * whole collection has been shown. Days count from [ROTATION_START] through the facts in
     * rotation order; facts added by a later update are appended to that order, so an update
     * never brings back a fact that was already shown in the current cycle.
     */
    suspend fun getTodaysDailyFact(): FactEntity? = getDailyFactForDate(LocalDate.now())

    suspend fun getRandomFact(language: Language): FactEntity? = db.factDao().getRandomFactAvailableIn(language.code)

    suspend fun getDailyFactForDate(date: LocalDate): FactEntity? {
        val all = db.factDao().getAllDailyFactsOnce()
        if (all.isEmpty()) return null
        return all[rotationIndex(date, all.size)]
    }

    /**
     * Surprise Me: the same fact is shown [SURPRISE_VIEWS_PER_FACT] times, then replaced by one
     * not shown before. The view count and shown set are saved, so this survives restarts.
     * Once every fact has been shown the cycle starts again.
     */
    suspend fun nextSurpriseFact(language: Language, prefs: UserPreferencesRepository): FactEntity? {
        val available = db.factDao().getIdsAvailableIn(language.code)
        if (available.isEmpty()) return null
        val state = prefs.surpriseState()
        val currentId = state.factId
        if (currentId != null && state.views < SURPRISE_VIEWS_PER_FACT && currentId in available) {
            db.factDao().getById(currentId)?.let {
                prefs.setSurpriseState(state.copy(views = state.views + 1))
                return it
            }
        }
        val todaysId = getTodaysDailyFact()?.id
        var seen = state.seen
        var candidates = available.filter { it !in seen && it != todaysId && it != currentId }
        if (candidates.isEmpty()) {
            seen = emptySet()
            candidates = available.filter { it != currentId }.ifEmpty { available }
        }
        val next = db.factDao().getById(candidates.random()) ?: return null
        prefs.setSurpriseState(UserPreferencesRepository.SurpriseState(next.id, 1, seen + next.id))
        return next
    }

    suspend fun getFact(id: String): FactEntity? = db.factDao().getById(id)
    suspend fun getFactsByIds(ids: List<String>): List<FactEntity> = db.factDao().getByIds(ids)

    suspend fun searchFacts(query: String): List<FactEntity> = db.factDao().search(query)

    suspend fun getQuestion(id: String): QuestionEntity? = db.questionDao().getById(id)
    suspend fun getQuestionsByIds(ids: List<String>): List<QuestionEntity> = db.questionDao().getByIds(ids)
    suspend fun getAllQuestionsAvailableIn(language: Language): List<QuestionEntity> =
        db.questionDao().getAllAvailableIn(language.code)

    suspend fun getQuestionsForCategory(categoryId: String, language: Language): List<QuestionEntity> =
        db.questionDao().getByCategoryAvailableIn(categoryId, language.code)

    suspend fun getQuestionsOfType(type: String, language: Language): List<QuestionEntity> =
        db.questionDao().getByTypeAvailableIn(type, language.code)

    suspend fun getQuestionsOfDifficulty(difficulty: String, language: Language): List<QuestionEntity> =
        db.questionDao().getByDifficultyAvailableIn(difficulty, language.code)

    suspend fun searchQuestions(query: String): List<QuestionEntity> = db.questionDao().search(query)

    suspend fun translationCoverage(): TranslationCoverage {
        val total = db.questionDao().count()
        return TranslationCoverage(
            totalQuestions = total,
            translatedTamil = db.questionDao().countTranslatedTamil(),
            translatedTelugu = db.questionDao().countTranslatedTelugu(),
            translatedHindi = db.questionDao().countTranslatedHindi(),
        )
    }

    data class TranslationCoverage(
        val totalQuestions: Int,
        val translatedTamil: Int,
        val translatedTelugu: Int,
        val translatedHindi: Int,
    )

    private val monthDayFormatter = DateTimeFormatter.ofPattern("MM-dd")

    suspend fun getTodaysHistoricalEvents(): List<HistoricalEventEntity> =
        db.historicalEventDao().getForMonthDay(LocalDate.now().format(monthDayFormatter))

    suspend fun getHistoricalEventsForMonthDay(monthDay: String): List<HistoricalEventEntity> =
        db.historicalEventDao().getForMonthDay(monthDay)

    suspend fun getTodaysWord(): WordOfDayEntity? {
        val count = db.wordOfDayDao().count()
        if (count == 0) return null
        // Same anchored rotation as Did You Know: no word repeats until all have been shown.
        return db.wordOfDayDao().getForDayIndex(rotationIndex(LocalDate.now(), count) + 1)
    }

    fun observeMockTests(): Flow<List<MockTestDefinitionEntity>> = db.mockTestDao().observeAll()
    suspend fun getMockTestQuestions(mockTestId: String): List<QuestionEntity> =
        db.mockTestDao().getQuestionsForTest(mockTestId)
}
