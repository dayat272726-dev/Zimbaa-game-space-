package com.zimba.aim

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.zimba.service.CaptureService
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder

class Detector(
    private val context: Context,
    private val onTarget: (AimEngine.Target?) -> Unit
) {
    companion object {
        private const val TAG = "ZimbaDetector"
        private const val INPUT_SIZE = 300
        private const val MIN_CONF = 0.5f
        // 30fps untuk snap — responsif, tidak terlalu berat CPU
        private const val FRAME_INTERVAL_MS = 33L

        private const val PREFS_CAPTURE = "zimba_capture"
        private const val KEY_RESULT_CODE = "result_code"
        private const val KEY_RESULT_DATA_URI = "result_data_uri"
    }

    private var interpreter: Interpreter? = null
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var running = false
    private val handler = Handler(Looper.getMainLooper())

    private val analyzeRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            try {
                analyzeFrame()
            } catch (e: Exception) {
                Log.e(TAG, "analyze: ${e.message}")
            }
            handler.postDelayed(this, FRAME_INTERVAL_MS)
        }
    }

    /**
     * Start detector.
     * - Muat model.tflite
     * - Auto-baca MediaProjection permission dari SharedPreferences "zimba_capture"
     *   (diisi oleh MainActivity saat user approve request)
     * - Kalau mediaProjectionIntent & resultCode dikirim eksplisit, itu yang dipakai
     */
    fun start(
        mediaProjectionIntent: Intent? = null,
        resultCode: Int = -1
    ) {
        try {
            interpreter = Interpreter(loadModel())
        } catch (e: Exception) {
            Log.e(TAG, "model load failed: ${e.message}")
            return
        }

        // Ambil permission: eksplisit dulu, fallback ke SharedPreferences
        var intent = mediaProjectionIntent
        var code = resultCode

        if (intent == null || code == -1) {
            val prefs = context.getSharedPreferences(PREFS_CAPTURE, Context.MODE_PRIVATE)
            val savedCode = prefs.getInt(KEY_RESULT_CODE, -1)
            val savedUri = prefs.getString(KEY_RESULT_DATA_URI, null)
            if (savedCode != -1 && savedUri != null) {
                code = savedCode
                intent = Intent().apply {
                    val uri = android.net.Uri.parse(savedUri)
                    putExtra("saved_uri", uri.toString())
                }
                Log.d(TAG, "using MediaProjection permission from prefs")
            }
        }

        if (intent != null && code != -1) {
            try {
                val svc = Intent(context, CaptureService::class.java)
                context.startForegroundService(svc)
            } catch (e: Exception) {
                Log.e(TAG, "startForegroundService: ${e.message}")
            }
            val mgr = context.getSystemService(
                Context.MEDIA_PROJECTION_SERVICE
            ) as MediaProjectionManager
            mediaProjection = mgr.getMediaProjection(code, intent)
            setupDisplay()
        } else {
            Log.w(TAG, "no MediaProjection permission - capture disabled")
        }

        running = true
        handler.post(analyzeRunnable)
    }

    private fun loadModel(): ByteBuffer {
        val bytes = context.assets.open("model.tflite").use { it.readBytes() }
        val buffer = ByteBuffer.allocateDirect(bytes.size)
            .order(ByteOrder.nativeOrder())
        buffer.put(bytes)
        buffer.rewind()
        return buffer
    }

    private fun setupDisplay() {
        val dm = context.resources.displayMetrics
        imageReader = ImageReader.newInstance(
            dm.widthPixels, dm.heightPixels,
            PixelFormat.RGBA_8888, 2)
        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "ZimbaCap",
            dm.widthPixels, dm.heightPixels, dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface, null, null)
    }

    private fun analyzeFrame() {
        val image = imageReader?.acquireLatestImage() ?: return
        try {
            val bitmap = imageToBitmap(image) ?: return
            val input = preprocess(bitmap)
            val output = Array(1) { Array(10) { FloatArray(5) } }
            interpreter?.run(input, output)
            onTarget(parseOutput(output, bitmap.width, bitmap.height))
        } finally {
            image.close()
        }
    }

    private fun imageToBitmap(image: Image): Bitmap? {
        val planes = image.planes
        val buffer = planes[0].buffer
        val pixelStride = planes[0].pixelStride
        val rowStride = planes[0].rowStride
        val rowPadding = rowStride - pixelStride * image.width
        val padded = Bitmap.createBitmap(
            image.width + rowPadding / pixelStride,
            image.height, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(buffer)
        return Bitmap.createBitmap(
            padded, 0, 0, image.width, image.height)
    }

    private fun preprocess(bitmap: Bitmap): ByteBuffer {
        val scaled = Bitmap.createScaledBitmap(
            bitmap, INPUT_SIZE, INPUT_SIZE, true)
        val buffer = ByteBuffer.allocateDirect(
            4 * INPUT_SIZE * INPUT_SIZE * 3)
            .order(ByteOrder.nativeOrder())
        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        scaled.getPixels(pixels, 0, INPUT_SIZE, 0, 0,
            INPUT_SIZE, INPUT_SIZE)
        for (p in pixels) {
            buffer.putFloat(((p shr 16) and 0xFF) / 255f)
            buffer.putFloat(((p shr 8) and 0xFF) / 255f)
            buffer.putFloat((p and 0xFF) / 255f)
        }
        buffer.rewind()
        return buffer
    }

    private fun parseOutput(
        output: Array<Array<FloatArray>>,
        w: Int, h: Int
    ): AimEngine.Target? {
        var best: AimEngine.Target? = null
        for (i in output[0].indices) {
            val box = output[0][i]
            val conf = box[4]
            if (conf < MIN_CONF) continue
            val cx = box[0] * w
            val cy = box[1] * h
            val bw = box[2] * w
            val bh = box[3] * h
            val headY = cy - bh * 0.3f
            val candidate = AimEngine.Target(
                headX = cx, headY = headY,
                bodyX = cx, bodyY = cy,
                confidence = conf
            )
            if (best == null || conf > best.confidence)
                best = candidate
        }
        return best
    }

    fun stop() {
        running = false
        handler.removeCallbacks(analyzeRunnable)
        interpreter?.close(); interpreter = null
        imageReader?.close(); imageReader = null
        virtualDisplay?.release(); virtualDisplay = null
        mediaProjection?.stop(); mediaProjection = null
        try {
            val svc = Intent(context, CaptureService::class.java)
            svc.action = CaptureService.ACTION_STOP
            context.startService(svc)
        } catch (_: Exception) {}
    }
}
