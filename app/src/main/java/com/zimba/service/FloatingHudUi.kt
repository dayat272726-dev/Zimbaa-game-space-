package com.zimba.service

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwipeUp
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.zimba.data.Macro
import com.zimba.data.TouchSettings
import com.zimba.monitor.PerformanceMetrics
import com.zimba.tools.TimerState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class HudSection {
    MAIN,
    SENSITIVITY,
    MACRO
}

private val HudBg = Color(0xF00B120C)
private val HudCard = Color(0xFF152217)
private val HudBorder = Color(0xFF285530)
private val HudPrimary = Color(0xFF00C853)
private val HudNeon = Color(0xFF69F0AE)
private val HudLight = Color(0xFFB9F6CA)

@Composable
fun FloatingHudOverlayUi(
    expanded: Boolean,
    section: HudSection,
    targetGamePackage: String,
    metrics: PerformanceMetrics,
    timerState: TimerState,
    touchSettings: TouchSettings,
    macros: List<Macro>,
    accessibilityConnected: Boolean,
    dndEnabled: Boolean,
    crosshairEnabled: Boolean,
    dragAreaEditing: Boolean,
    brightnessFraction: Float,
    volumeFraction: Float,
    statusFeedback: String,
    onSectionChange: (HudSection) -> Unit,
    onToggleExpand: (Boolean) -> Unit,
    onToggleAutoDrag: () -> Unit,
    onToggleCrosshair: () -> Unit,
    onToggleDnd: () -> Unit,
    onToggleMonitorMini: () -> Unit,
    onKillBackground: () -> Unit,
    onTimerStartPause: () -> Unit,
    onTimerReset: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSaveSensitivity: (TouchSettings) -> Unit,
    onToggleDragAreaEditor: (Boolean) -> Unit,
    onUpdateMacro: (Macro) -> Unit,
    onCreateQuickMacro: () -> Unit,
    onEnterMacroPlacement: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onStopAndRestore: () -> Unit
) {
    val mono = remember { FontFamily(Font(R.font.jetbrains_mono, FontWeight.Bold)) }

    if (!expanded) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color(0xD80A0F0A))
                    .border(
                        width = 2.dp,
                        brush = Brush.linearGradient(listOf(HudNeon, HudPrimary)),
                        shape = CircleShape
                    )
                    .clickable { onToggleExpand(true) },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Z", color = HudNeon, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text("${metrics.fps}", color = HudLight, fontSize = 9.sp, fontFamily = mono)
                }
            }
            if (touchSettings.monitorMiniVisible) {
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    color = Color(0xCC0A0F0A),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, HudPrimary)
                ) {
                    Text(
                        text = String.format(Locale.US, "%dFPS %.0f°C", metrics.fps, metrics.temperatureC),
                        color = HudNeon,
                        fontFamily = mono,
                        fontSize = 9.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        return
    }

    Surface(
        modifier = Modifier
            .widthIn(min = 320.dp, max = 380.dp)
            .padding(4.dp),
        shape = RoundedCornerShape(20.dp),
        color = HudBg,
        border = BorderStroke(1.5.dp, HudPrimary),
        shadowElevation = 14.dp
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (section) {
                HudSection.MAIN -> MainHudMenu(
                    targetGamePackage = targetGamePackage,
                    metrics = metrics,
                    timerState = timerState,
                    touchSettings = touchSettings,
                    accessibilityConnected = accessibilityConnected,
                    dndEnabled = dndEnabled,
                    crosshairEnabled = crosshairEnabled,
                    brightnessFraction = brightnessFraction,
                    volumeFraction = volumeFraction,
                    statusFeedback = statusFeedback,
                    mono = mono,
                    onCollapse = { onToggleExpand(false) },
                    onOpenMacro = { onSectionChange(HudSection.MACRO) },
                    onOpenSensitivity = { onSectionChange(HudSection.SENSITIVITY) },
                    onToggleAutoDrag = onToggleAutoDrag,
                    onToggleCrosshair = onToggleCrosshair,
                    onToggleDnd = onToggleDnd,
                    onToggleMonitorMini = onToggleMonitorMini,
                    onToggleDragArea = { onToggleDragAreaEditor(!dragAreaEditing) },
                    onKillBackground = onKillBackground,
                    onTimerStartPause = onTimerStartPause,
                    onTimerReset = onTimerReset,
                    onTakeScreenshot = onTakeScreenshot,
                    onBrightnessChange = onBrightnessChange,
                    onVolumeChange = onVolumeChange,
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                    onStopAndRestore = onStopAndRestore
                )

                HudSection.SENSITIVITY -> SensitivitySubPanel(
                    initial = touchSettings,
                    dragAreaEditing = dragAreaEditing,
                    mono = mono,
                    onBack = { onSectionChange(HudSection.MAIN) },
                    onToggleDragAreaEditor = onToggleDragAreaEditor,
                    onSave = { updated ->
                        onSaveSensitivity(updated)
                        onSectionChange(HudSection.MAIN)
                    }
                )

                HudSection.MACRO -> MacroSubPanel(
                    macros = macros,
                    macroOverlayVisible = touchSettings.macroOverlayVisible,
                    mono = mono,
                    onBack = { onSectionChange(HudSection.MAIN) },
                    onUpdateMacro = onUpdateMacro,
                    onCreateQuickMacro = onCreateQuickMacro,
                    onEnterPlacement = onEnterMacroPlacement
                )
            }
        }
    }
}

