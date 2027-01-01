package com.kshitiz.samachar24.util

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.text.Html
import android.text.Spanned
import kotlin.math.abs

object TextUtils {
    private val monogramPalette = intArrayOf(
        Color.parseColor("#C62828"),
        Color.parseColor("#1565C0"),
        Color.parseColor("#2E7D32"),
        Color.parseColor("#6A1B9A"),
        Color.parseColor("#EF6C00"),
        Color.parseColor("#00838F"),
        Color.parseColor("#AD1457"),
        Color.parseColor("#4527A0")
    )

    private val imageTag = Regex("<img\\b[^>]*>", RegexOption.IGNORE_CASE)

    /** Images are dropped, since a TextView would show each one as an empty box. */
    fun parseHtml(html: String): Spanned {
        return Html.fromHtml(html.replace(imageTag, ""), Html.FROM_HTML_MODE_LEGACY)
    }

    fun estimateReadingTime(text: String, useNepali: Boolean): String {
        val words = text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        val minutes = (words / 180).coerceAtLeast(1)
        return if (useNepali) {
            val nepaliDigits = charArrayOf('०', '१', '२', '३', '४', '५', '६', '७', '८', '९')
            val localized = minutes.toString().map { ch ->
                if (ch in '0'..'9') nepaliDigits[ch - '0'] else ch
            }.joinToString("")
            "$localized मिनेट पढाइ"
        } else {
            "$minutes min read"
        }
    }

    fun localizedCategory(category: String, useNepali: Boolean): String {
        if (!useNepali) return category
        return when (category) {
            "Business" -> "अर्थ"
            "Sports" -> "खेलकुद"
            "Tech" -> "प्रविधि"
            "Health" -> "स्वास्थ्य"
            "English" -> "English"
            else -> ""
        }
    }

    fun createMonogramDrawable(sourceName: String?): Drawable {
        val safeName = sourceName?.trim().orEmpty().ifEmpty { "S" }
        val letter = safeName.first().uppercaseChar().toString()
        val bgColor = monogramPalette[abs(safeName.hashCode()) % monogramPalette.size]
        return object : Drawable() {
            private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
            private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
            }

            override fun draw(canvas: Canvas) {
                val b = bounds
                val radius = minOf(b.width(), b.height()) / 2f
                canvas.drawCircle(b.exactCenterX(), b.exactCenterY(), radius, bgPaint)
                textPaint.textSize = radius * 1.15f
                val textY = b.exactCenterY() - (textPaint.descent() + textPaint.ascent()) / 2f
                canvas.drawText(letter, b.exactCenterX(), textY, textPaint)
            }

            override fun setAlpha(alpha: Int) {
                bgPaint.alpha = alpha
                textPaint.alpha = alpha
            }

            override fun setColorFilter(colorFilter: ColorFilter?) {
                bgPaint.colorFilter = colorFilter
                textPaint.colorFilter = colorFilter
            }

            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }
}
