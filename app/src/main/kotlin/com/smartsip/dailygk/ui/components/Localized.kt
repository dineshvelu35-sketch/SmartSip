package com.smartsip.dailygk.ui.components

import com.smartsip.dailygk.data.local.entity.CategoryEntity
import com.smartsip.dailygk.data.local.entity.FactEntity
import com.smartsip.dailygk.data.local.entity.HistoricalEventEntity
import com.smartsip.dailygk.data.local.entity.QuestionEntity
import com.smartsip.dailygk.data.local.entity.WordOfDayEntity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.smartsip.dailygk.data.model.Language

/**
 * Picks the text for the selected language. Falls back to English only when a translation
 * is missing (content pipeline guarantees 100% coverage for bundled content; imported packs may differ).
 */
fun CategoryEntity.nameFor(l: Language): String = when (l) {
    Language.ENGLISH -> nameEn
    Language.TAMIL -> nameTa
    Language.TELUGU -> nameTe
    Language.HINDI -> nameHi
}?.takeIf { it.isNotBlank() } ?: nameEn

fun FactEntity.textFor(l: Language): String = when (l) {
    Language.ENGLISH -> textEn
    Language.TAMIL -> textTa
    Language.TELUGU -> textTe
    Language.HINDI -> textHi
}?.takeIf { it.isNotBlank() } ?: textEn

fun FactEntity.explanationFor(l: Language): String? = when (l) {
    Language.ENGLISH -> explanationEn
    Language.TAMIL -> explanationTa
    Language.TELUGU -> explanationTe
    Language.HINDI -> explanationHi
}?.takeIf { it.isNotBlank() } ?: explanationEn

fun QuestionEntity.questionFor(l: Language): String = when (l) {
    Language.ENGLISH -> questionEn
    Language.TAMIL -> questionTa
    Language.TELUGU -> questionTe
    Language.HINDI -> questionHi
}?.takeIf { it.isNotBlank() } ?: questionEn

/** Option texts in stored order (A..D) for the selected language. */
fun QuestionEntity.optionsFor(l: Language): List<String> = when (l) {
    Language.ENGLISH -> listOf(optionAEn, optionBEn, optionCEn, optionDEn)
    Language.TAMIL -> listOf(optionATa, optionBTa, optionCTa, optionDTa)
    Language.TELUGU -> listOf(optionATe, optionBTe, optionCTe, optionDTe)
    Language.HINDI -> listOf(optionAHi, optionBHi, optionCHi, optionDHi)
}.let { translated ->
    val en = listOf(optionAEn, optionBEn, optionCEn, optionDEn)
    if (translated.all { !it.isNullOrBlank() }) translated.map { it!! } else en
}

fun QuestionEntity.explanationFor(l: Language): String? = when (l) {
    Language.ENGLISH -> explanationEn
    Language.TAMIL -> explanationTa
    Language.TELUGU -> explanationTe
    Language.HINDI -> explanationHi
}?.takeIf { it.isNotBlank() } ?: explanationEn

fun HistoricalEventEntity.titleFor(l: Language): String = when (l) {
    Language.ENGLISH -> titleEn
    Language.TAMIL -> titleTa
    Language.TELUGU -> titleTe
    Language.HINDI -> titleHi
}?.takeIf { it.isNotBlank() } ?: titleEn

fun HistoricalEventEntity.descriptionFor(l: Language): String = when (l) {
    Language.ENGLISH -> descriptionEn
    Language.TAMIL -> descriptionTa
    Language.TELUGU -> descriptionTe
    Language.HINDI -> descriptionHi
}?.takeIf { it.isNotBlank() } ?: descriptionEn

fun WordOfDayEntity.meaningFor(l: Language): String = when (l) {
    Language.ENGLISH -> meaningEn
    Language.TAMIL -> meaningTa
    Language.TELUGU -> meaningTe
    Language.HINDI -> meaningHi
}?.takeIf { it.isNotBlank() } ?: meaningEn

fun WordOfDayEntity.exampleFor(l: Language): String = when (l) {
    Language.ENGLISH -> exampleEn
    Language.TAMIL -> exampleTa
    Language.TELUGU -> exampleTe
    Language.HINDI -> exampleHi
}?.takeIf { it.isNotBlank() } ?: exampleEn

/** Current app language, updating live when the user changes it in Settings (no restart needed). */
@androidx.compose.runtime.Composable
fun rememberLanguage(container: com.smartsip.dailygk.AppContainer): Language {
    val lang by container.userPreferencesRepository.language
        .collectAsState(initial = Language.ENGLISH)
    return lang
}
