package com.smartsip.dailygk.util

/**
 * Single-configuration-value switch for "where should sharing / Refer a Friend point people"
 * (spec section 7): before SmartSip is on Google Play, every outbound link uses the real,
 * already-public GitHub release; the day it goes live on Play, set [PLAY_STORE_URL] below and
 * every caller of [getAppUrl] switches over automatically -- no other file needs to change.
 */
object AppLinks {
    /** Real, already-published CI release: every push to `main` re-publishes the latest signed
     *  debug APK under this exact tag (see .github/workflows/android.yml and README.md). */
    const val GITHUB_RELEASE_URL = "https://github.com/dineshvelu35-sketch/smartsip/releases/tag/debug-latest"

    /** Set this to the real listing the day SmartSip is published, e.g.
     *  "https://play.google.com/store/apps/details?id=com.smartsip.dailygk". Left null (and
     *  therefore ignored) until then. */
    val PLAY_STORE_URL: String? = null

    /** The link "Refer a Friend" and "Share result" should hand out right now. */
    val getAppUrl: String get() = PLAY_STORE_URL ?: GITHUB_RELEASE_URL
}
