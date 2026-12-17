package com.zimba.service

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.R
import com.zimba.aim.AimEngine
import com.zimba.aim.AimInjector
import com.zimba.aim.Detector
import com.zimba.aim.HeadshotDragController
import com.zimba.aim.TouchObserver
import com.zimba.app.LocaleManager
import com.zimba.app.MainActivity
import com.zimba.data.Macro
import com.zimba.data.MacroEvent
import com.zimba.data.MacroEventType
import com.zimba.data.MacroRepository
import com.zimba.data.TouchSettingsManager
import com.zimba.gamespace.DisplayStateManager
import com.zimba.gamespace.GameListManager
import com.zimba.gamespace.PerGameSettingsRepository
import com.zimba.monitor.PerformanceMonitor
import com.zimba.shizuku.ShizukuHelper
import com.zimba.tools.CrosshairOverlay
import com.zimba.tools.MacroTriggerOverlay
import com.zimba.tools.ScreenshotHelper
import com.zimba.tools.TimerOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Foreground service hosting the draggable green-themed Zimba in-game HUD overlay,
 * Macro triggers, TouchInputFilter (Sensitivity & Auto Drag), crosshair, timer,
 * Auto Drag Headshot, and auto-restore.
 */
class FloatingService : Service() {

    companion object {
        const val ACTION_START = "com.zimba.service.START"
        const val ACTION_STOP_RESTORE = "com.zimba.service.STOP_RESTORE"
        const val EXTRA_GAME_PACKAGE = "extra_game_package"
        const val EXTRA_MEDIA_INTENT = "extra_media_intent"
        const val EXTRA_MEDIA_RESULT_CODE = "extra_media_result_code"

        private const val CHANNEL_ID = "zimba_performance_channel"
        private const val NOTIFICATION_ID = 1001

        private val _isRunning = MutableStateFlow(false)
        val isRunningFlow = _isRunning

        fun start(
            context: Context,
            gamePackage: String,
            mediaIntent: Intent? = null,
            mediaResultCode: Int = -1
        ) {
            val intent = Intent(context, FloatingService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_GAME_PACKAGE, gamePackage)
                if (mediaIntent != null && mediaResultCode != -1) {
                    putExtra(EXTRA_MEDIA_INTENT, mediaIntent)
                    putExtra(EXTRA_MEDIA_RESULT_CODE, mediaResultCode)
                }
            }
            context.startForegroundService(intent)
        }

