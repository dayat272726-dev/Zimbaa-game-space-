package com.zimba.service

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.zimba.data.TouchSettings
import com.zimba.data.TouchSettingsManager
import kotlin.math.abs

/**
 * Transparent TYPE_APPLICATION_OVERLAY observer & configurable Drag Area overlay.
 *
 * Observes user touch trajectories (ACTION_DOWN -> MOVE -> UP) inside the configured
 * Drag Area when Sensitivity or Auto Drag is active AND ZimbaTouchService is enabled.
 * Also supports an interactive Drag Area editor ("Area Drag: Atur posisi & ukuran area respons").
 */
class TouchInputFilter(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var sensorView: DragSensorView? = null
    private var sensorParams: WindowManager.LayoutParams? = null

    private var isEditorMode: Boolean = false
    private var isAttached: Boolean = false

    fun syncWithSettings(settings: TouchSettings, editorMode: Boolean = isEditorMode) {
        isEditorMode = editorMode
        val shouldShow = editorMode ||
            ((settings.autodragEnabled || settings.sensitivityEnabled) && ZimbaTouchService.isRunning())

        if (!shouldShow) {
            detach()
            return
        }

        val metrics = context.resources.displayMetrics
        val w = (metrics.widthPixels * settings.dragAreaWidthPct).toInt().coerceAtLeast(140)
        val h = (metrics.heightPixels * settings.dragAreaHeightPct).toInt().coerceAtLeast(140)
        val x = ((metrics.widthPixels * settings.dragAreaXPct) - w / 2f).toInt()
            .coerceIn(0, (metrics.widthPixels - w).coerceAtLeast(0))
        val y = ((metrics.heightPixels * settings.dragAreaYPct) - h / 2f).toInt()
            .coerceIn(0, (metrics.heightPixels - h).coerceAtLeast(0))

        if (!isAttached) {
            attach(x, y, w, h, editorMode)
        } else {
            val view = sensorView ?: return
            val params = sensorParams ?: return
            val wasEditor = view.editorMode
            view.editorMode = editorMode
            // Avoid moving overlay while user is editing or if geometry hasn't changed
            if (!view.isBeingEdited && (wasEditor != editorMode || params.width != w || params.height != h)) {
                params.x = x
                params.y = y
                params.width = w
                params.height = h
                params.flags = buildWindowFlags(editorMode)
                try {
                    windowManager.updateViewLayout(view, params)
                } catch (_: Throwable) {
                }
            }
            view.invalidate()
        }
    }

    fun detach() {
        sensorView?.let { v ->
            try {
                windowManager.removeView(v)
            } catch (_: Throwable) {
            }
        }
        sensorView = null
        sensorParams = null
        isAttached = false
    }

    private fun buildWindowFlags(editorMode: Boolean): Int {
        val base = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        return if (editorMode || ZimbaTouchService.isRunning()) {
            base
        } else {
            base or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attach(x: Int, y: Int, w: Int, h: Int, editorMode: Boolean) {
        if (isAttached) return
        val params = WindowManager.LayoutParams(
            w,
            h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            buildWindowFlags(editorMode),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
        }

        val view = DragSensorView(context).apply {
            this.editorMode = editorMode
        }

        try {
            windowManager.addView(view, params)
            sensorView = view
            sensorParams = params
            isAttached = true
        } catch (_: Throwable) {
            sensorView = null
            sensorParams = null
            isAttached = false
        }
    }

    private inner class DragSensorView(context: Context) : View(context) {

        var editorMode: Boolean = false
        var isBeingEdited: Boolean = false

        private val trajectory = mutableListOf<TrajectoryPoint>()
        private var startRawX = 0f
        private var startRawY = 0f
        private var startParamX = 0
        private var startParamY = 0
        private var startWidth = 0
        private var startHeight = 0
        private var resizingCorner = false

        private val density = resources.displayMetrics.density

        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(42, 0, 200, 83)
            style = Paint.Style.FILL
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#69F0AE")
            style = Paint.Style.STROKE
            strokeWidth = 2f * density
            pathEffect = DashPathEffect(floatArrayOf(12f * density, 8f * density), 0f)
        }
        private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#69F0AE")
            textSize = 11f * density
            typeface = Typeface.MONOSPACE
        }
        private val handlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00C853")
            style = Paint.Style.FILL
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (!editorMode) return
            canvas.drawRoundRect(
                2f,
                2f,
                width - 2f,
                height - 2f,
                14f * density,
                14f * density,
                fillPaint
            )
            canvas.drawRoundRect(
                2f,
                2f,
                width - 2f,
                height - 2f,
                14f * density,
                14f * density,
                borderPaint
            )
            canvas.drawText("AREA DRAG", 10f * density, 18f * density, labelPaint)
            // Bottom-right resize handle
            canvas.drawCircle(width - 12f * density, height - 12f * density, 8f * density, handlePaint)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            val params = sensorParams ?: return false
            if (editorMode) {
                return handleEditorTouch(event, params)
            }
            return handleGameObservationTouch(event)
        }

        private fun handleEditorTouch(event: MotionEvent, params: WindowManager.LayoutParams): Boolean {
            val metrics = resources.displayMetrics
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    isBeingEdited = true
                    startRawX = event.rawX
                    startRawY = event.rawY
                    startParamX = params.x
                    startParamY = params.y
                    startWidth = params.width
                    startHeight = params.height
                    resizingCorner = event.x > width - 36f * density && event.y > height - 36f * density
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - startRawX).toInt()
                    val dy = (event.rawY - startRawY).toInt()
                    if (resizingCorner) {
                        params.width = (startWidth + dx).coerceIn(140, (metrics.widthPixels * 0.8f).toInt())
                        params.height = (startHeight + dy).coerceIn(140, (metrics.heightPixels * 0.8f).toInt())
                    } else {
                        params.x = (startParamX + dx).coerceIn(0, (metrics.widthPixels - params.width).coerceAtLeast(0))
                        params.y = (startParamY + dy).coerceIn(0, (metrics.heightPixels - params.height).coerceAtLeast(0))
                    }
                    try {
                        windowManager.updateViewLayout(this, params)
                    } catch (_: Throwable) {
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isBeingEdited = false
                    val centerXPct = (params.x + params.width / 2f) / metrics.widthPixels.toFloat()
                    val centerYPct = (params.y + params.height / 2f) / metrics.heightPixels.toFloat()
                    val widthPct = params.width / metrics.widthPixels.toFloat()
                    val heightPct = params.height / metrics.heightPixels.toFloat()
                    TouchSettingsManager.updateAsync(context) { cur ->
                        cur.copy(
                            dragAreaXPct = centerXPct,
                            dragAreaYPct = centerYPct,
                            dragAreaWidthPct = widthPct,
                            dragAreaHeightPct = heightPct
                        )
                    }
                    return true
                }
            }
            return false
        }

        private fun handleGameObservationTouch(event: MotionEvent): Boolean {
            val touchService = ZimbaTouchService.getInstance() ?: return false
            val settings = TouchSettingsManager.current

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    trajectory.clear()
                    trajectory.add(
                        TrajectoryPoint(
                            x = event.rawX,
                            y = event.rawY,
                            timeMs = event.eventTime,
                            pressure = event.pressure
                        )
                    )
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    trajectory.add(
                        TrajectoryPoint(
                            x = event.rawX,
                            y = event.rawY,
                            timeMs = event.eventTime,
                            pressure = event.pressure
                        )
                    )
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    trajectory.add(
                        TrajectoryPoint(
                            x = event.rawX,
                            y = event.rawY,
                            timeMs = event.eventTime,
                            pressure = event.pressure
                        )
                    )
                    val snapshot = trajectory.toList()
                    trajectory.clear()

                    if (snapshot.isEmpty()) return true
                    val first = snapshot.first()
                    val last = snapshot.last()
                    val totalDx = last.x - first.x
                    val totalDy = last.y - first.y
                    val durationMs = (last.timeMs - first.timeMs).coerceAtLeast(1L)

                    if (settings.sensitivityEnabled) {
                        touchService.dispatchScaledDrag(snapshot) {
                            if (settings.autodragEnabled && totalDy < -50f && durationMs < 300L) {
                                touchService.applyAutoDragCorrection(
                                    totalDx = totalDx,
                                    totalDy = totalDy,
                                    durationMs = durationMs,
                                    anchorX = last.x,
                                    anchorY = last.y
                                )
                            }
                        }
                    } else if (settings.autodragEnabled && totalDy < -50f && durationMs < 300L) {
                        // Forward primary gesture then apply Auto Drag overshoot/tilt correction
                        touchService.dispatchSwipe(
                            startX = first.x,
                            startY = first.y,
                            endX = last.x,
                            endY = last.y,
                            durationMs = durationMs.coerceIn(20L, 300L)
                        ) {
                            touchService.applyAutoDragCorrection(
                                totalDx = totalDx,
                                totalDy = totalDy,
                                durationMs = durationMs,
                                anchorX = last.x,
                                anchorY = last.y
                            )
                        }
                    } else if (abs(totalDx) < 8f && abs(totalDy) < 8f) {
                        touchService.dispatchTap(last.x, last.y)
                    } else {
                        touchService.dispatchSwipe(first.x, first.y, last.x, last.y, durationMs)
                    }
                    return true
                }
            }
            return false
        }
    }
}
