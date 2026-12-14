package com.smartsip.dailygk

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.smartsip.dailygk.data.model.AppThemeMode
import com.smartsip.dailygk.data.model.Language
import kotlinx.coroutines.runBlocking
import org.junit.rules.ExternalResource
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.io.File
import java.util.Locale

/** Shared helpers for emulator smoke tests. All text lookups go through localized resources, so tests run in every language. */
object TestSupport {
    val app: SmartSipApplication get() = ApplicationProvider.getApplicationContext()
    val container get() = app.container

    fun str(lang: Language, resId: Int, vararg args: Any): String {
        val cfg = android.content.res.Configuration(app.resources.configuration)
        cfg.setLocale(Locale.forLanguageTag(lang.code))
        return app.createConfigurationContext(cfg).getString(resId, *args)
    }

    /** Puts preferences into a known state (onboarding done) before launching the activity. */
    fun configure(lang: Language = Language.ENGLISH, theme: AppThemeMode = AppThemeMode.LIGHT, onboardingDone: Boolean = true) = runBlocking {
        val p = container.userPreferencesRepository
        p.setLanguage(lang); p.setThemeMode(theme); p.setOnboardingComplete(onboardingDone)
        container.databaseSeeder.seedIfNeeded()
    }


    fun ComposeTestRule.clickableText(text: String): SemanticsNodeInteraction = onNode(hasText(text) and hasClickAction())

    /** Like waitUntil, but tolerates the window before the first composition exists. */
    fun ComposeTestRule.waitUntilSafe(timeoutMs: Long = 20_000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            val ok = try { condition() } catch (e: IllegalStateException) { false }
            if (ok) return
            Thread.sleep(200)
        }
        val tree = try { onRoot().printToString(maxDepth = 6) } catch (e: Throwable) { "no semantics tree: ${e.message}" }
        throw AssertionError("Condition not met within ${timeoutMs}ms. UI tree:\n" + tree.take(2500))
    }

    fun ComposeTestRule.waitForText(text: String, timeoutMs: Long = 20_000) {
        waitUntilSafe(timeoutMs) { onAllNodesWithTextSafe(text) }
    }

    private fun ComposeTestRule.onAllNodesWithTextSafe(text: String): Boolean =
        onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    fun ComposeTestRule.tab(lang: Language, resId: Int) {
        val label = str(lang, resId)
        waitForText(label)
        clickableText(label).performClick()
        waitForIdle()
    }
}

object Screens {
    private const val DIR = "/data/local/tmp/smartsip_screens"
    private fun shell(cmd: String) {
        val pfd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(cmd)
        android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }   // blocks until the command ends
    }
    /** Shell-side screencap: the files survive the app being uninstalled when connectedAndroidTest finishes. */
    fun capture(name: String) { shell("mkdir -p $DIR"); shell("screencap -p $DIR/$name.png") }
}

/** On failure: saves a screenshot where CI can `adb pull` it (logcat is collected by the workflow). */
class FailureScreenshotRule : TestWatcher() {
    override fun failed(e: Throwable?, description: Description) {
        runCatching { Screens.capture("FAIL_${description.className.substringAfterLast('.')}_${description.methodName}") }
    }
}

/** Sets preferences BEFORE the activity under test is launched (use as the outer rule of a RuleChain). */
class PrefsRule(private val onboardingDone: Boolean = true) : ExternalResource() {
    override fun before() {
        // The system permission dialog (Android 13+) would take window focus from the activity under test.
        // Denied-permission behaviour is covered separately in AppSmokeTest (sendTest without permission).
        runCatching {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(TestSupport.app.packageName, "android.permission.POST_NOTIFICATIONS")
        }
        TestSupport.configure(Language.ENGLISH, AppThemeMode.LIGHT, onboardingDone)
    }
}
