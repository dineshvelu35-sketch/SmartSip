package com.smartsip.dailygk.ui.screens.settings

import com.smartsip.dailygk.ui.components.BrandLogo
import android.app.TimePickerDialog
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Divider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R
import com.smartsip.dailygk.data.backup.InvalidBackupException
import com.smartsip.dailygk.data.model.AppThemeMode
import com.smartsip.dailygk.data.model.FontScale
import com.smartsip.dailygk.data.model.Language
import com.smartsip.dailygk.data.model.ReadingSpeed
import com.smartsip.dailygk.notifications.DailyReminderReceiver
import com.smartsip.dailygk.notifications.DailyReminderScheduler
import com.smartsip.dailygk.util.AppLinks
import com.smartsip.dailygk.util.SiblingApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    onExploreMoreApps: () -> Unit,
) {
    val prefs = container.userPreferencesRepository
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val theme by prefs.themeMode.collectAsState(initial = AppThemeMode.LIGHT)
    val language by prefs.language.collectAsState(initial = Language.ENGLISH)
    val reminderOn by prefs.dailyReminderEnabled.collectAsState(initial = true)
    val hour by prefs.dailyReminderHour.collectAsState(initial = 7)
    val minute by prefs.dailyReminderMinute.collectAsState(initial = 0)
    val sound by prefs.soundEnabled.collectAsState(initial = true)
    val haptics by prefs.hapticsEnabled.collectAsState(initial = true)
    val tts by prefs.ttsEnabled.collectAsState(initial = true)
    val bilingual by prefs.bilingualMode.collectAsState(initial = false)
    val fontScale by prefs.fontScale.collectAsState(initial = FontScale.DEFAULT)
    val readingSpeed by prefs.readingSpeed.collectAsState(initial = ReadingSpeed.NORMAL)

    var confirmReset by remember { mutableStateOf(false) }
    var pendingRestoreText by remember { mutableStateOf<String?>(null) }

    fun toast(resId: Int) = Toast.makeText(context, context.getString(resId), Toast.LENGTH_LONG).show()

    // ---- file pickers (Storage Access Framework: no storage permission needed) ----
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = runCatching {
                val json = withContext(Dispatchers.IO) { container.backupManager.export() }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } ?: error("no stream")
                }
            }.isSuccess
            toast(if (ok) R.string.backup_export_success else R.string.backup_export_failure)
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = runCatching {
                withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }
            }.getOrNull()
            if (text == null) toast(R.string.backup_restore_failure) else pendingRestoreText = text
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val result = runCatching {
                val text = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } } ?: error("empty")
                val name = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "pack.json"
                withContext(Dispatchers.IO) { container.databaseSeeder.importPack(name, text) }
            }
            result.onSuccess { n ->
                Toast.makeText(context, context.getString(R.string.content_pack_import_success, n), Toast.LENGTH_LONG).show()
            }.onFailure { toast(R.string.content_pack_import_failure) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back)) } },
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {

            BrandLogo(56.dp, Modifier.padding(16.dp))
            SectionHeader(stringResource(R.string.settings_section_general))
            Text(stringResource(R.string.settings_language), modifier = Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyLarge)
            Column(Modifier.padding(horizontal = 16.dp)) {
                Language.entries.forEach { l ->
                    ChoiceRow(
                        label = when (l) {
                            Language.ENGLISH -> stringResource(R.string.language_name_en)
                            Language.TAMIL -> stringResource(R.string.language_name_ta)
                            Language.TELUGU -> stringResource(R.string.language_name_te)
                            Language.HINDI -> stringResource(R.string.language_name_hi)
                        },
                        desc = null, selected = language == l,
                        onClick = { scope.launch { prefs.setLanguage(l) } },
                    )
                }
            }
            SwitchRow(stringResource(R.string.settings_bilingual_learning), stringResource(R.string.settings_bilingual_learning_desc), bilingual) {
                scope.launch { prefs.setBilingualMode(it) }
            }
            Text(stringResource(R.string.settings_font_size), modifier = Modifier.padding(16.dp, 8.dp, 16.dp, 0.dp), style = MaterialTheme.typography.bodyLarge)
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(FontScale.SMALL to "A−", FontScale.DEFAULT to "A", FontScale.LARGE to "A+", FontScale.EXTRA_LARGE to "A++").forEach { (f, label) ->
                    FilterChip(selected = fontScale == f, onClick = { scope.launch { prefs.setFontScale(f) } }, label = { Text(label) })
                }
            }

            Divider(Modifier.padding(vertical = 12.dp))
            SectionHeader(stringResource(R.string.settings_section_appearance))
            Column(Modifier.padding(horizontal = 16.dp)) {
                ChoiceRow(stringResource(R.string.settings_theme_light), stringResource(R.string.settings_theme_light_desc), theme == AppThemeMode.LIGHT) { scope.launch { prefs.setThemeMode(AppThemeMode.LIGHT) } }
                ChoiceRow(stringResource(R.string.settings_theme_dark), stringResource(R.string.settings_theme_dark_desc), theme == AppThemeMode.DARK) { scope.launch { prefs.setThemeMode(AppThemeMode.DARK) } }
                ChoiceRow(stringResource(R.string.settings_theme_system), stringResource(R.string.settings_theme_system_desc), theme == AppThemeMode.SYSTEM) { scope.launch { prefs.setThemeMode(AppThemeMode.SYSTEM) } }
            }

            Divider(Modifier.padding(vertical = 12.dp))
            SectionHeader(stringResource(R.string.settings_section_notifications))
            SwitchRow(stringResource(R.string.settings_daily_notifications), null, reminderOn) { enabled ->
                scope.launch {
                    prefs.setDailyReminderEnabled(enabled)
                    if (enabled) DailyReminderScheduler.schedule(context, hour, minute) else DailyReminderScheduler.cancel(context)
                }
            }
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_notification_time)) },
                supportingContent = { Text("%02d:%02d".format(hour, minute)) },
                modifier = Modifier.clickable {
                    TimePickerDialog(context, { _, h, m ->
                        scope.launch {
                            prefs.setDailyReminderTime(h, m)
                            if (reminderOn) DailyReminderScheduler.schedule(context, h, m)
                        }
                    }, hour, minute, true).show()
                },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_test_notification)) },
                modifier = Modifier.clickable { DailyReminderReceiver.sendTest(context, language) },
            )
            Text(stringResource(R.string.permission_battery_optimization_hint), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))

            Divider(Modifier.padding(vertical = 12.dp))
            SectionHeader(stringResource(R.string.settings_section_audio))
            SwitchRow(stringResource(R.string.settings_tts), null, tts) { scope.launch { prefs.setTtsEnabled(it) } }
            Text(stringResource(R.string.settings_reading_speed), modifier = Modifier.padding(16.dp, 8.dp, 16.dp, 0.dp), style = MaterialTheme.typography.bodyLarge)
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ReadingSpeed.SLOW to "0.75×", ReadingSpeed.NORMAL to "1×", ReadingSpeed.FAST to "1.25×").forEach { (r, label) ->
                    FilterChip(selected = readingSpeed == r, onClick = { scope.launch { prefs.setReadingSpeed(r) } }, label = { Text(label) })
                }
            }
            SwitchRow(stringResource(R.string.settings_quiz_sound_effects), null, sound) { scope.launch { prefs.setSoundEnabled(it) } }
            SwitchRow(stringResource(R.string.settings_vibration), null, haptics) { scope.launch { prefs.setHapticsEnabled(it) } }

            Divider(Modifier.padding(vertical = 12.dp))
            SectionHeader(stringResource(R.string.settings_section_data))
            ListItem(headlineContent = { Text(stringResource(R.string.settings_export_backup)) },
                modifier = Modifier.clickable { exportLauncher.launch("smartsip-backup.json") })
            ListItem(headlineContent = { Text(stringResource(R.string.settings_restore_backup)) },
                modifier = Modifier.clickable { restoreLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) })
            ListItem(headlineContent = { Text(stringResource(R.string.settings_import_content_pack)) },
                modifier = Modifier.clickable { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) })
            ListItem(headlineContent = { Text(stringResource(R.string.settings_clear_search_history)) },
                modifier = Modifier.clickable { scope.launch { container.userDataRepository.clearSearchHistory() } })
            ListItem(headlineContent = { Text(stringResource(R.string.settings_reset_progress), color = MaterialTheme.colorScheme.error) },
                modifier = Modifier.clickable { confirmReset = true })

            Divider(Modifier.padding(vertical = 12.dp))
            SectionHeader(stringResource(R.string.settings_section_about))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_refer_a_friend)) },
                supportingContent = { Text(stringResource(R.string.settings_refer_a_friend_desc)) },
                modifier = Modifier.clickable {
                    val message = context.getString(R.string.refer_a_friend_message, AppLinks.getAppUrl)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, message)
                    }
                    context.startActivity(Intent.createChooser(send, context.getString(R.string.settings_refer_a_friend)))
                },
            )
            // Hidden rather than shown empty: SiblingApps is empty until this developer has a
            // verified Play Store listing to point to (see util/SiblingApps.kt).
            if (SiblingApps.isNotEmpty()) {
                ListItem(headlineContent = { Text(stringResource(R.string.settings_explore_more_apps)) }, modifier = Modifier.clickable(onClick = onExploreMoreApps))
            }
            ListItem(headlineContent = { Text(stringResource(R.string.privacy_policy_title)) }, modifier = Modifier.clickable(onClick = onPrivacyPolicy))
            ListItem(headlineContent = { Text(stringResource(R.string.settings_app_version)) }, supportingContent = { Text("${com.smartsip.dailygk.BuildConfig.VERSION_NAME} (${com.smartsip.dailygk.BuildConfig.VERSION_CODE})") })
            Text(stringResource(R.string.exam_disclaimer), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp, 8.dp))
            Text(stringResource(R.string.translation_review_notice), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp, 0.dp))
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.settings_reset_progress)) },
            text = { Text(stringResource(R.string.settings_reset_progress_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    scope.launch { withContext(Dispatchers.IO) { container.backupManager.resetProgress() } }
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }

    pendingRestoreText?.let { text ->
        AlertDialog(
            onDismissRequest = { pendingRestoreText = null },
            title = { Text(stringResource(R.string.backup_restore_confirm_title)) },
            text = { Text(stringResource(R.string.backup_restore_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestoreText = null
                    scope.launch {
                        val ok = try {
                            withContext(Dispatchers.IO) { container.backupManager.restore(text) }; true
                        } catch (e: InvalidBackupException) { false } catch (e: Exception) { false }
                        toast(if (ok) R.string.backup_restore_success else R.string.backup_restore_failure)
                    }
                }) { Text(stringResource(R.string.common_confirm)) }
            },
            dismissButton = { TextButton(onClick = { pendingRestoreText = null }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(16.dp))
}

@Composable
private fun ChoiceRow(label: String, desc: String?, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(selected = selected, onClick = onClick).padding(vertical = 4.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.padding(start = 8.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            desc?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun SwitchRow(label: String, desc: String?, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        supportingContent = desc?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        // The whole row toggles (larger tap target, announced as one switch by screen readers).
        modifier = Modifier.toggleable(value = checked, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = onCheckedChange),
    )
}

/** Local ListItem with a transparent container so rows match the page background in Light and Dark. */
@Composable
private fun ListItem(
    headlineContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    supportingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) = androidx.compose.material3.ListItem(
    headlineContent = headlineContent,
    modifier = modifier,
    supportingContent = supportingContent,
    trailingContent = trailingContent,
    colors = androidx.compose.material3.ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
)
