package com.zimba.app

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.util.Log
import com.zimba.data.MacroRepository
import com.zimba.data.TouchSettingsManager
import com.zimba.gamespace.PerGameSettingsRepository
import com.zimba.shizuku.ShizukuHelper
import java.io.File

class ZimbaApplication : Application() {

    companion object {
        private const val TAG = "Zimba"
        const val CRASH_LOG_FILE = "crash_last.txt"

        fun readLastCrash(context: android.content.Context): String? {
            val candidates = listOfNotNull(
                runCatching { context.getExternalFilesDir(null) }.getOrNull()?.let { File(it, CRASH_LOG_FILE) },
                runCatching { File(context.filesDir, CRASH_LOG_FILE) }.getOrNull()
            )
            return candidates.firstOrNull { it.exists() && it.length() > 0L }?.let { file ->
                runCatching { file.readText() }.getOrNull()
            }
        }

        fun clearLastCrash(context: android.content.Context) {
            runCatching {
                context.getExternalFilesDir(null)?.let { File(it, CRASH_LOG_FILE).delete() }
            }
            runCatching {
                File(context.filesDir, CRASH_LOG_FILE).delete()
            }
        }
    }

    @Volatile
    var isAppInForeground: Boolean = false
        private set

    override fun onCreate() {
        // === CRASH HANDLER — tulis crash_last.txt di external & internal files dir ===
        // Path: /sdcard/Android/data/com.aistudio.zimba.gxmvkp/files/crash_last.txt
        // Bisa dibaca lewat rish maupun ditampilkan otomatis di dialog MainActivity saat buka ulang
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                Log.e(TAG, "UNCAUGHT EXCEPTION on thread ${thread.name}", throwable)
                val report = buildString {
                    appendLine("Time: ${System.currentTimeMillis()}")
                    appendLine("Thread: ${thread.name}")
                    appendLine("Exception: ${throwable.javaClass.name}")
                    appendLine("Message: ${throwable.message}")
                    appendLine("Stack:")
                    appendLine(throwable.stackTraceToString())
                }
                runCatching {
                    getExternalFilesDir(null)?.let { File(it, CRASH_LOG_FILE).writeText(report) }
                }
                runCatching {
                    File(filesDir, CRASH_LOG_FILE).writeText(report)
                }
            } catch (_: Throwable) {}
            prevHandler?.uncaughtException(thread, throwable)
        }

        super.onCreate()

        try {
            PerGameSettingsRepository.init(this)
        } catch (t: Throwable) {
            Log.e(TAG, "ZimbaApplication.onCreate: PerGameSettingsRepository.init failed", t)
        }
        try {
            LocaleManager.init(this)
        } catch (t: Throwable) {
            Log.e(TAG, "ZimbaApplication.onCreate: LocaleManager.init failed", t)
        }
        try {
            TouchSettingsManager.init(this)
        } catch (t: Throwable) {
            Log.e(TAG, "ZimbaApplication.onCreate: TouchSettingsManager.init failed", t)
        }
        try {
            MacroRepository.initAndSeedIfEmpty(this)
        } catch (t: Throwable) {
            Log.e(TAG, "ZimbaApplication.onCreate: MacroRepository.initAndSeedIfEmpty failed", t)
        }
        try {
            ShizukuHelper.init(this)
        } catch (t: Throwable) {
            Log.e(TAG, "ZimbaApplication.onCreate: ShizukuHelper.init failed", t)
        }

        try {
            registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
                private var startedCount = 0

                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
                override fun onActivityStarted(activity: Activity) {
                    startedCount++
                    isAppInForeground = startedCount > 0
                }

                override fun onActivityResumed(activity: Activity) {
                    try {
                        ShizukuHelper.refreshState(this@ZimbaApplication)
                    } catch (t: Throwable) {
                        Log.e(TAG, "onActivityResumed: ShizukuHelper.refreshState failed", t)
                    }
                }

                override fun onActivityPaused(activity: Activity) {}
                override fun onActivityStopped(activity: Activity) {
                    startedCount = (startedCount - 1).coerceAtLeast(0)
                    isAppInForeground = startedCount > 0
                }

                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
                override fun onActivityDestroyed(activity: Activity) {}
            })
        } catch (t: Throwable) {
            Log.e(TAG, "ZimbaApplication.onCreate: registerActivityLifecycleCallbacks failed", t)
        }
    }
}

