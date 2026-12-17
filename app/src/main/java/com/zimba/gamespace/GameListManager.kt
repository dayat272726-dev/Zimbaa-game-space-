package com.zimba.gamespace

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.media.audiofx.Equalizer
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.example.R
import com.zimba.service.FloatingService
import com.zimba.shizuku.ShizukuHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.roundToInt

data class GameAppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val isInstalled: Boolean,
    val categoryBadge: String,
    val isFfMax: Boolean = false
)

data class BackgroundAppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val selectedForKill: Boolean
)

/**
 * Discovers installed games via PackageManager, manages Zimba Boost activation/launch,
 * applies display/config tweaks via Shizuku, and guarantees automatic restoration on exit.
 */
object GameListManager {

    const val FF_MAX_PACKAGE = "com.dts.freefiremax"
    private const val ALERT_CHANNEL_ID = "zimba_session_alerts"
    private const val ALERT_NOTIF_ID = 2042

    private val KNOWN_GAME_PACKAGES = setOf(
        FF_MAX_PACKAGE,
        "com.dts.freefireth",
        "com.mobile.legends",
        "com.tencent.ig",
        "com.pubg.imobile",
        "com.activision.callofduty.shooter",
        "com.miHoYo.GenshinImpact",
        "com.kurogame.wutheringwaves.global",
        "com.roblox.client",
        "com.supercell.brawlstars",
        "com.supercell.clashofclans",
        "com.mojang.minecraftpe"
    )

    private var activeEqualizer: Equalizer? = null

    suspend fun loadInstalledGames(context: Context): List<GameAppInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val pinned = PerGameSettingsRepository.getPinnedPackages(context)

