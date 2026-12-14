package com.smartsip.dailygk.data.local.seed

import com.smartsip.dailygk.data.local.entity.CategoryEntity
import com.smartsip.dailygk.data.local.entity.FactEntity
import com.smartsip.dailygk.data.local.entity.HistoricalEventEntity
import com.smartsip.dailygk.data.local.entity.MockTestDefinitionEntity
import com.smartsip.dailygk.data.local.entity.MockTestQuestionCrossRef
import com.smartsip.dailygk.data.local.entity.QuestionEntity
import com.smartsip.dailygk.data.local.entity.WordOfDayEntity

fun CategoryJson.toEntity() = CategoryEntity(
    id = id, orderIndex = orderIndex, iconName = iconName, colorHex = colorHex,
    nameEn = nameEn, nameTa = nameTa, nameTe = nameTe, nameHi = nameHi,
)

fun FactJson.toEntity() = FactEntity(
    id = id, categoryId = categoryId, isDailyFact = isDailyFact, dayOfYear = dayOfYear,
    difficulty = difficulty, sourceReference = sourceReference, contentVerifiedDate = contentVerifiedDate,
    textEn = textEn, explanationEn = explanationEn,
    textTa = textTa, explanationTa = explanationTa, statusTa = statusTa,
    textTe = textTe, explanationTe = explanationTe, statusTe = statusTe,
    textHi = textHi, explanationHi = explanationHi, statusHi = statusHi,
)

fun QuestionJson.toEntity() = QuestionEntity(
    id = id, categoryId = categoryId, type = type, difficulty = difficulty,
    correctOptionIndex = correctOptionIndex, sourceReference = sourceReference, imageAssetName = imageAssetName,
    questionEn = questionEn, optionAEn = optionAEn, optionBEn = optionBEn, optionCEn = optionCEn, optionDEn = optionDEn,
    explanationEn = explanationEn,
    questionTa = questionTa, optionATa = optionATa, optionBTa = optionBTa, optionCTa = optionCTa, optionDTa = optionDTa,
    explanationTa = explanationTa, statusTa = statusTa,
    questionTe = questionTe, optionATe = optionATe, optionBTe = optionBTe, optionCTe = optionCTe, optionDTe = optionDTe,
    explanationTe = explanationTe, statusTe = statusTe,
    questionHi = questionHi, optionAHi = optionAHi, optionBHi = optionBHi, optionCHi = optionCHi, optionDHi = optionDHi,
    explanationHi = explanationHi, statusHi = statusHi,
)

fun HistoricalEventJson.toEntity() = HistoricalEventEntity(
    id = id, monthDay = monthDay, year = year, category = category,
    titleEn = titleEn, descriptionEn = descriptionEn,
    titleTa = titleTa, descriptionTa = descriptionTa, statusTa = statusTa,
    titleTe = titleTe, descriptionTe = descriptionTe, statusTe = statusTe,
    titleHi = titleHi, descriptionHi = descriptionHi, statusHi = statusHi,
)

fun WordOfDayJson.toEntity() = WordOfDayEntity(
    id = id, dayIndex = dayIndex, wordEn = wordEn, pronunciation = pronunciation,
    meaningEn = meaningEn, exampleEn = exampleEn,
    meaningTa = meaningTa, exampleTa = exampleTa, statusTa = statusTa,
    meaningTe = meaningTe, exampleTe = exampleTe, statusTe = statusTe,
    meaningHi = meaningHi, exampleHi = exampleHi, statusHi = statusHi,
)

fun MockTestJson.toDefinitionEntity() = MockTestDefinitionEntity(
    id = id, titleEn = titleEn, length = length, difficulty = difficulty,
)

fun MockTestJson.toCrossRefs(): List<MockTestQuestionCrossRef> =
    questionIds.mapIndexed { index, qid -> MockTestQuestionCrossRef(mockTestId = id, questionId = qid, orderIndex = index) }
