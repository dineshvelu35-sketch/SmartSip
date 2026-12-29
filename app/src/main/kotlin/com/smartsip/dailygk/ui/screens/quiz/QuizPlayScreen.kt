package com.smartsip.dailygk.ui.screens.quiz

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R
import com.smartsip.dailygk.util.Feedback

@Composable
fun QuizPlayScreen(
    container: AppContainer,
    mode: String,
    categoryId: String?,
    difficulty: String?,
    mockTestId: String?,
    onBack: () -> Unit,
    onFinished: (attemptId: Long, xpEarned: Int) -> Unit,
    viewModel: QuizPlayViewModel = viewModel(
        factory = QuizPlayViewModel.factory(container, mode, categoryId, difficulty, mockTestId)
    ),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val soundOn by container.userPreferencesRepository.soundEnabled.collectAsState(initial = true)
    val hapticsOn by container.userPreferencesRepository.hapticsEnabled.collectAsState(initial = true)
    var confirmExit by remember { mutableStateOf(false) }

    LaunchedEffect(state.isFinished) { if (state.isFinished) onFinished(state.attemptId, state.xpEarnedThisSession) }
    LaunchedEffect(state.answerEventId) {
        if (state.answerEventId > 0) Feedback.answer(context, state.lastAnswerCorrect, soundOn, hapticsOn)
    }

    // Leaving mid-quiz asks first; the timer is paused while the dialog is open.
    val requestExit = { viewModel.pause(); confirmExit = true }
    BackHandler(enabled = !state.isLoading && !state.noQuestionsAvailable && state.allQuestionsSeen == null) { requestExit() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (!state.isLoading && !state.noQuestionsAvailable && state.allQuestionsSeen == null) {
                        Text(stringResource(R.string.quiz_question_counter, state.currentIndex + 1, state.totalQuestions))
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { if (state.isLoading || state.noQuestionsAvailable || state.allQuestionsSeen != null) onBack() else requestExit() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    state.timeLeftSeconds?.let {
                        Text(stringResource(R.string.quiz_time_left, it), fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
                    }
                    if (state.mode == "SURVIVAL") {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
                            Icon(Icons.Filled.Favorite, contentDescription = stringResource(R.string.quiz_lives_left, state.livesRemaining), tint = MaterialTheme.colorScheme.error)
                            Text(" ${state.livesRemaining}", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (!state.isLoading && !state.noQuestionsAvailable && state.allQuestionsSeen == null && !state.isAnswered) {
                        IconButton(onClick = viewModel::pause) { Icon(Icons.Filled.Pause, contentDescription = stringResource(R.string.quiz_pause)) }
                    }
                },
            )
        }
    ) { padding ->
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            state.noQuestionsAvailable -> Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.search_no_results), style = MaterialTheme.typography.bodyLarge)
            }
            state.allQuestionsSeen != null -> Column(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.quiz_all_seen_title), style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(stringResource(R.string.quiz_all_seen_body, state.allQuestionsSeen ?: 0), style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp, bottom = 24.dp))
                Button(onClick = viewModel::startOver) { Text(stringResource(R.string.quiz_start_again)) }
                TextButton(onClick = onBack) { Text(stringResource(R.string.common_back)) }
            }
            state.isPaused && !confirmExit -> PausedOverlay(padding, onResume = viewModel::resume)
            else -> QuizQuestionBody(state, padding, viewModel, mode)
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false; viewModel.resume() },
            title = { Text(stringResource(R.string.quiz_exit_confirm_title)) },
            text = { Text(stringResource(R.string.quiz_exit_confirm_body)) },
            confirmButton = { TextButton(onClick = { confirmExit = false; onBack() }) { Text(stringResource(R.string.common_confirm)) } },
            dismissButton = { TextButton(onClick = { confirmExit = false; viewModel.resume() }) { Text(stringResource(R.string.quiz_resume)) } },
        )
    }
}

