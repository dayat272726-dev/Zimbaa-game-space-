package com.zimba.tools

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager

/**
 * Separate touch-passthrough overlay rendering a crisp neon-green "+" crosshair
 * at the exact center of the screen.
 */
class CrosshairOverlay(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var crosshairView: View? = null

    var isShowing: Boolean = false
        private set

    fun show() {
        if (crosshairView != null) return
        val density = context.resources.displayMetrics.density
        val boxSizePx = (44 * density).toInt()

        val view = object : View(context) {
            private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(120, 0, 200, 83)
                strokeWidth = 4.5f * density
                strokeCap = Paint.Cap.ROUND
            }
            private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#69F0AE")
                strokeWidth = 2.0f * density
                strokeCap = Paint.Cap.ROUND
            }
            private val centerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#00C853")
                style = Paint.Style.FILL
            }

            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                val cx = width / 2f
                val cy = height / 2f
                val arm = 12f * density
                val gap = 3.5f * density

                // Outer glow lines
                canvas.drawLine(cx - arm, cy, cx - gap, cy, glowPaint)
                canvas.drawLine(cx + gap, cy, cx + arm, cy, glowPaint)
                canvas.drawLine(cx, cy - arm, cx, cy - gap, glowPaint)
                canvas.drawLine(cx, cy + gap, cx, cy + arm, glowPaint)

                // Sharp neon green "+" lines
                canvas.drawLine(cx - arm, cy, cx - gap, cy, corePaint)
                canvas.drawLine(cx + gap, cy, cx + arm, cy, corePaint)
                canvas.drawLine(cx, cy - arm, cx, cy - gap, corePaint)
                canvas.drawLine(cx, cy + gap, cx, cy + arm, corePaint)

                // Tiny center dot
                canvas.drawCircle(cx, cy, 1.5f * density, centerDotPaint)
            }
        }

        val params = WindowManager.LayoutParams(
            boxSizePx,
            boxSizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        try {
            windowManager.addView(view, params)
            crosshairView = view
            isShowing = true
        } catch (_: Throwable) {
            crosshairView = null
            isShowing = false
        }
    }

    fun hide() {
        crosshairView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Throwable) {
            }
        }
        crosshairView = null
        isShowing = false
    }
}
