package com.smartsip.dailygk.ui.screens.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R
import com.smartsip.dailygk.data.local.entity.QuizAttemptEntity
import com.smartsip.dailygk.domain.gamification.GamificationEngine

@Composable
fun QuizResultScreen(container: AppContainer, attemptId: Long, onDone: () -> Unit) {
    var attempt by remember { mutableStateOf<QuizAttemptEntity?>(null) }

    LaunchedEffect(attemptId) {
        attempt = container.database.quizDao().getAttempt(attemptId)
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.quiz_result_title)) }) }) { padding ->
        val a = attempt
        if (a == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }

        val accuracy = if (a.totalQuestions > 0) (a.correctCount * 100 / a.totalQuestions) else 0

        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${a.score}", style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.quiz_result_score), style = MaterialTheme.typography.labelLarge)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                StatBlock(label = stringResource(R.string.quiz_result_correct), value = "${a.correctCount}", modifier = Modifier.weight(1f))
                StatBlock(label = stringResource(R.string.quiz_result_incorrect), value = "${a.totalQuestions - a.correctCount}", modifier = Modifier.weight(1f))
                StatBlock(label = stringResource(R.string.quiz_result_accuracy), value = "$accuracy%", modifier = Modifier.weight(1f))
            }

            StatBlock(label = stringResource(R.string.quiz_result_time_taken), value = "${a.timeTakenSeconds}s", modifier = Modifier.fillMaxWidth())

            a.player2Score?.let { p2 ->
                val p1 = a.score - p2
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Player 1: $p1", style = MaterialTheme.typography.bodyLarge)
                        Text("Player 2: $p2", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = if (p1 == p2) "It's a tie!" else if (p1 > p2) "Player 1 wins!" else "Player 2 wins!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))

            Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.common_done))
            }
        }
    }
}

@Composable
private fun StatBlock(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}
