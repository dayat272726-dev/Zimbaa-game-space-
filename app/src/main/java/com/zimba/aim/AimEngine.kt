package com.zimba.aim

import kotlin.math.abs
import kotlin.math.sqrt

object AimEngine {

    data class Target(
        val headX: Float, val headY: Float,
        val bodyX: Float, val bodyY: Float,
        val confidence: Float
    )

    data class DragCorrection(
        val fromX: Float, val fromY: Float,
        val toX: Float, val toY: Float,
        val durationMs: Long,
        val delayBeforeMs: Long
    )

    @Volatile var fovRadius: Float = 300f
    @Volatile var snapCeiling: Float = 180f
    @Volatile var reactionDelayMs: Long = 80L
    @Volatile var headRatio: Float = 0.7f
    @Volatile var minConfidence: Float = 0.5f

    fun computeDrag(
        target: Target?,
        centerX: Float,
        centerY: Float,
        rng: java.util.Random = java.util.Random()
    ): DragCorrection? {
        if (target == null || target.confidence < minConfidence)
            return null

        val useHead = rng.nextFloat() < headRatio
        val aimX = if (useHead) target.headX else target.bodyX
        val aimY = if (useHead) target.headY else target.bodyY

        val dx = aimX - centerX
        val dy = aimY - centerY

        if (sqrt(dx * dx + dy * dy) > fovRadius) return null

        val clampDx = dx.coerceIn(-snapCeiling, snapCeiling)
        val clampDy = dy.coerceIn(-snapCeiling, snapCeiling)

        if (abs(clampDx) < 5f && abs(clampDy) < 5f) return null

        return DragCorrection(
            fromX = centerX, fromY = centerY,
            toX = centerX + clampDx, toY = centerY + clampDy,
            durationMs = 50L, delayBeforeMs = reactionDelayMs)
    }
}
