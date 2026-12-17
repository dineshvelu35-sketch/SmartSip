package com.smartsip.dailygk.util

/** One entry in Settings > Explore More Apps. [playStoreUrl] must be a real, verified Play Store
 *  listing, never a guessed or constructed one. */
data class SiblingApp(val name: String, val playStoreUrl: String)

/**
 * Other apps published by the same company (Super Apps for India) on Google Play, shown under
 * Settings > Explore More Apps. Each listing below was checked live on Google Play on
 * 17 Dec 2026 (app name and developer "Super Apps for India" confirmed on the store page).
 *
 * To add an app after it goes live, add one line. The Settings row hides itself if this list
 * is ever empty.
 */
val SiblingApps: List<SiblingApp> = listOf(
    SiblingApp("Thirukural - Tamil & English", "https://play.google.com/store/apps/details?id=com.timepassapps.kural"),
    SiblingApp("Hanuman Chalisa Big Text", "https://play.google.com/store/apps/details?id=com.timepassapps.hanumanchalisa"),
    SiblingApp("கந்த சஷ்டி கவசம் - பொருளுடன்", "https://play.google.com/store/apps/details?id=com.timepassapps.kavasam"),
)
