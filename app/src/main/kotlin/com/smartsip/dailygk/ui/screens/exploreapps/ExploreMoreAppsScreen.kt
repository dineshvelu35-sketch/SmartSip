package com.smartsip.dailygk.ui.screens.exploreapps

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.R
import com.smartsip.dailygk.util.SiblingApps

/**
 * Settings > Explore More Apps (spec section 8). The caller (SettingsScreen) already hides the
 * entry point when [SiblingApps] is empty; this screen defends the same way in case it's ever
 * reached directly, rather than showing a broken, empty list.
 */
@Composable
fun ExploreMoreAppsScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.settings_explore_more_apps)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back)) } },
        )
    }) { padding ->
        if (SiblingApps.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.explore_more_apps_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SiblingApps.forEach { app ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { openSiblingApp(context, app.playStoreUrl) },
                ) {
                    ListItem(
                        leadingContent = { Icon(Icons.Filled.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        headlineContent = { Text(app.name) },
                        trailingContent = { Icon(Icons.Filled.OpenInNew, contentDescription = null) },
                    )
                }
            }
        }
    }
}

/** Opens [url] in the Play Store app if installed, otherwise the browser; never crashes if
 *  neither is reachable (e.g. no internet, or a device with no Play Store or browser). */
fun openSiblingApp(context: android.content.Context, url: String) {
    val marketUri = runCatching {
        Uri.parse(url).getQueryParameter("id")?.let { Uri.parse("market://details?id=$it") }
    }.getOrNull()
    val attempts = listOfNotNull(
        marketUri?.let { Intent(Intent.ACTION_VIEW, it) },
        Intent(Intent.ACTION_VIEW, Uri.parse(url)),
    )
    for (intent in attempts) {
        try {
            context.startActivity(intent)
            return
        } catch (e: ActivityNotFoundException) {
            // try the next fallback
        }
    }
    Toast.makeText(context, context.getString(R.string.common_not_available_offline), Toast.LENGTH_LONG).show()
}
