package com.zimba.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import com.zimba.data.Macro
import com.zimba.data.MacroEvent
import com.zimba.data.MacroEventType
import com.zimba.data.MacroRepository
import com.zimba.data.TouchSettingsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.max

data class TrajectoryPoint(
    val x: Float,
    val y: Float,
    val timeMs: Long,
    val pressure: Float
)

/**
 * AccessibilityService powering Zimba's Auto Drag correction, custom Macro gesture
 * playback, and Sensitivity-scaled gesture dispatch across any foreground game.
 */
class ZimbaTouchService : AccessibilityService() {

    companion object {
        @Volatile
        private var instance: ZimbaTouchService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _lastGestureStatus = MutableStateFlow("Idle")
        val lastGestureStatus: StateFlow<String> = _lastGestureStatus.asStateFlow()

        private val _activeMacroId = MutableStateFlow<Long?>(null)
        val activeMacroId: StateFlow<Long?> = _activeMacroId.asStateFlow()

        fun getInstance(): ZimbaTouchService? = instance
        fun isRunning(): Boolean = instance != null && _isConnected.value

        /**
         * Static entry point used by AimInjector to dispatch a swipe correction
         * without needing a direct service reference.
         */
        fun injectSwipe(
            x1: Float,
            y1: Float,
            x2: Float,
            y2: Float,
            duration: Long = 50L
        ): Boolean {
            val svc = instance ?: return false
            return svc.dispatchSwipeSync(x1, y1, x2, y2, duration)
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var macroJob: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        TouchSettingsManager.init(this)
        MacroRepository.initAndSeedIfEmpty(this)
        _isConnected.value = true
        _lastGestureStatus.value = "Accessibility Engine Ready"
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally lightweight; gesture playback and touch correction are event-driven
    }

    override fun onInterrupt() {
        macroJob?.cancel()
        _activeMacroId.value = null
        _lastGestureStatus.value = "Interrupted"
    }

    override fun onDestroy() {
        super.onDestroy()
        macroJob?.cancel()
        serviceScope.cancel()
        _isConnected.value = false
        _activeMacroId.value = null
        if (instance === this) {
            instance = null
        }
    }

    fun dispatchTap(
        x: Float,
        y: Float,
        durationMs: Long = 35L,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val metrics = resources.displayMetrics
        val cx = x.coerceIn(1f, metrics.widthPixels.toFloat() - 1f)
        val cy = y.coerceIn(1f, metrics.heightPixels.toFloat() - 1f)
        val path = Path().apply { moveTo(cx, cy) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(15L, 2000L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGestureInternal(gesture, onComplete)
    }

    fun dispatchSwipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long = 50L,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val metrics = resources.displayMetrics
        val maxW = metrics.widthPixels.toFloat() - 1f
        val maxH = metrics.heightPixels.toFloat() - 1f
        val sx = startX.coerceIn(1f, maxW)
        val sy = startY.coerceIn(1f, maxH)
        val ex = endX.coerceIn(1f, maxW)
        val ey = endY.coerceIn(1f, maxH)

        val path = Path().apply {
            moveTo(sx, sy)
            lineTo(ex, ey)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(15L, 5000L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        dispatchGestureInternal(gesture, onComplete)
    }

    /**
     * Synchronous swipe dispatch — returns immediately whether the gesture was accepted.
     * Used by AimInjector via the static `injectSwipe` entry point.
     */
    internal fun dispatchSwipeSync(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long
    ): Boolean {
        val metrics = resources.displayMetrics
        val maxW = metrics.widthPixels.toFloat() - 1f
        val maxH = metrics.heightPixels.toFloat() - 1f
        val sx = startX.coerceIn(1f, maxW)
        val sy = startY.coerceIn(1f, maxH)
        val ex = endX.coerceIn(1f, maxW)
        val ey = endY.coerceIn(1f, maxH)

        val path = Path().apply {
            moveTo(sx, sy)
            lineTo(ex, ey)
        }
        val stroke = GestureDescription.StrokeDescription(
            path, 0L, durationMs.coerceIn(15L, 5000L)
        )
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return try {
            dispatchGesture(gesture, null, mainHandler)
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Dispatches a gesture scaled by Sensitivity settings (X/Y scale, pointer speed,
     * acceleration curve, and optional touch delay).
     */
    fun dispatchScaledDrag(
        trajectory: List<TrajectoryPoint>,
        onFinished: (() -> Unit)? = null
    ) {
        if (trajectory.size < 2) {
            trajectory.firstOrNull()?.let { pt ->
                dispatchTap(pt.x, pt.y) { onFinished?.invoke() }
            } ?: onFinished?.invoke()
            return
        }

        val settings = TouchSettingsManager.current
        val first = trajectory.first()
        val last = trajectory.last()
        val durationMs = (last.timeMs - first.timeMs).coerceIn(16L, 2000L)
        val rawDx = last.x - first.x
        val rawDy = last.y - first.y

        val accelMultiplier = if (settings.touchAcceleration) {
            val speedPxPerMs = (kotlin.math.hypot(rawDx.toDouble(), rawDy.toDouble()) / durationMs).toFloat()
            (1.0f + (speedPxPerMs * 0.18f)).coerceIn(1.0f, 1.85f)
        } else {
            1.0f
        }

        val scaledDx = rawDx * settings.axisXScale * settings.pointerSpeed * accelMultiplier
        val scaledDy = rawDy * settings.axisYScale * settings.pointerSpeed * accelMultiplier

        val maxDist = settings.autodragMaxDistance.toFloat()
        val clampedDx = scaledDx.coerceIn(-maxDist, maxDist)
        val clampedDy = scaledDy.coerceIn(-maxDist, maxDist)

        serviceScope.launch {
            if (settings.touchDelayMs > 0) {
                delay(settings.touchDelayMs.toLong())
            }
            dispatchSwipe(
                startX = first.x,
                startY = first.y,
                endX = first.x + clampedDx,
                endY = first.y + clampedDy,
                durationMs = durationMs.coerceIn(20L, 450L)
            ) {
                onFinished?.invoke()
            }
        }
    }

    /**
     * Applies Auto Drag overshoot damping and tilt straightening after an upward drag
     * (`totalDy < -50 px` within `< 300 ms`).
     */
    fun applyAutoDragCorrection(
        totalDx: Float,
        totalDy: Float,
        durationMs: Long,
        anchorX: Float? = null,
        anchorY: Float? = null
    ) {
        val settings = TouchSettingsManager.current
        if (!settings.autodragEnabled) return

        val metrics = resources.displayMetrics
        val centerX = anchorX ?: (metrics.widthPixels * 0.5f)
        val centerY = anchorY ?: (metrics.heightPixels * 0.5f)

        val damping = settings.autodragDamping
        val strengthFactor = settings.autodragStrength / 100f
        val straighten = settings.autodragStraighten / 100f
        val maxDist = settings.autodragMaxDistance.toFloat()

        val safeDuration = durationMs.coerceAtLeast(1L)
        val velocityY = totalDy / safeDuration
        val threshold = 0.5f
        val overshootScore = max(0f, abs(velocityY) - threshold)

        // Vertical overshoot correction on fast upward drag
        if (totalDy < -50f && safeDuration < 300L && overshootScore > 0f) {
            val overshoot = overshootScore * damping * 100f * strengthFactor.coerceAtLeast(0.2f)
            val correctionY = overshoot.coerceIn(8f, minOf(200f, maxDist))
            dispatchSwipe(
                startX = centerX,
                startY = centerY,
                endX = centerX,
                endY = centerY + correctionY,
                durationMs = 50L
            )
            _lastGestureStatus.value = "AutoDrag Y-Comp: +${correctionY.toInt()}px"
        }

        // Horizontal straighten module when tilted (|dx| / |dy| > 0.2)
        val tilt = abs(totalDx) / abs(totalDy).coerceAtLeast(1f)
        if (tilt > 0.2f && straighten > 0f) {
            val correctionX = (totalDx * straighten * strengthFactor.coerceAtLeast(0.25f))
                .coerceIn(-120f, 120f)
            if (abs(correctionX) >= 3f) {
                mainHandler.postDelayed({
                    dispatchSwipe(
                        startX = centerX,
                        startY = centerY,
                        endX = centerX - correctionX,
                        endY = centerY,
                        durationMs = 50L
                    )
                }, 55L)
                _lastGestureStatus.value = "AutoDrag Straighten: ${correctionX.toInt()}px"
            }
        }
    }

    /**
     * Executes a Room Macro & its ordered MacroEvents sequentially via AccessibilityService.
     */
    fun executeMacro(macro: Macro, events: List<MacroEvent>) {
        if (_activeMacroId.value == macro.id && macroJob?.isActive == true) {
            cancelActiveMacro()
            return
        }
        macroJob?.cancel()
        if (events.isEmpty()) {
            _lastGestureStatus.value = "Macro '${macro.name}' has no steps"
            return
        }

        val iterations = if (macro.loop) macro.maxIterations.coerceIn(1, 50) else 1
        val metrics = resources.displayMetrics
        val screenW = metrics.widthPixels.toFloat()
        val screenH = metrics.heightPixels.toFloat()

        macroJob = serviceScope.launch {
            _activeMacroId.value = macro.id
            _lastGestureStatus.value = "Running Macro: ${macro.name}"
            try {
                for (iter in 0 until iterations) {
                    if (!isActive) break
                    for (ev in events.sortedBy { it.order }) {
                        if (!isActive) break
                        if (ev.delayBeforeMs > 0L) {
                            delay(ev.delayBeforeMs)
                        }
                        when (ev.type) {
                            MacroEventType.DELAY -> {
                                delay(ev.durationMs.coerceIn(10L, 5000L))
                            }
                            MacroEventType.TAP -> {
                                val px = resolveCoord(ev.x1, screenW)
                                val py = resolveCoord(ev.y1, screenH)
                                dispatchTapAwait(px, py, ev.durationMs)
                            }
                            MacroEventType.SWIPE -> {
                                val sx = resolveCoord(ev.x1, screenW)
                                val sy = resolveCoord(ev.y1, screenH)
                                val ex = resolveCoord(ev.x2, screenW)
                                val ey = resolveCoord(ev.y2, screenH)
                                dispatchSwipeAwait(sx, sy, ex, ey, ev.durationMs)
                            }
                        }
                    }
                }
                _lastGestureStatus.value = "Macro '${macro.name}' finished"
            } finally {
                _activeMacroId.value = null
            }
        }
    }

    fun cancelActiveMacro() {
        macroJob?.cancel()
        macroJob = null
        _activeMacroId.value = null
        _lastGestureStatus.value = "Macro stopped"
    }

    private fun resolveCoord(value: Float, dimensionPx: Float): Float {
        return if (value in 0f..1.05f) value * dimensionPx else value
    }

    private suspend fun dispatchTapAwait(x: Float, y: Float, durationMs: Long): Boolean =
        suspendCancellableCoroutine { cont ->
            dispatchTap(x, y, durationMs) { ok ->
                if (cont.isActive) cont.resume(ok)
            }
        }

    private suspend fun dispatchSwipeAwait(
        sx: Float,
        sy: Float,
        ex: Float,
        ey: Float,
        durationMs: Long
    ): Boolean = suspendCancellableCoroutine { cont ->
        dispatchSwipe(sx, sy, ex, ey, durationMs) { ok ->
            if (cont.isActive) cont.resume(ok)
        }
    }

    private fun dispatchGestureInternal(
        gesture: GestureDescription,
        onComplete: ((Boolean) -> Unit)?
    ) {
        try {
            val accepted = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        onComplete?.invoke(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        onComplete?.invoke(false)
                    }
                },
                mainHandler
            )
            if (!accepted) {
                onComplete?.invoke(false)
            }
        } catch (_: Throwable) {
            onComplete?.invoke(false)
        }
    }
}
