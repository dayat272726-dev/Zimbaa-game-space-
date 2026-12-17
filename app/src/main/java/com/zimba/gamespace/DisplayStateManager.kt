package com.zimba.gamespace

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.zimba.shizuku.ShizukuHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DisplayStateManager(private val context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(
        "zimba_display", Context.MODE_PRIVATE)

    suspend fun saveOriginal(pkg: String) = withContext(Dispatchers.IO) {
        val densityOut = ShizukuHelper.execWithOutput("wm density")
        val sizeOut = ShizukuHelper.execWithOutput("wm size")
        val refreshOut = ShizukuHelper.execWithOutput(
            "settings get system peak_refresh_rate")
        val fpsOut = ShizukuHelper.execWithOutput(
            "settings get global fps_limit")
        val colorOut = ShizukuHelper.execWithOutput(
            "settings get secure color_mode")

        prefs.edit()
            .putString("orig_density_$pkg", parseDensity(densityOut))
            .putString("orig_size_$pkg", parseSize(sizeOut))
            .putString("orig_refresh_$pkg", refreshOut.trim())
            .putString("orig_fps_$pkg", fpsOut.trim())
            .putString("orig_color_$pkg", colorOut.trim())
            .putBoolean("has_original_$pkg", true)
            .apply()
    }

    private fun parseDensity(output: String): String {
        Regex("Override density: (\\d+)").find(output)
            ?.groupValues?.get(1)?.let { return it }
        Regex("Physical density: (\\d+)").find(output)
            ?.groupValues?.get(1)?.let { return it }
        return "600"
    }

    private fun parseSize(output: String): String =
        Regex("(\\d+x\\d+)").find(output)?.groupValues?.get(1)
            ?: "1080x2400"

    suspend fun applyResolutionScale(pkg: String, scale: Float) =
        withContext(Dispatchers.IO) {
            saveOriginal(pkg)
            val orig = prefs.getString("orig_density_$pkg", "600")
                ?.toIntOrNull() ?: 600
            val newDensity = (orig * scale).toInt()
            if (newDensity < orig * 0.5 || newDensity > orig * 2.0) {
                Log.e("Zimba", "Invalid density $newDensity, skip")
                return@withContext
            }
            ShizukuHelper.exec("wm density $newDensity")
        }

    suspend fun restore(pkg: String) = withContext(Dispatchers.IO) {
        val origDensity = prefs.getString("orig_density_$pkg", null)
        val origSize = prefs.getString("orig_size_$pkg", null)

        ShizukuHelper.exec(
            if (origDensity != null) "wm density $origDensity"
            else "wm density reset")

        ShizukuHelper.exec(
            if (origSize != null) "wm size $origSize"
            else "wm size reset")

        prefs.getString("orig_refresh_$pkg", null)?.let {
            if (it.isNotBlank() && it != "null")
                ShizukuHelper.exec(
                    "settings put system peak_refresh_rate $it")
        }
        prefs.getString("orig_fps_$pkg", null)?.let {
            if (it.isNotBlank() && it != "null")
                ShizukuHelper.exec(
                    "settings put global fps_limit $it")
        }
        prefs.getString("orig_color_$pkg", null)?.let {
            if (it.isNotBlank() && it != "null")
                ShizukuHelper.exec(
                    "settings put secure color_mode $it")
        }

        prefs.edit()
            .remove("orig_density_$pkg")
            .remove("orig_size_$pkg")
            .remove("orig_refresh_$pkg")
            .remove("orig_fps_$pkg")
            .remove("orig_color_$pkg")
            .putBoolean("has_original_$pkg", false)
            .apply()
    }

    suspend fun emergencyResetAll() = withContext(Dispatchers.IO) {
        ShizukuHelper.exec("wm density reset")
        ShizukuHelper.exec("wm size reset")
        prefs.edit().clear().apply()
    }

    suspend fun watchdogRestore() = withContext(Dispatchers.IO) {
        val keys = prefs.all.keys.toList()
        for (key in keys) {
            if (key.startsWith("has_original_") &&
                key != "has_original_") {
                val pkg = key.removePrefix("has_original_")
                if (prefs.getBoolean(key, false)) {
                    restore(pkg)
                }
            }
        }
    }
}
