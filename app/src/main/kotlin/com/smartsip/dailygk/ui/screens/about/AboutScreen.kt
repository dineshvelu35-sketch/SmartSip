package com.smartsip.dailygk.ui.screens.about

import com.smartsip.dailygk.ui.components.BrandLogo
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.R

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.settings_about_app)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back)) } },
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState())) {
            BrandLogo(80.dp)
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 8.dp))
            Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.settings_app_version) + ": " + com.smartsip.dailygk.BuildConfig.VERSION_NAME, style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.about_app_body), modifier = Modifier.padding(top = 12.dp))
            Text(stringResource(R.string.privacy_policy_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp))
            Text(stringResource(R.string.privacy_policy_body), modifier = Modifier.padding(top = 8.dp))
            Text(stringResource(R.string.translation_review_notice), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 24.dp))
        }
    }
}
