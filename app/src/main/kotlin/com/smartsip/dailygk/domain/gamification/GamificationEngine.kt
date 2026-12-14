package com.smartsip.dailygk.domain.gamification

/**
 * Pure, side-effect-free gamification rules (spec section 10): the XP table, the 7 named
 * levels, and the unlock conditions for all 15 named achievement badges. Kept free of Room/
 * Android dependencies so it is trivially unit-testable (see app/src/test).
 *
 * Achievement ids below are stable strings that double as the suffix of the matching
 * `achievement_<id>_name` / `achievement_<id>_desc` string resources in strings.xml — the two
 * must be kept in sync by hand since there is no codegen linking them.
 */
object GamificationEngine {

    // ---- XP awards -----------------------------------------------------------------------
    const val XP_DAILY_FACT_READ = 5
    const val XP_PER_CORRECT_ANSWER = 10
    const val XP_QUIZ_COMPLETION_BONUS = 25 // Daily Quiz completion
    const val XP_BRAIN_WORKOUT = 30
    const val XP_WEEKLY_CHALLENGE = 100
    const val REASON_BRAIN_WORKOUT = "brain_workout"
    const val REASON_WEEKLY_CHALLENGE = "weekly_challenge"
    const val XP_PERFECT_SCORE_BONUS = 50
    const val XP_ACHIEVEMENT_UNLOCK_BONUS = 25

    const val REASON_DAILY_FACT_READ = "daily_fact_read"
    const val REASON_CORRECT_ANSWER = "correct_answer"
    const val REASON_QUIZ_COMPLETION = "quiz_completion"
    const val REASON_PERFECT_SCORE = "perfect_score"
    const val REASON_ACHIEVEMENT_UNLOCK = "achievement_unlock"

    // ---- Levels (spec section 10: 7 named levels) -----------------------------------------
    /** XP required to REACH levels 1..7. Level 1 starts at 0 XP. */
    private val LEVEL_THRESHOLDS = intArrayOf(0, 100, 300, 600, 1000, 2000, 4000)
    const val MAX_LEVEL = 7

    fun levelForXp(totalXp: Int): Int {
        var level = 1
        for (i in LEVEL_THRESHOLDS.indices) {
            if (totalXp >= LEVEL_THRESHOLDS[i]) level = i + 1
        }
        return level.coerceIn(1, MAX_LEVEL)
    }

    /** Null currentLevelFloor/nextLevelCeiling pair means already at the max level (no further ceiling). */
    fun levelProgress(totalXp: Int): LevelProgress {
        val level = levelForXp(totalXp)
        val floor = LEVEL_THRESHOLDS[level - 1]
        val ceiling = if (level < MAX_LEVEL) LEVEL_THRESHOLDS[level] else null
        return LevelProgress(
            level = level,
            xpIntoLevel = totalXp - floor,
            xpSpanOfLevel = ceiling?.let { it - floor },
            isMaxLevel = ceiling == null,
        )
    }

    data class LevelProgress(
        val level: Int,
        val xpIntoLevel: Int,
        val xpSpanOfLevel: Int?,
        val isMaxLevel: Boolean,
    )

    // ---- Achievements (spec section 10: 15 named badges) ----------------------------------
    const val ACH_FIRST_SIP = "first_sip"
    const val ACH_EARLY_BIRD = "early_bird"
    const val ACH_QUIZ_STARTER = "quiz_starter"
    const val ACH_KNOWLEDGE_EXPLORER = "knowledge_explorer"
    const val ACH_STREAK_7 = "streak_7"
    const val ACH_STREAK_30 = "streak_30"
    const val ACH_STREAK_100 = "streak_100"
    const val ACH_SCIENCE_EXPERT = "science_expert"
    const val ACH_HISTORY_MASTER = "history_master"
    const val ACH_GEOGRAPHY_CHAMPION = "geography_champion"
    const val ACH_SPACE_EXPLORER = "space_explorer"
    const val ACH_PERFECT_SCORER = "perfect_scorer"
    const val ACH_RAPID_FIRE_CHAMPION = "rapid_fire_champion"
    const val ACH_THOUSAND_QUESTIONS = "thousand_questions"
    const val ACH_SMARTSIP_LEGEND = "smartsip_legend"

