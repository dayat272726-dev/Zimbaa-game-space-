package com.zimba.monitor

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Choreographer
import com.zimba.shizuku.ShizukuHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt

data class PerformanceMetrics(
    val fps: Int = 60,
    val temperatureC: Float = 34.0f,
    val pingMs: Int = 0,
    val isOverheating: Boolean = false,
    val activePackage: String = "",
    val fpsSource: String = "Choreographer",
    val tempSource: String = "Battery",
    val pingSource: String = "ICMP",
    val lastUpdatedMs: Long = 0L
)

/**
 * Low-overhead singleton performance monitor reading FPS, thermal temperature,
 * network ping to 8.8.8.8, and foreground app package every 1000ms.
 */
object PerformanceMonitor {

    private const val TAG = "Zimba"
    const val HEAT_ALERT_THRESHOLD_C = 42.0f

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "PerformanceMonitor coroutine error", throwable)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private var monitorJob: Job? = null

    private val _metrics = MutableStateFlow(PerformanceMetrics())
    val metrics: StateFlow<PerformanceMetrics> = _metrics.asStateFlow()

    private val frameCounter = AtomicInteger(0)
    @Volatile
    private var choreographerRunning = false
    @Volatile
    private var lastCalculatedChoreographerFps = 60

    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastFrameWindowStartNs = 0L

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!choreographerRunning) return
            if (lastFrameWindowStartNs == 0L) {
                lastFrameWindowStartNs = frameTimeNanos
            }
            frameCounter.incrementAndGet()
            val elapsedNs = frameTimeNanos - lastFrameWindowStartNs
            if (elapsedNs >= 1_000_000_000L) {
                val count = frameCounter.getAndSet(0)
                lastCalculatedChoreographerFps =
                    ((count * 1_000_000_000.0) / elapsedNs).roundToInt().coerceIn(1, 144)
                lastFrameWindowStartNs = frameTimeNanos
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun startMonitoring(
        context: Context,
        targetPackageProvider: () -> String? = { null }
    ) {
        if (monitorJob?.isActive == true) return
        val appContext = context.applicationContext
        try {
            startChoreographerFallback()
        } catch (t: Throwable) {
            Log.e(TAG, "PerformanceMonitor.startChoreographerFallback failed", t)
        }

        monitorJob = scope.launch {
            while (isActive) {
                try {
                    val targetPkg = targetPackageProvider().orEmpty()
                    val isExternalTarget = targetPkg.isNotBlank() && targetPkg != appContext.packageName
                    val activePkg = readForegroundPackage(appContext, allowShizuku = isExternalTarget)
                    val pkgForFps = if (isExternalTarget) targetPkg else ""

                    val (fps, fpsSource) = readFps(pkgForFps)
                    val (tempC, tempSource) = readTemperature(appContext)
                    val (ping, pingSource) = readPing()

                    _metrics.value = PerformanceMetrics(
                        fps = fps,
                        temperatureC = tempC,
                        pingMs = ping,
                        isOverheating = tempC > HEAT_ALERT_THRESHOLD_C,
                        activePackage = activePkg,
                        fpsSource = fpsSource,
                        tempSource = tempSource,
                        pingSource = pingSource,
                        lastUpdatedMs = System.currentTimeMillis()
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Log.e(TAG, "PerformanceMonitor polling iteration failed", t)
                }
                delay(1000L)
            }
        }
    }

    fun stopMonitoring() {
        monitorJob?.cancel()
        monitorJob = null
        stopChoreographerFallback()
    }

    private fun startChoreographerFallback() {
        if (choreographerRunning) return
        choreographerRunning = true
        mainHandler.post {
            try {
                lastFrameWindowStartNs = 0L
                frameCounter.set(0)
                Choreographer.getInstance().postFrameCallback(frameCallback)
            } catch (_: Throwable) {
                choreographerRunning = false
            }
        }
    }

    private fun stopChoreographerFallback() {
        choreographerRunning = false
        mainHandler.post {
            try {
                Choreographer.getInstance().removeFrameCallback(frameCallback)
            } catch (_: Throwable) {
            }
        }
    }

    private suspend fun readFps(packageName: String): Pair<Int, String> {
        if (ShizukuHelper.isActive() && packageName.isNotBlank()) {
            // Try SurfaceFlinger latency first
            val sfResult = ShizukuHelper.exec(
                "dumpsys SurfaceFlinger --latency \"$packageName\" 2>/dev/null | tail -n 30",
                timeoutMs = 1500L,
                trackHistory = false
            )
            if (sfResult.isSuccess && sfResult.stdout.isNotBlank()) {
                parseSurfaceFlingerLatency(sfResult.stdout)?.let { fps ->
                    return fps to "SurfaceFlinger"
                }
            }

            // Try dumpsys gfxinfo framestats
            val gfxResult = ShizukuHelper.exec(
                "dumpsys gfxinfo \"$packageName\" framestats 2>/dev/null | head -n 60",
                timeoutMs = 1500L,
                trackHistory = false
            )
            if (gfxResult.isSuccess && gfxResult.stdout.isNotBlank()) {
                parseGfxInfoFramestats(gfxResult.stdout)?.let { fps ->
                    return fps to "gfxinfo"
                }
            }
        }
        return lastCalculatedChoreographerFps to "Choreographer"
    }

    private fun parseSurfaceFlingerLatency(output: String): Int? {
        val timestamps = output.lineSequence()
            .mapNotNull { line ->
                val parts = line.trim().split(Regex("\\s+"))
                if (parts.size >= 2) parts[1].toLongOrNull() else null
            }
            .filter { it > 0L && it != Long.MAX_VALUE }
            .toList()

        if (timestamps.size < 3) return null
        val deltas = timestamps.zipWithNext { a, b -> b - a }.filter { it in 1_000_000L..500_000_000L }
        if (deltas.isEmpty()) return null
        val avgDeltaNs = deltas.average()
        return (1_000_000_000.0 / avgDeltaNs).roundToInt().coerceIn(1, 144)
    }

    private fun parseGfxInfoFramestats(output: String): Int? {
        val vsyncColumn = mutableListOf<Long>()
        var inProfileData = false
        for (line in output.lineSequence()) {
            if (line.contains("---PROFILEDATA---")) {
                inProfileData = !inProfileData
                continue
            }
            if (inProfileData && line.startsWith("0,")) {
                val cols = line.split(",")
                if (cols.size > 2) {
                    cols[1].toLongOrNull()?.let { if (it > 0L) vsyncColumn.add(it) }
                }
            }
        }
        if (vsyncColumn.size < 3) return null
        val deltas = vsyncColumn.zipWithNext { a, b -> b - a }.filter { it in 1_000_000L..500_000_000L }
        if (deltas.isEmpty()) return null
        return (1_000_000_000.0 / deltas.average()).roundToInt().coerceIn(1, 144)
    }

    private suspend fun readTemperature(context: Context): Pair<Float, String> {
        // 1. Try reading thermal_zone sysfs directly
        val thermalTemp = readSysThermalZones()
        if (thermalTemp != null) {
            return thermalTemp to "ThermalZone"
        }

        // 2. Standard Android BatteryManager Intent sticky broadcast (zero-subprocess, instant)
        try {
            val batteryIntent = context.registerReceiver(
                null,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            )
            val rawBatteryTemp = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
            if (rawBatteryTemp > 0) {
                return (rawBatteryTemp / 10f) to "Battery"
            }
        } catch (t: Throwable) {
            Log.e(TAG, "PerformanceMonitor.readTemperature BatteryManager failed", t)
        }

        // 3. Fallback to Shizuku thermal / dumpsys battery if BatteryManager is unavailable
        if (ShizukuHelper.isActive()) {
            val sysResult = ShizukuHelper.exec(
                "cat /sys/class/thermal/thermal_zone0/temp 2>/dev/null",
                timeoutMs = 1000L,
                trackHistory = false
            )
            if (sysResult.isSuccess) {
                normalizeTemp(sysResult.stdout.trim().toFloatOrNull())?.let {
                    return it to "Shizuku Thermal"
                }
            }

            val batteryDump = ShizukuHelper.exec(
                "dumpsys battery | grep temperature",
                timeoutMs = 1000L,
                trackHistory = false
            )
            if (batteryDump.isSuccess) {
                val match = Regex("temperature:\\s*(\\d+)").find(batteryDump.stdout)
                val tenths = match?.groupValues?.getOrNull(1)?.toFloatOrNull()
                if (tenths != null && tenths > 0f) {
                    return (tenths / 10f) to "dumpsys battery"
                }
            }
        }

        return 34.5f to "Estimated"
    }

    private fun readSysThermalZones(): Float? {
        return try {
            val thermalDir = File("/sys/class/thermal")
            val zones = thermalDir.listFiles { file ->
                file.isDirectory && file.name.startsWith("thermal_zone")
            } ?: return null

            val readings = zones.take(6).mapNotNull { zone ->
                val tempFile = File(zone, "temp")
                if (tempFile.canRead()) {
                    normalizeTemp(tempFile.readText().trim().toFloatOrNull())
                } else {
                    null
                }
            }
            readings.maxOrNull()
        } catch (_: Throwable) {
            null
        }
    }

    private fun normalizeTemp(raw: Float?): Float? {
        if (raw == null || raw <= 0f) return null
        val celsius = when {
            raw > 1000f -> raw / 1000f
            raw > 150f -> raw / 10f
            else -> raw
        }
        return if (celsius in 10f..110f) celsius else null
    }

    private suspend fun readPing(): Pair<Int, String> {
        // 1. Standard ping -c 1 -W 1 8.8.8.8
        try {
            val process = ProcessBuilder("ping", "-c", "1", "-W", "1", "8.8.8.8")
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()
            if (exitCode == 0) {
                val match = Regex("time=([0-9.]+)\\s*ms").find(output)
                val ms = match?.groupValues?.getOrNull(1)?.toFloatOrNull()?.roundToInt()
                if (ms != null) {
                    return ms to "ICMP"
                }
            }
        } catch (_: Throwable) {
        }

        // 2. TCP DNS port 53 RTT fallback when ICMP is blocked
        return try {
            val startNs = System.nanoTime()
            Socket().use { socket ->
                socket.connect(InetSocketAddress("8.8.8.8", 53), 1000)
            }
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
            elapsedMs to "TCP:53"
        } catch (_: Throwable) {
            -1 to "Offline"
        }
    }

    suspend fun readForegroundPackage(
        context: Context,
        allowShizuku: Boolean = true
    ): String {
        // 1. Try UsageStatsManager if PACKAGE_USAGE_STATS is granted
        try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            if (usm != null) {
                val end = System.currentTimeMillis()
                val begin = end - 10_000L
                val events = usm.queryEvents(begin, end)
                val event = UsageEvents.Event()
                var latestPkg = ""
                var latestTs = 0L
                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    val isResume = event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                        event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                    if (isResume && event.timeStamp >= latestTs && !event.packageName.isNullOrBlank()) {
                        latestTs = event.timeStamp
                        latestPkg = event.packageName
                    }
                }
                if (latestPkg.isNotBlank()) return latestPkg
            }
        } catch (_: Throwable) {
        }

        // 2. Shizuku dumpsys window fallback (only when watching an external game session)
        if (allowShizuku && ShizukuHelper.isActive()) {
            val res = ShizukuHelper.exec(
                "dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' | head -n 2",
                timeoutMs = 1000L,
                trackHistory = false
            )
            if (res.isSuccess) {
                val match = Regex("([a-zA-Z0-9_]+(?:\\.[a-zA-Z0-9_]+)+)/").find(res.stdout)
                match?.groupValues?.getOrNull(1)?.let { return it }
            }
        }
        return ""
    }
}
