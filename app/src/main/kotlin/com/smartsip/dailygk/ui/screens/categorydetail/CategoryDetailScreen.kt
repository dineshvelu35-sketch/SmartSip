package com.smartsip.dailygk.ui.screens.categorydetail

import com.smartsip.dailygk.ui.components.textFor
import com.smartsip.dailygk.ui.components.nameFor
import com.smartsip.dailygk.ui.components.rememberLanguage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Style
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R
import com.smartsip.dailygk.data.local.entity.CategoryEntity
import com.smartsip.dailygk.data.local.entity.FactEntity
import androidx.compose.ui.res.stringResource

@Composable
fun CategoryDetailScreen(
    container: AppContainer,
    categoryId: String,
    onBack: () -> Unit,
    onStartCategoryQuiz: (String) -> Unit,
    onOpenFlashcards: (String) -> Unit,
) {
    var category by remember { mutableStateOf<CategoryEntity?>(null) }
    var facts by remember { mutableStateOf<List<FactEntity>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val language = rememberLanguage(container)

    LaunchedEffect(categoryId) {
        category = container.contentRepository.getCategory(categoryId)
        container.contentRepository.observeFactsForCategory(categoryId).collect {
            facts = it
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(category?.nameFor(language) ?: "") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) } },
            )
        }
    ) { padding ->
        if (isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onStartCategoryQuiz(categoryId) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.home_start_quiz))
                }
                IconButton(onClick = { onOpenFlashcards(categoryId) }) {
                    Icon(Icons.Filled.Style, contentDescription = stringResource(R.string.flashcard_title))
                }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.padding(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(facts, key = { it.id }) { fact ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = fact.textFor(language),
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}
