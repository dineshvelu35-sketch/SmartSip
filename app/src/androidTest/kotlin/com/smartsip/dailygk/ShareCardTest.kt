package com.smartsip.dailygk

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.activity.compose.setContent
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.smartsip.dailygk.data.model.Language
import com.smartsip.dailygk.util.AppLinks
import com.smartsip.dailygk.util.ShareCardRenderer
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/** The "Share as Card" image: nothing may spill out of the white panel, in any language. */
@RunWith(AndroidJUnit4::class)
class ShareCardTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    @get:Rule val chain: RuleChain = RuleChain.outerRule(PrefsRule()).around(compose).around(FailureScreenshotRule())

    private fun card(lang: Language): Bitmap {
        val s = { id: Int -> TestSupport.str(lang, id) }
        val content = ShareCardRenderer.CardContent(
            appTitle = s(R.string.app_full_title), tagline = s(R.string.app_tagline),
            quizName = s(R.string.quiz_mode_topic), difficultyLabel = s(R.string.difficulty_easy),
            score = 80, scoreLabel = s(R.string.quiz_result_score),
            accuracyPercent = 45, accuracyLabel = s(R.string.quiz_result_accuracy),
            correctCount = 9, totalQuestions = 20, correctLabel = s(R.string.quiz_result_correct),
            xpEarned = 90, xpLabel = s(R.string.quiz_result_xp_earned_label),
            achievementMessage = s(R.string.share_message_keep_trying),
            footerLine = TestSupport.str(lang, R.string.share_get_app_line, AppLinks.getAppUrl),
        )
        val uri = ShareCardRenderer.renderToShareableUri(TestSupport.app, content)!!
        return TestSupport.app.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it) }
    }

    @Test fun textStaysInsideThePanel() {
        for (lang in Language.entries) {
            val bmp = card(lang)
            val indigo = TestSupport.app.getColor(R.color.primary_indigo)
            // Left and right of the white panel there must be nothing but the indigo field.
            val margin = 72
            for (y in 0 until bmp.height step 3) for (x in listOf(4, margin - 8, bmp.width - margin + 8, bmp.width - 5)) {
                val p = bmp.getPixel(x, y)
                val diff = Math.abs(Color.red(p) - Color.red(indigo)) + Math.abs(Color.green(p) - Color.green(indigo)) +
                    Math.abs(Color.blue(p) - Color.blue(indigo))
                assertTrue("${lang.code}: something drawn outside the panel at ($x, $y)", diff < 30)
            }
            // No empty half-card: the image is cut to its content.
            assertTrue("${lang.code}: card is ${bmp.height}px tall", bmp.height in 800..1600)
            show(bmp)
            Screens.capture("09_share_card_${lang.code}")
        }
    }

    private fun show(bmp: Bitmap) {
        compose.runOnUiThread {
            compose.activity.setContent {
                Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black), contentScale = ContentScale.Fit)
            }
        }
        compose.waitForIdle()
        Thread.sleep(500)
    }
}
