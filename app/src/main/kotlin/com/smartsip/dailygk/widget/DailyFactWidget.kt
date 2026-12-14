package com.smartsip.dailygk.widget

import com.smartsip.dailygk.util.localizedFor
import com.smartsip.dailygk.ui.components.textFor
import kotlinx.coroutines.flow.first
import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.unit.dp
import androidx.glance.layout.size
import androidx.compose.ui.graphics.Color
import com.smartsip.dailygk.MainActivity
import com.smartsip.dailygk.R

/**
 * Home-screen "Daily Fact" widget (spec section 9). Deliberately minimal (Glance, not a full
 * RemoteViews layout) — a static, no-network, no-image-loading text tile that always has
 * something to show because it reads the same bundled/seeded content Room already has on disk.
 */
class DailyFactWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as com.smartsip.dailygk.SmartSipApplication
        val lang = runCatching { app.container.userPreferencesRepository.language.first() }.getOrDefault(com.smartsip.dailygk.data.model.Language.ENGLISH)
        val fact = runCatching { app.container.contentRepository.getTodaysDailyFact() }.getOrNull()
        val loc = context.localizedFor(lang)
        val factText = fact?.textFor(lang) ?: loc.getString(R.string.notification_daily_fallback_body)

        provideContent {
            Column(
                modifier = androidx.glance.GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(Color(0xFF312E81)))
                    .padding(16.dp)
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                androidx.glance.Image(
                    provider = androidx.glance.ImageProvider(R.drawable.ic_logo_symbol),
                    contentDescription = null,
                    modifier = androidx.glance.GlanceModifier.size(28.dp),
                )
                Text(
                    text = loc.getString(R.string.widget_label),
                    style = TextStyle(color = ColorProvider(Color(0xFFF59E0B)), fontWeight = FontWeight.Bold),
                )
                Text(
                    text = factText,
                    style = TextStyle(color = ColorProvider(Color.White)),
                )
            }
        }
    }
}

/** The actual AppWidgetProvider the manifest declares — Glance requires this thin receiver subclass. */
class DailyFactWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DailyFactWidget()
}
