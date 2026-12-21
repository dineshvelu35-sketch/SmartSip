package com.smartsip.dailygk.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.smartsip.dailygk.data.local.entity.CategoryEntity
import com.smartsip.dailygk.data.local.entity.FactEntity
import com.smartsip.dailygk.data.local.entity.HistoricalEventEntity
import com.smartsip.dailygk.data.local.entity.MockTestDefinitionEntity
import com.smartsip.dailygk.data.local.entity.MockTestQuestionCrossRef
import com.smartsip.dailygk.data.local.entity.QuestionEntity
import com.smartsip.dailygk.data.local.entity.WordOfDayEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Query("SELECT * FROM categories ORDER BY orderIndex ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: String): CategoryEntity?

    @Query("SELECT * FROM categories ORDER BY orderIndex ASC")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int
}

@Dao
interface FactDao {
    /** Facts generated from the open datasets (see scripts/dataset_content.py for the prefixes). */
    @Query("DELETE FROM facts WHERE id LIKE 'fact_wd%' OR id LIKE 'fact_q_%' OR id LIKE 'fact_ds_%' OR id LIKE 'fact_reasoning_%'")
    suspend fun deleteDatasetFacts()

    @Query("SELECT COUNT(*) FROM facts WHERE (:lang = 'en') OR (:lang = 'ta' AND textTa IS NOT NULL) OR (:lang = 'te' AND textTe IS NOT NULL) OR (:lang = 'hi' AND textHi IS NOT NULL)")
    suspend fun countAvailableIn(lang: String): Int

