package com.smartsip.dailygk.ui.screens.mistakes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R
import com.smartsip.dailygk.data.local.entity.QuestionEntity
import com.smartsip.dailygk.ui.components.explanationFor
import com.smartsip.dailygk.ui.components.optionsFor
import com.smartsip.dailygk.ui.components.questionFor
import com.smartsip.dailygk.ui.components.rememberLanguage
import kotlinx.coroutines.launch

@Composable
fun MistakesScreen(container: AppContainer, onBack: () -> Unit) {
    val language = rememberLanguage(container)
    val scope = rememberCoroutineScope()
    var questions by remember { mutableStateOf<List<QuestionEntity>>(emptyList()) }
    var mastered by remember { mutableIntStateOf(0) }
    var dueToday by remember { mutableIntStateOf(0) }
    var upcoming by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        container.userDataRepository.observeUnmasteredMistakes().collect { list ->
            questions = container.contentRepository.getQuestionsByIds(list.map { it.questionId })
            mastered = container.userDataRepository.countMasteredMistakes()
            dueToday = container.userDataRepository.getDueRevisions().size
        }
    }
    LaunchedEffect(Unit) {
        container.userDataRepository.observeUpcomingRevisions().collect { upcoming = it.size }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.my_mistakes_title)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back)) } },
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${stringResource(R.string.revision_due_today)}: $dueToday", style = MaterialTheme.typography.bodyMedium)
            Text("${stringResource(R.string.revision_upcoming)}: $upcoming", style = MaterialTheme.typography.bodyMedium)
            Text("${stringResource(R.string.revision_mastered)}: $mastered", style = MaterialTheme.typography.bodyMedium)
            if (questions.isEmpty()) {
                Text(stringResource(R.string.revision_empty_state), modifier = Modifier.padding(top = 24.dp))
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(questions, key = { it.id }) { q ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(q.questionFor(language), fontWeight = FontWeight.Bold)
                                val answer = q.optionsFor(language).getOrNull(q.correctOptionIndex).orEmpty()
                                Text("✓ $answer", modifier = Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.primary)
                                q.explanationFor(language)?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = {
                                    scope.launch {
                                        container.userDataRepository.markMistakeMastered(q.id)
                                        container.userDataRepository.clearRevision(q.id)
                                    }
                                }) { Text(stringResource(R.string.flashcard_mark_mastered)) }
                            }
                        }
                    }
                }
            }
        }
    }
}
