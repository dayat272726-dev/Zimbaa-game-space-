package com.zimba.service

import android.content.Context
import com.zimba.data.Macro
import com.zimba.data.MacroEvent
import com.zimba.data.MacroEventType
import com.zimba.data.TouchSettingsManager
import com.zimba.shizuku.ShizukuHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

/**
 * Unified gesture dispatcher:
 * - Uses ZimbaTouchService (AccessibilityService) when enabled for zero-latency injection.
 * - Falls back seamlessly to Shizuku `input tap/swipe` + optional silent Accessibility
 *   activation via Shizuku when Shizuku is connected, so users never have to manually
 *   configure Accessibility Settings when Shizuku is active.
 */
object TouchGestureDispatcher {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var shizukuMacroJob: Job? = null

    fun isReady(): Boolean = ZimbaTouchService.isRunning() || ShizukuHelper.isActive()

    /**
     * Attempts to enable ZimbaTouchService silently using Shizuku WRITE_SECURE_SETTINGS
     * so users connected to Shizuku don't have to manually visit Accessibility Settings.
     */
    suspend fun ensureTouchEngineViaShizuku(context: Context): Boolean {
        if (ZimbaTouchService.isRunning()) return true
        if (!ShizukuHelper.isActive()) return false

        val component = "${context.packageName}/${ZimbaTouchService::class.java.name}"
        val current = ShizukuHelper.exec("settings get secure enabled_accessibility_services").stdout.trim()
        if (current.contains(component)) {
            ShizukuHelper.exec("settings put secure accessibility_enabled 1")
            return true
        }
        val nextValue = if (current.isBlank() || current == "null") {
            component
        } else {
            "$current:$component"
        }
        val res = ShizukuHelper.exec(
            "settings put secure enabled_accessibility_services \"$nextValue\" && settings put secure accessibility_enabled 1"
        )
        return res.isSuccess
    }

    fun executeMacro(context: Context, macro: Macro, events: List<MacroEvent>) {
        val acc = ZimbaTouchService.getInstance()
        if (acc != null) {
            acc.executeMacro(macro, events)
            return
        }

        if (!ShizukuHelper.isActive()) return
        shizukuMacroJob?.cancel()
        if (events.isEmpty()) return

        val metrics = context.resources.displayMetrics
        val screenW = metrics.widthPixels.toFloat()
        val screenH = metrics.heightPixels.toFloat()
        val iterations = if (macro.loop) macro.maxIterations.coerceIn(1, 50) else 1

        shizukuMacroJob = scope.launch {
            for (iter in 0 until iterations) {
                if (!isActive) break
                for (ev in events.sortedBy { it.order }) {
                    if (!isActive) break
                    if (ev.delayBeforeMs > 0L) delay(ev.delayBeforeMs)
                    when (ev.type) {
                        MacroEventType.DELAY -> delay(ev.durationMs.coerceIn(10L, 5000L))
                        MacroEventType.TAP -> {
                            val px = resolveCoord(ev.x1, screenW).toInt()
                            val py = resolveCoord(ev.y1, screenH).toInt()
                            ShizukuHelper.exec("input tap $px $py")
                        }
                        MacroEventType.SWIPE -> {
                            val sx = resolveCoord(ev.x1, screenW).toInt()
                            val sy = resolveCoord(ev.y1, screenH).toInt()
                            val ex = resolveCoord(ev.x2, screenW).toInt()
                            val ey = resolveCoord(ev.y2, screenH).toInt()
                            val dur = ev.durationMs.coerceIn(25L, 3000L)
                            ShizukuHelper.exec("input swipe $sx $sy $ex $ey $dur")
                        }
                    }
                }
            }
        }
    }

    fun applyAutoDragCorrection(
        context: Context,
        totalDx: Float,
        totalDy: Float,
        durationMs: Long,
        anchorX: Float? = null,
        anchorY: Float? = null
    ) {
        val acc = ZimbaTouchService.getInstance()
        if (acc != null) {
            acc.applyAutoDragCorrection(totalDx, totalDy, durationMs, anchorX, anchorY)
            return
        }

        if (!ShizukuHelper.isActive()) return
        val settings = TouchSettingsManager.current
        if (!settings.autodragEnabled) return

        val metrics = context.resources.displayMetrics
        val centerX = (anchorX ?: (metrics.widthPixels * 0.5f)).toInt()
        val centerY = (anchorY ?: (metrics.heightPixels * 0.5f)).toInt()
        val safeDuration = durationMs.coerceAtLeast(1L)
        val velocityY = totalDy / safeDuration
        val overshootScore = max(0f, abs(velocityY) - 0.5f)
        val strengthFactor = settings.autodragStrength / 100f

        scope.launch {
            if (totalDy < -50f && safeDuration < 300L && overshootScore > 0f) {
                val overshoot = overshootScore * settings.autodragDamping * 100f * strengthFactor.coerceAtLeast(0.2f)
                val correctionY = overshoot.coerceIn(8f, minOf(200f, settings.autodragMaxDistance.toFloat())).toInt()
                ShizukuHelper.exec("input swipe $centerX $centerY $centerX ${centerY + correctionY} 50")
            }
            val tilt = abs(totalDx) / abs(totalDy).coerceAtLeast(1f)
            val straighten = settings.autodragStraighten / 100f
            if (tilt > 0.2f && straighten > 0f) {
                val correctionX = (totalDx * straighten * strengthFactor.coerceAtLeast(0.25f))
                    .coerceIn(-120f, 120f).toInt()
                if (abs(correctionX) >= 3) {
                    ShizukuHelper.exec("input swipe $centerX $centerY ${centerX - correctionX} $centerY 50")
                }
            }
        }
    }

    /**
     * Applies Android pointer_speed (-7..7) via Shizuku when Sensitivity is saved.
     */
    suspend fun syncPointerSpeedViaShizuku() {
        if (!ShizukuHelper.isActive()) return
        val settings = TouchSettingsManager.current
        val mapped = if (settings.sensitivityEnabled) {
            ((settings.pointerSpeed - 1.0f) * 7f).toInt().coerceIn(-7, 7)
        } else {
            0
        }
        ShizukuHelper.exec("settings put system pointer_speed $mapped")
    }

    private fun resolveCoord(value: Float, dimensionPx: Float): Float {
        return if (value in 0f..1.05f) value * dimensionPx else value
    }
}
