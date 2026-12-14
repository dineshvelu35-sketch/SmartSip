package com.smartsip.dailygk.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartsip.dailygk.AppContainer
import com.smartsip.dailygk.R
import com.smartsip.dailygk.data.model.AppThemeMode
import com.smartsip.dailygk.data.model.Language
import com.smartsip.dailygk.notifications.DailyReminderScheduler
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

private data class SettingsState(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val language: Language = Language.ENGLISH,
    val dailyReminderEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val ttsEnabled: Boolean = true,
    val bilingualMode: Boolean = false,
)

@Composable
fun SettingsScreen(container: AppContainer, onBack: () -> Unit, onAbout: () -> Unit) {
    val prefs = container.userPreferencesRepository
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val state by combine(
        prefs.themeMode, prefs.language, prefs.dailyReminderEnabled,
        prefs.soundEnabled, prefs.hapticsEnabled, prefs.ttsEnabled,
    ) { values ->
        SettingsState(
            themeMode = values[0] as AppThemeMode,
            language = values[1] as Language,
            dailyReminderEnabled = values[2] as Boolean,
            soundEnabled = values[3] as Boolean,
            hapticsEnabled = values[4] as Boolean,
            ttsEnabled = values[5] as Boolean,
        )
    }.collectAsState(initial = SettingsState())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = null) } },
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
        ) {
            SectionHeader(stringResource(R.string.settings_section_appearance))
            Column(Modifier.padding(horizontal = 16.dp)) {
                ThemeOption(
                    label = stringResource(R.string.settings_theme_light),
                    desc = stringResource(R.string.settings_theme_light_desc),
                    selected = state.themeMode == AppThemeMode.LIGHT,
                    onClick = { scope.launch { prefs.setThemeMode(AppThemeMode.LIGHT) } },
                )
                ThemeOption(
                    label = stringResource(R.string.settings_theme_dark),
                    desc = stringResource(R.string.settings_theme_dark_desc),
                    selected = state.themeMode == AppThemeMode.DARK,
                    onClick = { scope.launch { prefs.setThemeMode(AppThemeMode.DARK) } },
                )
                ThemeOption(
                    label = stringResource(R.string.settings_theme_system),
                    desc = stringResource(R.string.settings_theme_system_desc),
                    selected = state.themeMode == AppThemeMode.SYSTEM,
                    onClick = { scope.launch { prefs.setThemeMode(AppThemeMode.SYSTEM) } },
                )
            }

            Divider(modifier = Modifier.padding(vertical = 8.dp))

            SectionHeader(stringResource(R.string.settings_section_general))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_language)) },
                supportingContent = { Text(state.language.englishLabel) },
            )
            SwitchRow(
                label = stringResource(R.string.settings_bilingual_learning),
                desc = stringResource(R.string.settings_bilingual_learning_desc),
                checked = state.bilingualMode,
                onCheckedChange = { scope.launch { prefs.setBilingualMode(it) } },
            )

            Divider(modifier = Modifier.padding(vertical = 8.dp))

            SectionHeader(stringResource(R.string.settings_section_notifications))
            SwitchRow(
                label = stringResource(R.string.settings_daily_notifications),
                desc = null,
                checked = state.dailyReminderEnabled,
                onCheckedChange = { enabled ->
                    scope.launch {
                        prefs.setDailyReminderEnabled(enabled)
                        if (!enabled) {
                            DailyReminderScheduler.cancel(context)
                        } else {
                            val hour = prefs.dailyReminderHour.first()
                            val minute = prefs.dailyReminderMinute.first()
                            DailyReminderScheduler.schedule(context, hour, minute)
                        }
                    }
                },
            )

            Divider(modifier = Modifier.padding(vertical = 8.dp))

            SectionHeader(stringResource(R.string.settings_section_audio))
            SwitchRow(
                label = stringResource(R.string.settings_tts),
                desc = null,
                checked = state.ttsEnabled,
                onCheckedChange = { scope.launch { prefs.setTtsEnabled(it) } },
            )
            SwitchRow(
                label = stringResource(R.string.settings_quiz_sound_effects),
                desc = null,
                checked = state.soundEnabled,
                onCheckedChange = { scope.launch { prefs.setSoundEnabled(it) } },
            )
            SwitchRow(
                label = stringResource(R.string.settings_vibration),
                desc = null,
                checked = state.hapticsEnabled,
                onCheckedChange = { scope.launch { prefs.setHapticsEnabled(it) } },
            )

            Divider(modifier = Modifier.padding(vertical = 8.dp))

            SectionHeader(stringResource(R.string.settings_section_about))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_about_app)) },
                modifier = Modifier.fillMaxWidth().clickable(onClick = onAbout),
            )
            ListItem(headlineContent = { Text(stringResource(R.string.settings_app_version)) }, supportingContent = { Text("1.0.0") })
            Text(
                text = stringResource(R.string.translation_review_notice),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(16.dp),
    )
}

@Composable
private fun ThemeOption(label: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(Modifier.padding(start = 8.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SwitchRow(label: String, desc: String?, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        supportingContent = desc?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = onCheckedChange) },
    )
}