@Composable
private fun PausedOverlay(padding: PaddingValues, onResume: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.quiz_paused_title), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.padding(12.dp))
        Button(onClick = onResume) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Text(stringResource(R.string.quiz_resume), modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun QuizQuestionBody(state: QuizPlayUiState, padding: PaddingValues, viewModel: QuizPlayViewModel, mode: String) {
    val rendered = state.rendered ?: return
    val context = LocalContext.current
    val scroll = rememberScrollState()
    // A long question can push the explanation and Next off screen: bring them up after an
    // answer, and start each new question at the top.
    LaunchedEffect(state.currentIndex, state.isAnswered) {
        if (state.isAnswered) {
            kotlinx.coroutines.delay(150) // let the explanation lay out first
            scroll.animateScrollTo(scroll.maxValue)
        } else {
            scroll.scrollTo(0)
        }
    }
    Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(scroll)) {
        LinearProgressIndicator(
            progress = { (state.currentIndex + 1).toFloat() / state.totalQuestions.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.isTwoPlayer) {
            Text(
                text = "P${state.currentPlayer}",
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("${stringResource(R.string.quiz_result_score)}: ${state.score}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            var bookmarked by remember(rendered.question.id) { mutableStateOf(false) }
            IconButton(onClick = { bookmarked = !bookmarked; viewModel.toggleBookmarkCurrentQuestion() }) {
                Icon(if (bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, contentDescription = stringResource(R.string.common_bookmark))
            }
        }

        if (mode == "FACT_OR_MYTH") {
            Text(stringResource(R.string.fact_or_myth_title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(Modifier.padding(20.dp)) {
                rendered.question.imageAssetName?.takeIf { it.isNotBlank() }?.let {
                    // Picture questions use Unicode flag emoji (no licensed images are bundled).
                    Text(it, style = MaterialTheme.typography.displayLarge, modifier = Modifier.padding(bottom = 8.dp))
                }
                Text(rendered.promptText, style = MaterialTheme.typography.headlineSmall)
            }
        }
        Spacer(Modifier.padding(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rendered.options.forEachIndexed { index, optionText ->
                val label = if (mode == "FACT_OR_MYTH" && rendered.question.type == "TRUE_FALSE") {
                    if (rendered.originalIndices.getOrNull(index) == 0) stringResource(R.string.fact_or_myth_fact) else stringResource(R.string.fact_or_myth_myth)
                } else optionText
                AnswerOption(
                    text = label,
                    isSelected = state.selectedOptionIndex == index,
                    isCorrect = index == rendered.correctDisplayIndex,
                    isAnswered = state.isAnswered,
                    onClick = { viewModel.selectOption(index) },
                )
            }
        }

        if (state.isAnswered) {
            if (state.timeLeftSeconds == 0 && state.selectedOptionIndex == -1) {
                Text("⏱ 0", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
            }
            rendered.explanationText?.let {
                Text(
                    text = "${stringResource(R.string.answer_explanation)}: $it",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            Button(onClick = viewModel::nextQuestion, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Text(stringResource(R.string.common_next))
            }
        } else if (mode == "PRACTICE") {
            OutlinedButton(onClick = viewModel::skip, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                Text(stringResource(R.string.quiz_skip))
            }
        }
    }
}

@Composable
private fun AnswerOption(text: String, isSelected: Boolean, isCorrect: Boolean, isAnswered: Boolean, onClick: () -> Unit) {
    // Correct is ALWAYS revealed in green once answered (even if the user picked something
    // else); the user's own wrong pick is the only one shown in red. Both the fill colour and
    // the border use the brand green/red containers defined in ui/theme/Theme.kt, so this reads
    // clearly in both Light and Dark (bug fix: tertiaryContainer/errorContainer previously fell
    // back to Material3's default, non-brand colours when left unset there).
    val revealWrongSelection = isAnswered && isSelected && !isCorrect
    val revealCorrect = isAnswered && isCorrect
    val containerColor = when {
        revealCorrect -> MaterialTheme.colorScheme.tertiaryContainer
        revealWrongSelection -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        revealCorrect -> MaterialTheme.colorScheme.tertiary
        revealWrongSelection -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.outline
    }
    // Correct/incorrect is also shown with symbols so it never relies on colour alone.
    val prefix = when {
        revealCorrect -> "✓  "
        revealWrongSelection -> "✗  "
        else -> ""
    }
    Card(
        modifier = Modifier.fillMaxWidth().testTag("answer_option").clickable(enabled = !isAnswered, onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = androidx.compose.foundation.BorderStroke(if (isAnswered && (revealCorrect || revealWrongSelection)) 2.dp else 1.dp, borderColor),
        shape = RoundedCornerShape(12.dp),
    ) {
        Text(
            text = prefix + text,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (revealCorrect || revealWrongSelection) FontWeight.Bold else FontWeight.Normal,
        )
    }
}
