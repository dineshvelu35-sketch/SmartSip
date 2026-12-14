package com.smartsip.dailygk.data.local.seed

import kotlinx.serialization.json.Json

/**
 * Lightweight, on-device validation for a user-imported content pack (Settings > Data
 * management > Import content pack). This intentionally only catches structural problems
 * (bad JSON, wrong shape, an empty file, a question with an out-of-range correct answer
 * index) — it cannot judge factual accuracy or translation quality. The heavier
 * duplicate/consistency checks over the *bundled* content live in scripts/validate_content.py
 * and run at build time, where there's a full picture of the whole content set to compare against.
 */
object ContentPackValidator {

    class ValidationException(message: String) : Exception(message)

    fun validateOrThrow(fileName: String, text: String, json: Json) {
        if (text.isBlank()) throw ValidationException("The file is empty.")
        when {
            fileName.startsWith("categories") -> {
                val items = runCatching { json.decodeFromString<List<CategoryJson>>(text) }
                    .getOrElse { throw ValidationException("Not a valid categories pack: ${it.message}") }
                requireUnique(items.map { it.id }, "category id")
            }
            fileName.startsWith("facts") -> {
                val items = runCatching { json.decodeFromString<List<FactJson>>(text) }
                    .getOrElse { throw ValidationException("Not a valid facts pack: ${it.message}") }
                requireUnique(items.map { it.id }, "fact id")
                items.forEach { require(it.textEn.isNotBlank()) { "Fact ${it.id} has no English text" } }
            }
            fileName.startsWith("questions") -> {
                val items = runCatching { json.decodeFromString<List<QuestionJson>>(text) }
                    .getOrElse { throw ValidationException("Not a valid questions pack: ${it.message}") }
                requireUnique(items.map { it.id }, "question id")
                items.forEach {
                    if (it.correctOptionIndex !in 0..3) {
                        throw ValidationException("Question ${it.id} has correctOptionIndex ${it.correctOptionIndex}, must be 0-3")
                    }
                }
            }
            fileName.startsWith("historical_events") -> {
                val items = runCatching { json.decodeFromString<List<HistoricalEventJson>>(text) }
                    .getOrElse { throw ValidationException("Not a valid historical-events pack: ${it.message}") }
                items.forEach {
                    if (!it.monthDay.matches(Regex("\\d{2}-\\d{2}"))) {
                        throw ValidationException("Event ${it.id} has invalid monthDay '${it.monthDay}', expected MM-dd")
                    }
                }
            }
            fileName.startsWith("word_of_day") -> {
                runCatching { json.decodeFromString<List<WordOfDayJson>>(text) }
                    .getOrElse { throw ValidationException("Not a valid word-of-day pack: ${it.message}") }
            }
            fileName.startsWith("mock_tests") -> {
                runCatching { json.decodeFromString<List<MockTestJson>>(text) }
                    .getOrElse { throw ValidationException("Not a valid mock-tests pack: ${it.message}") }
            }
            else -> throw ValidationException(
                "Unrecognized file name '$fileName'. Expected it to start with one of: " +
                    "categories, facts, questions, historical_events, word_of_day, mock_tests."
            )
        }
    }

    private fun requireUnique(ids: List<String>, label: String) {
        val duplicates = ids.groupingBy { it }.eachCount().filter { it.value > 1 }.keys
        if (duplicates.isNotEmpty()) {
            throw ValidationException("Duplicate $label(s) in this pack: ${duplicates.joinToString()}")
        }
    }
}