    @Query(
        """SELECT id FROM facts
           WHERE (:lang = 'en')
              OR (:lang = 'ta' AND textTa IS NOT NULL)
              OR (:lang = 'te' AND textTe IS NOT NULL)
              OR (:lang = 'hi' AND textHi IS NOT NULL)
           ORDER BY id LIMIT 1 OFFSET :offset"""
    )
    suspend fun idAvailableInAt(lang: String, offset: Int): String?
    @Query("DELETE FROM facts WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(facts: List<FactEntity>)


    @Query("SELECT * FROM facts WHERE isDailyFact = 1 ORDER BY COALESCE(dayOfYear, 9999) ASC, id ASC")
    suspend fun getAllDailyFactsOnce(): List<FactEntity>

    @Query("SELECT * FROM facts WHERE id = :id")
    suspend fun getById(id: String): FactEntity?

    @Query("SELECT * FROM facts WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<FactEntity>

    @Query("SELECT * FROM facts WHERE isDailyFact = 1 ORDER BY dayOfYear ASC")
    fun observeAllDailyFacts(): Flow<List<FactEntity>>

    /** Hand-written facts first, then the most recent Wikidata ones, capped so a category with
     *  thousands of facts still opens instantly (Search reaches the rest). */
    @Query("SELECT * FROM facts WHERE categoryId = :categoryId ORDER BY (sourceReference IS NOT NULL AND sourceReference LIKE 'Wikidata%') ASC, id ASC LIMIT 300")
    fun observeByCategory(categoryId: String): Flow<List<FactEntity>>

    @Query("SELECT * FROM facts ORDER BY RANDOM() LIMIT 1")
    suspend fun getRandomFact(): FactEntity?

    @Query(
        """SELECT * FROM facts
           WHERE (:lang = 'en')
              OR (:lang = 'ta' AND textTa IS NOT NULL)
              OR (:lang = 'te' AND textTe IS NOT NULL)
              OR (:lang = 'hi' AND textHi IS NOT NULL)
           ORDER BY RANDOM() LIMIT 1"""
    )
    suspend fun getRandomFactAvailableIn(lang: String): FactEntity?


    @Query("SELECT COUNT(*) FROM facts")
    suspend fun count(): Int

    @Query(
        """SELECT * FROM facts WHERE
           textEn LIKE '%' || :query || '%' OR explanationEn LIKE '%' || :query || '%'
           OR textTa LIKE '%' || :query || '%' OR textTe LIKE '%' || :query || '%'
           OR textHi LIKE '%' || :query || '%'
           LIMIT 50"""
    )
    suspend fun search(query: String): List<FactEntity>

    /** Keyword search built by ContentRepository.keywordQuery (every keyword must match). */
    @androidx.room.RawQuery
    suspend fun searchRaw(query: androidx.sqlite.db.SupportSQLiteQuery): List<FactEntity>
}

@Dao
interface QuestionDao {
    @Query("DELETE FROM questions WHERE id LIKE 'q_otdb_%' OR id LIKE 'q_ds_%' OR id LIKE 'q_reasoning_gen_%'")
    suspend fun deleteDatasetQuestions()
    @Query(
        """SELECT id, categoryId, type, difficulty FROM questions
           WHERE (:lang = 'en' AND (sourceReference IS NULL OR sourceReference NOT LIKE '%| native:%'))
              OR (:lang = 'ta' AND questionTa IS NOT NULL)
              OR (:lang = 'te' AND questionTe IS NOT NULL)
              OR (:lang = 'hi' AND questionHi IS NOT NULL)"""
    )
    suspend fun getRefsAvailableIn(lang: String): List<com.smartsip.dailygk.domain.quiz.QuestionRef>
    @Query(
        """SELECT categoryId, COUNT(*) AS count FROM questions
           WHERE (:lang = 'en' AND (sourceReference IS NULL OR sourceReference NOT LIKE '%| native:%'))
              OR (:lang = 'ta' AND questionTa IS NOT NULL)
              OR (:lang = 'te' AND questionTe IS NOT NULL)
              OR (:lang = 'hi' AND questionHi IS NOT NULL)
           GROUP BY categoryId"""
    )
    suspend fun countByCategoryAvailableIn(lang: String): List<CategoryCount>
    @Query("DELETE FROM questions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(questions: List<QuestionEntity>)

    @Query("SELECT * FROM questions WHERE id = :id")
    suspend fun getById(id: String): QuestionEntity?

    @Query("SELECT * FROM questions WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<QuestionEntity>

    @Query(
        """SELECT * FROM questions WHERE
           (:lang = 'en' AND (sourceReference IS NULL OR sourceReference NOT LIKE '%| native:%'))
           OR (:lang = 'ta' AND questionTa IS NOT NULL)
           OR (:lang = 'te' AND questionTe IS NOT NULL)
           OR (:lang = 'hi' AND questionHi IS NOT NULL)"""
    )
    suspend fun getAllAvailableIn(lang: String): List<QuestionEntity>

    @Query(
        """SELECT * FROM questions WHERE categoryId = :categoryId AND (
           (:lang = 'en' AND (sourceReference IS NULL OR sourceReference NOT LIKE '%| native:%'))
           OR (:lang = 'ta' AND questionTa IS NOT NULL)
           OR (:lang = 'te' AND questionTe IS NOT NULL)
           OR (:lang = 'hi' AND questionHi IS NOT NULL))"""
    )
    suspend fun getByCategoryAvailableIn(categoryId: String, lang: String): List<QuestionEntity>

    @Query(
        """SELECT * FROM questions WHERE type = :type AND (
           (:lang = 'en' AND (sourceReference IS NULL OR sourceReference NOT LIKE '%| native:%'))
           OR (:lang = 'ta' AND questionTa IS NOT NULL)
           OR (:lang = 'te' AND questionTe IS NOT NULL)
           OR (:lang = 'hi' AND questionHi IS NOT NULL))"""
    )
    suspend fun getByTypeAvailableIn(type: String, lang: String): List<QuestionEntity>

    @Query(
        """SELECT * FROM questions WHERE difficulty = :difficulty AND (
           (:lang = 'en' AND (sourceReference IS NULL OR sourceReference NOT LIKE '%| native:%'))
           OR (:lang = 'ta' AND questionTa IS NOT NULL)
           OR (:lang = 'te' AND questionTe IS NOT NULL)
           OR (:lang = 'hi' AND questionHi IS NOT NULL))"""
    )
    suspend fun getByDifficultyAvailableIn(difficulty: String, lang: String): List<QuestionEntity>

    @Query("SELECT COUNT(*) FROM questions")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM questions WHERE questionTa IS NOT NULL")
    suspend fun countTranslatedTamil(): Int

    @Query("SELECT COUNT(*) FROM questions WHERE questionTe IS NOT NULL")
    suspend fun countTranslatedTelugu(): Int

    @Query("SELECT COUNT(*) FROM questions WHERE questionHi IS NOT NULL")
    suspend fun countTranslatedHindi(): Int

    @Query(
        """SELECT * FROM questions WHERE
           questionEn LIKE '%' || :query || '%'
           OR questionTa LIKE '%' || :query || '%'
           OR questionTe LIKE '%' || :query || '%'
           OR questionHi LIKE '%' || :query || '%'
           LIMIT 50"""
    )
    suspend fun search(query: String): List<QuestionEntity>

    @androidx.room.RawQuery
    suspend fun searchRaw(query: androidx.sqlite.db.SupportSQLiteQuery): List<QuestionEntity>
}

@Dao
interface HistoricalEventDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<HistoricalEventEntity>)

    @Query("SELECT * FROM historical_events WHERE monthDay = :monthDay ORDER BY year ASC")
    suspend fun getForMonthDay(monthDay: String): List<HistoricalEventEntity>

    @Query(
        """SELECT * FROM historical_events WHERE
           titleEn LIKE '%' || :query || '%' OR descriptionEn LIKE '%' || :query || '%'
           OR titleTa LIKE '%' || :query || '%' OR titleTe LIKE '%' || :query || '%'
           OR titleHi LIKE '%' || :query || '%'
           LIMIT 30"""
    )
    suspend fun search(query: String): List<HistoricalEventEntity>

    @Query("SELECT COUNT(*) FROM historical_events")
    suspend fun count(): Int
}

@Dao
interface WordOfDayDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(words: List<WordOfDayEntity>)

    @Query("SELECT * FROM word_of_day WHERE dayIndex = :dayIndex LIMIT 1")
    suspend fun getForDayIndex(dayIndex: Int): WordOfDayEntity?

    @Query("SELECT COUNT(*) FROM word_of_day")
    suspend fun count(): Int
}

@Dao
interface MockTestDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDefinitions(defs: List<MockTestDefinitionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCrossRefs(refs: List<MockTestQuestionCrossRef>)

    @Query("SELECT * FROM mock_tests ORDER BY length ASC")
    fun observeAll(): Flow<List<MockTestDefinitionEntity>>

    @Query(
        """SELECT q.* FROM questions q
           INNER JOIN mock_test_questions x ON x.questionId = q.id
           WHERE x.mockTestId = :mockTestId ORDER BY x.orderIndex ASC"""
    )
    suspend fun getQuestionsForTest(mockTestId: String): List<QuestionEntity>

    @Query("DELETE FROM mock_test_questions")
    suspend fun clearCrossRefs()

    @Query("SELECT COUNT(*) FROM mock_tests")
    suspend fun count(): Int
}