@Composable
private fun MainHudMenu(
    targetGamePackage: String,
    metrics: PerformanceMetrics,
    timerState: TimerState,
    touchSettings: TouchSettings,
    accessibilityConnected: Boolean,
    dndEnabled: Boolean,
    crosshairEnabled: Boolean,
    brightnessFraction: Float,
    volumeFraction: Float,
    statusFeedback: String,
    mono: FontFamily,
    onCollapse: () -> Unit,
    onOpenMacro: () -> Unit,
    onOpenSensitivity: () -> Unit,
    onToggleAutoDrag: () -> Unit,
    onToggleCrosshair: () -> Unit,
    onToggleDnd: () -> Unit,
    onToggleMonitorMini: () -> Unit,
    onToggleDragArea: () -> Unit,
    onKillBackground: () -> Unit,
    onTimerStartPause: () -> Unit,
    onTimerReset: () -> Unit,
    onTakeScreenshot: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onStopAndRestore: () -> Unit
) {
    val timeText = remember(metrics.lastUpdatedMs) {
        SimpleDateFormat("HH:mm", Locale.US).format(Date())
    }

    // Header
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ZIMBA HUD", color = HudNeon, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(8.dp))
                Text(timeText, color = HudLight.copy(alpha = 0.7f), fontFamily = mono, fontSize = 11.sp)
            }
            Text(
                text = targetGamePackage.ifBlank { "Green Tactical Mode" },
                color = HudLight.copy(alpha = 0.7f),
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onCollapse) {
            Icon(Icons.Filled.Close, contentDescription = "Close HUD", tint = HudNeon)
        }
    }

    if (!accessibilityConnected) {
        Surface(
            color = Color(0x33FFD740),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, Color(0xFFFFD740)),
            modifier = Modifier.clickable { onOpenAccessibilitySettings() }
        ) {
            Text(
                text = "Tap to enable ZimbaTouchService (Accessibility) for Auto Drag & Macro",
                color = Color(0xFFFFECB3),
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }

    // Center Circular Gauge + Live Stats (FPS, Temp, Ping)
    Surface(
        color = HudCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, HudBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Circular FPS Ring
            Box(
                modifier = Modifier.size(72.dp),
                contentAlignment = Alignment.Center
            ) {
                val fpsProgress = (metrics.fps / 120f).coerceIn(0.1f, 1f)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = Color(0xFF1F3822),
                        startAngle = -220f,
                        sweepAngle = 260f,
                        useCenter = false,
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = HudNeon,
                        startAngle = -220f,
                        sweepAngle = 260f * fpsProgress,
                        useCenter = false,
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("FPS", color = HudLight, fontSize = 9.sp)
                    Text("${metrics.fps}", color = HudNeon, fontFamily = mono, fontSize = 18.sp)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = String.format(Locale.US, "TEMP: %.1f°C", metrics.temperatureC),
                    color = if (metrics.isOverheating) Color(0xFFFF5252) else HudLight,
                    fontFamily = mono,
                    fontSize = 12.sp
                )
                Text(
                    text = "PING: ${if (metrics.pingMs >= 0) "${metrics.pingMs}ms" else "--"}",
                    color = HudNeon,
                    fontFamily = mono,
                    fontSize = 12.sp
                )
                Text(
                    text = "TIMER: ${timerState.formatted}",
                    color = HudLight,
                    fontFamily = mono,
                    fontSize = 11.sp
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                OutlinedButton(
                    onClick = onTimerStartPause,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    border = BorderStroke(1.dp, HudPrimary)
                ) {
                    Text(if (timerState.isRunning) "Pause" else "Start", color = HudNeon, fontSize = 10.sp)
                }
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onTimerReset,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    border = BorderStroke(1.dp, HudBorder)
                ) {
                    Text("Reset", color = HudLight, fontSize = 10.sp)
                }
            }
        }
    }

    if (metrics.isOverheating) {
        Surface(
            color = Color(0x33FF5252),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, Color(0xFFFF5252))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Heat Alert > 42°C! Tap Kill BG to cool down.",
                    color = Color(0xFFFFCDD2),
                    fontSize = 11.sp
                )
            }
        }
    }

    // Feature Grid Row 1 (Video 2 inspired: Macro | Sensitivitas | Drag)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        HudTileButton(
            icon = Icons.Filled.GpsFixed,
            label = "Macro",
            active = touchSettings.macroOverlayVisible,
            onClick = onOpenMacro,
            modifier = Modifier.weight(1f)
        )
        HudTileButton(
            icon = Icons.Filled.TouchApp,
            label = "Sensitivitas",
            active = touchSettings.sensitivityEnabled,
            onClick = onOpenSensitivity,
            modifier = Modifier.weight(1f)
        )
        HudTileButton(
            icon = Icons.Filled.SwipeUp,
            label = "Auto Drag",
            active = touchSettings.autodragEnabled,
            onClick = onToggleAutoDrag,
            modifier = Modifier.weight(1f)
        )
    }

    // Feature Grid Row 2 (Crosshair | Monitor | Area Drag)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        HudTileButton(
            icon = Icons.Filled.MyLocation,
            label = "Crosshair",
            active = crosshairEnabled,
            onClick = onToggleCrosshair,
            modifier = Modifier.weight(1f)
        )
        HudTileButton(
            icon = Icons.Filled.Visibility,
            label = "Monitor",
            active = touchSettings.monitorMiniVisible,
            onClick = onToggleMonitorMini,
            modifier = Modifier.weight(1f)
        )
        HudTileButton(
            icon = Icons.Filled.Settings,
            label = "Area Drag",
            active = false,
            onClick = onToggleDragArea,
            modifier = Modifier.weight(1f)
        )
    }

    // System Actions Row 3 (Kill BG | Notifikasi DND | Screenshot)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        HudTileButton(
            icon = Icons.Filled.CleaningServices,
            label = "Kill BG",
            active = false,
            onClick = onKillBackground,
            modifier = Modifier.weight(1f)
        )
        HudTileButton(
            icon = Icons.Filled.NotificationsOff,
            label = "Notifikasi",
            active = dndEnabled,
            onClick = onToggleDnd,
            modifier = Modifier.weight(1f)
        )
        HudTileButton(
            icon = Icons.Filled.CameraAlt,
            label = "Screenshot",
            active = false,
            onClick = onTakeScreenshot,
            modifier = Modifier.weight(1f)
        )
    }

    // Quick Brightness & Volume Sliders (as shown in Video 2)
    Surface(
        color = HudCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HudBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Brightness6, contentDescription = null, tint = HudNeon, modifier = Modifier.size(16.dp))
                Slider(
                    value = brightnessFraction,
                    onValueChange = onBrightnessChange,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = HudNeon, activeTrackColor = HudPrimary)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.VolumeUp, contentDescription = null, tint = HudNeon, modifier = Modifier.size(16.dp))
                Slider(
                    value = volumeFraction,
                    onValueChange = onVolumeChange,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(thumbColor = HudNeon, activeTrackColor = HudPrimary)
                )
            }
        }
    }

    if (statusFeedback.isNotBlank()) {
        Text(statusFeedback, color = HudNeon, fontFamily = mono, fontSize = 10.sp)
    }

    OutlinedButton(
        onClick = onStopAndRestore,
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, HudPrimary)
    ) {
        Text("End Boost & Restore Settings", color = HudLight, fontSize = 11.sp)
    }
}

