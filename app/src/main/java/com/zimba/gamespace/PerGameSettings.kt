package com.zimba.gamespace

import android.content.Context
import android.content.SharedPreferences
import com.zimba.app.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

enum class ColorMode(val label: String, val systemValue: Int) {
    NATURAL("Natural", 0),
    VIVID("Vivid", 1),
    GAME("Game", 2);

    companion object {
        fun fromName(name: String?): ColorMode =
            entries.firstOrNull { it.name == name } ?: GAME
    }
}

data class PerGameSettings(
    val packageName: String,
    val boostEnabled: Boolean = false,
    val refreshRateHz: Int = 90,
    val fpsLimit: Int = 60,
    val resolutionScale: Float = 1.0f,
    val colorMode: ColorMode = ColorMode.GAME,
    val dndOnLaunch: Boolean = false,
    val lightTextureBeta: Boolean = false,
    val neckLockBeta: Boolean = false,
    val eqEnabledBeta: Boolean = false,
    val eqBands: List<Float> = listOf(0f, 0f, 0f, 0f, 0f)
)

data class DisplaySnapshot(
    val activeGamePackage: String,
    val peakRefreshRate: String,
    val minRefreshRate: String,
    val fpsLimit: String,
    val colorMode: String,
    val zenMode: String,
    val wmSize: String,
    val wmDensity: String,
    val capturedAtMs: Long
)

data class TouchProfile(
    val id: String,
    val label: String,
    val gamePackage: String,
    val estimatedHz: Int,
    val deadZonesDetected: Int,
    val ghostTouchesDetected: Int,
    val timestampMs: Long
)

/**
 * SharedPreferences-backed repository for per-game tuning profiles,
 * original display snapshots (for guaranteed restoration), kill-list selections,
 * and Touch Lab profiles.
 */
object PerGameSettingsRepository {

    private const val PREFS_NAME = "zimba_game_space_prefs"
    private const val KEY_ONBOARDING_DONE = "onboarding_done"
    private const val KEY_PINNED_PACKAGES = "pinned_game_packages"
    private const val KEY_KILL_PACKAGES = "kill_background_packages"
    private const val KEY_ACTIVE_SNAPSHOT = "active_display_snapshot"
    private const val KEY_DEFAULT_PREFIX = "default_profile"
    private const val KEY_GAME_PREFIX = "game_profile_"
    private const val KEY_TOUCH_PROFILES = "touch_profiles_json"
    private const val KEY_APP_LANGUAGE = "app_language_code"

    private lateinit var prefs: SharedPreferences

    private val _activeBoostPackage = MutableStateFlow<String?>(null)
    val activeBoostPackage: StateFlow<String?> = _activeBoostPackage.asStateFlow()

    private val _settingsVersion = MutableStateFlow(0)
    val settingsVersion: StateFlow<Int> = _settingsVersion.asStateFlow()

    fun init(context: Context) {
        if (!::prefs.isInitialized) {
            prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _activeBoostPackage.value = getActiveSnapshot()?.activeGamePackage
        }
    }

    private fun ensurePrefs(context: Context? = null): SharedPreferences {
        if (!::prefs.isInitialized && context != null) {
            init(context)
        }
        return prefs
    }

    fun isOnboardingCompleted(context: Context): Boolean =
        ensurePrefs(context).getBoolean(KEY_ONBOARDING_DONE, false)

    fun setOnboardingCompleted(context: Context, completed: Boolean) {
        ensurePrefs(context).edit().putBoolean(KEY_ONBOARDING_DONE, completed).apply()
    }

    fun getAppLanguage(context: Context): AppLanguage {
        val code = ensurePrefs(context).getString(KEY_APP_LANGUAGE, AppLanguage.INDONESIA.code)
        return AppLanguage.fromCode(code)
    }

    fun setAppLanguage(context: Context, language: AppLanguage) {
        ensurePrefs(context).edit().putString(KEY_APP_LANGUAGE, language.code).apply()
        _settingsVersion.value++
    }

