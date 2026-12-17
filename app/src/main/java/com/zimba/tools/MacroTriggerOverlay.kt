package com.zimba.tools

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import com.zimba.data.Macro
import com.zimba.data.MacroRepository
import com.zimba.service.TouchGestureDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Manages floating Macro trigger buttons (T1, T2, ...) over the game screen.
 * Supports both live execution via ZimbaTouchService and drag-to-place target positioning.
 */
class MacroTriggerOverlay(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val activeViews = mutableMapOf<Long, Pair<TextView, WindowManager.LayoutParams>>()
    private var targetBannerView: TextView? = null

    fun syncMacros(
        macros: List<Macro>,
        overlayVisible: Boolean,
        placementMode: Boolean,
        onExitPlacementMode: () -> Unit
    ) {
        if (!overlayVisible && !placementMode) {
            hideAll()
            return
        }

        val visibleMacros = if (placementMode) {
            macros
        } else {
            macros.filter { it.isEnabled }
        }

        val keepIds = visibleMacros.map { it.id }.toSet()
        val toRemove = activeViews.keys.filter { it !in keepIds }
        toRemove.forEach { id ->
            activeViews.remove(id)?.let { (view, _) ->
                try {
                    windowManager.removeView(view)
                } catch (_: Throwable) {
                }
            }
        }

        visibleMacros.forEach { macro ->
            upsertTriggerButton(macro, placementMode)
        }

        if (placementMode) {
            showTargetBanner(onExitPlacementMode)
        } else {
            hideTargetBanner()
        }
    }

    fun hideAll() {
        activeViews.values.forEach { (view, _) ->
            try {
                windowManager.removeView(view)
            } catch (_: Throwable) {
            }
        }
        activeViews.clear()
        hideTargetBanner()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun upsertTriggerButton(macro: Macro, placementMode: Boolean) {
        val metrics = context.resources.displayMetrics
        val density = metrics.density
        val sizePx = (macro.buttonSizeDp.coerceIn(36, 84) * density).toInt()
        val alphaVal = macro.buttonAlpha.coerceIn(0.2f, 1.0f)

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.argb((alphaVal * 195).toInt(), 12, 22, 14))
            setStroke(
                (2f * density).toInt(),
                if (placementMode) Color.parseColor("#69F0AE") else Color.parseColor("#00C853")
            )
        }

        val existing = activeViews[macro.id]
        if (existing != null) {
            val (tv, params) = existing
            tv.text = macro.triggerKey
            tv.background = bg
            tv.alpha = alphaVal
            params.width = sizePx
            params.height = sizePx
            try {
                windowManager.updateViewLayout(tv, params)
            } catch (_: Throwable) {
            }
            attachTouchBehavior(tv, params, macro, placementMode)
            return
        }

        val tv = TextView(context).apply {
            text = macro.triggerKey
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#69F0AE"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.MONOSPACE
            background = bg
            alpha = alphaVal
        }

        val px = ((metrics.widthPixels * macro.triggerX) - sizePx / 2f).toInt()
            .coerceIn(0, (metrics.widthPixels - sizePx).coerceAtLeast(0))
        val py = ((metrics.heightPixels * macro.triggerY) - sizePx / 2f).toInt()
            .coerceIn(0, (metrics.heightPixels - sizePx).coerceAtLeast(0))

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = px
            y = py
        }

        attachTouchBehavior(tv, params, macro, placementMode)

        try {
            windowManager.addView(tv, params)
            activeViews[macro.id] = tv to params
        } catch (_: Throwable) {
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachTouchBehavior(
        tv: TextView,
        params: WindowManager.LayoutParams,
        macro: Macro,
        placementMode: Boolean
    ) {
        val metrics = context.resources.displayMetrics
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var dragged = false

        tv.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    dragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (placementMode || abs(dx) > 10 || abs(dy) > 10) {
                        dragged = true
                        params.x = (startX + dx).coerceIn(0, (metrics.widthPixels - params.width).coerceAtLeast(0))
                        params.y = (startY + dy).coerceIn(0, (metrics.heightPixels - params.height).coerceAtLeast(0))
                        try {
                            windowManager.updateViewLayout(view, params)
                        } catch (_: Throwable) {
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (dragged) {
                        val normX = (params.x + params.width / 2f) / metrics.widthPixels.toFloat()
                        val normY = (params.y + params.height / 2f) / metrics.heightPixels.toFloat()
                        scope.launch(Dispatchers.IO) {
                            MacroRepository.updateMacro(
                                context,
                                macro.copy(triggerX = normX.coerceIn(0.05f, 0.95f), triggerY = normY.coerceIn(0.05f, 0.95f))
                            )
                        }
                    } else if (!placementMode) {
                        scope.launch(Dispatchers.IO) {
                            val events = MacroRepository.getEventsForMacro(context, macro.id)
                            TouchGestureDispatcher.executeMacro(context, macro, events)
                        }
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun showTargetBanner(onExit: () -> Unit) {
        if (targetBannerView != null) return
        val density = context.resources.displayMetrics.density
        val bg = GradientDrawable().apply {
            setColor(Color.argb(225, 16, 28, 16))
            setStroke((1.5f * density).toInt(), Color.parseColor("#69F0AE"))
            cornerRadius = 18 * density
        }
        val tv = TextView(context).apply {
            text = "Pengaturan Target • Geser T1 lalu ketuk Selesai"
            setTextColor(Color.parseColor("#69F0AE"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.MONOSPACE
            background = bg
            setPadding((14 * density).toInt(), (8 * density).toInt(), (14 * density).toInt(), (8 * density).toInt())
            setOnClickListener { onExit() }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (20 * density).toInt()
        }
        try {
            windowManager.addView(tv, params)
            targetBannerView = tv
        } catch (_: Throwable) {
        }
    }

    private fun hideTargetBanner() {
        targetBannerView?.let { v ->
            try {
                windowManager.removeView(v)
            } catch (_: Throwable) {
            }
        }
        targetBannerView = null
    }
}