        fun stopAndRestore(context: Context) {
            val intent = Intent(context, FloatingService::class.java).apply {
                action = ACTION_STOP_RESTORE
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var crosshairOverlay: CrosshairOverlay
    private lateinit var timerOverlay: TimerOverlay
    private lateinit var touchInputFilter: TouchInputFilter
    private lateinit var macroTriggerOverlay: MacroTriggerOverlay

    private var overlayView: ComposeView? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null
    private var snapAnimator: ValueAnimator? = null
    private var savedBubbleX: Int = 0
    private var savedBubbleY: Int = 0
    private var hasSavedBubblePos: Boolean = false

    private var targetGamePackage: String = ""
    private var lastMediaIntent: Intent? = null
    private var lastMediaResultCode: Int = -1
    private var gameWatcherJob: Job? = null
    private var overlaySyncJob: Job? = null
    private var isRestoringOrStopping = false

    // Auto Drag Headshot components
    private var touchObserver: TouchObserver? = null
    private var aimController: HeadshotDragController? = null
    private var detector: Detector? = null
    private var aimInjector: AimInjector? = null
    private var watchdogJob: Job? = null

    private val isExpandedState = mutableStateOf(false)
    private val hudSectionState = mutableStateOf(HudSection.MAIN)
    private val isDndEnabledState = mutableStateOf(false)
    private val isCrosshairEnabledState = mutableStateOf(false)
    private val dragAreaEditingState = mutableStateOf(false)
    private val macroPlacementState = mutableStateOf(false)
    private val brightnessState = mutableFloatStateOf(0.6f)
    private val volumeState = mutableFloatStateOf(0.7f)
    private val statusFeedbackState = mutableStateOf("")

    override fun onCreate() {
        super.onCreate()
        PerGameSettingsRepository.init(this)
        LocaleManager.init(this)
        TouchSettingsManager.init(this)
        MacroRepository.initAndSeedIfEmpty(this)

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        crosshairOverlay = CrosshairOverlay(this)
        timerOverlay = TimerOverlay(this)
        touchInputFilter = TouchInputFilter(this)
        macroTriggerOverlay = MacroTriggerOverlay(this, serviceScope)

        initAudioAndBrightnessLevels()
        createNotificationChannel()
    }

    private fun initAudioAndBrightnessLevels() {
        try {
            val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            val cur = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            volumeState.floatValue = (cur.toFloat() / max).coerceIn(0f, 1f)
        } catch (_: Throwable) {
        }
        try {
            val b = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 150)
            brightnessState.floatValue = (b / 255f).coerceIn(0.05f, 1f)
        } catch (_: Throwable) {
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_RESTORE -> {
                serviceScope.launch {
                    if (targetGamePackage.isNotBlank()) {
                        DisplayStateManager(applicationContext).restore(targetGamePackage)
                    }
                    stopAimFeature()
                    cleanupAndRestore(showNotification = true)
                }
                return START_NOT_STICKY
            }
            else -> {
                val pkg = intent?.getStringExtra(EXTRA_GAME_PACKAGE)
                    ?: PerGameSettingsRepository.getActiveSnapshot(this)?.activeGamePackage
                    ?: ""
                targetGamePackage = pkg
                lastMediaIntent = if (Build.VERSION.SDK_INT >= 33) {
                    intent?.getParcelableExtra(EXTRA_MEDIA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent?.getParcelableExtra(EXTRA_MEDIA_INTENT)
                }
                lastMediaResultCode = intent?.getIntExtra(EXTRA_MEDIA_RESULT_CODE, -1) ?: -1

                val initialSettings = if (pkg.isNotBlank()) {
                    PerGameSettingsRepository.getGameSettings(this, pkg)
                } else {
                    null
                }
                isDndEnabledState.value = initialSettings?.dndOnLaunch ?: false

                startForegroundCompat(buildNotification(pkg))
                _isRunning.value = true

                PerformanceMonitor.startMonitoring(this) { targetGamePackage }
                showFloatingOverlay()
                startOverlaySyncLoop()
                startGameExitWatcher()

                // Start Auto Drag Headshot only for FF or FF Max
                val isFF = pkg == "com.dts.freefireth" || pkg == "com.dts.freefiremax"
                if (isFF) {
                    startAimFeature()
                    startWatchdog(pkg)
                }

                // Silently prepare touch engine & pointer speed via Shizuku if active
                if (ShizukuHelper.isActive()) {
                    serviceScope.launch(Dispatchers.IO) {
                        val ts = TouchSettingsManager.current
                        if (ts.autodragEnabled || ts.sensitivityEnabled || ts.macroOverlayVisible) {
                            TouchGestureDispatcher.ensureTouchEngineViaShizuku(this@FloatingService)
                        }
                        if (ts.sensitivityEnabled) {
                            TouchGestureDispatcher.syncPointerSpeedViaShizuku()
                        }
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        _isRunning.value = false
        gameWatcherJob?.cancel()
        overlaySyncJob?.cancel()
        watchdogJob?.cancel()
        stopAimFeature()
        if (targetGamePackage.isNotBlank()) {
            serviceScope.launch {
                DisplayStateManager(applicationContext).restore(targetGamePackage)
            }
        }
        removeFloatingOverlay()
        crosshairOverlay.hide()
        timerOverlay.hide()
        touchInputFilter.detach()
        macroTriggerOverlay.hideAll()
        serviceScope.cancel()
    }

    // === Auto Drag Headshot components ===

    private fun startAimFeature() {
        if (!Settings.canDrawOverlays(this)) return
        stopAimFeature()
        touchObserver = TouchObserver(this).also { it.start() }
        aimInjector = AimInjector()
        aimController = HeadshotDragController(
            resources.displayMetrics.widthPixels,
            resources.displayMetrics.heightPixels,
            touchObserver!!,
            aimInjector!!
        )
        detector = Detector(this) { target ->
            aimController?.onDetection(target)
        }
        detector?.start(lastMediaIntent, lastMediaResultCode)
    }

    private fun stopAimFeature() {
        detector?.stop(); detector = null
        aimController?.release(); aimController = null
        touchObserver?.stop(); touchObserver = null
        aimInjector = null
    }

    private fun startWatchdog(pkg: String) {
        watchdogJob?.cancel()
        watchdogJob = serviceScope.launch {
            delay(30 * 60 * 1000L)
            if (pkg.isNotBlank()) {
                DisplayStateManager(applicationContext).restore(pkg)
            }
            stopAimFeature()
            stopSelf()
        }
    }

    private fun startOverlaySyncLoop() {
        overlaySyncJob?.cancel()
        overlaySyncJob = serviceScope.launch {
            combine(
                TouchSettingsManager.settingsFlow,
                MacroRepository.getAll(this@FloatingService),
                ZimbaTouchService.isConnected
            ) { settings, macros, _ ->
                settings to macros
            }.collect { (settings, macros) ->
                touchInputFilter.syncWithSettings(settings, dragAreaEditingState.value)
                macroTriggerOverlay.syncMacros(
                    macros = macros,
                    overlayVisible = settings.macroOverlayVisible,
                    placementMode = macroPlacementState.value,
                    onExitPlacementMode = {
                        macroPlacementState.value = false
                        setOverlayExpanded(true)
                    }
                )
            }
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.perf_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.perf_channel_desc)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(gamePackage: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingService::class.java).apply { action = ACTION_STOP_RESTORE },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val subtitle = if (gamePackage.isNotBlank()) {
            "Boosting $gamePackage"
        } else {
            "Green Mode monitoring active"
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setContentTitle("Zimba Performance")
            .setContentText(subtitle)
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Restore & Exit", stopIntent)
            .build()
    }

    private fun startGameExitWatcher() {
        gameWatcherJob?.cancel()
        if (targetGamePackage.isBlank()) return

        gameWatcherJob = serviceScope.launch {
            delay(6500L)
            var awayCount = 0
            while (isActive && !isRestoringOrStopping) {
                val activePkg = PerformanceMonitor.metrics.value.activePackage
                if (activePkg.isNotBlank()) {
                    val isStillInGame = activePkg == targetGamePackage
                    val isTransientSystem = activePkg == packageName ||
                        activePkg.contains("permissioncontroller") ||
                        activePkg == "com.android.systemui" ||
                        activePkg == "moe.shizuku.privileged.api"

                    if (isStillInGame) {
                        awayCount = 0
                    } else if (!isTransientSystem) {
                        awayCount++
                        if (awayCount >= 3) {
                            cleanupAndRestore(showNotification = true)
                            break
                        }
                    }
                }
                delay(1000L)
            }
        }
    }

    private suspend fun cleanupAndRestore(showNotification: Boolean) {
        if (isRestoringOrStopping) return
        isRestoringOrStopping = true
        crosshairOverlay.hide()
        timerOverlay.hide()
        touchInputFilter.detach()
        macroTriggerOverlay.hideAll()
        removeFloatingOverlay()
        if (targetGamePackage.isNotBlank()) {
            DisplayStateManager(applicationContext).restore(targetGamePackage)
        }
        stopAimFeature()
        GameListManager.restoreOriginalSettings(this@FloatingService, showNotification = showNotification)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showFloatingOverlay() {
        if (overlayView != null) return

        val density = resources.displayMetrics.density
        val lifecycleOwner = OverlayLifecycleOwner().apply {
            performRestore(null)
            handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            handleLifecycleEvent(Lifecycle.Event.ON_START)
            handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        overlayLifecycleOwner = lifecycleOwner

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (10 * density).toInt()
            y = (140 * density).toInt()
        }
        overlayParams = params
        savedBubbleX = params.x
        savedBubbleY = params.y

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setContent {
                val metrics by PerformanceMonitor.metrics.collectAsState()
                val timerState by timerOverlay.state.collectAsState()
                val touchSettings by TouchSettingsManager.settingsFlow.collectAsState()
                val macros by MacroRepository.getAll(this@FloatingService).collectAsState(initial = emptyList())
                val accConnected by ZimbaTouchService.isConnected.collectAsState()
                val privilegeState by ShizukuHelper.state.collectAsState()
                val shizukuConnected = privilegeState.isConnected

                FloatingHudOverlayUi(
                    expanded = isExpandedState.value,
                    section = hudSectionState.value,
                    targetGamePackage = targetGamePackage,
                    metrics = metrics,
                    timerState = timerState,
                    touchSettings = touchSettings,
                    macros = macros,
                    accessibilityConnected = accConnected,
                    shizukuActive = shizukuConnected,
                    dndEnabled = isDndEnabledState.value,
                    crosshairEnabled = isCrosshairEnabledState.value,
                    dragAreaEditing = dragAreaEditingState.value,
                    brightnessFraction = brightnessState.floatValue,
                    volumeFraction = volumeState.floatValue,
                    statusFeedback = statusFeedbackState.value,
                    onSectionChange = { hudSectionState.value = it },
                    onToggleExpand = { expand ->
                        setOverlayExpanded(expand)
                    },
                    onToggleAutoDrag = {
                        val next = !touchSettings.autodragEnabled
                        TouchSettingsManager.updateAsync(this@FloatingService) {
                            it.copy(autodragEnabled = next)
                        }
                        if (next && shizukuConnected && !accConnected) {
                            serviceScope.launch(Dispatchers.IO) {
                                TouchGestureDispatcher.ensureTouchEngineViaShizuku(this@FloatingService)
                            }
                        }
                        statusFeedbackState.value = when {
                            !next -> "Auto Drag OFF"
                            accConnected -> "Auto Drag ON"
                            shizukuConnected -> "Auto Drag ON (Shizuku)"
                            else -> "Auto Drag ON (Setup needed)"
                        }
                    },
                    onToggleCrosshair = {
                        val next = !isCrosshairEnabledState.value
                        isCrosshairEnabledState.value = next
                        if (next) crosshairOverlay.show() else crosshairOverlay.hide()
                    },
                    onToggleDnd = {
                        val next = !isDndEnabledState.value
                        isDndEnabledState.value = next
                        serviceScope.launch {
                            val ok = GameListManager.setDndEnabled(next)
                            statusFeedbackState.value = if (ok) {
                                if (next) "DND ON (zen_mode=1)" else "DND OFF"
                            } else {
                                "DND requires Shizuku privilege"
                            }
                        }
                    },
                    onToggleMonitorMini = {
                        TouchSettingsManager.updateAsync(this@FloatingService) {
                            it.copy(monitorMiniVisible = !it.monitorMiniVisible)
                        }
                    },
                    onKillBackground = {
                        serviceScope.launch {
                            val count = GameListManager.killBackgroundApps(
                                this@FloatingService,
                                targetGamePackage
                            )
                            statusFeedbackState.value = if (count > 0) {
                                "Force-stopped $count apps"
                            } else {
                                "No apps stopped (check Shizuku)"
                            }
                        }
                    },
                    onTimerStartPause = {
                        if (timerState.isRunning) timerOverlay.pause() else timerOverlay.startOrResume()
                    },
                    onTimerReset = { timerOverlay.reset() },
                    onTakeScreenshot = {
                        serviceScope.launch {
                            val res = ScreenshotHelper.captureScreenshot(this@FloatingService)
                            statusFeedbackState.value = res.message
                        }
                    },
                    onBrightnessChange = { fraction ->
                        brightnessState.floatValue = fraction
                        val level = (fraction * 255f).roundToInt().coerceIn(10, 255)
                        serviceScope.launch {
                            if (ShizukuHelper.isActive()) {
                                ShizukuHelper.exec("settings put system screen_brightness $level")
                            }
                        }
                    },
                    onVolumeChange = { fraction ->
                        volumeState.floatValue = fraction
                        try {
                            val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            audio.setStreamVolume(
                                AudioManager.STREAM_MUSIC,
                                (fraction * max).roundToInt().coerceIn(0, max),
                                0
                            )
                        } catch (_: Throwable) {
                        }
                    },
                    onSaveSensitivity = { updated ->
                        TouchSettingsManager.updateAsync(this@FloatingService) { updated }
                        dragAreaEditingState.value = false
                        touchInputFilter.syncWithSettings(updated, editorMode = false)
                        if (ShizukuHelper.isActive()) {
                            serviceScope.launch(Dispatchers.IO) {
                                TouchGestureDispatcher.syncPointerSpeedViaShizuku()
                                if (updated.sensitivityEnabled) {
                                    TouchGestureDispatcher.ensureTouchEngineViaShizuku(this@FloatingService)
                                }
                            }
                        }
                        statusFeedbackState.value = "SAVED (X:${String.format(Locale.US, "%.2f", updated.axisXScale)} Y:${String.format(Locale.US, "%.2f", updated.axisYScale)})"
                    },
                    onToggleDragAreaEditor = { editing ->
                        dragAreaEditingState.value = editing
                        touchInputFilter.syncWithSettings(touchSettings, editorMode = editing)
                        if (editing) {
                            setOverlayExpanded(false)
                        }
                    },
                    onUpdateMacro = { updatedMacro ->
                        serviceScope.launch(Dispatchers.IO) {
                            MacroRepository.updateMacro(this@FloatingService, updatedMacro)
                        }
                    },
                    onCreateQuickMacro = {
                        serviceScope.launch(Dispatchers.IO) {
                            val nextIndex = macros.size + 1
                            val newMacro = Macro(
                                name = "Custom Macro $nextIndex",
                                triggerKey = "T$nextIndex",
                                triggerX = 0.72f,
                                triggerY = 0.45f
                            )
                            MacroRepository.saveMacroWithEvents(
                                this@FloatingService,
                                newMacro,
                                listOf(
                                    MacroEvent(
                                        macroId = 0L,
                                        order = 0,
                                        type = MacroEventType.TAP,
                                        x1 = 0.85f,
                                        y1 = 0.80f,
                                        durationMs = 35L
                                    )
                                )
                            )
                        }
                    },
                    onEnterMacroPlacement = {
                        val nextVisible = !touchSettings.macroOverlayVisible || !macroPlacementState.value
                        TouchSettingsManager.updateAsync(this@FloatingService) {
                            it.copy(macroOverlayVisible = true)
                        }
                        if (ShizukuHelper.isActive()) {
                            serviceScope.launch(Dispatchers.IO) {
                                TouchGestureDispatcher.ensureTouchEngineViaShizuku(this@FloatingService)
                            }
                        }
                        macroPlacementState.value = nextVisible
                        if (nextVisible) {
                            setOverlayExpanded(false)
                        }
                    },
                    onOpenAccessibilitySettings = {
                        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        startActivity(intent)
                    },
                    onStopAndRestore = {
                        serviceScope.launch {
                            cleanupAndRestore(showNotification = true)
                        }
                    }
                )
            }
        }

        // Drag with edge snapping when collapsed
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        composeView.setOnTouchListener { view, event ->
            if (isExpandedState.value) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) {
                        moved = true
                        params.x = initialX + dx
                        params.y = (initialY + dy).coerceAtLeast(0)
                        try {
                            windowManager.updateViewLayout(view, params)
                        } catch (_: Throwable) {
                        }
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        snapToNearestEdge(view, params)
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }

        try {
            windowManager.addView(composeView, params)
            overlayView = composeView
        } catch (_: Throwable) {
            overlayView = null
        }
    }

    private fun setOverlayExpanded(expand: Boolean) {
        snapAnimator?.cancel()
        isExpandedState.value = expand
        if (!expand) {
            hudSectionState.value = HudSection.MAIN
        }
        val view = overlayView ?: return
        val params = overlayParams ?: return
        val metrics = resources.displayMetrics
        val density = metrics.density
        val margin = (8 * density).toInt()
        val screenW = metrics.widthPixels
        val screenH = metrics.heightPixels

        if (expand) {
            if (!hasSavedBubblePos) {
                savedBubbleX = params.x
                savedBubbleY = params.y
                hasSavedBubblePos = true
            }
            val panelW = (264 * density).toInt().coerceAtMost((screenW - margin * 2).coerceAtLeast(180))
            val estPanelH = (400 * density).toInt().coerceAtMost((screenH - margin * 2).coerceAtLeast(220))
            params.width = panelW
            params.height = WindowManager.LayoutParams.WRAP_CONTENT
            params.x = params.x.coerceIn(margin, (screenW - panelW - margin).coerceAtLeast(margin))
            params.y = params.y.coerceIn(margin, (screenH - estPanelH - margin).coerceAtLeast(margin))
        } else {
            params.width = WindowManager.LayoutParams.WRAP_CONTENT
            params.height = WindowManager.LayoutParams.WRAP_CONTENT
            if (hasSavedBubblePos) {
                val bubbleSize = (54 * density).toInt()
                params.x = savedBubbleX.coerceIn(margin, (screenW - bubbleSize - margin).coerceAtLeast(margin))
                params.y = savedBubbleY.coerceIn(margin, (screenH - bubbleSize - margin).coerceAtLeast(margin))
                hasSavedBubblePos = false
            }
        }
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Throwable) {
        }
    }

    private fun snapToNearestEdge(view: View, params: WindowManager.LayoutParams) {
        if (isExpandedState.value) return
        snapAnimator?.cancel()
        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val margin = (8 * resources.displayMetrics.density).toInt()
        val viewWidth = view.width.coerceAtLeast((48 * resources.displayMetrics.density).toInt())
        val viewHeight = view.height.coerceAtLeast((48 * resources.displayMetrics.density).toInt())
        params.y = params.y.coerceIn(margin, (screenHeight - viewHeight - margin).coerceAtLeast(margin))
        val targetX = if (params.x + viewWidth / 2 < screenWidth / 2) {
            margin
        } else {
            (screenWidth - viewWidth - margin).coerceAtLeast(margin)
        }
        savedBubbleX = targetX
        savedBubbleY = params.y
        snapAnimator = ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 180L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                if (isExpandedState.value) return@addUpdateListener
                params.x = anim.animatedValue as Int
                try {
                    windowManager.updateViewLayout(view, params)
                } catch (_: Throwable) {
                }
            }
            start()
        }
    }

    private fun removeFloatingOverlay() {
        overlayView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: Throwable) {
            }
        }
        overlayView = null
        overlayLifecycleOwner?.let { owner ->
            owner.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            owner.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            owner.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            owner.viewModelStore.clear()
        }
        overlayLifecycleOwner = null
    }
}

private class OverlayLifecycleOwner :
    LifecycleOwner,
    SavedStateRegistryOwner,
    ViewModelStoreOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val viewModelStore: ViewModelStore = ViewModelStore()

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    fun performRestore(bundle: android.os.Bundle?) {
        savedStateController.performRestore(bundle)
    }

    fun handleLifecycleEvent(event: Lifecycle.Event) {
        lifecycleRegistry.handleLifecycleEvent(event)
    }
    }
