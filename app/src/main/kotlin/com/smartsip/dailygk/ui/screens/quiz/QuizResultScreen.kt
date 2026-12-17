package com.smartsip.dailygk.ui.screens.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.smartsip.dailygk.ui.components.textFor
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
import com.smartsip.dailygk.ui.components.difficultyLabelRes
import com.smartsip.dailygk.ui.components.quizModeTitleRes
import com.smartsip.dailygk.util.AppLinks
import com.smartsip.dailygk.util.ShareCardRenderer

@Composable
fun QuizResultScreen(
    container: AppContainer,
    attemptId: Long,
    xpEarned: Int = 0,
    onDone: () -> Unit,
    onReview: () -> Unit,
    onRetryIncorrect: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val language = com.smartsip.dailygk.ui.components.rememberLanguage(container)
    var workoutFact by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf<QuizAttemptEntity?>(null) }

    LaunchedEffect(attemptId) {
        attempt = container.database.quizDao().getAttempt(attemptId)
        if (attempt?.mode == "BRAIN_WORKOUT") {
            // Daily Brain Workout = 5 GK questions + 1 reasoning question + 1 interesting fact.
            workoutFact = container.contentRepository.getRandomFact(language)?.let { it.textFor(language) }
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.quiz_result_title)) }) }) { padding ->
        val a = attempt
        if (a == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }

        val accuracy = if (a.totalQuestions > 0) (a.correctCount * 100 / a.totalQuestions) else 0

        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp).verticalScroll(rememberScrollState()),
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

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                StatBlock(label = stringResource(R.string.quiz_result_time_taken), value = "${a.timeTakenSeconds}s", modifier = Modifier.weight(1f))
                if (xpEarned > 0) {
                    StatBlock(label = stringResource(R.string.quiz_result_xp_earned_label), value = "+$xpEarned", modifier = Modifier.weight(1f))
                }
            }

            a.player2Score?.let { p2 ->
                val p1 = a.score - p2
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.two_player_score_line, stringResource(R.string.two_player_player1), p1), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.two_player_score_line, stringResource(R.string.two_player_player2), p2), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = when {
                                p1 == p2 -> stringResource(R.string.two_player_tie)
                                p1 > p2 -> stringResource(R.string.two_player_wins, stringResource(R.string.two_player_player1))
                                else -> stringResource(R.string.two_player_wins, stringResource(R.string.two_player_player2))
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            workoutFact?.let {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.home_daily_gk_card_title), style = MaterialTheme.typography.labelLarge)
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (a.mode == "BRAIN_WORKOUT") Text(stringResource(R.string.brain_workout_complete), fontWeight = FontWeight.Bold)

            androidx.compose.foundation.layout.Spacer(Modifier.padding(8.dp))

            OutlinedButton(onClick = onReview, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.quiz_result_review_answers)) }
            if (a.totalQuestions - a.correctCount > 0 && a.mode != "TWO_PLAYER") {
                OutlinedButton(onClick = onRetryIncorrect, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.quiz_result_retry_incorrect)) }
            }
            val quizName = quizModeTitleRes(a.mode)?.let { stringResource(it) } ?: a.mode
            val difficultyLabel = difficultyLabelRes(a.difficulty)?.let { stringResource(it) }
            val achievementMessage = stringResource(
                when {
                    accuracy >= 100 -> R.string.share_message_perfect
                    accuracy >= 80 -> R.string.share_message_great
                    accuracy >= 50 -> R.string.share_message_good
                    else -> R.string.share_message_keep_trying
                },
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val lines = mutableListOf(context.getString(R.string.app_full_title))
                        lines += if (difficultyLabel != null) "$quizName ($difficultyLabel)" else quizName
                        lines += "${context.getString(R.string.quiz_result_score)}: ${a.score}"
                        lines += "${context.getString(R.string.quiz_result_accuracy)}: $accuracy%"
                        lines += achievementMessage
                        lines += context.getString(R.string.app_tagline)
                        lines += context.getString(R.string.share_get_app_line, AppLinks.getAppUrl)
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, lines.joinToString("\n"))
                        }
                        context.startActivity(android.content.Intent.createChooser(send, null))
                    },
                ) { Text(stringResource(R.string.quiz_result_share_text)) }

                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val content = ShareCardRenderer.CardContent(
                            appTitle = context.getString(R.string.app_full_title),
                            tagline = context.getString(R.string.app_tagline),
                            quizName = quizName,
                            difficultyLabel = difficultyLabel,
                            score = a.score,
                            scoreLabel = context.getString(R.string.quiz_result_score),
                            accuracyPercent = accuracy,
                            accuracyLabel = context.getString(R.string.quiz_result_accuracy),
                            correctCount = a.correctCount,
                            totalQuestions = a.totalQuestions,
                            correctLabel = context.getString(R.string.quiz_result_correct),
                            xpEarned = xpEarned.takeIf { it > 0 },
                            xpLabel = context.getString(R.string.quiz_result_xp_earned_label),
                            achievementMessage = achievementMessage,
                            footerLine = context.getString(R.string.share_get_app_line, AppLinks.getAppUrl),
                        )
                        val uri = ShareCardRenderer.renderToShareableUri(context, content)
                        if (uri == null) {
                            android.widget.Toast.makeText(context, context.getString(R.string.share_card_failed), android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(android.content.Intent.createChooser(send, null))
                        }
                    },
                ) { Text(stringResource(R.string.quiz_result_share_card)) }
            }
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
