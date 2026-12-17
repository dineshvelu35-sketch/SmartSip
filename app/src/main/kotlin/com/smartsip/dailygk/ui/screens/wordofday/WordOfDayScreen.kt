package com.smartsip.dailygk.ui.screens.wordofday

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R
import com.smartsip.dailygk.data.local.entity.WordOfDayEntity
import com.smartsip.dailygk.ui.components.exampleFor
import com.smartsip.dailygk.ui.components.meaningFor
import com.smartsip.dailygk.ui.components.rememberLanguage

@Composable
fun WordOfDayScreen(container: AppContainer, onBack: () -> Unit) {
    val language = rememberLanguage(container)
    var word by remember { mutableStateOf<WordOfDayEntity?>(null) }
    LaunchedEffect(Unit) { word = container.contentRepository.getTodaysWord() }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.word_of_day_title)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back)) } },
        )
    }) { padding ->
        val w = word
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            if (w != null) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp)) {
                        Text(w.wordEn, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                        Text("${stringResource(R.string.word_of_day_pronunciation)}: ${w.pronunciation}", style = MaterialTheme.typography.bodyMedium)
                        Text(w.meaningEn, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
                        if (language != com.smartsip.dailygk.data.model.Language.ENGLISH) {
                            Text(w.meaningFor(language), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                        }
                        Text(stringResource(R.string.word_of_day_example), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 16.dp))
                        Text(w.exampleEn, style = MaterialTheme.typography.bodyMedium)
                        // Only when a translated example exists; otherwise exampleFor() falls back to
                        // English and the same sentence would be shown twice.
                        w.exampleFor(language).takeIf { language != com.smartsip.dailygk.data.model.Language.ENGLISH && it != w.exampleEn }?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
