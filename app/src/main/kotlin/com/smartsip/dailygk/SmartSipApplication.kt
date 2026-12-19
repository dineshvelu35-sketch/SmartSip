package com.smartsip.dailygk

import android.app.Application
import com.smartsip.dailygk.notifications.DailyReminderReceiver
import com.smartsip.dailygk.notifications.DailyReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SmartSipApplication : Application() {

    val container: AppContainer by lazy { AppContainer(this) }

    /** Process-scoped coroutine scope for startup work that must outlive any single Activity. */
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()

        DailyReminderReceiver.ensureChannels(this)

        applicationScope.launch {
            // Seed the bundled content pack on first run (version-gated; a no-op on subsequent launches).
            container.databaseSeeder.seedIfNeeded()

            // (Re)schedule the daily 7 AM reminder so a fresh install, or a reinstall that wiped
            // the alarm, always ends up with one pending - idempotent, cheap, and safe to repeat.
            val enabled = container.userPreferencesRepository.dailyReminderEnabled.first()
            if (enabled) {
                val hour = container.userPreferencesRepository.dailyReminderHour.first()
                val minute = container.userPreferencesRepository.dailyReminderMinute.first()
                DailyReminderScheduler.schedule(this@SmartSipApplication, hour, minute)
            }
        }
    }
}
