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
    private val minDragInterval = 250L
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun onDetection(target: AimEngine.Target?) {
        if (!touchObserver.isUserTouching) return

        val now = System.currentTimeMillis()
        if (now - lastDragTime < minDragInterval) return

        val correction = AimEngine.computeDrag(
            target, screenWidth / 2f, screenHeight / 2f
        ) ?: return

        handler.postDelayed({
            if (!touchObserver.isUserTouching) return@postDelayed
            scope.launch {
                injector.injectSwipe(
                    correction.fromX, correction.fromY,
                    correction.toX, correction.toY,
                    correction.durationMs)
                lastDragTime = System.currentTimeMillis()
            }
        }, correction.delayBeforeMs)
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        scope.cancel()
    }
}