    val ALL_ACHIEVEMENT_IDS = listOf(
        ACH_FIRST_SIP, ACH_EARLY_BIRD, ACH_QUIZ_STARTER, ACH_KNOWLEDGE_EXPLORER,
        ACH_STREAK_7, ACH_STREAK_30, ACH_STREAK_100,
        ACH_SCIENCE_EXPERT, ACH_HISTORY_MASTER, ACH_GEOGRAPHY_CHAMPION, ACH_SPACE_EXPLORER,
        ACH_PERFECT_SCORER, ACH_RAPID_FIRE_CHAMPION, ACH_THOUSAND_QUESTIONS, ACH_SMARTSIP_LEGEND,
    )

    /** Snapshot of everything needed to decide which achievements just became unlockable. */
    data class AchievementStats(
        val totalXp: Int,
        val currentStreak: Int,
        val totalQuestionsAnswered: Int,
        val categoriesAttempted: Set<String>,
        val totalCategoryCount: Int,
        val hasReadAnyFact: Boolean,
        val hasCompletedAnyQuiz: Boolean,
        val appOpenedAtHourOfDay: Int?,
        /** categoryId -> accuracy in [0.0, 1.0], across all completed attempts in that category. */
        val categoryAccuracy: Map<String, Double>,
        val lastCompletedQuizWasPerfect: Boolean,
        val lastCompletedQuizWasRapidFirePerfect: Boolean,
        val alreadyUnlocked: Set<String>,
    )

    fun evaluateNewlyUnlocked(stats: AchievementStats): List<String> {
        val newly = mutableListOf<String>()
        fun consider(id: String, condition: Boolean) {
            if (condition && id !in stats.alreadyUnlocked) newly += id
        }

        consider(ACH_FIRST_SIP, stats.hasReadAnyFact)
        consider(ACH_EARLY_BIRD, stats.appOpenedAtHourOfDay != null && stats.appOpenedAtHourOfDay < 8)
        consider(ACH_QUIZ_STARTER, stats.hasCompletedAnyQuiz)
        consider(
            ACH_KNOWLEDGE_EXPLORER,
            stats.totalCategoryCount > 0 && stats.categoriesAttempted.size >= stats.totalCategoryCount
        )
        consider(ACH_STREAK_7, stats.currentStreak >= 7)
        consider(ACH_STREAK_30, stats.currentStreak >= 30)
        consider(ACH_STREAK_100, stats.currentStreak >= 100)
        consider(ACH_SCIENCE_EXPERT, (stats.categoryAccuracy["general_science"] ?: 0.0) >= 0.9)
        consider(
            ACH_HISTORY_MASTER,
            maxOf(stats.categoryAccuracy["indian_history"] ?: 0.0, stats.categoryAccuracy["world_history"] ?: 0.0) >= 0.9
        )
        consider(ACH_GEOGRAPHY_CHAMPION, (stats.categoryAccuracy["geography"] ?: 0.0) >= 0.9)
        consider(ACH_SPACE_EXPLORER, (stats.categoryAccuracy["space_astronomy"] ?: 0.0) >= 0.9)
        consider(ACH_PERFECT_SCORER, stats.lastCompletedQuizWasPerfect)
        consider(ACH_RAPID_FIRE_CHAMPION, stats.lastCompletedQuizWasRapidFirePerfect)
        consider(ACH_THOUSAND_QUESTIONS, stats.totalQuestionsAnswered >= 1000)
        consider(ACH_SMARTSIP_LEGEND, levelForXp(stats.totalXp) >= MAX_LEVEL)

        return newly
    }
}
