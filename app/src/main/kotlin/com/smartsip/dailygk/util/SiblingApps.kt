package com.smartsip.dailygk.util

/** One entry in Settings > Explore More Apps. [playStoreUrl] must be a real, verified Play Store
 *  listing -- never a guessed or constructed one. */
data class SiblingApp(val name: String, val playStoreUrl: String)

/**
 * Other apps from this developer to list under Settings > Explore More Apps (spec section 8).
 *
 * Deliberately EMPTY: this repo (dineshvelu35-sketch/smartsip) has no confirmed Google Play
 * developer listing of its own yet, so there is no verified link to show. The spec is explicit
 * that an unverified or invented link must not appear here ("do not invent developer IDs or
 * application links... if publication links are not yet configured, hide unavailable entries"),
 * and SettingsScreen / ExploreMoreAppsScreen both already do that: the whole feature hides itself
 * automatically while this list is empty.
 *
 * To add a real app once it's published, add one line here -- nothing else needs to change:
 *   SiblingApp("App Name", "https://play.google.com/store/apps/details?id=com.example.app"),
 */
val SiblingApps: List<SiblingApp> = emptyList()