    fun getDefaultSettings(context: Context): PerGameSettings {
        val raw = ensurePrefs(context).getString(KEY_DEFAULT_PREFIX, null)
        return if (raw != null) deserializeSettings("__default__", raw) else PerGameSettings("__default__")
    }

    fun saveDefaultSettings(context: Context, settings: PerGameSettings) {
        ensurePrefs(context).edit()
            .putString(KEY_DEFAULT_PREFIX, serializeSettings(settings))
            .apply()
        _settingsVersion.value++
    }

    fun getGameSettings(context: Context, packageName: String): PerGameSettings {
        val p = ensurePrefs(context)
        val raw = p.getString("$KEY_GAME_PREFIX$packageName", null)
        return if (raw != null) {
            deserializeSettings(packageName, raw)
        } else {
            getDefaultSettings(context).copy(packageName = packageName, boostEnabled = false)
        }
    }

    fun saveGameSettings(context: Context, settings: PerGameSettings) {
        ensurePrefs(context).edit()
            .putString("$KEY_GAME_PREFIX${settings.packageName}", serializeSettings(settings))
            .apply()
        _settingsVersion.value++
    }

    fun getPinnedPackages(context: Context): Set<String> =
        ensurePrefs(context).getStringSet(KEY_PINNED_PACKAGES, emptySet()) ?: emptySet()

    fun togglePinnedPackage(context: Context, packageName: String) {
        val current = getPinnedPackages(context).toMutableSet()
        if (!current.add(packageName)) {
            current.remove(packageName)
        }
        ensurePrefs(context).edit().putStringSet(KEY_PINNED_PACKAGES, current).apply()
        _settingsVersion.value++
    }

    fun getKillPackages(context: Context): Set<String> =
        ensurePrefs(context).getStringSet(KEY_KILL_PACKAGES, emptySet()) ?: emptySet()

    fun setKillPackages(context: Context, packages: Set<String>) {
        ensurePrefs(context).edit().putStringSet(KEY_KILL_PACKAGES, packages).apply()
        _settingsVersion.value++
    }

    fun saveActiveSnapshot(context: Context, snapshot: DisplaySnapshot) {
        val json = JSONObject().apply {
            put("activeGamePackage", snapshot.activeGamePackage)
            put("peakRefreshRate", snapshot.peakRefreshRate)
            put("minRefreshRate", snapshot.minRefreshRate)
            put("fpsLimit", snapshot.fpsLimit)
            put("colorMode", snapshot.colorMode)
            put("zenMode", snapshot.zenMode)
            put("wmSize", snapshot.wmSize)
            put("wmDensity", snapshot.wmDensity)
            put("capturedAtMs", snapshot.capturedAtMs)
        }
        ensurePrefs(context).edit().putString(KEY_ACTIVE_SNAPSHOT, json.toString()).apply()
        _activeBoostPackage.value = snapshot.activeGamePackage
    }

