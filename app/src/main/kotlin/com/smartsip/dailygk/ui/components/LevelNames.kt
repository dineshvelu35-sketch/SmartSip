package com.smartsip.dailygk.ui.components

import com.smartsip.dailygk.R

/** Maps a gamification level number (1..7) to its named string resource (spec section 10). */
fun levelNameRes(level: Int): Int = when (level.coerceIn(1, 7)) {
    1 -> R.string.level_1_name
    2 -> R.string.level_2_name
    3 -> R.string.level_3_name
    4 -> R.string.level_4_name
    5 -> R.string.level_5_name
    6 -> R.string.level_6_name
    else -> R.string.level_7_name
}

/** Maps an achievement id (see GamificationEngine.ACH_*) to its name/description string resources. */
fun achievementNameRes(id: String): Int = when (id) {
    "first_sip" -> R.string.achievement_first_sip_name
    "early_bird" -> R.string.achievement_early_bird_name
    "quiz_starter" -> R.string.achievement_quiz_starter_name
    "knowledge_explorer" -> R.string.achievement_knowledge_explorer_name
    "streak_7" -> R.string.achievement_streak_7_name
    "streak_30" -> R.string.achievement_streak_30_name
    "streak_100" -> R.string.achievement_streak_100_name
    "science_expert" -> R.string.achievement_science_expert_name
    "history_master" -> R.string.achievement_history_master_name
    "geography_champion" -> R.string.achievement_geography_champion_name
    "space_explorer" -> R.string.achievement_space_explorer_name
    "perfect_scorer" -> R.string.achievement_perfect_scorer_name
    "rapid_fire_champion" -> R.string.achievement_rapid_fire_champion_name
    "thousand_questions" -> R.string.achievement_thousand_questions_name
    else -> R.string.achievement_smartsip_legend_name
}

fun achievementDescRes(id: String): Int = when (id) {
    "first_sip" -> R.string.achievement_first_sip_desc
    "early_bird" -> R.string.achievement_early_bird_desc
    "quiz_starter" -> R.string.achievement_quiz_starter_desc
    "knowledge_explorer" -> R.string.achievement_knowledge_explorer_desc
    "streak_7" -> R.string.achievement_streak_7_desc
    "streak_30" -> R.string.achievement_streak_30_desc
    "streak_100" -> R.string.achievement_streak_100_desc
    "science_expert" -> R.string.achievement_science_expert_desc
    "history_master" -> R.string.achievement_history_master_desc
    "geography_champion" -> R.string.achievement_geography_champion_desc
    "space_explorer" -> R.string.achievement_space_explorer_desc
    "perfect_scorer" -> R.string.achievement_perfect_scorer_desc
    "rapid_fire_champion" -> R.string.achievement_rapid_fire_champion_desc
    "thousand_questions" -> R.string.achievement_thousand_questions_desc
    else -> R.string.achievement_smartsip_legend_desc
}
