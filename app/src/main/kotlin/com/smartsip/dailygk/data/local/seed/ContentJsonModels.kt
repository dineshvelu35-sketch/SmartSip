package com.smartsip.dailygk.data.local.seed

import kotlinx.serialization.Serializable

/**
 * Mirrors of the bundled JSON content packs in src/main/assets/content/. These are the
 * "validated offline JSON content packs" the spec asks for (section 14, Content Expansion):
 * dropping a new file with the same shape into assets/content/ (or importing one at runtime
 * via Settings > Data management > Import content pack) adds content without touching code.
 *
 * Keep field names in sync with the Room entities in data.local.entity — mapping is a
 * straight 1:1 `toEntity()` on purpose, see ContentMappers.kt.
 */

@Serializable
data class CategoryJson(
    val id: String,
    val orderIndex: Int,
    val iconName: String,
    val colorHex: String,
    val nameEn: String,
    val nameTa: String? = null,
    val nameTe: String? = null,
    val nameHi: String? = null,
)

@Serializable
data class FactJson(
    val id: String,
    val categoryId: String,
    val isDailyFact: Boolean,
    val dayOfYear: Int? = null,
    val difficulty: String = "EASY",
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

@Serializable
data class QuestionJson(
    val id: String,
    val categoryId: String,
    val type: String = "STANDARD_MCQ",
    val difficulty: String = "EASY",
    val correctOptionIndex: Int,
    val sourceReference: String? = null,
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

@Serializable
data class HistoricalEventJson(
    val id: String,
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

@Serializable
data class WordOfDayJson(
    val id: String,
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

@Serializable
data class MockTestJson(
    val id: String,
    val titleEn: String,
    val length: Int,
    val difficulty: String = "MIXED",
    val questionIds: List<String>,
)

@Serializable
data class ContentPackVersion(
    val packKey: String,
    val version: Int,
)
