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
 * where that language column is actually populated - this is the mechanism that keeps a
 * non-English quiz session from silently showing untranslated English text (see
 * [com.smartsip.dailygk.data.model.Language] KDoc for the rationale).
 */
class ContentRepository(private val db: AppDatabase) {

    companion object {
        /** Day 0 of the daily rotations (Did You Know, Word of the Day). */
        val ROTATION_START: LocalDate = LocalDate.of(2026, 12, 18)
        const val SURPRISE_VIEWS_PER_FACT = 3

        /** Position [step] of a walk that visits 0 until [size] once each before repeating. */
        fun walkIndex(step: Int, size: Int): Int {
            val stride = listOf(7919L, 7907L, 7901L).first { size % it != 0L || size < it }
            return Math.floorMod(step.toLong() * stride + 17L, size.toLong()).toInt()
        }

        private val STOP_WORDS = setOf(
            "what", "which", "who", "whom", "whose", "where", "when", "why", "how", "is", "are", "was", "were",
            "the", "a", "an", "of", "in", "on", "at", "to", "for", "by", "from", "with", "and", "or", "do",
            "does", "did", "tell", "me", "about", "called", "known", "as", "name", "its", "it", "this", "that",
        )

        /** Splits a free-text query into search keywords: punctuation and question words dropped. */
        fun keywords(query: String): List<String> =
            query.lowercase().split(Regex("[\\s\\p{Punct}]+"))
                .filter { it.length >= 2 && it !in STOP_WORDS }
                .distinct().sortedByDescending { it.length }.take(5)

        /** AND of keywords, each matching any of [columns]; null when the query has no keywords. */
        fun keywordQuery(table: String, columns: List<String>, query: String, orderBy: String): androidx.sqlite.db.SimpleSQLiteQuery? {
            val words = keywords(query)
            if (words.isEmpty()) return null
            val clause = words.joinToString(" AND ") { "(" + columns.joinToString(" OR ") { c -> "$c LIKE ?" } + ")" }
            val args = words.flatMap { w -> List(columns.size) { "%$w%" } }
            return androidx.sqlite.db.SimpleSQLiteQuery("SELECT * FROM $table WHERE $clause ORDER BY $orderBy LIMIT 50", args.toTypedArray())
        }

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
     * Surprise Me: the same fact is shown [SURPRISE_VIEWS_PER_FACT] times, then replaced by the
     * next one in a fixed pseudo-random walk over every fact available in the language. The walk
     * visits each fact once before any repeats, and only a counter is saved, so this stays cheap
     * with a very large fact collection and survives restarts.
     */
    suspend fun nextSurpriseFact(language: Language, prefs: UserPreferencesRepository): FactEntity? {
        val total = db.factDao().countAvailableIn(language.code)
        if (total == 0) return null
        val state = prefs.surpriseState()
        val currentId = state.factId
        if (currentId != null && state.views < SURPRISE_VIEWS_PER_FACT) {
            db.factDao().getById(currentId)?.takeIf { it.hasTextIn(language) }?.let {
                prefs.setSurpriseState(state.copy(views = state.views + 1))
                return it
            }
        }
        val todaysId = getTodaysDailyFact()?.id
        var cursor = state.cursor
        repeat(3) { // skip today's Did You Know or the fact just shown, if the walk lands on them
            val id = db.factDao().idAvailableInAt(language.code, walkIndex(cursor, total))
            cursor++
            val fact = id?.let { db.factDao().getById(it) }
            if (fact != null && (fact.id != todaysId && fact.id != currentId || total <= 2)) {
                prefs.setSurpriseState(UserPreferencesRepository.SurpriseState(fact.id, 1, cursor))
                return fact
            }
        }
        return null
    }

    private fun FactEntity.hasTextIn(l: Language): Boolean = when (l) {
        Language.ENGLISH -> true
        Language.TAMIL -> textTa != null
        Language.TELUGU -> textTe != null
        Language.HINDI -> textHi != null
    }

    suspend fun getFact(id: String): FactEntity? = db.factDao().getById(id)
    suspend fun getFactsByIds(ids: List<String>): List<FactEntity> = db.factDao().getByIds(ids)

    /** Every keyword in [query] must appear (in any language column), so a natural question
     *  like "What is the capital of Russia" finds "The capital of Russia is Moscow." */
    suspend fun searchFacts(query: String): List<FactEntity> {
        val sql = keywordQuery("facts", listOf("textEn", "textTa", "textTe", "textHi", "explanationEn"), query, "LENGTH(textEn)")
            ?: return db.factDao().search(query)
        return db.factDao().searchRaw(sql)
    }

    suspend fun getQuestion(id: String): QuestionEntity? = db.questionDao().getById(id)
    suspend fun getQuestionsByIds(ids: List<String>): List<QuestionEntity> = db.questionDao().getByIds(ids)
    suspend fun getQuestionRefsAvailableIn(language: Language): List<com.smartsip.dailygk.domain.quiz.QuestionRef> =
        db.questionDao().getRefsAvailableIn(language.code)

    suspend fun getAllQuestionsAvailableIn(language: Language): List<QuestionEntity> =
        db.questionDao().getAllAvailableIn(language.code)

    suspend fun getQuestionsForCategory(categoryId: String, language: Language): List<QuestionEntity> =
        db.questionDao().getByCategoryAvailableIn(categoryId, language.code)

    suspend fun getQuestionsOfType(type: String, language: Language): List<QuestionEntity> =
        db.questionDao().getByTypeAvailableIn(type, language.code)

    suspend fun getQuestionsOfDifficulty(difficulty: String, language: Language): List<QuestionEntity> =
        db.questionDao().getByDifficultyAvailableIn(difficulty, language.code)

    suspend fun searchQuestions(query: String): List<QuestionEntity> {
        val sql = keywordQuery(
            "questions",
            listOf("questionEn", "questionTa", "questionTe", "questionHi", "optionAEn", "optionBEn", "optionCEn", "optionDEn", "explanationEn"),
            query, "LENGTH(questionEn)",
        ) ?: return db.questionDao().search(query)
        return db.questionDao().searchRaw(sql)
    }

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
