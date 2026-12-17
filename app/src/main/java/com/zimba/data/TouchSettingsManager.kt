package com.zimba.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private val Context.touchDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "zimba_touch_settings"
)

data class TouchSettings(
    val sensitivityEnabled: Boolean = false,
    val touchAcceleration: Boolean = false,
    val pointerSpeed: Float = 1.0f,       // 0.5f - 2.0f
    val touchDelayMs: Int = 0,            // 0 - 30 ms
    val axisXScale: Float = 1.36f,        // 0.5f - 2.0f (supports 0.5-1.5+ & video 1.36)
    val axisYScale: Float = 1.73f,        // 0.5f - 2.0f (supports 0.5-1.5+ & video 1.73)
    val autodragEnabled: Boolean = false,
    val autodragStrength: Int = 50,       // 0 - 100 %
    val autodragDamping: Float = 0.25f,   // 0.1 - 0.5
    val autodragStraighten: Float = 5.0f, // 0 - 15 %
    val autodragMaxDistance: Int = 500,   // 200 - 800 px
    val dragAreaXPct: Float = 0.58f,      // Normalized drag zone center X
    val dragAreaYPct: Float = 0.62f,      // Normalized drag zone center Y
    val dragAreaWidthPct: Float = 0.28f,  // Normalized width fraction
    val dragAreaHeightPct: Float = 0.30f, // Normalized height fraction
    val macroOverlayVisible: Boolean = false,
    val monitorMiniVisible: Boolean = false,
    val accidentalTouchGuard: Boolean = false
)

/**
 * DataStore-backed manager for Zimba Sensitivity, Auto Drag, and Drag Area configuration.
 */
object TouchSettingsManager {

    private val KEY_SENSITIVITY_ENABLED = booleanPreferencesKey("sensitivity_enabled")
    private val KEY_TOUCH_ACCELERATION = booleanPreferencesKey("touch_acceleration")
    private val KEY_POINTER_SPEED = floatPreferencesKey("pointer_speed")
    private val KEY_TOUCH_DELAY_MS = intPreferencesKey("touch_delay_ms")
    private val KEY_AXIS_X_SCALE = floatPreferencesKey("axis_x_scale")
    private val KEY_AXIS_Y_SCALE = floatPreferencesKey("axis_y_scale")
    private val KEY_AUTODRAG_ENABLED = booleanPreferencesKey("autodrag_enabled")
    private val KEY_AUTODRAG_STRENGTH = intPreferencesKey("autodrag_strength")
    private val KEY_AUTODRAG_DAMPING = floatPreferencesKey("autodrag_damping")
    private val KEY_AUTODRAG_STRAIGHTEN = floatPreferencesKey("autodrag_straighten")
    private val KEY_AUTODRAG_MAX_DIST = intPreferencesKey("autodrag_max_distance")
    private val KEY_DRAG_X_PCT = floatPreferencesKey("drag_area_x_pct")
    private val KEY_DRAG_Y_PCT = floatPreferencesKey("drag_area_y_pct")
    private val KEY_DRAG_W_PCT = floatPreferencesKey("drag_area_w_pct")
    private val KEY_DRAG_H_PCT = floatPreferencesKey("drag_area_h_pct")
    private val KEY_MACRO_OVERLAY_VISIBLE = booleanPreferencesKey("macro_overlay_visible")
    private val KEY_MONITOR_MINI_VISIBLE = booleanPreferencesKey("monitor_mini_visible")
    private val KEY_ACCIDENTAL_TOUCH_GUARD = booleanPreferencesKey("accidental_touch_guard")

