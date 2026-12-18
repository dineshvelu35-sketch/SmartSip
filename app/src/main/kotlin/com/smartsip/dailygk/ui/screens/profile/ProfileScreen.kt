package com.smartsip.dailygk.ui.screens.profile

import com.smartsip.dailygk.ui.components.BrandLogo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.verticalScroll
import com.smartsip.dailygk.ui.components.nameFor
import com.smartsip.dailygk.domain.gamification.PassportEngine
import com.smartsip.dailygk.domain.gamification.GamificationEngine
import com.smartsip.dailygk.ui.components.achievementDescRes
import com.smartsip.dailygk.ui.components.achievementNameRes
import com.smartsip.dailygk.ui.components.levelNameRes

@Composable
fun ProfileScreen(
    container: AppContainer,
    onSettings: () -> Unit,
    onMistakes: () -> Unit,
    onAnalytics: () -> Unit,
) {
    var totalXp by remember { mutableStateOf(0) }
    var streak by remember { mutableStateOf(0) }
    var unlockedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var highestScore by remember { mutableStateOf<Int?>(null) }
    var fastestPerfect by remember { mutableStateOf<Int?>(null) }
    var passport by remember { mutableStateOf<List<PassportEngine.Stamp>>(emptyList()) }
    var categoryNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val language = com.smartsip.dailygk.ui.components.rememberLanguage(container)
    LaunchedEffect(language) {
        passport = container.progressRepository.passport(language)
        categoryNames = container.contentRepository.observeCategoriesOnce().associate { it.id to it.nameFor(language) }
    }

    LaunchedEffect(Unit) {
        container.progressRepository.observeTotalXp().collect { totalXp = it }
    }
    LaunchedEffect(Unit) {
        container.progressRepository.observeStreak().collect { streak = it?.currentStreak ?: 0 }
    }
    LaunchedEffect(Unit) {
        container.progressRepository.observeUnlockedAchievements().collect { list -> unlockedIds = list.map { it.achievementId }.toSet() }
    }
    LaunchedEffect(Unit) {
        highestScore = container.quizRepository.highestScore()
        fastestPerfect = container.quizRepository.fastestPerfectCompletionSeconds()
    }

    val levelProgress = GamificationEngine.levelProgress(totalXp)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.profile_title)) },
                actions = { IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title)) } },
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    BrandLogo(48.dp, Modifier.padding(bottom = 8.dp))
                    Text(
                        stringResource(R.string.home_level_label, levelProgress.level, stringResource(levelNameRes(levelProgress.level))),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    val span = levelProgress.xpSpanOfLevel
                    if (span != null && span > 0) {
                        LinearProgressIndicator(
                            progress = { (levelProgress.xpIntoLevel.toFloat() / span).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                        Text("${levelProgress.xpIntoLevel} / $span XP", style = MaterialTheme.typography.labelMedium)
                    } else {
                        Text("$totalXp XP", style = MaterialTheme.typography.labelMedium)
                    }
                    Text("${stringResource(R.string.home_streak_label)}: $streak", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                }
            }

            ListItem(
                headlineContent = { Text(stringResource(R.string.my_mistakes_title)) },
                trailingContent = { Icon(Icons.Filled.ChevronRight, contentDescription = null) },
                modifier = Modifier.fillMaxWidth().clickable(onClick = onMistakes),
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.analytics_title)) },
                trailingContent = { Icon(Icons.Filled.ChevronRight, contentDescription = null) },
                modifier = Modifier.fillMaxWidth().clickable(onClick = onAnalytics),
            )

            highestScore?.let {
                Text("${stringResource(R.string.personal_best_highest_score)}: $it", style = MaterialTheme.typography.bodyMedium)
            }
            fastestPerfect?.let {
                Text("${stringResource(R.string.personal_best_fastest)}: ${it}s", style = MaterialTheme.typography.bodyMedium)
            }

            Text(stringResource(R.string.knowledge_passport_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            val earned = passport.count { it.tier != PassportEngine.Tier.NONE }
            Text(stringResource(R.string.knowledge_passport_stamps_earned, earned, passport.size), style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.passport_explainer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            passport.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { stamp ->
                        PassportStamp(stamp, categoryNames[stamp.categoryId] ?: stamp.categoryId, Modifier.weight(1f))
                    }
                    repeat(3 - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                }
            }

            Text(stringResource(R.string.achievements_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            GamificationEngine.ALL_ACHIEVEMENT_IDS.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { id ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) { AchievementBadge(id = id, isUnlocked = id in unlockedIds) }
                    }
                    repeat(3 - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun PassportStamp(stamp: PassportEngine.Stamp, name: String, modifier: Modifier = Modifier) {
    val (tierRes, color) = when (stamp.tier) {
        PassportEngine.Tier.GOLD -> R.string.passport_tier_gold to androidx.compose.ui.graphics.Color(0xFFD4A017)
        PassportEngine.Tier.SILVER -> R.string.passport_tier_silver to androidx.compose.ui.graphics.Color(0xFF9CA3AF)
        PassportEngine.Tier.BRONZE -> R.string.passport_tier_bronze to androidx.compose.ui.graphics.Color(0xFFB0703C)
        PassportEngine.Tier.NONE -> R.string.passport_tier_none to MaterialTheme.colorScheme.outline
    }
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                if (stamp.tier == PassportEngine.Tier.NONE) Icons.Filled.Lock else Icons.Filled.EmojiEvents,
                contentDescription = null, tint = color,
            )
            Text(name, style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
            Text(stringResource(tierRes), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color)
            stamp.nextTarget?.let {
                Text(stringResource(R.string.passport_progress, stamp.correct, it), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun AchievementBadge(id: String, isUnlocked: Boolean) {
    Column(
        modifier = Modifier.padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isUnlocked) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceVariant
            ),
        ) {
            Icon(
                if (isUnlocked) Icons.Filled.EmojiEvents else Icons.Filled.Lock,
                contentDescription = stringResource(achievementNameRes(id)),
                modifier = Modifier.padding(16.dp),
            )
        }
        Text(
            text = stringResource(achievementNameRes(id)),
            style = MaterialTheme.typography.labelSmall,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2,
        )
    }
}
