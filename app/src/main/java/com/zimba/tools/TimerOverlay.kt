package com.zimba.tools

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class TimerState(
    val isVisible: Boolean = false,
    val isRunning: Boolean = false,
    val elapsedSeconds: Long = 0L
) {
    val formatted: String
        get() {
            val mins = elapsedSeconds / 60
            val secs = elapsedSeconds % 60
            return String.format(Locale.US, "%02d:%02d", mins, secs)
        }
}

/**
 * Separate lightweight green monospace overlay showing an active in-game timer.
 */
class TimerOverlay(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var timerTextView: TextView? = null

    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (_state.value.isRunning) {
                val next = _state.value.elapsedSeconds + 1L
                _state.value = _state.value.copy(elapsedSeconds = next)
                timerTextView?.text = _state.value.formatted
                handler.postDelayed(this, 1000L)
            }
        }
    }

    fun startOrResume() {
        ensureVisible()
        if (!_state.value.isRunning) {
            _state.value = _state.value.copy(isRunning = true)
            handler.removeCallbacks(tickRunnable)
            handler.postDelayed(tickRunnable, 1000L)
        }
    }

    fun pause() {
        _state.value = _state.value.copy(isRunning = false)
        handler.removeCallbacks(tickRunnable)
    }

    fun reset() {
        handler.removeCallbacks(tickRunnable)
        _state.value = _state.value.copy(isRunning = false, elapsedSeconds = 0L)
        timerTextView?.text = "00:00"
    }

    fun hide() {
        pause()
        timerTextView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Throwable) {
            }
        }
        timerTextView = null
        _state.value = _state.value.copy(isVisible = false)
    }

    private fun ensureVisible() {
        if (timerTextView != null) return
        val density = context.resources.displayMetrics.density
        val padH = (12 * density).toInt()
        val padV = (5 * density).toInt()

        val bg = GradientDrawable().apply {
            setColor(Color.argb(190, 12, 18, 12))
            setStroke((1.5f * density).toInt(), Color.parseColor("#00C853"))
            cornerRadius = 14 * density
        }

        val tv = TextView(context).apply {
            text = _state.value.formatted
            setTextColor(Color.parseColor("#69F0AE"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.MONOSPACE
            background = bg
            setPadding(padH, padV, padH, padV)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (28 * density).toInt()
        }

        try {
            windowManager.addView(tv, params)
            timerTextView = tv
            _state.value = _state.value.copy(isVisible = true)
        } catch (_: Throwable) {
            timerTextView = null
        }
    }
}
