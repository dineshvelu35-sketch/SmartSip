package com.smartsip.dailygk.notifications

import com.smartsip.dailygk.util.localizedFor
import com.smartsip.dailygk.ui.components.textFor
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.smartsip.dailygk.MainActivity
import com.smartsip.dailygk.R
import com.smartsip.dailygk.SmartSipApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

const val NOTIFICATION_CHANNEL_DAILY = "daily_gk_channel"
const val NOTIFICATION_CHANNEL_OTHER = "other_reminders_channel"
private const val NOTIFICATION_ID_DAILY = 2001

/**
 * Fires once a day (scheduled by [DailyReminderScheduler]) to show today's GK fact as a
 * notification, then reschedules itself for the following day — AlarmManager one-shot alarms
 * do not repeat on their own. Uses [goAsync] because reading today's fact needs a (brief)
 * coroutine hop to Room, and a plain [BroadcastReceiver] is normally killed the instant
 * [onReceive] returns.
 */
class DailyReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        ensureChannels(context)

        val pendingResult = goAsync()
        val app = context.applicationContext as SmartSipApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val alreadySent = app.container.userDataRepository.hasNotifiedToday()
                if (!alreadySent) {
                    val lang = app.container.userPreferencesRepository.language.first()
                    val fact = app.container.contentRepository.getTodaysDailyFact()
                    postNotification(context.localizedFor(lang), factText = fact?.textFor(lang))
                    app.container.userDataRepository.logNotificationSentToday()
                }
            } finally {
                // Re-read the stored time to reschedule tomorrow's alarm (one-shot alarms don't repeat).
                val h = app.container.userPreferencesRepository.dailyReminderHour.first()
                val m = app.container.userPreferencesRepository.dailyReminderMinute.first()
                DailyReminderScheduler.schedule(context, h, m)
                pendingResult.finish()
            }
        }
    }

    private fun postNotification(context: Context, factText: String?) {
        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context, 0, contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val body = factText?.let { context.getString(R.string.notification_daily_body, it) }
            ?: context.getString(R.string.notification_daily_fallback_body)

        val notification = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_DAILY)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_daily_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return // user denied notification permission; nothing we can do here
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID_DAILY, notification)
    }

    companion object {
        /** Settings > "Send test notification". Uses the same channel so it proves the real path works. */
        fun sendTest(context: Context, language: com.smartsip.dailygk.data.model.Language) {
            ensureChannels(context)
            val loc = context.localizedFor(language)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            val pi = PendingIntent.getActivity(
                context, 1, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val n = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_DAILY)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(loc.getString(R.string.notification_test_title))
                .setContentText(loc.getString(R.string.notification_test_body))
                .setAutoCancel(true).setContentIntent(pi).build()
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(NOTIFICATION_ID_DAILY + 1, n)
        }

        fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(
                NotificationChannel(
                    NOTIFICATION_CHANNEL_DAILY,
                    context.getString(R.string.notification_channel_daily_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply { description = context.getString(R.string.notification_channel_daily_desc) }
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    NOTIFICATION_CHANNEL_OTHER,
                    context.getString(R.string.notification_channel_other_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply { description = context.getString(R.string.notification_channel_other_desc) }
            )
        }
    }
}
