package com.tvbridge.launcher.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import com.tvbridge.launcher.data.CursorSize

/**
 * Hardware-accelerated Canvas cursor rendered inside TYPE_ACCESSIBILITY_OVERLAY.
 * Features a high-contrast neon ring for 10-foot TV legibility, scroll-mode indicator,
 * and click/long-press pulse animations.
 */
class CursorOverlayView(context: Context) : View(context) {

    var cursorX: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    var cursorY: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    var cursorSize: CursorSize = CursorSize.MEDIUM
        set(value) {
            field = value
            invalidate()
        }

    var isScrollMode: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    var isCursorVisible: Boolean = false
        set(value) {
            field = value
            visibility = if (value) VISIBLE else INVISIBLE
            invalidate()
        }

    private var pulseStartMs: Long = 0L
    private var pulseDurationMs: Long = 320L
    private var pulseColor: Int = Color.parseColor("#00E5FF")

    private val neonRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#00E5FF")
    }

    private val outerHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.argb(95, 0, 229, 255)
    }

    private val arrowFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.WHITE
    }

    private val arrowStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#080E1A")
    }

    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val scrollDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#FFB300")
    }

    private val arrowPath = Path()

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        isClickable = false
        isFocusable = false
    }

    fun triggerClickPulse(isLongPress: Boolean = false) {
        pulseStartMs = System.currentTimeMillis()
        pulseDurationMs = if (isLongPress) 600L else 280L
        pulseColor = if (isLongPress) {
            Color.parseColor("#7C4DFF")
        } else {
            Color.parseColor("#00E5FF")
        }
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!isCursorVisible) return

        val scale = cursorSize.scaleFactor
        val baseRingColor = if (isScrollMode) Color.parseColor("#FFB300") else Color.parseColor("#00E5FF")
        val baseHaloColor = if (isScrollMode) {
            Color.argb(110, 255, 179, 0)
        } else {
            Color.argb(105, 0, 229, 255)
        }

        // 1. Tap / Long-Press Ripple Animation
        val elapsed = System.currentTimeMillis() - pulseStartMs
        if (pulseStartMs > 0L && elapsed in 0..pulseDurationMs) {
            val t = elapsed.toFloat() / pulseDurationMs.toFloat()
            val eased = 1f - (1f - t) * (1f - t)
            val radius = (18f + eased * 44f) * scale
            val alpha = ((1f - t) * 220f).toInt().coerceIn(0, 255)
            ripplePaint.color = Color.argb(
                alpha,
                Color.red(pulseColor),
                Color.green(pulseColor),
                Color.blue(pulseColor)
            )
            ripplePaint.strokeWidth = (4.5f - t * 2.5f) * scale
            canvas.drawCircle(cursorX, cursorY, radius, ripplePaint)
            postInvalidateOnAnimation()
        }

        // 2. High-contrast neon targeting ring anchored at exact hotspot (cursorX, cursorY)
        outerHaloPaint.color = baseHaloColor
        outerHaloPaint.strokeWidth = 7f * scale
        canvas.drawCircle(cursorX, cursorY, 17f * scale, outerHaloPaint)

        neonRingPaint.color = baseRingColor
        neonRingPaint.strokeWidth = 3f * scale
        canvas.drawCircle(cursorX, cursorY, 16f * scale, neonRingPaint)

        // 3. Crisp arrow pointer whose tip sits right at (cursorX, cursorY)
        arrowPath.reset()
        arrowPath.moveTo(cursorX, cursorY)
        arrowPath.lineTo(cursorX, cursorY + 28f * scale)
        arrowPath.lineTo(cursorX + 8.5f * scale, cursorY + 21.5f * scale)
        arrowPath.lineTo(cursorX + 14.5f * scale, cursorY + 32f * scale)
        arrowPath.lineTo(cursorX + 19.5f * scale, cursorY + 29.5f * scale)
        arrowPath.lineTo(cursorX + 13.5f * scale, cursorY + 19f * scale)
        arrowPath.lineTo(cursorX + 23f * scale, cursorY + 18.5f * scale)
        arrowPath.close()

        arrowStrokePaint.strokeWidth = 3.2f * scale
        canvas.drawPath(arrowPath, arrowStrokePaint)
        canvas.drawPath(arrowPath, arrowFillPaint)

        // 4. Hotspot precision dot / scroll arrows badge
        if (isScrollMode) {
            val offset = 27f * scale
            val r = 3.5f * scale
            canvas.drawCircle(cursorX, cursorY - offset, r, scrollDotPaint)
            canvas.drawCircle(cursorX, cursorY + offset, r, scrollDotPaint)
            canvas.drawCircle(cursorX - offset, cursorY, r, scrollDotPaint)
            canvas.drawCircle(cursorX + offset, cursorY, r, scrollDotPaint)
        } else {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = baseRingColor
            }
            canvas.drawCircle(cursorX, cursorY, 2.8f * scale, dotPaint)
        }
    }
}
