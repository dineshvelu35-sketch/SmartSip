package com.smartsip.dailygk.ui.screens.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Card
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R
import com.smartsip.dailygk.data.local.entity.FactEntity
import com.smartsip.dailygk.data.local.entity.HistoricalEventEntity
import com.smartsip.dailygk.ui.components.descriptionFor
import com.smartsip.dailygk.ui.components.rememberLanguage
import com.smartsip.dailygk.ui.components.textFor
import com.smartsip.dailygk.ui.components.titleFor
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** Knowledge Calendar (learned days, revisit past daily facts) plus On This Day for the selected date. */
@Composable
fun CalendarScreen(container: AppContainer, onBack: () -> Unit) {
    val language = rememberLanguage(container)
    val today = remember { LocalDate.now() }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var selected by remember { mutableStateOf(today) }
    var learnedDays by remember { mutableStateOf<Set<String>>(emptySet()) }
    var fact by remember { mutableStateOf<FactEntity?>(null) }
    var events by remember { mutableStateOf<List<HistoricalEventEntity>>(emptyList()) }

    LaunchedEffect(Unit) {
        container.database.dailyActivityDao().observeAll().collect { list ->
            learnedDays = list.filter { it.factRead || it.quizCompleted }.map { it.date }.toSet()
        }
    }
    LaunchedEffect(selected) {
        fact = if (selected.isAfter(today)) null else container.contentRepository.getDailyFactForDay(selected.dayOfYear)
        events = container.contentRepository.getHistoricalEventsForMonthDay(
            "%02d-%02d".format(selected.monthValue, selected.dayOfMonth)
        )
    }

    val localeForMonth = Locale.forLanguageTag(language.code)

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.knowledge_calendar_title)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back)) } },
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IconButton(onClick = { month = month.minusMonths(1) }) { Icon(Icons.Filled.ChevronLeft, contentDescription = null) }
                Text(
                    "${month.month.getDisplayName(TextStyle.FULL, localeForMonth)} ${month.year}",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = { month = month.plusMonths(1) }) { Icon(Icons.Filled.ChevronRight, contentDescription = null) }
            }
            val lead = month.atDay(1).dayOfWeek.value % 7 // Sunday-first grid
            val cells = List(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                modifier = Modifier.fillMaxWidth().height7(cells.size),
                userScrollEnabled = false,
            ) {
                items(cells.size) { i ->
                    val d = cells[i]
                    if (d == null) Box(Modifier.aspectRatio(1f)) else {
                        val learned = d.toString() in learnedDays
                        val isSel = d == selected
                        Box(
                            Modifier.aspectRatio(1f).padding(2.dp)
                                .background(
                                    when {
                                        isSel -> MaterialTheme.colorScheme.primary
                                        learned -> MaterialTheme.colorScheme.tertiaryContainer
                                        else -> MaterialTheme.colorScheme.surface
                                    }, CircleShape,
                                )
                                .clickable { selected = d },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                // Learned days also get a check mark so state is not conveyed by colour alone.
                                if (learned) "${d.dayOfMonth}✓" else "${d.dayOfMonth}",
                                style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                                color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            Text(selected.toString(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
            fact?.let {
                Card(Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(it.textFor(language), modifier = Modifier.padding(16.dp)) }
            }
            if (events.isNotEmpty()) {
                Text(stringResource(R.string.on_this_day_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp))
                events.forEach { e ->
                    Card(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            Text("${e.year ?: ""} · ${e.titleFor(language)}", fontWeight = FontWeight.Bold)
                            Text(e.descriptionFor(language), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.height7(cellCount: Int): Modifier {
    val rows = (cellCount + 6) / 7
    return this.then(Modifier.height((rows * 48).dp))
}