            val installedApps = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstalledApplications(0)
                }
            } catch (_: Throwable) {
                emptyList()
            }

            val detected = installedApps.mapNotNull { appInfo ->
                try {
                    if (appInfo.packageName == context.packageName) return@mapNotNull null
                    pm.getLaunchIntentForPackage(appInfo.packageName) ?: return@mapNotNull null
                    val isCategoryGame = appInfo.category == ApplicationInfo.CATEGORY_GAME
                    @Suppress("DEPRECATION")
                    val isLegacyGame = (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
                    val isKnown = appInfo.packageName in KNOWN_GAME_PACKAGES
                    val isPinned = appInfo.packageName in pinned

                    if (isCategoryGame || isLegacyGame || isKnown || isPinned) {
                        val label = try {
                            pm.getApplicationLabel(appInfo).toString()
                        } catch (_: Throwable) {
                            appInfo.packageName
                        }
                        val icon = try {
                            pm.getApplicationIcon(appInfo)
                        } catch (_: Throwable) {
                            null
                        }
                        val badge = when {
                            appInfo.packageName == FF_MAX_PACKAGE -> "FF MAX"
                            isCategoryGame || isLegacyGame -> "GAME"
                            isPinned -> "CUSTOM"
                            else -> "KNOWN"
                        }
                        GameAppInfo(
                            packageName = appInfo.packageName,
                            label = label,
                            icon = icon,
                            isInstalled = true,
                            categoryBadge = badge,
                            isFfMax = appInfo.packageName == FF_MAX_PACKAGE
                        )
                    } else {
                        null
                    }
                } catch (t: Throwable) {
                    Log.e("Zimba", "Skipping broken package during game scan: ${appInfo.packageName}", t)
                    null
                }
            }.distinctBy { it.packageName }.sortedWith(
                compareByDescending<GameAppInfo> { it.isFfMax }
                    .thenBy { it.label.lowercase() }
            )

            detected
        }

    suspend fun loadAllLaunchableApps(context: Context): List<BackgroundAppInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val selectedSet = PerGameSettingsRepository.getKillPackages(context)

            val installedApps = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstalledApplications(0)
                }
            } catch (_: Throwable) {
                emptyList()
            }

            installedApps.mapNotNull { appInfo ->
                try {
                    val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    if (isSystem ||
                        appInfo.packageName == context.packageName ||
                        appInfo.packageName == ShizukuHelper.SHIZUKU_PACKAGE
                    ) {
                        return@mapNotNull null
                    }
                    pm.getLaunchIntentForPackage(appInfo.packageName) ?: return@mapNotNull null
                    val label = try {
                        pm.getApplicationLabel(appInfo).toString()
                    } catch (_: Throwable) {
                        appInfo.packageName
                    }
                    BackgroundAppInfo(
                        packageName = appInfo.packageName,
                        label = label,
                        icon = try {
                            pm.getApplicationIcon(appInfo)
                        } catch (_: Throwable) {
                            null
                        },
                        selectedForKill = appInfo.packageName in selectedSet
                    )
                } catch (t: Throwable) {
                    Log.e("Zimba", "Skipping broken package during app scan: ${appInfo.packageName}", t)
                    null
                }
            }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
        }

    /**
     * Activates Zimba Boost for [packageName].
     * mediaIntent + mediaResultCode: hasil dari MediaProjection dialog di MainActivity.
     * Diteruskan ke FloatingService.start() supaya Detector bisa aktif.
     */
    suspend fun activateBoostAndLaunch(
        context: Context,
        packageName: String,
        mediaIntent: Intent? = null,
        mediaResultCode: Int = -1
    ): Result<String> {
        val appContext = context.applicationContext
        val settings = PerGameSettingsRepository.getGameSettings(appContext, packageName)
            .copy(boostEnabled = true)
        PerGameSettingsRepository.saveGameSettings(appContext, settings)

        if (ShizukuHelper.isShizukuRunning() && !ShizukuHelper.hasPermission()) {
            ShizukuHelper.requestPermission()
        }

        // Capture original display values before applying changes
        if (PerGameSettingsRepository.getActiveSnapshot(appContext) == null) {
            val snapshot = captureDisplaySnapshot(packageName)
            PerGameSettingsRepository.saveActiveSnapshot(appContext, snapshot)
        }

        // Apply per-game display tweaks via Shizuku
        applyPerGameSettings(appContext, settings)

        // Start FloatingService foreground overlay if overlay permission is granted
        if (Settings.canDrawOverlays(appContext)) {
            FloatingService.start(appContext, packageName, mediaIntent, mediaResultCode)
        }

        // Launch the game
        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(packageName)
        return if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            withContext(Dispatchers.Main) {
                appContext.startActivity(launchIntent)
                Toast.makeText(
                    appContext,
                    appContext.getString(R.string.boost_active_toast),
                    Toast.LENGTH_SHORT
                ).show()
            }
            Result.success("Zimba Boost Active — Green Mode")
        } else {
            Result.failure(IllegalStateException("Package $packageName is not installed on this device."))
        }
    }

    private suspend fun captureDisplaySnapshot(gamePackage: String): DisplaySnapshot {
        if (!ShizukuHelper.isActive()) {
            return DisplaySnapshot(
                activeGamePackage = gamePackage,
                peakRefreshRate = "null",
                minRefreshRate = "null",
                fpsLimit = "null",
                colorMode = "null",
                zenMode = "0",
                wmSize = "",
                wmDensity = "",
                capturedAtMs = System.currentTimeMillis()
            )
        }

        val peak = ShizukuHelper.exec("settings get system peak_refresh_rate").stdout.ifBlank { "null" }
        val min = ShizukuHelper.exec("settings get system min_refresh_rate").stdout.ifBlank { "null" }
        val fps = ShizukuHelper.exec("settings get global fps_limit").stdout.ifBlank { "null" }
        val color = ShizukuHelper.exec("settings get secure color_mode").stdout.ifBlank { "null" }
        val zen = ShizukuHelper.exec("settings get global zen_mode").stdout.ifBlank { "0" }
        val sizeOut = ShizukuHelper.exec("wm size").stdout
        val densityOut = ShizukuHelper.exec("wm density").stdout

        val sizeMatch = Regex("(\\d+x\\d+)").find(sizeOut)?.groupValues?.getOrNull(1).orEmpty()
        val densityMatch = Regex("(\\d+)").find(densityOut)?.groupValues?.getOrNull(1).orEmpty()

        return DisplaySnapshot(
            activeGamePackage = gamePackage,
            peakRefreshRate = peak,
            minRefreshRate = min,
            fpsLimit = fps,
            colorMode = color,
            zenMode = zen,
            wmSize = sizeMatch,
            wmDensity = densityMatch,
            capturedAtMs = System.currentTimeMillis()
        )
    }

    suspend fun applyPerGameSettings(context: Context, settings: PerGameSettings) {
        if (ShizukuHelper.isActive()) {
            // 1. Refresh Rate (60 / 90 / 120 Hz)
            ShizukuHelper.exec("settings put system peak_refresh_rate ${settings.refreshRateHz}")
            ShizukuHelper.exec("settings put system min_refresh_rate ${settings.refreshRateHz}")

            // 2. FPS Limit (30 / 45 / 60 / 90 / Unlimited=0)
            if (settings.fpsLimit <= 0) {
                ShizukuHelper.exec("settings delete global fps_limit")
            } else {
                ShizukuHelper.exec("settings put global fps_limit ${settings.fpsLimit}")
            }

            // 3. Resolution Scale (0.5x / 0.75x / 1.0x) — never alter DPI (wm density)
            val snapshot = PerGameSettingsRepository.getActiveSnapshot(context)
            if (settings.resolutionScale < 0.99f && snapshot != null && snapshot.wmSize.contains("x")) {
                val parts = snapshot.wmSize.split("x")
                val baseW = parts.getOrNull(0)?.toIntOrNull()
                val baseH = parts.getOrNull(1)?.toIntOrNull()
                if (baseW != null && baseH != null && baseW > 0 && baseH > 0) {
                    val scaledW = ((baseW * settings.resolutionScale).roundToInt() / 2) * 2
                    val scaledH = ((baseH * settings.resolutionScale).roundToInt() / 2) * 2
                    ShizukuHelper.exec("wm size ${scaledW}x${scaledH}")
                }
            }

            // 4. Color Mode (Natural=0 / Vivid=1 / Game=2)
            ShizukuHelper.exec("settings put secure color_mode ${settings.colorMode.systemValue}")

            // 5. Notification Block (DND)
            if (settings.dndOnLaunch) {
                ShizukuHelper.exec("settings put global zen_mode 1")
            }

            // 6. Beta Light Texture / localConfig.json injection (file-based config only)
            if (settings.lightTextureBeta || settings.packageName == FF_MAX_PACKAGE) {
                applyLightTextureConfig(settings)
            }
        }

        // 7. Beta 5-band Equalizer via AudioEffect Equalizer API (or AudioManager fallback)
        if (settings.eqEnabledBeta) {
            applyEqualizer(context, settings.eqBands)
        }
    }

    /**
     * Writes safe file-based configuration JSON into the target app's external files directory
     * via Shizuku (`localConfig.json`). For FF Max, writes low-resolution "Minecraft-style"
     * texture pack flags and optional boolean neck-assist placeholder field—zero memory access
     * or native patching.
     */
    suspend fun applyLightTextureConfig(settings: PerGameSettings): Boolean {
        if (!ShizukuHelper.isActive()) return false
        val targetDir = "/sdcard/Android/data/${settings.packageName}/files"
        val configFile = "$targetDir/localConfig.json"
        val json = JSONObject().apply {
            put("zimbaConfigVersion", 1)
            put("lightTextureMode", settings.lightTextureBeta)
            put(
                "texturePreset",
                if (settings.lightTextureBeta) "minecraft_low_res_placeholder" else "default"
            )
            put("shaderComplexity", if (settings.lightTextureBeta) "low" else "standard")
            if (settings.packageName == FF_MAX_PACKAGE) {
                put("neckLockPlaceholder", settings.neckLockBeta)
            }
        }.toString(2)

        val escaped = json.replace("'", "'\\''")
        val cmd = "mkdir -p \"$targetDir\" && printf '%s\n' '$escaped' > \"$configFile\""
        return ShizukuHelper.exec(cmd).isSuccess
    }

    fun applyEqualizer(context: Context, bandsDb: List<Float>) {
        try {
            activeEqualizer?.release()
            val eq = Equalizer(0, 0)
            eq.enabled = true
            val numBands = eq.numberOfBands.toInt().coerceAtMost(bandsDb.size)
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            for (i in 0 until numBands) {
                val targetMb = (bandsDb[i] * 100f).roundToInt().coerceIn(minMb, maxMb)
                eq.setBandLevel(i.toShort(), targetMb.toShort())
            }
            activeEqualizer = eq
        } catch (_: Throwable) {
            // Mock/fallback adjustment using AudioManager media stream inspection
            try {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC)
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Restores all original display and DND settings captured before boost,
     * releases Equalizer, and shows "Zimba Boost ended — settings restored." notification.
     */
    suspend fun restoreOriginalSettings(context: Context, showNotification: Boolean = true): Boolean {
        val appContext = context.applicationContext
        val snapshot = PerGameSettingsRepository.getActiveSnapshot(appContext)

        var allOk = true
        if (ShizukuHelper.isActive()) {
            if (snapshot != null) {
                restoreSetting("system", "peak_refresh_rate", snapshot.peakRefreshRate)
                restoreSetting("system", "min_refresh_rate", snapshot.minRefreshRate)
                restoreSetting("global", "fps_limit", snapshot.fpsLimit)
                restoreSetting("secure", "color_mode", snapshot.colorMode)
                restoreSetting("global", "zen_mode", snapshot.zenMode.ifBlank { "0" })
            } else {
                ShizukuHelper.exec("settings delete global fps_limit")
                ShizukuHelper.exec("settings put global zen_mode 0")
            }
            // Restore wm size only if resolution scale was modified; never touch wm density
            val currentGame = snapshot?.activeGamePackage.orEmpty()
            val wasScaled = currentGame.isNotBlank() &&
                PerGameSettingsRepository.getGameSettings(appContext, currentGame).resolutionScale < 0.99f
            if (wasScaled) {
                val resetSize = ShizukuHelper.exec("wm size reset")
                allOk = resetSize.isSuccess
            }
        }

        try {
            activeEqualizer?.release()
            activeEqualizer = null
        } catch (_: Throwable) {
        }

        PerGameSettingsRepository.clearActiveSnapshot(appContext)

        if (showNotification) {
            postRestoreNotification(appContext)
        }
        return allOk
    }

    private suspend fun restoreSetting(namespace: String, key: String, originalValue: String) {
        if (originalValue.isBlank() || originalValue == "null") {
            ShizukuHelper.exec("settings delete $namespace $key")
        } else {
            ShizukuHelper.exec("settings put $namespace $key $originalValue")
        }
    }

    suspend fun setDndEnabled(enabled: Boolean): Boolean {
        if (!ShizukuHelper.isActive()) return false
        val value = if (enabled) 1 else 0
        return ShizukuHelper.exec("settings put global zen_mode $value").isSuccess
    }

    suspend fun killBackgroundApps(context: Context, currentGamePackage: String): Int {
        if (!ShizukuHelper.isActive()) return 0
        val customTargets = PerGameSettingsRepository.getKillPackages(context)
        val targets = if (customTargets.isNotEmpty()) {
            customTargets.filter {
                it != context.packageName &&
                    it != currentGamePackage &&
                    it != ShizukuHelper.SHIZUKU_PACKAGE
            }
        } else {
            loadAllLaunchableApps(context)
                .map { it.packageName }
                .filter {
                    it != context.packageName &&
                        it != currentGamePackage &&
                        it != ShizukuHelper.SHIZUKU_PACKAGE
                }
        }

        var killedCount = 0
        targets.forEach { pkg ->
            val res = ShizukuHelper.exec("am force-stop \"$pkg\"", timeoutMs = 1500L)
            if (res.isSuccess) killedCount++
        }
        return killedCount
    }

    private fun postRestoreNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val channel = NotificationChannel(
            ALERT_CHANNEL_ID,
            context.getString(R.string.perf_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        )
        manager.createNotificationChannel(channel)

        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(context.getString(R.string.boost_ended_notif_title))
            .setContentText(context.getString(R.string.boost_ended_notif_body))
            .setAutoCancel(true)
            .build()

        try {
            manager.notify(ALERT_NOTIF_ID, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not yet granted on Android 13+
        }
    }
}
