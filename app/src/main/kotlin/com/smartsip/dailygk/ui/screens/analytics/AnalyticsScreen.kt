package com.smartsip.dailygk.ui.screens.analytics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R
import com.smartsip.dailygk.ui.components.nameFor
import com.smartsip.dailygk.ui.components.rememberLanguage
import kotlinx.coroutines.flow.first
import java.time.LocalDate

private data class Analytics(
    val factsRead: Int = 0,
    val quizzesCompleted: Int = 0,
    val attempted: Int = 0,
    val correct: Int = 0,
    val strongest: String? = null,
    val weakest: String? = null,
    val xp: Int = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val weekXp: List<Int> = List(7) { 0 },
)

@Composable
fun AnalyticsScreen(container: AppContainer, onBack: () -> Unit) {
    val language = rememberLanguage(container)
    var data by remember { mutableStateOf(Analytics()) }

    // All numbers come from locally stored activity; nothing is estimated or fabricated.
    LaunchedEffect(language) {
        container.database.dailyActivityDao().observeAll().collect { days ->
            val today = LocalDate.now()
            val weekXp = (6 downTo 0).map { off ->
                val d = today.minusDays(off.toLong()).toString()
                days.firstOrNull { it.date == d }?.xpEarned ?: 0
            }
            val ranking = container.quizRepository.categoryAccuracyRanking()
            val cats = container.contentRepository.observeCategoriesOnce().associateBy { it.id }
            val streak = container.progressRepository.observeStreak().let { it.first() }
            val attempts = container.quizRepository.observeHistory().first()
            data = Analytics(
                factsRead = days.count { it.factRead },
                quizzesCompleted = attempts.count { it.completedAtEpochMillis != null },
                attempted = container.quizRepository.totalAnswers(),
                correct = container.quizRepository.totalCorrectAnswers(),
                strongest = ranking.firstOrNull()?.let { cats[it.categoryId]?.nameFor(language) },
                weakest = ranking.takeIf { it.size > 1 }?.lastOrNull()?.let { cats[it.categoryId]?.nameFor(language) },
                xp = container.progressRepository.getTotalXp(),
                currentStreak = streak?.currentStreak ?: 0,
                longestStreak = streak?.longestStreak ?: 0,
                weekXp = weekXp,
            )
        }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.analytics_title)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back)) } },
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val accuracy = if (data.attempted > 0) data.correct * 100 / data.attempted else 0
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat(stringResource(R.string.analytics_facts_read), "${data.factsRead}", Modifier.weight(1f))
                Stat(stringResource(R.string.analytics_quizzes_completed), "${data.quizzesCompleted}", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat(stringResource(R.string.analytics_questions_attempted), "${data.attempted}", Modifier.weight(1f))
                Stat(stringResource(R.string.analytics_overall_accuracy), "$accuracy%", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat(stringResource(R.string.home_streak_label), "${data.currentStreak}", Modifier.weight(1f))
                Stat(stringResource(R.string.home_xp_label), "${data.xp}", Modifier.weight(1f))
            }
            data.strongest?.let { Stat(stringResource(R.string.analytics_strongest_category), it, Modifier.fillMaxWidth()) }
            data.weakest?.let { Stat(stringResource(R.string.analytics_weakest_category), it, Modifier.fillMaxWidth()) }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("${stringResource(R.string.analytics_weekly)} (XP)", style = MaterialTheme.typography.titleSmall)
                    WeekBars(data.weekXp)
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.padding(16.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun WeekBars(values: List<Int>) {
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    Canvas(Modifier.fillMaxWidth().height(120.dp).padding(top = 12.dp)) {
        val slot = size.width / values.size
        val barW = slot * 0.5f
        values.forEachIndexed { i, v ->
            val x = i * slot + (slot - barW) / 2
            drawRoundRect(track, Offset(x, 0f), Size(barW, size.height), CornerRadius(8f))
            val h = size.height * v / max
            drawRoundRect(color, Offset(x, size.height - h), Size(barW, h), CornerRadius(8f))
        }
    }
}
