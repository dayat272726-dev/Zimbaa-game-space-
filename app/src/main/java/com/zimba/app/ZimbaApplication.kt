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
    }

    @Volatile
    var isAppInForeground: Boolean = false
        private set

    override fun onCreate() {
        // === CRASH HANDLER — tulis crash_last.txt di external files dir ===
        // Path: /sdcard/Android/data/com.aistudio.zimba.gxmvkp/files/crash_last.txt
        // Bisa dibaca lewat rish (bukan internal filesDir yang tidak accessible)
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                Log.e(TAG, "UNCAUGHT EXCEPTION on thread ${thread.name}", throwable)
                val baseDir = getExternalFilesDir(null) ?: filesDir
                val f = File(baseDir, CRASH_LOG_FILE)
                f.writeText(buildString {
                    appendLine("Time: ${System.currentTimeMillis()}")
                    appendLine("Thread: ${thread.name}")
                    appendLine("Exception: ${throwable.javaClass.name}")
                    appendLine("Message: ${throwable.message}")
                    appendLine("Stack:")
                    appendLine(throwable.stackTraceToString())
                })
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

