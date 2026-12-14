package com.smartsip.dailygk.ui.screens.quiz

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R

@Composable
fun QuizPlayScreen(
    container: AppContainer,
    mode: String,
    categoryId: String?,
    difficulty: String?,
    mockTestId: String?,
    onBack: () -> Unit,
    onFinished: (attemptId: Long) -> Unit,
    viewModel: QuizPlayViewModel = viewModel(
        factory = QuizPlayViewModel.factory(container, mode, categoryId, difficulty, mockTestId)
    ),
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(state.isFinished) {
        if (state.isFinished) onFinished(state.attemptId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (!state.isLoading && !state.noQuestionsAvailable) {
                        Text(stringResource(R.string.quiz_question_counter, state.currentIndex + 1, state.totalQuestions))
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) } },
                actions = {
                    if (state.mode == "SURVIVAL") {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 12.dp)) {
                            Icon(Icons.Filled.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(" ${state.livesRemaining}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            )
        }
    ) { padding ->
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            state.noQuestionsAvailable -> Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.search_no_results), style = MaterialTheme.typography.bodyLarge)
            }
            else -> QuizQuestionBody(state, padding, viewModel)
        }
    }
}

@Composable
private fun QuizQuestionBody(state: QuizPlayUiState, padding: androidx.compose.foundation.layout.PaddingValues, viewModel: QuizPlayViewModel) {
    val rendered = state.rendered ?: return
    Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
        LinearProgressIndicator(
            progress = { (state.currentIndex + 1).toFloat() / state.totalQuestions.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth(),
        )

        if (state.isTwoPlayer) {
            Text(
                text = "Player ${state.currentPlayer}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${stringResource(R.string.quiz_result_score)}: ${state.score}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            IconButton(onClick = viewModel::toggleBookmarkCurrentQuestion) {
                Icon(Icons.Filled.BookmarkBorder, contentDescription = stringResource(R.string.common_bookmark))
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = rendered.promptText,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(20.dp),
            )
        }

        androidx.compose.foundation.layout.Spacer(Modifier.padding(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rendered.options.forEachIndexed { index, optionText ->
                AnswerOption(
                    text = optionText,
                    isSelected = state.selectedOptionIndex == index,
                    isCorrect = index == rendered.correctDisplayIndex,
                    isAnswered = state.isAnswered,
                    onClick = { viewModel.selectOption(index) },
                )
            }
        }

        androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))

        if (state.isAnswered) {
            rendered.explanationText?.let {
                Text(
                    text = "${stringResource(R.string.answer_explanation)}: $it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }
            Button(onClick = viewModel::nextQuestion, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.common_next))
            }
        }
    }
}

@Composable
private fun AnswerOption(text: String, isSelected: Boolean, isCorrect: Boolean, isAnswered: Boolean, onClick: () -> Unit) {
    val containerColor = when {
        !isAnswered -> MaterialTheme.colorScheme.surfaceVariant
        isCorrect -> MaterialTheme.colorScheme.tertiaryContainer
        isSelected && !isCorrect -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(enabled = !isAnswered, onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        shape = RoundedCornerShape(12.dp),
    ) {
        Text(text = text, modifier = Modifier.fillMaxWidth().padding(16.dp), style = MaterialTheme.typography.bodyLarge)
    }
}
