package com.smartsip.dailygk.ui.screens.saved

import com.smartsip.dailygk.ui.components.rememberLanguage
import com.smartsip.dailygk.ui.components.textFor
import com.smartsip.dailygk.ui.components.questionFor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R
import com.smartsip.dailygk.data.local.entity.BookmarkEntity
import com.smartsip.dailygk.data.local.entity.BookmarkedContentType

@Composable
fun SavedScreen(container: AppContainer) {
    val language = rememberLanguage(container)
    var tabIndex by remember { mutableIntStateOf(0) }
    val tabs = listOf(stringResource(R.string.saved_tab_facts), stringResource(R.string.saved_tab_questions))

    var factBookmarks by remember { mutableStateOf<List<BookmarkEntity>>(emptyList()) }
    var questionBookmarks by remember { mutableStateOf<List<BookmarkEntity>>(emptyList()) }
    var factTexts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var questionTexts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    LaunchedEffect(language) {
        container.userDataRepository.observeBookmarks(BookmarkedContentType.FACT).collect { bookmarks ->
            factBookmarks = bookmarks
            factTexts = bookmarks.associate { b -> b.contentId to (container.contentRepository.getFact(b.contentId)?.textFor(language) ?: b.contentId) }
        }
    }
    LaunchedEffect(language) {
        container.userDataRepository.observeBookmarks(BookmarkedContentType.QUESTION).collect { bookmarks ->
            questionBookmarks = bookmarks
            questionTexts = bookmarks.associate { b -> b.contentId to (container.contentRepository.getQuestion(b.contentId)?.questionFor(language) ?: b.contentId) }
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_saved)) }) }) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            androidx.compose.foundation.layout.Column {
                TabRow(selectedTabIndex = tabIndex) {
                    tabs.forEachIndexed { index, title ->
                        Tab(selected = tabIndex == index, onClick = { tabIndex = index }, text = { Text(title) })
                    }
                }
                val items = if (tabIndex == 0) factTexts else questionTexts
                if (items.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.revision_empty_state), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(items.values.toList()) { text ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Text(text = text, modifier = Modifier.padding(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
