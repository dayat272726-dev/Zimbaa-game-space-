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

    // Auto Drag (koreksi overshoot)
    @Volatile var fovRadius: Float = 300f
    @Volatile var snapCeiling: Float = 180f
    @Volatile var reactionDelayMs: Long = 80L
    @Volatile var headRatio: Float = 0.7f
    @Volatile var minConfidence: Float = 0.5f

    // Snap-to-Head (95% jaminan headshot)
    @Volatile var snapThreshold: Float = 0.95f   // 95% progress = snap
    @Volatile var snapMinDistance: Float = 5f    // minimal jarak untuk snap
    @Volatile var snapConfidence: Float = 0.7f   // minimal confidence model

    // === Auto Drag: koreksi overshoot ===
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

    // === Snap-to-Head: 95% jaminan headshot ===
    // Return: Pair(remainingDx, remainingDy) kalau perlu snap, null kalau tidak
    fun computeSnap(
        target: Target?,
        dragStartX: Float,
        dragStartY: Float,
        currentX: Float,
        currentY: Float
    ): Pair<Float, Float>? {
        if (target == null || target.confidence < snapConfidence) return null

        // Total jarak dari titik start drag ke kepala target
        val totalDx = target.headX - dragStartX
        val totalDy = target.headY - dragStartY
        val totalDist = sqrt(totalDx * totalDx + totalDy * totalDy)
        if (totalDist < snapMinDistance) return null

        // Seberapa jauh user sudah drag (progress)
        val movedDx = currentX - dragStartX
        val movedDy = currentY - dragStartY
        val movedDist = sqrt(movedDx * movedDx + movedDy * movedDy)

        // Progress < 95%: belum snap, tunggu user selesai drag sendiri
        if (movedDist / totalDist < snapThreshold) return null

        // Sisa jarak ke kepala
        val remainDx = target.headX - currentX
        val remainDy = target.headY - currentY
        val remainDist = sqrt(remainDx * remainDx + remainDy * remainDy)
        if (remainDist < snapMinDistance) return null  // sudah di kepala

        return remainDx to remainDy
    }
}
