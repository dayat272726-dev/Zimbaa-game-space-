package com.zimba.aim

import android.content.Context
import android.graphics.PixelFormat
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

class TouchObserver(private val context: Context) {

    private var overlayView: View? = null
    private var windowManager: WindowManager? = null

    @Volatile var isUserTouching: Boolean = false
    @Volatile var lastTouchX: Float = 0f
    @Volatile var lastTouchY: Float = 0f
    @Volatile var lastTouchTime: Long = 0L

    // Snap-to-Head: titik mulai drag (hanya di-set pada ACTION_DOWN, bukan POINTER_DOWN)
    @Volatile var dragStartX: Float = 0f
    @Volatile var dragStartY: Float = 0f

    fun start() {
        if (overlayView != null) return
        windowManager = context.getSystemService(
            Context.WINDOW_SERVICE) as WindowManager

        val view = object : View(context) {
            override fun onTouchEvent(event: MotionEvent): Boolean {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        isUserTouching = true
                        lastTouchX = event.rawX
                        lastTouchY = event.rawY
                        lastTouchTime = System.currentTimeMillis()
                        // Snap: catat titik awal drag
                        dragStartX = event.rawX
                        dragStartY = event.rawY
                    }
                    MotionEvent.ACTION_POINTER_DOWN -> {
                        // Multi-touch: user masih menyentuh layar, tapi drag start
                        // tetap dari jari pertama (jangan update dragStartX/Y)
                        isUserTouching = true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        lastTouchX = event.rawX
                        lastTouchY = event.rawY
                        lastTouchTime = System.currentTimeMillis()
                    }
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_CANCEL -> {
                        isUserTouching = false
                    }
                }
                return false
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSPARENT
        )
        overlayView = view
        try {
            windowManager?.addView(view, params)
        } catch (e: Exception) {
            overlayView = null
        }
    }

    fun stop() {
        overlayView?.let {
            try { windowManager?.removeView(it) } catch (_: Exception) {}
        }
        overlayView = null
        isUserTouching = false
    }
}
