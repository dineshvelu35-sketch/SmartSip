package com.smartsip.dailygk.util

import android.content.Context
import android.content.res.Configuration
import com.smartsip.dailygk.data.model.Language
import java.util.Locale

/** A Context whose resources resolve in [language] regardless of the device locale (notifications, widget). */
fun Context.localizedFor(language: Language): Context {
    val config = Configuration(resources.configuration)
    config.setLocale(Locale.forLanguageTag(language.code))
    return createConfigurationContext(config)
}
