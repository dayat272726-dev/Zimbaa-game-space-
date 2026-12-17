package com.zimba.tools

import android.content.Context
import android.media.MediaScannerConnection
import com.zimba.shizuku.ShizukuHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ScreenshotResult(
    val success: Boolean,
    val path: String,
    val message: String
)

/**
 * Captures screenshots via Shizuku `screencap -p` into `/sdcard/Pictures/Zimba/`
 * and registers them with Android's MediaScanner.
 */
object ScreenshotHelper {

    private const val SCREENSHOT_DIR = "/sdcard/Pictures/Zimba"

    suspend fun captureScreenshot(context: Context): ScreenshotResult {
        if (!ShizukuHelper.isActive()) {
            return ScreenshotResult(
                success = false,
                path = "",
                message = "Shizuku inactive — cannot run screencap"
            )
        }

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val filePath = "$SCREENSHOT_DIR/zimba_$stamp.png"

        val result = ShizukuHelper.exec(
            "mkdir -p \"$SCREENSHOT_DIR\" && screencap -p \"$filePath\"",
            timeoutMs = 6000L
        )

        return if (result.isSuccess) {
            try {
                MediaScannerConnection.scanFile(
                    context.applicationContext,
                    arrayOf(filePath),
                    arrayOf("image/png"),
                    null
                )
            } catch (_: Throwable) {
            }
            ScreenshotResult(
                success = true,
                path = filePath,
                message = "Saved to Pictures/Zimba/zimba_$stamp.png"
            )
        } else {
            ScreenshotResult(
                success = false,
                path = "",
                message = result.stderr.ifBlank { "Screenshot capture failed" }
            )
        }
    }
}
