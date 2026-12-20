package com.example.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View

/**
 * Custom Canvas-drawn optical targeting crosshair used inside the system
 * `TYPE_ACCESSIBILITY_OVERLAY` window. Matches ChronoTap's dark cyan/amber/emerald palette.
 */
class ReticleOverlayView(context: Context) : View(context) {

    enum class VisualState {
        UNLOCKED,
        LOCKED,
        ARMED,
        FIRING,
    }

    var visualState: VisualState = VisualState.UNLOCKED
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private val density = context.resources.displayMetrics.density
    private fun dp(value: Float): Float = value * density

    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val outerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.2f)
    }
    private val innerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.4f)
        color = Color.argb(220, 255, 255, 255)
    }
    private val armPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.2f)
        strokeCap = Paint.Cap.ROUND
    }
    private val indexPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2.8f)
        strokeCap = Paint.Cap.ROUND
        color = COLOR_AMBER
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val coreWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f

        val primaryColor = when (visualState) {
            VisualState.UNLOCKED -> COLOR_CYAN
            VisualState.LOCKED -> COLOR_EMERALD
            VisualState.ARMED -> COLOR_AMBER
            VisualState.FIRING -> COLOR_EMERALD
        }

        val alphaScale = when (visualState) {
            VisualState.LOCKED -> 185
            VisualState.ARMED -> 215
            else -> 255
        }

        haloPaint.color = Color.argb(
            if (visualState == VisualState.FIRING) 95 else 42,
            Color.red(primaryColor),
            Color.green(primaryColor),
            Color.blue(primaryColor),
        )
        outerRingPaint.color = primaryColor
        outerRingPaint.alpha = alphaScale
        armPaint.color = primaryColor
        armPaint.alpha = alphaScale
        dotPaint.color = primaryColor
        dotPaint.alpha = alphaScale
        innerRingPaint.alpha = if (visualState == VisualState.LOCKED) 150 else 220

        val outerR = dp(30f)
        val innerR = dp(13f)
        val armGap = dp(6f)
        val armLen = dp(42f)

        // Soft background fill so the reticle remains readable on bright white or dark apps
        canvas.drawCircle(cx, cy, outerR + dp(4f), haloPaint)
        canvas.drawCircle(cx, cy, outerR, outerRingPaint)
        canvas.drawCircle(cx, cy, innerR, innerRingPaint)

        // 4 cardinal crosshair arms
        canvas.drawLine(cx - armLen, cy, cx - armGap, cy, armPaint)
        canvas.drawLine(cx + armGap, cy, cx + armLen, cy, armPaint)
        canvas.drawLine(cx, cy - armLen, cx, cy - armGap, armPaint)
        canvas.drawLine(cx, cy + armGap, cx, cy + armLen, armPaint)

        // 12-o-clock amber calibration tick
        canvas.drawLine(cx, cy - outerR + dp(1.5f), cx, cy - innerR - dp(3f), indexPaint)

        // Exact center tap pinpoint
        canvas.drawCircle(cx, cy, dp(3.5f), dotPaint)
        canvas.drawCircle(cx, cy, dp(1.5f), coreWhitePaint)
    }

    companion object {
        private val COLOR_CYAN = Color.parseColor("#00E5FF")
        private val COLOR_EMERALD = Color.parseColor("#00E676")
        private val COLOR_AMBER = Color.parseColor("#FFB300")
    }
}
