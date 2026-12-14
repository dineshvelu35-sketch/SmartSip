package com.smartsip.dailygk.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.smartsip.dailygk.SmartSipApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * AlarmManager one-shot alarms are cleared by a device reboot (and can be invalidated by a
 * timezone/clock change or an app update). This receiver re-schedules the daily reminder in
 * all of those cases so the user never silently stops receiving it.
 */
class BootAndTimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext as SmartSipApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val enabled = app.container.userPreferencesRepository.dailyReminderEnabled.first()
                if (enabled) {
                    val hour = app.container.userPreferencesRepository.dailyReminderHour.first()
                    val minute = app.container.userPreferencesRepository.dailyReminderMinute.first()
                    DailyReminderReceiver.ensureChannels(context)
                    DailyReminderScheduler.schedule(context, hour, minute)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
