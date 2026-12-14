package com.smartsip.dailygk.ui.screens.flashcards

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R
import com.smartsip.dailygk.data.local.entity.QuestionEntity
import com.smartsip.dailygk.data.model.FlashcardMark
import com.smartsip.dailygk.ui.components.explanationFor
import com.smartsip.dailygk.ui.components.nameFor
import com.smartsip.dailygk.ui.components.optionsFor
import com.smartsip.dailygk.ui.components.questionFor
import com.smartsip.dailygk.ui.components.rememberLanguage
import kotlinx.coroutines.launch

@Composable
fun FlashcardsScreen(container: AppContainer, categoryId: String, onBack: () -> Unit) {
    val language = rememberLanguage(container)
    val scope = rememberCoroutineScope()
    var cards by remember { mutableStateOf<List<QuestionEntity>>(emptyList()) }
    var title by remember { mutableStateOf("") }
    var index by remember { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }

    LaunchedEffect(categoryId, language) {
        cards = container.contentRepository.getQuestionsForCategory(categoryId, language)
        title = container.contentRepository.getCategory(categoryId)?.nameFor(language).orEmpty()
        index = 0
        flipped = false
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("${stringResource(R.string.flashcard_title)} · $title") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back)) } },
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val card = cards.getOrNull(index)
            if (card == null) {
                Text(stringResource(R.string.search_no_results))
                return@Column
            }
            Text("${index + 1} / ${cards.size}", style = MaterialTheme.typography.labelLarge)
            val rotation by animateFloatAsState(if (flipped) 180f else 0f, label = "flip")
            Card(
                Modifier.fillMaxWidth().height(280.dp).clickable { flipped = !flipped }
                    .graphicsLayer { rotationY = rotation; cameraDistance = 12f * density },
            ) {
                Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    // Past 90 degrees the card shows its back; counter-rotate so the text is not mirrored.
                    if (rotation <= 90f) {
                        Text(card.questionFor(language), style = MaterialTheme.typography.headlineSmall)
                    } else {
                        Column(Modifier.graphicsLayer { rotationY = 180f }) {
                            Text(card.optionsFor(language).getOrNull(card.correctOptionIndex).orEmpty(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            card.explanationFor(language)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 12.dp)) }
                        }
                    }
                }
            }
            Text(stringResource(R.string.flashcard_tap_hint), style = MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    R.string.flashcard_mark_easy to FlashcardMark.EASY,
                    R.string.flashcard_mark_difficult to FlashcardMark.DIFFICULT,
                    R.string.flashcard_mark_mastered to FlashcardMark.MASTERED,
                ).forEach { (label, mark) ->
                    OutlinedButton(
                        onClick = { scope.launch { container.progressRepository.setFlashcardMark(card.id, mark.name) } },
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(label), maxLines = 1) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { if (index > 0) { index--; flipped = false } },
                    enabled = index > 0, modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.common_back)) }
                Button(
                    onClick = { if (index < cards.size - 1) { index++; flipped = false } },
                    enabled = index < cards.size - 1, modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.common_next)) }
            }
        }
    }
}
