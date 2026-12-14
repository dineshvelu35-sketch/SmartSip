package com.smartsip.dailygk.data.model

/**
 * The four languages SmartSip supports. [code] matches both the JSON content-pack language
 * keys and the suffix used in Android resource qualifiers (values-ta, values-te, values-hi).
 *
 * IMPORTANT: translation coverage is NOT uniform. English is complete. Tamil/Telugu/Hindi
 * content is machine-assisted and marked per-item with [com.smartsip.dailygk.data.model.TranslationStatus].
 * Repositories must never silently fall back to English text inside a non-English quiz
 * session (spec: "do not leave untranslated English content in regional language screens") -
 * instead they filter the question/fact pool down to what is actually translated for the
 * selected language.
 */
enum class Language(val code: String, val englishLabel: String) {
    ENGLISH("en", "English"),
    TAMIL("ta", "Tamil"),
    TELUGU("te", "Telugu"),
    HINDI("hi", "Hindi");

    companion object {
        fun fromCode(code: String): Language = entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

/** Per-item, per-language translation provenance, surfaced honestly rather than hidden. */
enum class TranslationStatus {
    ORIGINAL,                 // authored directly in this language (always true for English)
    MACHINE_ASSISTED_PENDING_REVIEW,
    NATIVE_REVIEWED
}
