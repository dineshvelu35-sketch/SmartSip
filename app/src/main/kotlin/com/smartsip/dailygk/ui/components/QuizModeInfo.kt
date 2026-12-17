package com.smartsip.dailygk.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.ThumbsUpDown
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.vector.ImageVector
import com.smartsip.dailygk.R

/**
 * One row per quiz mode (name, description and icon string resources). Pulled out of
 * QuizModeSelectScreen so other screens -- e.g. the Result screen's "Share as Text"/"Share as
 * Card", which both need the human-readable mode name -- don't duplicate this list.
 */
data class QuizModeItem(val mode: String, val titleRes: Int, val descRes: Int, val icon: ImageVector)

val QuizModes = listOf(
    QuizModeItem("DAILY", R.string.quiz_mode_daily, R.string.quiz_mode_daily_desc, Icons.Filled.Check),
    QuizModeItem("QUICK", R.string.quiz_mode_quick, R.string.quiz_mode_quick_desc, Icons.Filled.Bolt),
    QuizModeItem("TOPIC", R.string.quiz_mode_topic, R.string.quiz_mode_topic_desc, Icons.Filled.Category),
    QuizModeItem("RAPID_FIRE", R.string.quiz_mode_rapid_fire, R.string.quiz_mode_rapid_fire_desc, Icons.Filled.Timer),
    QuizModeItem("TRUE_FALSE", R.string.quiz_mode_true_false, R.string.quiz_mode_true_false_desc, Icons.Filled.ThumbsUpDown),
    QuizModeItem("PICTURE", R.string.quiz_mode_picture, R.string.quiz_mode_picture_desc, Icons.Filled.Image),
    QuizModeItem("SURVIVAL", R.string.quiz_mode_survival, R.string.quiz_mode_survival_desc, Icons.Filled.Warning),
    QuizModeItem("MIXED", R.string.quiz_mode_mixed, R.string.quiz_mode_mixed_desc, Icons.Filled.Shuffle),
    QuizModeItem("MOCK_TEST", R.string.quiz_mode_mock, R.string.quiz_mode_mock_desc, Icons.Filled.MenuBook),
    QuizModeItem("PRACTICE", R.string.quiz_mode_practice, R.string.quiz_mode_practice_desc, Icons.Filled.SelfImprovement),
    QuizModeItem("TWO_PLAYER", R.string.quiz_mode_two_player, R.string.quiz_mode_two_player_desc, Icons.Filled.Groups),
    QuizModeItem("BRAIN_WORKOUT", R.string.brain_workout_title, R.string.quiz_mode_brain_desc, Icons.Filled.Memory),
    QuizModeItem("FACT_OR_MYTH", R.string.fact_or_myth_title, R.string.quiz_mode_fact_myth_desc, Icons.Filled.Lightbulb),
    QuizModeItem("WEEKLY_CHALLENGE", R.string.quiz_mode_weekly, R.string.quiz_mode_weekly_desc, Icons.Filled.CalendarViewWeek),
)

/** Falls back to the mode's raw id (e.g. "RETRY_INCORRECT") when it isn't one of the picker's
 *  named modes -- that id is never shown to a user directly except inside share text, where it's
 *  still better than a crash from an unmapped string resource. */
fun quizModeTitleRes(mode: String): Int? =
    if (mode == "HOME_DAILY") R.string.home_daily_quiz_cta else QuizModes.firstOrNull { it.mode == mode }?.titleRes

/** Maps a stored difficulty value (EASY/MEDIUM/HARD, or null for Mixed) to its display string --
 *  Beginner/Intermediate/Advanced (spec section 5). The internal EASY/MEDIUM/HARD identifiers are
 *  unchanged on purpose (stored in Room / DataStore for existing users); only the user-facing
 *  label was renamed, here and in DifficultySelectScreen. */
fun difficultyLabelRes(difficulty: String?): Int? = when (difficulty) {
    "EASY" -> R.string.difficulty_easy
    "MEDIUM" -> R.string.difficulty_medium
    "HARD" -> R.string.difficulty_hard
    else -> null
}