@Composable
private fun SensitivitySubPanel(
    initial: TouchSettings,
    dragAreaEditing: Boolean,
    mono: FontFamily,
    onBack: () -> Unit,
    onToggleDragAreaEditor: (Boolean) -> Unit,
    onSave: (TouchSettings) -> Unit
) {
    var enabled by remember { mutableStateOf(initial.sensitivityEnabled) }
    var accel by remember { mutableStateOf(initial.touchAcceleration) }
    var axisX by remember { mutableFloatStateOf(initial.axisXScale) }
    var axisY by remember { mutableFloatStateOf(initial.axisYScale) }
    var previewDot by remember { mutableStateOf(Offset(0.5f, 0.5f)) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = HudNeon)
        }
        Text("Pengaturan Sensitivitas", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }

    Surface(
        color = HudCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HudBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Aktifkan Sensitivitas", color = Color.White, fontSize = 12.sp)
                Switch(
                    checked = enabled,
                    onCheckedChange = { enabled = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = HudPrimary)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Akselerasi Sentuhan", color = Color.White, fontSize = 12.sp)
                Switch(
                    checked = accel,
                    onCheckedChange = { accel = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = HudPrimary)
                )
            }
        }
    }

    // Interactive Touch Preview Box (matching Video 2)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(90.dp)
            .background(Color(0xFF0A100A), RoundedCornerShape(12.dp))
            .border(1.dp, HudPrimary, RoundedCornerShape(12.dp))
            .pointerInput(axisX, axisY) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val nx = (previewDot.x + (dragAmount.x * axisX) / size.width).coerceIn(0.08f, 0.92f)
                    val ny = (previewDot.y + (dragAmount.y * axisY) / size.height).coerceIn(0.12f, 0.88f)
                    previewDot = Offset(nx, ny)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val px = previewDot.x * size.width
            val py = previewDot.y * size.height
            drawLine(HudNeon.copy(alpha = 0.35f), Offset(px, 0f), Offset(px, size.height), strokeWidth = 1.5f)
            drawLine(HudNeon.copy(alpha = 0.35f), Offset(0f, py), Offset(size.width, py), strokeWidth = 1.5f)
            drawCircle(HudPrimary.copy(alpha = 0.3f), radius = 16.dp.toPx(), center = Offset(px, py))
            drawCircle(HudNeon, radius = 6.dp.toPx(), center = Offset(px, py))
        }
        Text(
            text = "Touch Preview (${String.format(Locale.US, "%.2f", axisX)}x, ${String.format(Locale.US, "%.2f", axisY)}y)",
            color = HudLight,
            fontFamily = mono,
            fontSize = 10.sp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(6.dp)
        )
    }

    AxisStepperRow(
        label = "Sensitivitas Y",
        value = axisY,
        mono = mono,
        onValueChange = { axisY = it }
    )
    AxisStepperRow(
        label = "Sensitivitas X",
        value = axisX,
        mono = mono,
        onValueChange = { axisX = it }
    )

    OutlinedButton(
        onClick = { onToggleDragAreaEditor(!dragAreaEditing) },
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, if (dragAreaEditing) HudNeon else HudBorder)
    ) {
        Text(
            text = if (dragAreaEditing) "Selesai Atur Area Drag" else "Area Drag (Atur posisi & ukuran)",
            color = HudNeon,
            fontSize = 12.sp
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.weight(1f),
            border = BorderStroke(1.dp, HudBorder)
        ) {
            Text("BATAL", color = HudLight)
        }
        Button(
            onClick = {
                onSave(
                    initial.copy(
                        sensitivityEnabled = enabled,
                        touchAcceleration = accel,
                        axisXScale = axisX,
                        axisYScale = axisY
                    )
                )
            },
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = HudPrimary, contentColor = Color.Black)
        ) {
            Text("SIMPAN", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AxisStepperRow(
    label: String,
    value: Float,
    mono: FontFamily,
    onValueChange: (Float) -> Unit
) {
    Surface(
        color = HudCard,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, HudBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(label, color = Color.White, fontSize = 12.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onValueChange((value - 0.05f).coerceIn(0.5f, 2.0f)) }) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease", tint = HudNeon, modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = String.format(Locale.US, "%.2f", value),
                        color = HudNeon,
                        fontFamily = mono,
                        fontSize = 13.sp
                    )
                    IconButton(onClick = { onValueChange((value + 0.05f).coerceIn(0.5f, 2.0f)) }) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase", tint = HudNeon, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Slider(
                value = value,
                onValueChange = { onValueChange(it.coerceIn(0.5f, 2.0f)) },
                valueRange = 0.5f..2.0f,
                colors = SliderDefaults.colors(thumbColor = HudNeon, activeTrackColor = HudPrimary)
            )
        }
    }
}

