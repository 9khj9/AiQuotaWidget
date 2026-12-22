package com.example.aiquotawidget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.ContextCompat

object RingBitmapRenderer {
    private const val WARNING_THRESHOLD = 85

    fun render(
        context: Context,
        agent: AgentQuota,
        sizePx: Int = 220
    ): Bitmap {
        val clamped = agent.usagePercent.coerceIn(0, 100)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val strokeWidth = sizePx * 0.115f
        val inset = strokeWidth / 2f + sizePx * 0.04f
        val arcRect = RectF(inset, inset, sizePx - inset, sizePx - inset)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = ContextCompat.getColor(context, R.color.track_color)
        }
        canvas.drawOval(arcRect, trackPaint)

        val fillColorRes = if (clamped >= WARNING_THRESHOLD) {
            R.color.accent_warning
        } else {
            agent.colorRes
        }

        if (clamped > 0) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                strokeCap = Paint.Cap.ROUND
                color = ContextCompat.getColor(context, fillColorRes)
            }
            val sweepAngle = 360f * (clamped / 100f)
            canvas.drawArc(arcRect, -90f, sweepAngle, false, fillPaint)
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, R.color.text_primary)
            textSize = sizePx * 0.24f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val label = "$clamped%"
        val textY = sizePx / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(label, sizePx / 2f, textY, textPaint)

        return bitmap
    }
}
