package com.smartsip.dailygk.ui.screens.legal

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.R

/**
 * Settings > Privacy Policy (spec section 10). Rewritten against what SmartSip actually does
 * today, not a generic template: fully offline storage, the exact permissions declared in
 * AndroidManifest.xml, user-initiated backup/import via the system file picker, the native share
 * sheet for "Share as Text"/"Share as Card"/"Refer a Friend" (SmartSip hands off to whichever app
 * the user picks there; nothing is transmitted by SmartSip itself), and how to delete data.
 * Kept as plain, offline-readable text -- no network fetch of hosted policy text -- so it's
 * available with the app in airplane mode or on first launch before any permission is granted.
 */
@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    val sections = listOf(
        R.string.privacy_policy_section_data_title to R.string.privacy_policy_section_data_body,
        R.string.privacy_policy_section_permissions_title to R.string.privacy_policy_section_permissions_body,
        R.string.privacy_policy_section_notifications_title to R.string.privacy_policy_section_notifications_body,
        R.string.privacy_policy_section_backup_title to R.string.privacy_policy_section_backup_body,
        R.string.privacy_policy_section_sharing_title to R.string.privacy_policy_section_sharing_body,
        R.string.privacy_policy_section_deletion_title to R.string.privacy_policy_section_deletion_body,
    )
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(stringResource(R.string.privacy_policy_title)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back)) } },
        )
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(20.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(stringResource(R.string.privacy_policy_intro), style = MaterialTheme.typography.bodyLarge)
            sections.forEach { (titleRes, bodyRes) ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(bodyRes), style = MaterialTheme.typography.bodyMedium)
                }
            }
            for (note in listOf(R.string.privacy_policy_offline_note, R.string.content_sources_note, R.string.exam_disclaimer, R.string.translation_review_notice)) {
                Text(
                    stringResource(note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