    private const val TAG = "Zimba"
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "TouchSettingsManager coroutine error", throwable)
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val _settings = MutableStateFlow(TouchSettings())
    val settingsFlow: StateFlow<TouchSettings> = _settings.asStateFlow()

    val current: TouchSettings
        get() = _settings.value

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val appContext = context.applicationContext
        scope.launch {
            try {
                appContext.touchDataStore.data
                    .catch { t ->
                        Log.e(TAG, "TouchSettingsManager DataStore read error", t)
                        emit(emptyPreferences())
                    }
                    .map { prefs ->
                        TouchSettings(
                            sensitivityEnabled = prefs[KEY_SENSITIVITY_ENABLED] ?: false,
                            touchAcceleration = prefs[KEY_TOUCH_ACCELERATION] ?: false,
                            pointerSpeed = (prefs[KEY_POINTER_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
                            touchDelayMs = (prefs[KEY_TOUCH_DELAY_MS] ?: 0).coerceIn(0, 30),
                            axisXScale = (prefs[KEY_AXIS_X_SCALE] ?: 1.36f).coerceIn(0.5f, 2.0f),
                            axisYScale = (prefs[KEY_AXIS_Y_SCALE] ?: 1.73f).coerceIn(0.5f, 2.0f),
                            autodragEnabled = prefs[KEY_AUTODRAG_ENABLED] ?: false,
                            autodragStrength = (prefs[KEY_AUTODRAG_STRENGTH] ?: 50).coerceIn(0, 100),
                            autodragDamping = (prefs[KEY_AUTODRAG_DAMPING] ?: 0.25f).coerceIn(0.1f, 0.5f),
                            autodragStraighten = (prefs[KEY_AUTODRAG_STRAIGHTEN] ?: 5.0f).coerceIn(0f, 15f),
                            autodragMaxDistance = (prefs[KEY_AUTODRAG_MAX_DIST] ?: 500).coerceIn(200, 800),
                            dragAreaXPct = (prefs[KEY_DRAG_X_PCT] ?: 0.58f).coerceIn(0.1f, 0.9f),
                            dragAreaYPct = (prefs[KEY_DRAG_Y_PCT] ?: 0.62f).coerceIn(0.1f, 0.9f),
                            dragAreaWidthPct = (prefs[KEY_DRAG_W_PCT] ?: 0.28f).coerceIn(0.12f, 0.8f),
                            dragAreaHeightPct = (prefs[KEY_DRAG_H_PCT] ?: 0.30f).coerceIn(0.12f, 0.8f),
                            macroOverlayVisible = prefs[KEY_MACRO_OVERLAY_VISIBLE] ?: false,
                            monitorMiniVisible = prefs[KEY_MONITOR_MINI_VISIBLE] ?: false,
                            accidentalTouchGuard = prefs[KEY_ACCIDENTAL_TOUCH_GUARD] ?: false
                        )
                    }
                    .collect { loaded ->
                        _settings.value = loaded
                    }
            } catch (t: Throwable) {
                Log.e(TAG, "TouchSettingsManager.init failed", t)
            }
        }
    }

    suspend fun update(context: Context, transform: (TouchSettings) -> TouchSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        try {
            context.applicationContext.touchDataStore.edit { prefs ->
                prefs[KEY_SENSITIVITY_ENABLED] = next.sensitivityEnabled
                prefs[KEY_TOUCH_ACCELERATION] = next.touchAcceleration
                prefs[KEY_POINTER_SPEED] = next.pointerSpeed.coerceIn(0.5f, 2.0f)
                prefs[KEY_TOUCH_DELAY_MS] = next.touchDelayMs.coerceIn(0, 30)
                prefs[KEY_AXIS_X_SCALE] = next.axisXScale.coerceIn(0.5f, 2.0f)
                prefs[KEY_AXIS_Y_SCALE] = next.axisYScale.coerceIn(0.5f, 2.0f)
                prefs[KEY_AUTODRAG_ENABLED] = next.autodragEnabled
                prefs[KEY_AUTODRAG_STRENGTH] = next.autodragStrength.coerceIn(0, 100)
                prefs[KEY_AUTODRAG_DAMPING] = next.autodragDamping.coerceIn(0.1f, 0.5f)
                prefs[KEY_AUTODRAG_STRAIGHTEN] = next.autodragStraighten.coerceIn(0f, 15f)
                prefs[KEY_AUTODRAG_MAX_DIST] = next.autodragMaxDistance.coerceIn(200, 800)
                prefs[KEY_DRAG_X_PCT] = next.dragAreaXPct.coerceIn(0.1f, 0.9f)
                prefs[KEY_DRAG_Y_PCT] = next.dragAreaYPct.coerceIn(0.1f, 0.9f)
                prefs[KEY_DRAG_W_PCT] = next.dragAreaWidthPct.coerceIn(0.12f, 0.8f)
                prefs[KEY_DRAG_H_PCT] = next.dragAreaHeightPct.coerceIn(0.12f, 0.8f)
                prefs[KEY_MACRO_OVERLAY_VISIBLE] = next.macroOverlayVisible
                prefs[KEY_MONITOR_MINI_VISIBLE] = next.monitorMiniVisible
                prefs[KEY_ACCIDENTAL_TOUCH_GUARD] = next.accidentalTouchGuard
            }
        } catch (t: Throwable) {
            Log.e(TAG, "TouchSettingsManager.update failed", t)
        }
    }

    fun updateAsync(context: Context, transform: (TouchSettings) -> TouchSettings) {
        scope.launch { update(context, transform) }
    }
}
