package com.smartsip.dailygk.ui.screens.calendar

import androidx.compose.foundation.background
import java.time.format.FormatStyle
import java.time.format.DateTimeFormatter
import java.time.DayOfWeek
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
        fact = if (selected.isAfter(today)) null else container.contentRepository.getDailyFactForDate(selected)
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
            MonthGrid(
                month = month,
                today = today,
                selected = selected,
                learnedDays = learnedDays,
                locale = localeForMonth,
                onSelect = { selected = it },
            )
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.tertiary, CircleShape))
                Text(
                    stringResource(R.string.calendar_learned_legend),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }

            Text(
                selected.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(localeForMonth)),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 16.dp),
            )
            fact?.let {
                Card(Modifier.fillMaxWidth().padding(top = 8.dp)) { Text(it.textFor(language), modifier = Modifier.padding(16.dp)) }
            }
            if (events.isNotEmpty()) {
                Text(stringResource(R.string.on_this_day_title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp))
                events.forEach { e ->
                    Card(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            e.year?.let { Text(it.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                            Text(e.titleFor(language), fontWeight = FontWeight.Bold)
                            Text(e.descriptionFor(language), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Seven equal columns that always span the screen width; each day is a square cell, so the
 * month fits on any phone and at any of the app's font sizes (no fixed row height to clip).
 */
@Composable
private fun MonthGrid(
    month: YearMonth,
    today: LocalDate,
    selected: LocalDate,
    learnedDays: Set<String>,
    locale: Locale,
    onSelect: (LocalDate) -> Unit,
) {
    val firstDay = DayOfWeek.SUNDAY
    val weekDays = (0 until 7).map { firstDay.plus(it.toLong()) }
    val lead = (month.atDay(1).dayOfWeek.value - firstDay.value + 7) % 7
    val cells: List<LocalDate?> = List(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
    // English short names ("Sun") fit; Tamil, Telugu and Hindi short names don't, so use one letter.
    val style = if (locale.language == "en") TextStyle.SHORT else TextStyle.NARROW

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            weekDays.forEach { day ->
                Text(
                    day.getDisplayName(style, locale),
                    modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                (0 until 7).forEach { i ->
                    val d = week.getOrNull(i)
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                        if (d != null) DayCell(d, d == today, d == selected, d.toString() in learnedDays, d.isAfter(today), locale, onSelect)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    isToday: Boolean,
    isSelected: Boolean,
    learned: Boolean,
    isFuture: Boolean,
    locale: Locale,
    onSelect: (LocalDate) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val label = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale))
    val description = if (learned) stringResource(R.string.calendar_learned_day, label) else label
    Box(
        Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(if (isSelected) colors.primary else androidx.compose.ui.graphics.Color.Transparent)
            .then(if (isToday && !isSelected) Modifier.border(1.5.dp, colors.primary, CircleShape) else Modifier)
            .clickable { onSelect(date) }
            .semantics(mergeDescendants = true) { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            date.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal,
            color = when {
                isSelected -> colors.onPrimary
                isFuture -> colors.onSurface.copy(alpha = 0.45f)
                else -> colors.onSurface
            },
            maxLines = 1,
            softWrap = false,
        )
        if (learned) {
            // A dot under the number rather than a check mark beside it, which didn't fit.
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp)
                    .size(5.dp)
                    .background(if (isSelected) colors.onPrimary else colors.tertiary, CircleShape),
            )
        }
    }
}
