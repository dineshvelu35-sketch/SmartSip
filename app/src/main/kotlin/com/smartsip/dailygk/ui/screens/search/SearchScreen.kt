package com.smartsip.dailygk.ui.screens.search

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R
import com.smartsip.dailygk.data.local.entity.HistoricalEventEntity
import com.smartsip.dailygk.ui.components.descriptionFor
import com.smartsip.dailygk.ui.components.explanationFor
import com.smartsip.dailygk.ui.components.nameFor
import com.smartsip.dailygk.ui.components.optionsFor
import com.smartsip.dailygk.ui.components.questionFor
import com.smartsip.dailygk.ui.components.rememberLanguage
import com.smartsip.dailygk.ui.components.textFor
import com.smartsip.dailygk.ui.components.titleFor
import kotlinx.coroutines.launch

private data class SearchHit(val kind: String, val title: String, val body: String?)

@Composable
fun SearchScreen(container: AppContainer, onBack: () -> Unit) {
    val language = rememberLanguage(container)
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    var recent by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        container.userDataRepository.observeRecentSearches().collect { list -> recent = list.map { it.query }.distinct() }
    }

    // Debounced offline search across facts, questions, categories and historical events,
    // in every stored language so users can type in whichever script they prefer.
    val answerLabel = stringResource(R.string.search_answer)
    LaunchedEffect(query, language) {
        val q = query.trim()
        if (q.length < 2) { hits = emptyList(); return@LaunchedEffect }
        kotlinx.coroutines.delay(250)
        val facts = container.contentRepository.searchFacts(q).map { SearchHit("Fact", it.textFor(language), it.explanationFor(language)) }
        // Quiz hits show their answer too, so a search works as a lookup, not just a pointer.
        val questions = container.contentRepository.searchQuestions(q).map {
            val answer = it.optionsFor(language).getOrNull(it.correctOptionIndex).orEmpty()
            val detail = listOfNotNull(answerLabel.format(answer), it.explanationFor(language)).joinToString("\n")
            SearchHit("Quiz", it.questionFor(language), detail)
        }
        val cats = container.contentRepository.observeCategoriesOnce().filter { c ->
            listOfNotNull(c.nameEn, c.nameTa, c.nameTe, c.nameHi).any { it.contains(q, ignoreCase = true) }
        }.map { SearchHit("Category", it.nameFor(language), null) }
        val events = container.contentRepository.searchHistoricalEvents(q).map { e: HistoricalEventEntity ->
            SearchHit("History", "${e.year ?: ""} ${e.titleFor(language)}".trim(), e.descriptionFor(language))
        }
        hits = cats + facts + questions + events
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.search_title)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back)) } },
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.common_search_hint)) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            if (query.trim().length < 2) {
                if (recent.isNotEmpty()) {
                    Text(stringResource(R.string.search_recent), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp))
                    recent.take(8).forEach { r ->
                        Text(r, modifier = Modifier.fillMaxWidth().clickable { query = r }.padding(vertical = 10.dp))
                    }
                    TextButton(onClick = { scope.launch { container.userDataRepository.clearSearchHistory() } }) {
                        Text(stringResource(R.string.search_clear_history))
                    }
                }
            } else if (hits.isEmpty()) {
                Text(stringResource(R.string.search_no_results), modifier = Modifier.padding(top = 24.dp))
            } else {
                LazyColumn(modifier = Modifier.padding(top = 12.dp)) {
                    items(hits) { h ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable {
                            scope.launch { container.userDataRepository.recordSearch(query.trim()) }
                        }) {
                            Column(Modifier.padding(12.dp)) {
                                Text(h.kind, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(h.title, style = MaterialTheme.typography.bodyLarge)
                                h.body?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                        }
                    }
                }
            }
        }
    }
}
