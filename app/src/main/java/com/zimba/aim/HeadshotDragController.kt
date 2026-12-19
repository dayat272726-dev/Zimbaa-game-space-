package com.zimba.aim

import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class HeadshotDragController(
    private val screenWidth: Int,
    private val screenHeight: Int,
    private val touchObserver: TouchObserver,
    private val injector: AimInjector
) {
    private val handler = Handler(Looper.getMainLooper())
    private var lastDragTime = 0L
    private val minDragInterval = 100L
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Volatile var autoInjectEnabled: Boolean = false

    fun onDetection(target: AimEngine.Target?) {
        if (!autoInjectEnabled) return
        if (!touchObserver.isUserTouching) return

        val now = System.currentTimeMillis()
        if (now - lastDragTime < minDragInterval) return

        // Snap-to-Head 95%:
        // - user sedang drag (isUserTouching = true)
        // - target detected
        // - progress user >= 95% dari start drag ke kepala target
        // → snap sisa 5% terakhir ke kepala, jaminan headshot
        val snap = AimEngine.computeSnap(
            target = target,
            dragStartX = touchObserver.dragStartX,
            dragStartY = touchObserver.dragStartY,
            currentX = touchObserver.lastTouchX,
            currentY = touchObserver.lastTouchY
        ) ?: return

        // Inject snap langsung (tanpa delay — snap harus terjadi saat user masih drag)
        val currentX = touchObserver.lastTouchX
        val currentY = touchObserver.lastTouchY

        scope.launch {
            injector.injectSwipe(
                x1 = currentX,
                y1 = currentY,
                x2 = currentX + snap.first,   // remainingDx
                y2 = currentY + snap.second,  // remainingDy
                durationMs = 30L              // cepat untuk snap
            )
            lastDragTime = System.currentTimeMillis()
        }
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
    }
}