    fun getActiveSnapshot(context: Context? = null): DisplaySnapshot? {
        val p = if (context != null) ensurePrefs(context) else if (::prefs.isInitialized) prefs else return null
        val raw = p.getString(KEY_ACTIVE_SNAPSHOT, null) ?: return null
        return try {
            val json = JSONObject(raw)
            DisplaySnapshot(
                activeGamePackage = json.optString("activeGamePackage", ""),
                peakRefreshRate = json.optString("peakRefreshRate", "null"),
                minRefreshRate = json.optString("minRefreshRate", "null"),
                fpsLimit = json.optString("fpsLimit", "null"),
                colorMode = json.optString("colorMode", "null"),
                zenMode = json.optString("zenMode", "0"),
                wmSize = json.optString("wmSize", ""),
                wmDensity = json.optString("wmDensity", ""),
                capturedAtMs = json.optLong("capturedAtMs", 0L)
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun clearActiveSnapshot(context: Context) {
        ensurePrefs(context).edit().remove(KEY_ACTIVE_SNAPSHOT).apply()
        _activeBoostPackage.value = null
    }

    fun getTouchProfiles(context: Context): List<TouchProfile> {
        val raw = ensurePrefs(context).getString(KEY_TOUCH_PROFILES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        TouchProfile(
                            id = obj.optString("id"),
                            label = obj.optString("label"),
                            gamePackage = obj.optString("gamePackage"),
                            estimatedHz = obj.optInt("estimatedHz", 60),
                            deadZonesDetected = obj.optInt("deadZonesDetected", 0),
                            ghostTouchesDetected = obj.optInt("ghostTouchesDetected", 0),
                            timestampMs = obj.optLong("timestampMs", 0L)
                        )
                    )
                }
            }.sortedByDescending { it.timestampMs }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveTouchProfile(context: Context, profile: TouchProfile) {
        val existing = getTouchProfiles(context).filterNot { it.id == profile.id }
        val updated = listOf(profile) + existing
        val arr = JSONArray()
        updated.take(30).forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("label", item.label)
                put("gamePackage", item.gamePackage)
                put("estimatedHz", item.estimatedHz)
                put("deadZonesDetected", item.deadZonesDetected)
                put("ghostTouchesDetected", item.ghostTouchesDetected)
                put("timestampMs", item.timestampMs)
            })
        }
        ensurePrefs(context).edit().putString(KEY_TOUCH_PROFILES, arr.toString()).apply()
        _settingsVersion.value++
    }

    fun deleteTouchProfile(context: Context, profileId: String) {
        val remaining = getTouchProfiles(context).filterNot { it.id == profileId }
        val arr = JSONArray()
        remaining.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("label", item.label)
                put("gamePackage", item.gamePackage)
                put("estimatedHz", item.estimatedHz)
                put("deadZonesDetected", item.deadZonesDetected)
                put("ghostTouchesDetected", item.ghostTouchesDetected)
                put("timestampMs", item.timestampMs)
            })
        }
        ensurePrefs(context).edit().putString(KEY_TOUCH_PROFILES, arr.toString()).apply()
        _settingsVersion.value++
    }

    private fun serializeSettings(s: PerGameSettings): String {
        return JSONObject().apply {
            put("boostEnabled", s.boostEnabled)
            put("refreshRateHz", s.refreshRateHz)
            put("fpsLimit", s.fpsLimit)
            put("resolutionScale", s.resolutionScale.toDouble())
            put("colorMode", s.colorMode.name)
            put("dndOnLaunch", s.dndOnLaunch)
            put("lightTextureBeta", s.lightTextureBeta)
            put("neckLockBeta", s.neckLockBeta)
            put("eqEnabledBeta", s.eqEnabledBeta)
            put("eqBands", JSONArray(s.eqBands.map { it.toDouble() }))
        }.toString()
    }

    private fun deserializeSettings(packageName: String, raw: String): PerGameSettings {
        return try {
            val json = JSONObject(raw)
            val bandsArr = json.optJSONArray("eqBands")
            val bands = if (bandsArr != null && bandsArr.length() == 5) {
                List(5) { idx -> bandsArr.optDouble(idx, 0.0).toFloat() }
            } else {
                listOf(0f, 0f, 0f, 0f, 0f)
            }
            PerGameSettings(
                packageName = packageName,
                boostEnabled = json.optBoolean("boostEnabled", false),
                refreshRateHz = json.optInt("refreshRateHz", 90),
                fpsLimit = json.optInt("fpsLimit", 60),
                resolutionScale = json.optDouble("resolutionScale", 1.0).toFloat(),
                colorMode = ColorMode.fromName(json.optString("colorMode", ColorMode.GAME.name)),
                dndOnLaunch = json.optBoolean("dndOnLaunch", false),
                lightTextureBeta = json.optBoolean("lightTextureBeta", false),
                neckLockBeta = json.optBoolean("neckLockBeta", false),
                eqEnabledBeta = json.optBoolean("eqEnabledBeta", false),
                eqBands = bands
            )
        } catch (_: Throwable) {
            PerGameSettings(packageName)
        }
    }
}
