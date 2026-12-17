package com.zimba.aim

import android.util.Log
import com.zimba.service.ZimbaTouchService

class AimInjector {

    private fun hasAccessibility(): Boolean =
        ZimbaTouchService.getInstance() != null

    suspend fun injectSwipe(
        x1: Float, y1: Float, x2: Float, y2: Float,
        durationMs: Long = 50L
    ): Boolean {
        if (hasAccessibility()) {
            return ZimbaTouchService.injectSwipe(
                x1, y1, x2, y2, durationMs)
        }
        Log.e("ZimbaAim", "Accessibility service not connected")
        return false
    }
}
