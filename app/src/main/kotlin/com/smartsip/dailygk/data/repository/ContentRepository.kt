package com.smartsip.dailygk.data.repository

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

    fun observeCategories(): Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    suspend fun observeCategoriesOnce(): List<CategoryEntity> = db.categoryDao().getAll()
    suspend fun searchHistoricalEvents(query: String): List<HistoricalEventEntity> = db.historicalEventDao().search(query)

    suspend fun getCategory(id: String): CategoryEntity? = db.categoryDao().getById(id)

    fun observeDailyFacts(): Flow<List<FactEntity>> = db.factDao().observeAllDailyFacts()
    fun observeFactsForCategory(categoryId: String): Flow<List<FactEntity>> = db.factDao().observeByCategory(categoryId)

    /**
     * Deterministic daily fact: same fact all day, no repeats until the whole daily-fact collection
     * has been used (then the cycle restarts). Stable across calls, restarts and the 7 AM notification.
     */
    suspend fun getTodaysDailyFact(): FactEntity? = getDailyFactForDay(LocalDate.now().dayOfYear)

    suspend fun getRandomFact(language: Language): FactEntity? = db.factDao().getRandomFactAvailableIn(language.code)

    suspend fun getDailyFactForDay(dayOfYear: Int): FactEntity? {
        val all = db.factDao().getAllDailyFactsOnce()
        if (all.isEmpty()) return null
        return all[(dayOfYear - 1).mod(all.size)]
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
        val dayIndex = (LocalDate.now().dayOfYear % count).let { if (it == 0) count else it }
        return db.wordOfDayDao().getForDayIndex(dayIndex)
    }

    fun observeMockTests(): Flow<List<MockTestDefinitionEntity>> = db.mockTestDao().observeAll()
    suspend fun getMockTestQuestions(mockTestId: String): List<QuestionEntity> =
        db.mockTestDao().getQuestionsForTest(mockTestId)
}
