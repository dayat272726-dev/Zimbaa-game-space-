package com.zimba.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.zimba.app.ui.OnboardingScreen
import com.zimba.app.ui.theme.JetBrainsMonoFontFamily
import com.zimba.app.ui.theme.ZimbaLightGreen
import com.zimba.app.ui.theme.ZimbaNeonGreen
import com.zimba.app.ui.theme.ZimbaTheme
import com.zimba.data.MacroRepository
import com.zimba.data.TouchSettingsManager
import com.zimba.gamespace.GameListManager
import com.zimba.gamespace.PerGameSettingsRepository
import com.zimba.monitor.PerformanceMonitor
import com.zimba.shizuku.ShizukuHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val LocalZimbaErrorReporter = staticCompositionLocalOf<(String, Throwable) -> Unit> {
    { location, throwable ->
        Log.e("Zimba", "Compose error at $location", throwable)
    }
}

private enum class AppStage {
    SPLASH,
    ONBOARDING,
    MAIN
}

class MainActivity : ComponentActivity() {

    companion object {
        private const val TAG = "ZimbaMainActivity"

        @Volatile
        private var instance: MainActivity? = null

        /**
         * Digunakan oleh screen (mis. Game Space) untuk request boost + MediaProjection.
         * Kalau instance null (activity sudah ditutup), return false.
         */
        fun requestBoost(packageName: String): Boolean {
            val act = instance ?: return false
            act.requestBoostWithCapture(packageName)
            return true
        }
    }

    private var pendingBoostPackage: String? = null

    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val pkg = pendingBoostPackage
        pendingBoostPackage = null
        if (pkg == null) return@registerForActivityResult

