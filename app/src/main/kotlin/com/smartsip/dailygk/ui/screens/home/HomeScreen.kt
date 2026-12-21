package com.smartsip.dailygk.ui.screens.home

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import com.smartsip.dailygk.data.model.Language
import com.smartsip.dailygk.ui.components.nameFor
import com.smartsip.dailygk.ui.components.textFor
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeUp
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R
import com.smartsip.dailygk.data.local.entity.CategoryEntity
import com.smartsip.dailygk.ui.AppViewModelFactory
import com.smartsip.dailygk.ui.components.levelNameRes
import com.smartsip.dailygk.ui.components.resolveIcon
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    onStartDailyQuiz: () -> Unit,
    onCategoryClick: (String) -> Unit,
    onExplore: () -> Unit,
    onBrainWorkout: () -> Unit,
    onWordOfDay: () -> Unit,
    onOnThisDay: () -> Unit,
    onSurpriseMe: () -> Unit,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = AppViewModelFactory(container)),
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { com.smartsip.dailygk.ui.components.BrandTitle(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onSearch) { Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.nav_explore)) }
                    IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title)) }
                }
            )
        }
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()) // large font sizes push the categories off screen
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GreetingHeader(state)
            StatsRow(state)
            DailyFactCard(
                state = state,
                onMarkRead = viewModel::markDailyFactRead,
                onBookmark = { state.dailyFact?.let { viewModel.toggleBookmarkFact(it.id) } },
                onSpeak = {
                    state.dailyFact?.let { fact ->
                        container.ttsHelper.initialize {
                            container.ttsHelper.speak(fact.textFor(state.language), state.language, com.smartsip.dailygk.data.model.ReadingSpeed.NORMAL)
                        }
                    }
                },
            )

            Button(onClick = onStartDailyQuiz, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.home_start_quiz))
            }

            // 2 x 2 grid: labels can wrap to two lines (long Tamil/Telugu/Hindi text is never clipped).
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                QuickActionButton(R.string.home_word_of_day, onWordOfDay, Modifier.weight(1f))
                QuickActionButton(R.string.home_on_this_day, onOnThisDay, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                QuickActionButton(R.string.home_surprise_me, onSurpriseMe, Modifier.weight(1f))
                QuickActionButton(R.string.home_brain_workout, onBrainWorkout, Modifier.weight(1f))
            }

            Text(
                text = stringResource(R.string.home_popular_categories),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(state.popularCategories) { category ->
                    CategoryChip(category = category, language = state.language, onClick = { onCategoryClick(category.id) })
                }
                item {
                    OutlinedButton(onClick = onExplore) { Text(stringResource(R.string.explore_title)) }
                }
            }
        }
    }
}

@Composable
private fun GreetingHeader(state: HomeUiState) {
    val greetingRes = when (state.greetingHour) {
        in 5..11 -> R.string.home_greeting_morning
        in 12..16 -> R.string.home_greeting_afternoon
        else -> R.string.home_greeting_evening
    }
    Column {
        Text(stringResource(greetingRes), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.home_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StatsRow(state: HomeUiState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(modifier = Modifier.weight(1f)) {
            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                    Spacer(Modifier.size(4.dp))
                    Text("${state.currentStreak}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Text(stringResource(R.string.home_streak_label), style = MaterialTheme.typography.labelMedium)
            }
        }
        Card(modifier = Modifier.weight(1f)) {
            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${state.totalXp}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.home_xp_label), style = MaterialTheme.typography.labelMedium)
            }
        }
        Card(modifier = Modifier.weight(2f)) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    stringResource(R.string.home_level_label, state.levelProgress.level, stringResource(levelNameRes(state.levelProgress.level))),
                    style = MaterialTheme.typography.labelLarge,
                )
                val span = state.levelProgress.xpSpanOfLevel
                if (span != null && span > 0) {
                    LinearProgressIndicator(
                        progress = { (state.levelProgress.xpIntoLevel.toFloat() / span).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyFactCard(
    state: HomeUiState,
    onMarkRead: () -> Unit,
    onBookmark: () -> Unit,
    onSpeak: () -> Unit,
) {
    val fact = state.dailyFact
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onMarkRead() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    stringResource(R.string.home_daily_gk_card_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
                Row {
                    IconButton(onClick = onSpeak) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                    IconButton(onClick = onBookmark) {
                        Icon(
                            if (state.isDailyFactBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
            Text(
                text = fact?.textFor(state.language) ?: "",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun CategoryChip(category: CategoryEntity, language: Language, onClick: () -> Unit) {
    val color = runCatching { Color(android.graphics.Color.parseColor(category.colorHex)) }.getOrDefault(MaterialTheme.colorScheme.primary)
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .width(80.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(color.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(resolveIcon(category.iconName), contentDescription = null, tint = color)
        }
        Spacer(Modifier.height(4.dp))
        Text(category.nameFor(language), style = MaterialTheme.typography.labelSmall, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun QuickActionButton(labelRes: Int, onClick: () -> Unit, modifier: Modifier) {
    OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = 56.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
        Text(stringResource(labelRes), maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}
