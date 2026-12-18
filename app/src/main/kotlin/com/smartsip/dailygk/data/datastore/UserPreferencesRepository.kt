package com.smartsip.dailygk.data.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.smartsip.dailygk.data.model.AppThemeMode
import com.smartsip.dailygk.data.model.FontScale
import com.smartsip.dailygk.data.model.Language
import com.smartsip.dailygk.data.model.ReadingSpeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "smartsip_prefs")

/**
 * Single source of truth for every user-adjustable setting (spec section 17 "Settings").
 *
 * CRITICAL — theme independence: [themeMode] is read ONLY by [com.smartsip.dailygk.ui.theme.SmartSipTheme],
 * which is the one place `isSystemInDarkTheme()` may be called, and only when the stored mode is
 * [AppThemeMode.SYSTEM]. Nothing else in the app should ever call `isSystemInDarkTheme()` directly —
 * doing so would let the OS's dark-mode toggle silently override a user's explicit Light/Dark choice,
 * which is exactly the bug spec section 17 calls out and forbids.
 */
class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val READING_SPEED = stringPreferencesKey("reading_speed")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val DAILY_REMINDER_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val DAILY_REMINDER_HOUR = intPreferencesKey("daily_reminder_hour")
        val DAILY_REMINDER_MINUTE = intPreferencesKey("daily_reminder_minute")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val BILINGUAL_MODE = booleanPreferencesKey("bilingual_mode")
        val LAST_DAILY_FACT_DAY_OF_YEAR = intPreferencesKey("last_daily_fact_day_of_year")
        /** Pre-1.2 per-difficulty histories, folded into [USED_QUESTIONS] on first read. */
        val LEGACY_SEEN = listOf("EASY", "MEDIUM", "HARD").map { stringSetPreferencesKey("seen_questions_$it") }
        val USED_QUESTIONS = stringSetPreferencesKey("used_question_ids")
        fun allocationKey(slot: String) = stringPreferencesKey("quiz_allocation_$slot")
        val SURPRISE_FACT_ID = stringPreferencesKey("surprise_fact_id")
        val SURPRISE_FACT_VIEWS = intPreferencesKey("surprise_fact_views")
        val SURPRISE_CURSOR = intPreferencesKey("surprise_cursor")
        /** Pre-1.3 shown-set; replaced by [SURPRISE_CURSOR] so the file stays small with 100k facts. */
        val LEGACY_SURPRISE_SEEN = stringSetPreferencesKey("surprise_seen_fact_ids")
    }

    /**
     * Global quiz-question usage history: every question id already handed to any quiz mode.
     * Kept in DataStore (not Room) so it survives restarts, language switches and APK updates
     * without a database migration. Ids are language independent.
     */
    suspend fun usedQuestionIds(): Set<String> {
        var result: Set<String> = emptySet()
        context.dataStore.edit { prefs ->
            val legacy = Keys.LEGACY_SEEN.flatMap { prefs[it].orEmpty() }
            if (legacy.isNotEmpty()) {
                prefs[Keys.USED_QUESTIONS] = prefs[Keys.USED_QUESTIONS].orEmpty() + legacy
                Keys.LEGACY_SEEN.forEach { prefs.remove(it) }
            }
            result = prefs[Keys.USED_QUESTIONS].orEmpty()
        }
        return result
    }

    /** Drops [released] (a pool that just started a new cycle), then records [picked]. */
    suspend fun recordQuestionUse(released: Set<String>, picked: Collection<String>) {
        if (released.isEmpty() && picked.isEmpty()) return
        context.dataStore.edit { prefs ->
            prefs[Keys.USED_QUESTIONS] = prefs[Keys.USED_QUESTIONS].orEmpty() - released + picked
        }
    }

    /** A scheduled quiz's allocation, stored as "period|id1,id2,...". */
    suspend fun quizAllocation(slot: String): Pair<String, List<String>>? {
        val raw = context.dataStore.data.first()[Keys.allocationKey(slot)] ?: return null
        val period = raw.substringBefore('|', "")
        val ids = raw.substringAfter('|', "").split(',').filter { it.isNotBlank() }
        return if (period.isEmpty() || ids.isEmpty()) null else period to ids
    }

    suspend fun setQuizAllocation(slot: String, period: String, ids: List<String>) {
        context.dataStore.edit { it[Keys.allocationKey(slot)] = period + "|" + ids.joinToString(",") }
    }

    /** Clears the usage history and scheduled allocations (Settings > Reset learning progress). */
    suspend fun clearQuestionHistory(slots: Collection<String>) {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.USED_QUESTIONS)
            Keys.LEGACY_SEEN.forEach { prefs.remove(it) }
            slots.forEach { prefs.remove(Keys.allocationKey(it)) }
        }
    }

    /** Surprise Me: the fact on show, how many times it has been shown, and the position in the
     *  non-repeating walk through all facts (see ContentRepository.nextSurpriseFact). */
    data class SurpriseState(val factId: String?, val views: Int, val cursor: Int)

    suspend fun surpriseState(): SurpriseState {
        val p = context.dataStore.data.first()
        return SurpriseState(p[Keys.SURPRISE_FACT_ID], p[Keys.SURPRISE_FACT_VIEWS] ?: 0, p[Keys.SURPRISE_CURSOR] ?: 0)
    }

    suspend fun setSurpriseState(state: SurpriseState) {
        context.dataStore.edit { prefs ->
            if (state.factId == null) prefs.remove(Keys.SURPRISE_FACT_ID) else prefs[Keys.SURPRISE_FACT_ID] = state.factId
            prefs[Keys.SURPRISE_FACT_VIEWS] = state.views
            prefs[Keys.SURPRISE_CURSOR] = state.cursor
            prefs.remove(Keys.LEGACY_SURPRISE_SEEN)
        }
    }

    val themeMode: Flow<AppThemeMode> = context.dataStore.data.map { prefs ->
        prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() } ?: AppThemeMode.LIGHT
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    val language: Flow<Language> = context.dataStore.data.map { prefs ->
        prefs[Keys.LANGUAGE]?.let { Language.fromCode(it) } ?: Language.ENGLISH
    }

    suspend fun setLanguage(language: Language) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    val onboardingComplete: Flow<Boolean> = context.dataStore.data.map { it[Keys.ONBOARDING_COMPLETE] ?: false }

    suspend fun setOnboardingComplete(complete: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETE] = complete }
    }

    val fontScale: Flow<FontScale> = context.dataStore.data.map { prefs ->
        prefs[Keys.FONT_SCALE]?.let { runCatching { FontScale.valueOf(it) }.getOrNull() } ?: FontScale.DEFAULT
    }

    suspend fun setFontScale(scale: FontScale) {
        context.dataStore.edit { it[Keys.FONT_SCALE] = scale.name }
    }

    val readingSpeed: Flow<ReadingSpeed> = context.dataStore.data.map { prefs ->
        prefs[Keys.READING_SPEED]?.let { runCatching { ReadingSpeed.valueOf(it) }.getOrNull() } ?: ReadingSpeed.NORMAL
    }

    suspend fun setReadingSpeed(speed: ReadingSpeed) {
        context.dataStore.edit { it[Keys.READING_SPEED] = speed.name }
    }

    val soundEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.SOUND_ENABLED] ?: true }
    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    val hapticsEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.HAPTICS_ENABLED] ?: true }
    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    val ttsEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.TTS_ENABLED] ?: true }
    suspend fun setTtsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    val bilingualMode: Flow<Boolean> = context.dataStore.data.map { it[Keys.BILINGUAL_MODE] ?: false }
    suspend fun setBilingualMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BILINGUAL_MODE] = enabled }
    }

    val dailyReminderEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.DAILY_REMINDER_ENABLED] ?: true }
    suspend fun setDailyReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DAILY_REMINDER_ENABLED] = enabled }
    }

    /** Defaults to 07:00 per spec section 6 ("daily 7 AM GK notification"). */
    val dailyReminderHour: Flow<Int> = context.dataStore.data.map { it[Keys.DAILY_REMINDER_HOUR] ?: 7 }
    val dailyReminderMinute: Flow<Int> = context.dataStore.data.map { it[Keys.DAILY_REMINDER_MINUTE] ?: 0 }

    suspend fun setDailyReminderTime(hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.DAILY_REMINDER_HOUR] = hour
            it[Keys.DAILY_REMINDER_MINUTE] = minute
        }
    }

    val lastDailyFactDayOfYear: Flow<Int> = context.dataStore.data.map { it[Keys.LAST_DAILY_FACT_DAY_OF_YEAR] ?: -1 }
    suspend fun setLastDailyFactDayOfYear(dayOfYear: Int) {
        context.dataStore.edit { it[Keys.LAST_DAILY_FACT_DAY_OF_YEAR] = dayOfYear }
    }

    /** Settings snapshot for backup (string values only; keys are stable names). */
    suspend fun exportAll(): Map<String, String> {
        val p = context.dataStore.data.first()
        return buildMap {
            p[Keys.THEME_MODE]?.let { put("theme_mode", it) }
            p[Keys.LANGUAGE]?.let { put("language", it) }
            p[Keys.FONT_SCALE]?.let { put("font_scale", it) }
            p[Keys.READING_SPEED]?.let { put("reading_speed", it) }
            p[Keys.SOUND_ENABLED]?.let { put("sound_enabled", it.toString()) }
            p[Keys.HAPTICS_ENABLED]?.let { put("haptics_enabled", it.toString()) }
            p[Keys.TTS_ENABLED]?.let { put("tts_enabled", it.toString()) }
            p[Keys.BILINGUAL_MODE]?.let { put("bilingual_mode", it.toString()) }
            p[Keys.DAILY_REMINDER_ENABLED]?.let { put("daily_reminder_enabled", it.toString()) }
            p[Keys.DAILY_REMINDER_HOUR]?.let { put("daily_reminder_hour", it.toString()) }
            p[Keys.DAILY_REMINDER_MINUTE]?.let { put("daily_reminder_minute", it.toString()) }
        }
    }

    /** Restores a snapshot; unknown or malformed values are ignored rather than trusted. */
    suspend fun restoreAll(values: Map<String, String>) {
        context.dataStore.edit { p ->
            values["theme_mode"]?.takeIf { v -> AppThemeMode.entries.any { it.name == v } }?.let { p[Keys.THEME_MODE] = it }
            values["language"]?.takeIf { v -> Language.entries.any { it.code == v } }?.let { p[Keys.LANGUAGE] = it }
            values["font_scale"]?.takeIf { v -> FontScale.entries.any { it.name == v } }?.let { p[Keys.FONT_SCALE] = it }
            values["reading_speed"]?.takeIf { v -> ReadingSpeed.entries.any { it.name == v } }?.let { p[Keys.READING_SPEED] = it }
            values["sound_enabled"]?.toBooleanStrictOrNull()?.let { p[Keys.SOUND_ENABLED] = it }
            values["haptics_enabled"]?.toBooleanStrictOrNull()?.let { p[Keys.HAPTICS_ENABLED] = it }
            values["tts_enabled"]?.toBooleanStrictOrNull()?.let { p[Keys.TTS_ENABLED] = it }
            values["bilingual_mode"]?.toBooleanStrictOrNull()?.let { p[Keys.BILINGUAL_MODE] = it }
            values["daily_reminder_enabled"]?.toBooleanStrictOrNull()?.let { p[Keys.DAILY_REMINDER_ENABLED] = it }
            values["daily_reminder_hour"]?.toIntOrNull()?.takeIf { it in 0..23 }?.let { p[Keys.DAILY_REMINDER_HOUR] = it }
            values["daily_reminder_minute"]?.toIntOrNull()?.takeIf { it in 0..59 }?.let { p[Keys.DAILY_REMINDER_MINUTE] = it }
        }
    }
}