        lifecycleScope.launch {
            val intent: Intent? = result.data
            val code = result.resultCode

            if (code == Activity.RESULT_OK && intent != null) {
                Log.d(TAG, "MediaProjection granted for $pkg")
                GameListManager.activateBoostAndLaunch(
                    this@MainActivity, pkg, intent, code
                )
            } else {
                Log.w(TAG, "MediaProjection denied")
                Toast.makeText(
                    this@MainActivity,
                    "Screen capture denied — Auto Drag disabled",
                    Toast.LENGTH_LONG
                ).show()
                GameListManager.activateBoostAndLaunch(
                    this@MainActivity, pkg, null, -1
                )
            }
        }
    }

    /**
     * Request MediaProjection permission dulu, lalu boost.
     * Dipanggil dari Game Space saat user tap "Boost".
     */
    fun requestBoostWithCapture(packageName: String) {
        pendingBoostPackage = packageName
        try {
            val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE)
                as MediaProjectionManager
            mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
        } catch (e: Exception) {
            Log.e(TAG, "MediaProjection launch failed: ${e.message}")
            pendingBoostPackage = null
            lifecycleScope.launch {
                GameListManager.activateBoostAndLaunch(
                    this@MainActivity, packageName, null, -1
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        instance = this

        try {
            enableEdgeToEdge()
        } catch (t: Throwable) {
            Log.e("Zimba", "MainActivity.onCreate: enableEdgeToEdge failed", t)
        }

        val appCtx = applicationContext
        try {
            PerGameSettingsRepository.init(appCtx)
        } catch (t: Throwable) {
            Log.e("Zimba", "MainActivity.onCreate: PerGameSettingsRepository.init failed", t)
        }
        try {
            LocaleManager.init(appCtx)
        } catch (t: Throwable) {
            Log.e("Zimba", "MainActivity.onCreate: LocaleManager.init failed", t)
        }
        try {
            TouchSettingsManager.init(appCtx)
        } catch (t: Throwable) {
            Log.e("Zimba", "MainActivity.onCreate: TouchSettingsManager.init failed", t)
        }
        try {
            MacroRepository.initAndSeedIfEmpty(appCtx)
        } catch (t: Throwable) {
            Log.e("Zimba", "MainActivity.onCreate: MacroRepository.initAndSeedIfEmpty failed", t)
        }
        try {
            ShizukuHelper.init(appCtx)
        } catch (t: Throwable) {
            Log.e("Zimba", "MainActivity.onCreate: ShizukuHelper.init failed", t)
        }
        try {
            PerformanceMonitor.startMonitoring(appCtx) {
                try {
                    PerGameSettingsRepository.getActiveSnapshot(appCtx)?.activeGamePackage
                } catch (t: Throwable) {
                    Log.e("Zimba", "PerformanceMonitor targetPackageProvider failed", t)
                    null
                }
            }
        } catch (t: Throwable) {
            Log.e("Zimba", "MainActivity.onCreate: PerformanceMonitor.startMonitoring failed", t)
        }

        try {
            setContent {
                val errorReporter: (String, Throwable) -> Unit = remember {
                    { location, throwable ->
                        Log.e("Zimba", "UI error at $location", throwable)
                    }
                }
                CompositionLocalProvider(LocalZimbaErrorReporter provides errorReporter) {
                    ZimbaTheme {
                        val privilegeState by ShizukuHelper.state.collectAsState()
                        val onboardingDone = remember {
                            runCatching {
                                PerGameSettingsRepository.isOnboardingCompleted(appCtx)
                            }.onFailure { t ->
                                errorReporter("MainActivity.isOnboardingCompleted", t)
                            }.getOrDefault(false)
                        }
                        var stage by remember { mutableStateOf(AppStage.SPLASH) }
                        var pendingCrashLog by remember {
                            mutableStateOf(
                                runCatching { ZimbaApplication.readLastCrash(appCtx) }.getOrNull()
                            )
                        }
                        val clipboardManager = LocalClipboardManager.current

                        LaunchedEffect(stage) {
                            Log.d("Zimba", "MainActivity stage -> $stage (onboardingDone=$onboardingDone)")
                        }

                        AnimatedContent(
                            targetState = stage,
                            label = "ZimbaStageTransition"
                        ) { currentStage ->
                            when (currentStage) {
                                AppStage.SPLASH -> {
                                    ZimbaSplashScreen(
                                        onSplashFinished = {
                                            stage = if (onboardingDone) AppStage.MAIN else AppStage.ONBOARDING
                                        }
                                    )
                                }
                                AppStage.ONBOARDING -> {
                                    if (onboardingDone) {
                                        BackHandler { stage = AppStage.MAIN }
                                    }
                                    OnboardingScreen(
                                        privilegeState = privilegeState,
                                        onContinue = {
                                            runCatching {
                                                PerGameSettingsRepository.setOnboardingCompleted(appCtx, true)
                                            }.onFailure { t ->
                                                errorReporter("Onboarding.setCompleted", t)
                                            }
                                            stage = AppStage.MAIN
                                        },
                                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                                    )
                                }
                                AppStage.MAIN -> {
                                    ZimbaMainShell(
                                        onOpenActivationGuide = {
                                            stage = AppStage.ONBOARDING
                                        }
                                    )
                                }
                            }
                        }

                        if (stage != AppStage.SPLASH && !pendingCrashLog.isNullOrBlank()) {
                            val crashText = pendingCrashLog.orEmpty()
                            AlertDialog(
                                onDismissRequest = {
                                    ZimbaApplication.clearLastCrash(appCtx)
                                    pendingCrashLog = null
                                },
                                containerColor = Color(0xFF141C14),
                                title = {
                                    Text(
                                        text = "Crash Log Terakhir",
                                        color = ZimbaNeonGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                text = {
                                    Column(
                                        modifier = Modifier.verticalScroll(rememberScrollState())
                                    ) {
                                        Text(
                                            text = crashText,
                                            color = Color.White,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp
                                        )
                                    }
                                },
                                confirmButton = {
                                    TextButton(
                                        onClick = {
                                            runCatching {
                                                clipboardManager.setText(AnnotatedString(crashText))
                                                Toast.makeText(
                                                    this@MainActivity,
                                                    "Crash log disalin",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    ) {
                                        Text("Salin Log", color = ZimbaNeonGreen)
                                    }
                                },
                                dismissButton = {
                                    TextButton(
                                        onClick = {
                                            ZimbaApplication.clearLastCrash(appCtx)
                                            pendingCrashLog = null
                                        }
                                    ) {
                                        Text("Tutup", color = ZimbaLightGreen)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            Log.e("Zimba", "MainActivity.onCreate: setContent failed", t)
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            ShizukuHelper.refreshState(applicationContext)
        } catch (t: Throwable) {
            Log.e("Zimba", "MainActivity.onResume: ShizukuHelper.refreshState failed", t)
        }
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }
}

@Composable
private fun ZimbaSplashScreen(
    onSplashFinished: () -> Unit
) {
    val pulseScale = remember { Animatable(0.88f) }
    val glowAlpha = remember { Animatable(0.35f) }

    LaunchedEffect(Unit) {
        pulseScale.animateTo(
            targetValue = 1.08f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
        glowAlpha.animateTo(
            targetValue = 0.95f,
            animationSpec = tween(durationMillis = 280)
        )
        pulseScale.animateTo(
            targetValue = 1.0f,
            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
        )
        delay(220L)
        onSplashFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.scale(pulseScale.value)
        ) {
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    ZimbaNeonGreen.copy(alpha = glowAlpha.value * 0.45f),
                                    Color.Transparent
                                )
                            ),
                            radius = size.maxDimension * 0.95f
                        )
                    }
                    .background(Color(0xFF0A0E0A), RoundedCornerShape(28.dp))
                    .border(2.5.dp, ZimbaNeonGreen, RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Z",
                    color = ZimbaNeonGreen,
                    fontSize = 62.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "ZIMBA",
                style = MaterialTheme.typography.displaySmall,
                color = ZimbaNeonGreen,
                letterSpacing = 6.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "GREEN PERFORMANCE ENGINE",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = ZimbaLightGreen,
                modifier = Modifier.alpha(glowAlpha.value)
            )
        }
    }
}
