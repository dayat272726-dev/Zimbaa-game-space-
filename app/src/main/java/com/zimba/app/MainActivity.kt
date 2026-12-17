package com.zimba.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zimba.app.ui.OnboardingScreen
import com.zimba.app.ui.theme.JetBrainsMonoFontFamily
import com.zimba.app.ui.theme.ZimbaForestGreen
import com.zimba.app.ui.theme.ZimbaLightGreen
import com.zimba.app.ui.theme.ZimbaNeonGreen
import com.zimba.app.ui.theme.ZimbaTheme
import com.zimba.gamespace.PerGameSettingsRepository
import com.zimba.monitor.PerformanceMonitor
import com.zimba.shizuku.ShizukuHelper
import kotlinx.coroutines.delay

private enum class AppStage {
    SPLASH,
    ONBOARDING,
    MAIN
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PerGameSettingsRepository.init(this)
        ShizukuHelper.init(this)
        PerformanceMonitor.startMonitoring(this) {
            PerGameSettingsRepository.getActiveSnapshot(this)?.activeGamePackage
        }

        setContent {
            ZimbaTheme {
                val privilegeState by ShizukuHelper.state.collectAsState()
                val onboardingDone = remember {
                    PerGameSettingsRepository.isOnboardingCompleted(this)
                }
                var stage by remember { mutableStateOf(AppStage.SPLASH) }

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
                                    PerGameSettingsRepository.setOnboardingCompleted(this@MainActivity, true)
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
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ShizukuHelper.refreshState(this)
    }
}

@Composable
private fun ZimbaSplashScreen(
    onSplashFinished: () -> Unit
) {
    val pulseScale = remember { Animatable(0.88f) }
    val glowAlpha = remember { Animatable(0.35f) }

    LaunchedEffect(Unit) {
        // Single smooth glow pulse on pure black background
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
