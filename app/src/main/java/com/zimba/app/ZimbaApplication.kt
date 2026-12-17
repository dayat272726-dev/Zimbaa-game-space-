package com.zimba.app

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.zimba.data.MacroRepository
import com.zimba.data.TouchSettingsManager
import com.zimba.gamespace.PerGameSettingsRepository
import com.zimba.shizuku.ShizukuHelper
import java.io.File

class ZimbaApplication : Application() {

    @Volatile
    var isAppInForeground: Boolean = false
        private set

    override fun onCreate() {
        super.onCreate()

        // === CRASH HANDLER — tulis crash_last.txt di external files dir ===
        // Path: /sdcard/Android/data/com.aistudio.zimba.gxmvkp/files/crash_last.txt
        // Bisa dibaca lewat rish (bukan internal filesDir yang tidak accessible)
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val baseDir = getExternalFilesDir(null) ?: filesDir
                val f = File(baseDir, "crash_last.txt")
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

        PerGameSettingsRepository.init(this)
        LocaleManager.init(this)
        TouchSettingsManager.init(this)
        MacroRepository.initAndSeedIfEmpty(this)
        ShizukuHelper.init(this)

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var startedCount = 0

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {
                startedCount++
                isAppInForeground = startedCount > 0
            }

            override fun onActivityResumed(activity: Activity) {
                ShizukuHelper.refreshState(this@ZimbaApplication)
            }

            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {
                startedCount = (startedCount - 1).coerceAtLeast(0)
                isAppInForeground = startedCount > 0
            }

            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
}
