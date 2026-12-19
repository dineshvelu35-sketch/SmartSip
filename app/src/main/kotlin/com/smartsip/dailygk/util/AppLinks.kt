package com.smartsip.dailygk.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.smartsip.dailygk.R

object AppLinks {
    // Latest APK from CI. Opening this downloads the app directly.
    const val APK_DOWNLOAD_URL = "https://github.com/dineshvelu35-sketch/SmartSip/releases/download/debug-latest/SmartSip-debug.apk"

    // Set once SmartSip is live on Play, e.g. "https://play.google.com/store/apps/details?id=com.smartsip.dailygk".
    val PLAY_STORE_URL: String? = null

    val getAppUrl: String get() = PLAY_STORE_URL ?: APK_DOWNLOAD_URL

    private const val DEVELOPER = "Super Apps for India"
    const val DEVELOPER_PAGE_URL = "https://play.google.com/store/apps/developer?id=Super+Apps+for+India"

    /** Our apps on Google Play: the Play Store app if installed, else the browser. */
    fun openDeveloperPage(context: Context) {
        val attempts = listOf(
            Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=pub:\"$DEVELOPER\"")),
            Intent(Intent.ACTION_VIEW, Uri.parse(DEVELOPER_PAGE_URL)),
        )
        for (intent in attempts) {
            try {
                context.startActivity(intent)
                return
            } catch (e: ActivityNotFoundException) {
                // no Play Store; try the browser
            }
        }
        Toast.makeText(context, context.getString(R.string.common_not_available_offline), Toast.LENGTH_LONG).show()
    }
}
