package com.smartsip.dailygk.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.smartsip.dailygk.R
import java.io.File
import java.io.FileOutputStream

/**
 * Renders the "Share as Card" image for the quiz result screen (spec section 3) as a plain
 * [Canvas] drawing -- no Compose capture pipeline, no network, no bundled stock photography,
 * just the same brand colours and logo already shipped as app resources. Entirely offline:
 * the PNG is written to this app's own cache directory and handed to the share sheet as a
 * content:// URI via the FileProvider declared in AndroidManifest.xml.
 */
object ShareCardRenderer {

    data class CardContent(
        val appTitle: String,
        val tagline: String,
        val quizName: String,
        val difficultyLabel: String?,
        val score: Int,
        val scoreLabel: String,
        val accuracyPercent: Int,
        val accuracyLabel: String,
        val correctCount: Int,
        val totalQuestions: Int,
        val correctLabel: String,
        val xpEarned: Int?,
        val xpLabel: String,
        val achievementMessage: String?,
        val footerLine: String,
    )

    private const val WIDTH = 1080
    private const val HEIGHT = 1350
    private const val MARGIN = 72f

    /** Renders [content] and returns a shareable content:// Uri for the PNG, or null if writing
     *  the file failed (disk full, etc.) -- callers fall back to text-only sharing in that case. */
    fun renderToShareableUri(context: Context, content: CardContent): Uri? {
        val bitmap = runCatching { draw(context, content) }.getOrNull() ?: return null
        return runCatching { saveAndGetUri(context, bitmap) }.getOrNull()
    }

    private fun draw(context: Context, c: CardContent): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val colorBg = ContextCompat.getColor(context, R.color.primary_indigo)
        val colorPanel = ContextCompat.getColor(context, R.color.light_card)
        val colorPrimaryText = ContextCompat.getColor(context, R.color.primary_light_text)
        val colorMutedText = ContextCompat.getColor(context, R.color.secondary_light_text)
        val colorAccent = ContextCompat.getColor(context, R.color.accent_amber)
        val colorSuccess = ContextCompat.getColor(context, R.color.success_green)
        val colorWhite = ContextCompat.getColor(context, R.color.white)

        canvas.drawColor(colorBg)

        val panel = RectF(MARGIN, 220f, WIDTH - MARGIN, HEIGHT - MARGIN)
        val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorPanel }
        canvas.drawRoundRect(panel, 56f, 56f, panelPaint)

        // ---- header: logo mark + app name, drawn outside the white panel on the indigo field ----
        ResourcesCompat.getDrawable(context.resources, R.drawable.ic_logo_symbol, context.theme)?.let { logo ->
            val size = 120
            logo.setBounds(WIDTH / 2 - size / 2, 40, WIDTH / 2 + size / 2, 40 + size)
            logo.draw(canvas)
        }

        val titlePaint = textPaint(colorWhite, 44f, bold = true)
        canvas.drawText(c.appTitle, WIDTH / 2f, 200f, titlePaint)

        var y = 300f
        val quizLine = if (c.difficultyLabel != null) "${c.quizName} \u2022 ${c.difficultyLabel}" else c.quizName
        canvas.drawText(quizLine, WIDTH / 2f, y, textPaint(colorMutedText, 32f))
        y += 110f

        // ---- big score ----
        canvas.drawText("${c.score}", WIDTH / 2f, y, textPaint(colorPrimaryText, 150f, bold = true))
        y += 60f
        canvas.drawText(c.scoreLabel, WIDTH / 2f, y, textPaint(colorMutedText, 30f))
        y += 100f

        // ---- stat row: accuracy / correct / xp ----
        val stats = buildList {
            add(Triple("${c.accuracyPercent}%", c.accuracyLabel, colorSuccess))
            add(Triple("${c.correctCount}/${c.totalQuestions}", c.correctLabel, colorPrimaryText))
            if (c.xpEarned != null) add(Triple("+${c.xpEarned}", c.xpLabel, colorAccent))
        }
        val slot = (WIDTH - 2 * MARGIN) / stats.size
        stats.forEachIndexed { i, (value, label, color) ->
            val cx = MARGIN + slot * i + slot / 2f
            canvas.drawText(value, cx, y, textPaint(color, 46f, bold = true))
            canvas.drawText(label, cx, y + 44f, textPaint(colorMutedText, 24f))
        }
        y += 140f

        c.achievementMessage?.let { msg ->
            val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ContextCompat.getColor(context, R.color.light_background); strokeWidth = 2f }
            canvas.drawLine(MARGIN + 40, y, WIDTH - MARGIN - 40, y, divider)
            y += 70f
            drawCenteredWrapped(canvas, msg, WIDTH / 2f, y, WIDTH - 2 * (MARGIN + 60), textPaint(colorAccent, 32f, bold = true))
        }

        canvas.drawText(c.footerLine, WIDTH / 2f, HEIGHT - MARGIN - 20f, textPaint(colorMutedText, 26f))

        return bitmap
    }

    private fun textPaint(color: Int, size: Float, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    /** Minimal manual word-wrap for the one line of free-form text this card ever shows (an
     *  achievement/completion message) -- not a general rich-text layout engine. */
    private fun drawCenteredWrapped(canvas: Canvas, text: String, cx: Float, startY: Float, maxWidth: Float, paint: Paint) {
        val words = text.split(" ")
        var line = StringBuilder()
        var y = startY
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                canvas.drawText(line.toString(), cx, y, paint)
                line = StringBuilder(word)
                y += paint.textSize * 1.25f
            } else {
                line = StringBuilder(candidate)
            }
        }
        if (line.isNotEmpty()) canvas.drawText(line.toString(), cx, y, paint)
    }

    private fun saveAndGetUri(context: Context, bitmap: Bitmap): Uri {
        val dir = File(context.cacheDir, "share_cards").apply { mkdirs() }
        // Old cards are small (<200KB) and few; still, don't let them accumulate forever.
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach { it.delete() }
        val file = File(dir, "smartsip_result_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}
