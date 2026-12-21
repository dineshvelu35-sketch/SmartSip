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
 * Renders the "Share as Card" image for the quiz result screen as a plain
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
    private const val MARGIN = 72f
    private const val PAD = 56f

    /** Renders [content] and returns a shareable content:// Uri for the PNG, or null if writing
     *  the file failed (disk full, etc.) -- callers fall back to text-only sharing in that case. */
    fun renderToShareableUri(context: Context, content: CardContent): Uri? {
        val bitmap = runCatching { draw(context, content) }.getOrNull() ?: return null
        return runCatching { saveAndGetUri(context, bitmap) }.getOrNull()
    }

    /**
     * The card is laid out top to bottom from real font measurements, and the bitmap is cut to
     * the content's height: text never overlaps (the big score used to run into the quiz name),
     * long lines wrap inside the white panel (the download link used to run off it), and there is
     * no empty half-card under short results.
     */
    private fun draw(context: Context, c: CardContent): Bitmap {
        val color = { id: Int -> ContextCompat.getColor(context, id) }
        val muted = color(R.color.secondary_light_text)
        val inner = WIDTH - 2 * (MARGIN + PAD)

        val quizLine = if (c.difficultyLabel != null) "${c.quizName} - ${c.difficultyLabel}" else c.quizName
        val stats = buildList {
            add(Triple("${c.accuracyPercent}%", c.accuracyLabel, color(R.color.success_green)))
            add(Triple("${c.correctCount}/${c.totalQuestions}", c.correctLabel, color(R.color.primary_light_text)))
            if (c.xpEarned != null) add(Triple("+${c.xpEarned}", c.xpLabel, color(R.color.accent_amber)))
        }
        val titlePaint = textPaint(color(R.color.white), 44f, bold = true)
        val quizPaint = textPaint(muted, 32f)
        val scorePaint = textPaint(color(R.color.primary_light_text), 150f, bold = true)
        val labelPaint = textPaint(muted, 30f)
        val statPaint = textPaint(0, 46f, bold = true)
        val statLabelPaint = textPaint(muted, 24f)
        val messagePaint = textPaint(color(R.color.accent_amber), 32f, bold = true)
        val footerPaint = textPaint(muted, 26f)

        val quizLines = wrap(quizLine, quizPaint, inner)
        val messageLines = c.achievementMessage?.let { wrap(it, messagePaint, inner) }.orEmpty()
        val footerLines = wrap(c.footerLine, footerPaint, inner)

        // Heights first, so the bitmap fits the content.
        val logoSize = 120f
        val headerHeight = 40f + logoSize + 20f + lineHeight(titlePaint) + 36f
        var panelHeight = PAD + quizLines.size * lineHeight(quizPaint) + 20f + lineHeight(scorePaint) +
            lineHeight(labelPaint) + 48f + lineHeight(statPaint) + 8f + lineHeight(statLabelPaint) + 48f
        if (messageLines.isNotEmpty()) panelHeight += 2f + 40f + messageLines.size * lineHeight(messagePaint) + 40f
        panelHeight += footerLines.size * lineHeight(footerPaint) + PAD
        val height = (headerHeight + panelHeight + MARGIN).toInt()

        val bitmap = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(color(R.color.primary_indigo))
        val cx = WIDTH / 2f

        // Header on the indigo field: logo tile and app name.
        ResourcesCompat.getDrawable(context.resources, R.drawable.ic_logo_symbol, context.theme)?.let { logo ->
            logo.setBounds((cx - logoSize / 2).toInt(), 40, (cx + logoSize / 2).toInt(), (40 + logoSize).toInt())
            logo.draw(canvas)
        }
        var y = 40f + logoSize + 20f
        y = drawLine(canvas, c.appTitle, cx, y, titlePaint)

        val panel = RectF(MARGIN, headerHeight, WIDTH - MARGIN, headerHeight + panelHeight)
        canvas.drawRoundRect(panel, 56f, 56f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color(R.color.light_card) })

        y = panel.top + PAD
        quizLines.forEach { y = drawLine(canvas, it, cx, y, quizPaint) }
        y += 20f
        y = drawLine(canvas, "${c.score}", cx, y, scorePaint)
        y = drawLine(canvas, c.scoreLabel, cx, y, labelPaint)
        y += 48f

        val slot = (WIDTH - 2 * MARGIN) / stats.size
        val statTop = y
        stats.forEachIndexed { i, (value, label, valueColor) ->
            val x = MARGIN + slot * i + slot / 2f
            statPaint.color = valueColor
            val below = drawLine(canvas, value, x, statTop, statPaint) + 8f
            y = drawLine(canvas, label, x, below, statLabelPaint)
        }
        y += 48f

        if (messageLines.isNotEmpty()) {
            val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color(R.color.light_background); strokeWidth = 2f }
            canvas.drawLine(MARGIN + 40, y, WIDTH - MARGIN - 40, y, divider)
            y += 2f + 40f
            messageLines.forEach { y = drawLine(canvas, it, cx, y, messagePaint) }
            y += 40f
        }
        footerLines.forEach { y = drawLine(canvas, it, cx, y, footerPaint) }
        return bitmap
    }

    private fun textPaint(color: Int, size: Float, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun lineHeight(paint: Paint): Float = paint.fontMetrics.let { it.descent - it.ascent }

    /** Draws one line whose top edge is at [top]; returns the y just below it. */
    private fun drawLine(canvas: Canvas, text: String, cx: Float, top: Float, paint: Paint): Float {
        canvas.drawText(text, cx, top - paint.fontMetrics.ascent, paint)
        return top + lineHeight(paint)
    }

    /**
     * Word wrap to [maxWidth]. A word too long for a line on its own (a web address) is broken
     * after a "/" where possible, otherwise wherever it has to be.
     */
    private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        val lines = mutableListOf<String>()
        var line = ""
        fun fits(s: String) = paint.measureText(s) <= maxWidth
        for (word in text.split(" ")) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (fits(candidate)) { line = candidate; continue }
            if (line.isNotEmpty()) { lines += line; line = "" }
            var rest = word
            while (!fits(rest)) {
                var cut = rest.length - 1
                while (cut > 1 && !fits(rest.substring(0, cut))) cut--
                val slash = rest.lastIndexOf('/', cut - 1)
                if (slash > cut / 2) cut = slash + 1
                lines += rest.substring(0, cut)
                rest = rest.substring(cut)
            }
            line = rest
        }
        if (line.isNotEmpty()) lines += line
        return lines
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