@Composable
private fun MacroSubPanel(
    macros: List<Macro>,
    macroOverlayVisible: Boolean,
    mono: FontFamily,
    onBack: () -> Unit,
    onUpdateMacro: (Macro) -> Unit,
    onCreateQuickMacro: () -> Unit,
    onEnterPlacement: () -> Unit
) {
    var selectedIdx by remember { mutableIntStateOf(0) }
    val safeIdx = if (macros.isEmpty()) 0 else selectedIdx.coerceIn(0, macros.lastIndex)
    val current = macros.getOrNull(safeIdx)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = HudNeon)
            }
            Text(
                text = "MACRO ${if (macros.isEmpty()) 0 else safeIdx + 1}/${macros.size}",
                color = Color.White,
                fontFamily = mono,
                fontSize = 13.sp
            )
        }
        OutlinedButton(
            onClick = onCreateQuickMacro,
            border = BorderStroke(1.dp, HudPrimary),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text("+ TRIGGER", color = HudNeon, fontSize = 10.sp)
        }
    }

    if (current == null) {
        Text("Tap + TRIGGER to create a macro.", color = HudLight, fontSize = 12.sp)
        return
    }

    if (macros.size > 1) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(
                onClick = { selectedIdx = (safeIdx - 1).coerceAtLeast(0) },
                enabled = safeIdx > 0,
                border = BorderStroke(1.dp, HudBorder)
            ) {
                Text("< Prev", color = HudLight, fontSize = 11.sp)
            }
            OutlinedButton(
                onClick = { selectedIdx = (safeIdx + 1).coerceAtMost(macros.lastIndex) },
                enabled = safeIdx < macros.lastIndex,
                border = BorderStroke(1.dp, HudBorder)
            ) {
                Text("Next >", color = HudLight, fontSize = 11.sp)
            }
        }
    }

    Surface(
        color = HudCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, HudBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${current.triggerKey} • ${current.name}",
                        color = HudNeon,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        text = if (current.loop) "Loop x${current.maxIterations}" else "Single burst",
                        color = HudLight,
                        fontSize = 11.sp
                    )
                }
                Switch(
                    checked = current.isEnabled,
                    onCheckedChange = { onUpdateMacro(current.copy(isEnabled = it)) },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = HudPrimary)
                )
            }

            Text("Ukuran tombol: ${current.buttonSizeDp}dp", color = HudLight, fontSize = 11.sp, fontFamily = mono)
            Slider(
                value = current.buttonSizeDp.toFloat(),
                onValueChange = { onUpdateMacro(current.copy(buttonSizeDp = it.roundToInt())) },
                valueRange = 36f..80f,
                colors = SliderDefaults.colors(thumbColor = HudNeon, activeTrackColor = HudPrimary)
            )

            Text(
                text = "Visibilitas tombol: ${(current.buttonAlpha * 100).roundToInt()}%",
                color = HudLight,
                fontSize = 11.sp,
                fontFamily = mono
            )
            Slider(
                value = current.buttonAlpha,
                onValueChange = { onUpdateMacro(current.copy(buttonAlpha = it)) },
                valueRange = 0.2f..1.0f,
                colors = SliderDefaults.colors(thumbColor = HudNeon, activeTrackColor = HudPrimary)
            )
        }
    }

    Button(
        onClick = onEnterPlacement,
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = HudPrimary, contentColor = Color.Black)
    ) {
        Icon(Icons.Filled.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("PASANG TARGET (${if (macroOverlayVisible) "AKTIF" else "TAMPILKAN"})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

@Composable
private fun HudTileButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable { onClick() },
        color = if (active) Color(0xFF1A3E22) else HudCard,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (active) HudNeon else HudBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) HudNeon else HudLight,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                color = if (active) HudNeon else Color.White,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
