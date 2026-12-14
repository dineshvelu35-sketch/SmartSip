package com.smartsip.dailygk.ui.screens.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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

private data class ReviewItem(val question: QuestionEntity, val chosenOriginalIndex: Int?, val isCorrect: Boolean)

@Composable
fun AnswerReviewScreen(container: AppContainer, attemptId: Long, onBack: () -> Unit) {
    val language = rememberLanguage(container)
    var items by remember { mutableStateOf<List<ReviewItem>>(emptyList()) }

    LaunchedEffect(attemptId) {
        val answers = container.database.quizDao().getAnswers(attemptId)
        val byId = container.contentRepository.getQuestionsByIds(answers.map { it.questionId }).associateBy { it.id }
        items = answers.mapNotNull { a -> byId[a.questionId]?.let { ReviewItem(it, a.selectedOptionIndex, a.isCorrect) } }
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.answer_review_title)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back)) } },
        )
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(items) { i, item ->
                val options = item.question.optionsFor(language)
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (item.isCorrect) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.errorContainer
                    ),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("${i + 1}. ${if (item.isCorrect) "✓" else "✗"}  ${item.question.questionFor(language)}", fontWeight = FontWeight.Bold)
                        Text(
                            "${stringResource(R.string.answer_your_answer)}: " +
                                (item.chosenOriginalIndex?.let { options.getOrNull(it) } ?: "—"),
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        if (!item.isCorrect) {
                            Text("${stringResource(R.string.answer_correct_answer)}: ${options.getOrNull(item.question.correctOptionIndex).orEmpty()}")
                        }
                        item.question.explanationFor(language)?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }
    }
}
