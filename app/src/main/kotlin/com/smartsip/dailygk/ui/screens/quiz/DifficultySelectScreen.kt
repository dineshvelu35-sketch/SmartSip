package com.smartsip.dailygk.ui.screens.quiz

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.R

/** Easy / Medium / Hard / Mixed picker. [onChosen] receives EASY, MEDIUM, HARD or null for Mixed. */
@Composable
fun DifficultySelectScreen(onBack: () -> Unit, onChosen: (String?) -> Unit) {
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.difficulty_title)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back)) } },
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(onClick = { onChosen("EASY") }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.difficulty_easy)) }
            Button(onClick = { onChosen("MEDIUM") }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.difficulty_medium)) }
            Button(onClick = { onChosen("HARD") }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.difficulty_hard)) }
            OutlinedButton(onClick = { onChosen(null) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.difficulty_mixed)) }
        }
    }
}
