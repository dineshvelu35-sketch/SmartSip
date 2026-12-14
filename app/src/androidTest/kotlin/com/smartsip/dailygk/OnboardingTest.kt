package com.smartsip.dailygk

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.smartsip.dailygk.TestSupport.waitForText
import com.smartsip.dailygk.data.model.Language
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val chain: RuleChain = RuleChain.outerRule(PrefsRule(onboardingDone = false)).around(compose).around(FailureScreenshotRule())

    @Test fun freshInstallShowsOnboarding() {
        compose.waitForText(TestSupport.str(Language.ENGLISH, R.string.onboarding_get_started))
    }
}
