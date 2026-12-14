package com.smartsip.dailygk.ui.screens.quiz

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.ThumbsUpDown
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.R

private data class QuizModeItem(val mode: String, val titleRes: Int, val descRes: Int, val icon: ImageVector)

private val quizModes = listOf(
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

@Composable
fun QuizModeSelectScreen(
    onModeSelected: (mode: String) -> Unit,
) {
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.quiz_mode_selection_title)) }) }) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(quizModes, key = { it.mode }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onModeSelected(item.mode) },
                ) {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Icon(item.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(stringResource(item.titleRes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(stringResource(item.descRes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
