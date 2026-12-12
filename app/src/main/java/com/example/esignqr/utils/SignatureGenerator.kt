package com.example.esignqr.utils

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.min

object SignatureGenerator {

    /**
     * Generates a transparent ARGB_8888 PNG bitmap containing a stylized handwritten
     * signature derived from the user's full name along with a sweeping curved underline.
     */
    fun generateTransparentSignature(
        fullName: String,
        inkColor: Int = Color.parseColor("#0F172A"),
        width: Int = 960,
        height: Int = 420
    ): Bitmap {
        val cleanName = fullName.trim().ifEmpty { "Tanda Tangan" }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT)

        // Create expressive italic serif/script typeface look
        val baseTypeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            typeface = baseTypeface
            textSkewX = -0.34f
            letterSpacing = 0.03f
            style = Paint.Style.FILL
        }

        // Fit text size gracefully within canvas bounds
        var textSize = 148f
        val maxTextWidth = width * 0.78f
        textPaint.textSize = textSize
        while (textPaint.measureText(cleanName) > maxTextWidth && textSize > 48f) {
            textSize -= 4f
            textPaint.textSize = textSize
        }

        val textWidth = textPaint.measureText(cleanName)
        val startX = (width - textWidth) / 2f
        val baselineY = height * 0.56f

        // Subtle slight rotation for organic handwriting slant (-2.5 degrees)
        canvas.save()
        canvas.rotate(-2.2f, width / 2f, baselineY)

        // Draw primary handwritten name
        canvas.drawText(cleanName, startX, baselineY, textPaint)

        // Subtle second pass for organic pen ink weight
        val penEdgePaint = Paint(textPaint).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
            alpha = 190
        }
        canvas.drawText(cleanName, startX + 0.8f, baselineY + 0.5f, penEdgePaint)

        // Draw decorative initial loop flourish seeded by name hash
        val seed = abs(cleanName.hashCode())
        val flourishPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = min(5.5f, textSize * 0.042f)
            alpha = 225
        }

        val initialLoop = Path().apply {
            val fx = startX - 18f
            val fy = baselineY - textSize * 0.35f
            moveTo(fx - 12f, fy + 26f)
            cubicTo(
                fx - 34f, fy - 24f,
                fx + 28f, fy - 42f,
                fx + 14f, fy + 8f
            )
        }
        canvas.drawPath(initialLoop, flourishPaint)

        // Draw sweeping curved underline stroke beneath the name
        val underlineStartX = startX - 24f
        val underlineEndX = startX + textWidth + 32f
        val underlineY = baselineY + textSize * 0.22f
        val curveDip = 22f + (seed % 14)

        val mainStrokePath = Path().apply {
            moveTo(underlineStartX, underlineY + 6f)
            cubicTo(
                underlineStartX + (underlineEndX - underlineStartX) * 0.28f,
                underlineY - curveDip * 0.45f,
                underlineStartX + (underlineEndX - underlineStartX) * 0.65f,
                underlineY + curveDip * 0.35f,
                underlineEndX,
                underlineY - 14f
            )
        }

        val underlineMainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = 6.5f
        }
        canvas.drawPath(mainStrokePath, underlineMainPaint)

        // Tapered return accent stroke
        val returnStrokePath = Path().apply {
            val midStart = underlineStartX + (underlineEndX - underlineStartX) * 0.18f
            val midEnd = underlineStartX + (underlineEndX - underlineStartX) * 0.72f
            moveTo(midEnd, underlineY + 10f)
            quadTo(
                (midStart + midEnd) / 2f,
                underlineY + 24f,
                midStart,
                underlineY + 14f
            )
        }
        val returnPaint = Paint(underlineMainPaint).apply {
            strokeWidth = 3.2f
            alpha = 205
        }
        canvas.drawPath(returnStrokePath, returnPaint)

        canvas.restore()
        return bitmap
    }
}
