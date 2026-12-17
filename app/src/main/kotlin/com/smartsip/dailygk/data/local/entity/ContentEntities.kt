package com.smartsip.dailygk.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Schema note (see docs/ARCHITECTURE.md for the full rationale): rather than the
 * Category/CategoryTranslation, Fact/FactTranslation, Question/QuestionTranslation table
 * pairs sketched in the original spec, each content entity below carries its English text
 * plus one column per other language directly ("wide table"). For bulk quiz/fact content
 * this is simpler to seed from JSON, simpler to query ("only rows where *_ta IS NOT NULL"
 * for a Tamil quiz pool), and removes a join from every read. It stores exactly the same
 * information a translation-table design would.
 *
 * Every question's [QuestionEntity.correctOptionIndex] is a single column shared by all
 * four language variants, so the correct answer can never drift between languages.
 */

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val orderIndex: Int,
    val iconName: String,
    val colorHex: String,
    val nameEn: String,
    val nameTa: String? = null,
    val nameTe: String? = null,
    val nameHi: String? = null,
)

@Entity(tableName = "facts")
data class FactEntity(
    @PrimaryKey val id: String,
    val categoryId: String,
    val isDailyFact: Boolean,
    /** Position in the Did You Know rotation (1..N, assigned by scripts/build_content.py; new facts are appended). Kept under its original column name to avoid a schema change. Was: day-of-year the fact is scheduled for. */
    val dayOfYear: Int? = null,
    val difficulty: String,
    val sourceReference: String? = null,
    val contentVerifiedDate: String? = null,

    val textEn: String,
    val explanationEn: String? = null,

    val textTa: String? = null,
    val explanationTa: String? = null,
    val statusTa: String? = null,

    val textTe: String? = null,
    val explanationTe: String? = null,
    val statusTe: String? = null,

    val textHi: String? = null,
    val explanationHi: String? = null,
    val statusHi: String? = null,
)

@Entity(tableName = "questions")
data class QuestionEntity(
    @PrimaryKey val id: String,
    val categoryId: String,
    val type: String,
    val difficulty: String,
    val correctOptionIndex: Int,
    val sourceReference: String? = null,
    /** For PICTURE_MCQ: an emoji glyph (flags) or a bundled drawable name. Never a fetched photo. */
    val imageAssetName: String? = null,

    val questionEn: String,
    val optionAEn: String,
    val optionBEn: String,
    val optionCEn: String,
    val optionDEn: String,
    val explanationEn: String? = null,

    val questionTa: String? = null,
    val optionATa: String? = null,
    val optionBTa: String? = null,
    val optionCTa: String? = null,
    val optionDTa: String? = null,
    val explanationTa: String? = null,
    val statusTa: String? = null,

    val questionTe: String? = null,
    val optionATe: String? = null,
    val optionBTe: String? = null,
    val optionCTe: String? = null,
    val optionDTe: String? = null,
    val explanationTe: String? = null,
    val statusTe: String? = null,

    val questionHi: String? = null,
    val optionAHi: String? = null,
    val optionBHi: String? = null,
    val optionCHi: String? = null,
    val optionDHi: String? = null,
    val explanationHi: String? = null,
    val statusHi: String? = null,
)

@Entity(tableName = "historical_events")
data class HistoricalEventEntity(
    @PrimaryKey val id: String,
    /** "MM-dd", e.g. "08-15" for 15 August. */
    val monthDay: String,
    val year: Int? = null,
    val category: String? = null,

    val titleEn: String,
    val descriptionEn: String,

    val titleTa: String? = null,
    val descriptionTa: String? = null,
    val statusTa: String? = null,

    val titleTe: String? = null,
    val descriptionTe: String? = null,
    val statusTe: String? = null,

    val titleHi: String? = null,
    val descriptionHi: String? = null,
    val statusHi: String? = null,
)

@Entity(tableName = "word_of_day")
data class WordOfDayEntity(
    @PrimaryKey val id: String,
    val dayIndex: Int,
    val wordEn: String,
    val pronunciation: String,
    val meaningEn: String,
    val exampleEn: String,

    val meaningTa: String? = null,
    val exampleTa: String? = null,
    val statusTa: String? = null,

    val meaningTe: String? = null,
    val exampleTe: String? = null,
    val statusTe: String? = null,

    val meaningHi: String? = null,
    val exampleHi: String? = null,
    val statusHi: String? = null,
)

@Entity(tableName = "mock_tests")
data class MockTestDefinitionEntity(
    @PrimaryKey val id: String,
    val titleEn: String,
    val length: Int,
    val difficulty: String,
)

@Entity(tableName = "mock_test_questions", primaryKeys = ["mockTestId", "questionId"])
data class MockTestQuestionCrossRef(
    val mockTestId: String,
    val questionId: String,
    val orderIndex: Int,
)
