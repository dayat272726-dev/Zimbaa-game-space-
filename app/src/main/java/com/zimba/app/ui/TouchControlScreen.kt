package com.zimba.app.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwipeUp
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zimba.app.LocaleManager
import com.zimba.app.ui.theme.JetBrainsMonoFontFamily
import com.zimba.app.ui.theme.ZimbaAmberAlert
import com.zimba.app.ui.theme.ZimbaCardBorder
import com.zimba.app.ui.theme.ZimbaCardElevated
import com.zimba.app.ui.theme.ZimbaCardSurface
import com.zimba.app.ui.theme.ZimbaCharcoal
import com.zimba.app.ui.theme.ZimbaForestGreen
import com.zimba.app.ui.theme.ZimbaLightGreen
import com.zimba.app.ui.theme.ZimbaNeonGreen
import com.zimba.data.Macro
import com.zimba.data.MacroEvent
import com.zimba.data.MacroEventType
import com.zimba.data.MacroRepository
import com.zimba.data.TouchSettings
import com.zimba.data.TouchSettingsManager
import com.zimba.service.TouchGestureDispatcher
import com.zimba.service.ZimbaTouchService
import com.zimba.shizuku.ShizukuHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private enum class TouchTabSection(val label: String) {
    AUTO_DRAG("Auto Drag"),
    SENSITIVITY("Sensitivity"),
    MACRO("Macro")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TouchControlScreen(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocaleManager.rememberStrings()
    val touchSettings by TouchSettingsManager.settingsFlow.collectAsState()
    val macros by MacroRepository.getAll(context).collectAsState(initial = emptyList())
    val accessibilityConnected by ZimbaTouchService.isConnected.collectAsState()
    val privilegeState by ShizukuHelper.state.collectAsState()
    val shizukuReady = privilegeState.isConnected
    val engineReady = accessibilityConnected || shizukuReady
    val gestureStatus by ZimbaTouchService.lastGestureStatus.collectAsState()

    var activeSection by remember { mutableStateOf(TouchTabSection.AUTO_DRAG) }
    var showNewMacroDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ZimbaCharcoal)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Title
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = strings.touchEngineTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = strings.touchEngineSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZimbaLightGreen
                )
            }
            Surface(
                color = if (engineReady) Color(0xFF132D19) else Color(0xFF2D2412),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(
                    1.dp,
                    if (engineReady) ZimbaForestGreen else ZimbaAmberAlert
                )
            ) {
                Text(
                    text = when {
                        accessibilityConnected -> strings.touchEngineReadyAcc
                        shizukuReady -> strings.touchEngineReadyShizuku
                        else -> strings.touchEngineNeedPerm
                    },
                    color = if (engineReady) ZimbaNeonGreen else ZimbaAmberAlert,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Accessibility Service Activation Card — ONLY shown if Shizuku is NOT connected
        if (!engineReady) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1D2315)),
                border = BorderStroke(1.dp, ZimbaAmberAlert.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.AccessibilityNew, contentDescription = null, tint = ZimbaAmberAlert)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.accessibilityBanner,
                            color = Color.White,
                            fontSize = 12.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            try {
                                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                            } catch (t: Throwable) {
                                android.util.Log.e("Zimba", "TouchControlScreen: failed opening accessibility settings", t)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZimbaForestGreen,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier.testTag("enable_accessibility_button")
                    ) {
                        Text(strings.enableBtn, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            Text(
                text = if (accessibilityConnected) {
                    "Engine Status: $gestureStatus"
                } else {
                    "Engine Status: Shizuku Direct Touch Active"
                },
                color = ZimbaNeonGreen,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp
            )
        }

        // Section Chips
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TouchTabSection.entries.forEach { sec ->
                FilterChip(
                    selected = activeSection == sec,
                    onClick = { activeSection = sec },
                    label = { Text(sec.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ZimbaForestGreen,
                        selectedLabelColor = Color.Black,
                        containerColor = ZimbaCardSurface,
                        labelColor = ZimbaLightGreen
                    ),
                    modifier = Modifier.testTag("touch_section_${sec.name.lowercase()}")
                )
            }
        }

        when (activeSection) {
            TouchTabSection.AUTO_DRAG -> AutoDragSection(
                settings = touchSettings,
                onUpdate = { updated ->
                    TouchSettingsManager.updateAsync(context) { updated }
                    if (updated.autodragEnabled && shizukuReady && !accessibilityConnected) {
                        scope.launch(Dispatchers.IO) {
                            TouchGestureDispatcher.ensureTouchEngineViaShizuku(context)
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            )
            TouchTabSection.SENSITIVITY -> SensitivitySection(
                settings = touchSettings,
                onUpdate = { updated ->
                    TouchSettingsManager.updateAsync(context) { updated }
                    if (shizukuReady) {
                        scope.launch(Dispatchers.IO) {
                            TouchGestureDispatcher.syncPointerSpeedViaShizuku()
                            if (updated.sensitivityEnabled && !accessibilityConnected) {
                                TouchGestureDispatcher.ensureTouchEngineViaShizuku(context)
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            )
            TouchTabSection.MACRO -> MacroSection(
                macros = macros,
                overlayVisible = touchSettings.macroOverlayVisible,
                onToggleOverlayVisible = { visible ->
                    TouchSettingsManager.updateAsync(context) {
                        it.copy(macroOverlayVisible = visible)
                    }
                    if (visible && shizukuReady && !accessibilityConnected) {
                        scope.launch(Dispatchers.IO) {
                            TouchGestureDispatcher.ensureTouchEngineViaShizuku(context)
                        }
                    }
                },
                onUpdateMacro = { macro ->
                    scope.launch(Dispatchers.IO) {
                        MacroRepository.updateMacro(context, macro)
                    }
                },
                onDeleteMacro = { macro ->
                    scope.launch(Dispatchers.IO) {
                        MacroRepository.delete(context, macro)
                    }
                },
                onRunMacro = { macro ->
                    scope.launch(Dispatchers.IO) {
                        val events = MacroRepository.getEventsForMacro(context, macro.id)
                        TouchGestureDispatcher.executeMacro(context, macro, events)
                    }
                },
                onCreateClick = { showNewMacroDialog = true },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showNewMacroDialog) {
        CreateMacroDialog(
            nextKey = "T${macros.size + 1}",
            onDismiss = { showNewMacroDialog = false },
            onConfirm = { macro, events ->
                scope.launch(Dispatchers.IO) {
                    MacroRepository.saveMacroWithEvents(context, macro, events)
                }
                showNewMacroDialog = false
            }
        )
    }
}

@Composable
private fun AutoDragSection(
    settings: TouchSettings,
    onUpdate: (TouchSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
            border = BorderStroke(1.dp, ZimbaCardBorder),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.SwipeUp, contentDescription = null, tint = ZimbaNeonGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Auto Drag Stabilizer", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Detects fast upward drag (<300ms, dy<-50px) & compensates overshoot + tilt",
                                color = ZimbaLightGreen,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Switch(
                        checked = settings.autodragEnabled,
                        onCheckedChange = { onUpdate(settings.copy(autodragEnabled = it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = ZimbaForestGreen,
                            uncheckedTrackColor = ZimbaCardElevated
                        ),
                        modifier = Modifier.testTag("autodrag_switch")
                    )
                }

                // Strength 0-100%
                TouchParamSlider(
                    label = "Strength",
                    valueText = "${settings.autodragStrength}%",
                    value = settings.autodragStrength.toFloat(),
                    range = 0f..100f,
                    onValueChange = { onUpdate(settings.copy(autodragStrength = it.roundToInt())) }
                )

                // Damping 0.1-0.5
                TouchParamSlider(
                    label = "Damping Factor",
                    valueText = String.format(Locale.US, "%.2f", settings.autodragDamping),
                    value = settings.autodragDamping,
                    range = 0.1f..0.5f,
                    onValueChange = { onUpdate(settings.copy(autodragDamping = it)) }
                )

                // Straighten 0-15%
                TouchParamSlider(
                    label = "Straighten (Anti-Tilt)",
                    valueText = String.format(Locale.US, "%.1f%%", settings.autodragStraighten),
                    value = settings.autodragStraighten,
                    range = 0f..15f,
                    onValueChange = { onUpdate(settings.copy(autodragStraighten = it)) }
                )

                // Max Distance 200-800px
                TouchParamSlider(
                    label = "Max Distance",
                    valueText = "${settings.autodragMaxDistance} px",
                    value = settings.autodragMaxDistance.toFloat(),
                    range = 200f..800f,
                    onValueChange = { onUpdate(settings.copy(autodragMaxDistance = it.roundToInt())) }
                )
            }
        }

        // Drag Area Mini Map Preview & Position Tuning
        Card(
            colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
            border = BorderStroke(1.dp, ZimbaCardBorder),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Area Drag Zone (Response Bounds)", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(Color(0xFF0A0F0A), RoundedCornerShape(12.dp))
                        .border(1.dp, ZimbaCardBorder, RoundedCornerShape(12.dp))
                        .pointerInput(settings) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                val nx = (change.position.x / size.width).coerceIn(0.15f, 0.85f)
                                val ny = (change.position.y / size.height).coerceIn(0.15f, 0.85f)
                                onUpdate(settings.copy(dragAreaXPct = nx, dragAreaYPct = ny))
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val bw = size.width * settings.dragAreaWidthPct
                        val bh = size.height * settings.dragAreaHeightPct
                        val left = (size.width * settings.dragAreaXPct - bw / 2f)
                            .coerceIn(0f, size.width - bw)
                        val top = (size.height * settings.dragAreaYPct - bh / 2f)
                            .coerceIn(0f, size.height - bh)

                        drawRect(
                            color = ZimbaForestGreen.copy(alpha = 0.25f),
                            topLeft = Offset(left, top),
                            size = Size(bw, bh)
                        )
                        drawRect(
                            color = ZimbaNeonGreen,
                            topLeft = Offset(left, top),
                            size = Size(bw, bh),
                            style = Stroke(
                                width = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                            )
                        )
                    }
                    Text(
                        text = "Drag inside preview to move Area Drag",
                        color = ZimbaLightGreen.copy(alpha = 0.75f),
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMonoFontFamily,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(6.dp)
                    )
                }

                TouchParamSlider(
                    label = "Area Width",
                    valueText = "${(settings.dragAreaWidthPct * 100).roundToInt()}%",
                    value = settings.dragAreaWidthPct,
                    range = 0.15f..0.75f,
                    onValueChange = { onUpdate(settings.copy(dragAreaWidthPct = it)) }
                )
                TouchParamSlider(
                    label = "Area Height",
                    valueText = "${(settings.dragAreaHeightPct * 100).roundToInt()}%",
                    value = settings.dragAreaHeightPct,
                    range = 0.15f..0.75f,
                    onValueChange = { onUpdate(settings.copy(dragAreaHeightPct = it)) }
                )
            }
        }
    }
}

@Composable
private fun SensitivitySection(
    settings: TouchSettings,
    onUpdate: (TouchSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    var previewPos by remember { mutableStateOf(Offset(0.5f, 0.5f)) }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
            border = BorderStroke(1.dp, ZimbaCardBorder),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.TouchApp, contentDescription = null, tint = ZimbaNeonGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Aktifkan Sensitivitas", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                    Switch(
                        checked = settings.sensitivityEnabled,
                        onCheckedChange = { onUpdate(settings.copy(sensitivityEnabled = it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = ZimbaForestGreen,
                            uncheckedTrackColor = ZimbaCardElevated
                        ),
                        modifier = Modifier.testTag("sensitivity_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Akselerasi Sentuhan", color = Color.White, fontSize = 14.sp)
                    Switch(
                        checked = settings.touchAcceleration,
                        onCheckedChange = { onUpdate(settings.copy(touchAcceleration = it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = ZimbaForestGreen,
                            uncheckedTrackColor = ZimbaCardElevated
                        )
                    )
                }

                // Live Sensitivity Touch Preview Pad
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .background(Color(0xFF0A0F0A), RoundedCornerShape(12.dp))
                        .border(1.dp, ZimbaForestGreen, RoundedCornerShape(12.dp))
                        .pointerInput(settings.axisXScale, settings.axisYScale, settings.pointerSpeed) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val nx = (previewPos.x + (dragAmount.x * settings.axisXScale * settings.pointerSpeed) / size.width)
                                    .coerceIn(0.06f, 0.94f)
                                val ny = (previewPos.y + (dragAmount.y * settings.axisYScale * settings.pointerSpeed) / size.height)
                                    .coerceIn(0.08f, 0.92f)
                                previewPos = Offset(nx, ny)
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val px = previewPos.x * size.width
                        val py = previewPos.y * size.height
                        drawLine(ZimbaNeonGreen.copy(alpha = 0.3f), Offset(px, 0f), Offset(px, size.height))
                        drawLine(ZimbaNeonGreen.copy(alpha = 0.3f), Offset(0f, py), Offset(size.width, py))
                        drawCircle(ZimbaForestGreen.copy(alpha = 0.3f), radius = 18.dp.toPx(), center = Offset(px, py))
                        drawCircle(ZimbaNeonGreen, radius = 6.dp.toPx(), center = Offset(px, py))
                    }
                    Text(
                        text = "Preview X:${String.format(Locale.US, "%.2f", settings.axisXScale)} Y:${String.format(Locale.US, "%.2f", settings.axisYScale)}",
                        color = ZimbaLightGreen,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(8.dp)
                    )
                }

                // Sensitivitas X & Y steppers + sliders
                AxisStepperCard(
                    label = "Sensitivitas Y (Vertical)",
                    value = settings.axisYScale,
                    onValueChange = { onUpdate(settings.copy(axisYScale = it)) }
                )
                AxisStepperCard(
                    label = "Sensitivitas X (Horizontal)",
                    value = settings.axisXScale,
                    onValueChange = { onUpdate(settings.copy(axisXScale = it)) }
                )

                TouchParamSlider(
                    label = "Pointer Speed",
                    valueText = String.format(Locale.US, "%.2fx", settings.pointerSpeed),
                    value = settings.pointerSpeed,
                    range = 0.5f..2.0f,
                    onValueChange = { onUpdate(settings.copy(pointerSpeed = it)) }
                )

                TouchParamSlider(
                    label = "Touch Delay",
                    valueText = "${settings.touchDelayMs} ms",
                    value = settings.touchDelayMs.toFloat(),
                    range = 0f..30f,
                    onValueChange = { onUpdate(settings.copy(touchDelayMs = it.roundToInt())) }
                )
            }
        }
    }
}

@Composable
private fun MacroSection(
    macros: List<Macro>,
    overlayVisible: Boolean,
    onToggleOverlayVisible: (Boolean) -> Unit,
    onUpdateMacro: (Macro) -> Unit,
    onDeleteMacro: (Macro) -> Unit,
    onRunMacro: (Macro) -> Unit,
    onCreateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
            border = BorderStroke(1.dp, ZimbaCardBorder),
            shape = RoundedCornerShape(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Floating Macro Triggers", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Show T1/T2 buttons inside Floating Service", color = ZimbaLightGreen, fontSize = 11.sp)
                }
                Switch(
                    checked = overlayVisible,
                    onCheckedChange = onToggleOverlayVisible,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = ZimbaForestGreen,
                        uncheckedTrackColor = ZimbaCardElevated
                    )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "SAVED MACROS (${macros.size})",
                color = ZimbaLightGreen,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp
            )
            Button(
                onClick = onCreateClick,
                colors = ButtonDefaults.buttonColors(containerColor = ZimbaForestGreen, contentColor = Color.Black),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("create_macro_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New Macro", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(macros, key = { it.id }) { macro ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
                    border = BorderStroke(1.dp, if (macro.isEnabled) ZimbaForestGreen else ZimbaCardBorder),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Surface(
                                    color = Color(0xFF133B1C),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, ZimbaNeonGreen)
                                ) {
                                    Text(
                                        text = macro.triggerKey,
                                        color = ZimbaNeonGreen,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(macro.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = if (macro.loop) "Loop x${macro.maxIterations}" else "Single execution",
                                        color = ZimbaLightGreen,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Switch(
                                checked = macro.isEnabled,
                                onCheckedChange = { onUpdateMacro(macro.copy(isEnabled = it)) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.Black,
                                    checkedTrackColor = ZimbaForestGreen,
                                    uncheckedTrackColor = ZimbaCardElevated
                                )
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Btn ${macro.buttonSizeDp}dp • ${(macro.buttonAlpha * 100).roundToInt()}% alpha",
                                color = ZimbaLightGreen.copy(alpha = 0.8f),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp
                            )
                            Row {
                                OutlinedButton(
                                    onClick = { onRunMacro(macro) },
                                    border = BorderStroke(1.dp, ZimbaForestGreen),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = ZimbaNeonGreen, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Test", color = ZimbaNeonGreen, fontSize = 11.sp)
                                }
                                IconButton(onClick = { onDeleteMacro(macro) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete Macro", tint = ZimbaLightGreen)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TouchParamSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = Color.White, fontSize = 13.sp)
            Text(valueText, color = ZimbaNeonGreen, fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = ZimbaNeonGreen,
                activeTrackColor = ZimbaForestGreen,
                inactiveTrackColor = ZimbaCardElevated
            )
        )
    }
}

@Composable
private fun AxisStepperCard(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    Surface(
        color = ZimbaCardElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ZimbaCardBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(label, color = Color.White, fontSize = 13.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onValueChange((value - 0.05f).coerceIn(0.5f, 2.0f)) }) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease", tint = ZimbaNeonGreen)
                    }
                    Text(
                        text = String.format(Locale.US, "%.2f", value),
                        color = ZimbaNeonGreen,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 14.sp
                    )
                    IconButton(onClick = { onValueChange((value + 0.05f).coerceIn(0.5f, 2.0f)) }) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase", tint = ZimbaNeonGreen)
                    }
                }
            }
            Slider(
                value = value,
                onValueChange = { onValueChange(it.coerceIn(0.5f, 2.0f)) },
                valueRange = 0.5f..2.0f,
                colors = SliderDefaults.colors(
                    thumbColor = ZimbaNeonGreen,
                    activeTrackColor = ZimbaForestGreen
                )
            )
        }
    }
}

@Composable
private fun CreateMacroDialog(
    nextKey: String,
    onDismiss: () -> Unit,
    onConfirm: (Macro, List<MacroEvent>) -> Unit
) {
    var name by remember { mutableStateOf("Quick Combo") }
    var triggerKey by remember { mutableStateOf(nextKey) }
    var loop by remember { mutableStateOf(false) }
    var maxIter by remember { mutableIntStateOf(3) }
    val events = remember {
        mutableStateListOf(
            MacroEvent(macroId = 0L, order = 0, type = MacroEventType.TAP, x1 = 0.85f, y1 = 0.82f, durationMs = 35L),
            MacroEvent(macroId = 0L, order = 1, type = MacroEventType.SWIPE, x1 = 0.78f, y1 = 0.55f, x2 = 0.78f, y2 = 0.35f, durationMs = 60L, delayBeforeMs = 40L)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ZimbaCardSurface,
        title = { Text("Create Macro", color = ZimbaNeonGreen) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Macro Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZimbaNeonGreen,
                        unfocusedBorderColor = ZimbaCardBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
                OutlinedTextField(
                    value = triggerKey,
                    onValueChange = { triggerKey = it.take(4) },
                    label = { Text("Trigger Badge (e.g. T3)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ZimbaNeonGreen,
                        unfocusedBorderColor = ZimbaCardBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Loop Execution", color = Color.White, fontSize = 13.sp)
                    Switch(
                        checked = loop,
                        onCheckedChange = { loop = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = ZimbaForestGreen)
                    )
                }
                if (loop) {
                    Text("Max Iterations: $maxIter", color = ZimbaLightGreen, fontSize = 12.sp)
                    Slider(
                        value = maxIter.toFloat(),
                        onValueChange = { maxIter = it.roundToInt() },
                        valueRange = 1f..20f,
                        colors = SliderDefaults.colors(thumbColor = ZimbaNeonGreen, activeTrackColor = ZimbaForestGreen)
                    )
                }
                Text("Steps (${events.size}):", color = ZimbaLightGreen, fontSize = 12.sp)
                events.forEachIndexed { idx, ev ->
                    Text(
                        text = "${idx + 1}. ${ev.type} (${String.format(Locale.US, "%.2f", ev.x1)}, ${String.format(Locale.US, "%.2f", ev.y1)}) ${ev.durationMs}ms",
                        color = Color.White,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            events.add(
                                MacroEvent(
                                    macroId = 0L,
                                    order = events.size,
                                    type = MacroEventType.TAP,
                                    x1 = 0.5f,
                                    y1 = 0.5f,
                                    durationMs = 35L,
                                    delayBeforeMs = 40L
                                )
                            )
                        },
                        border = BorderStroke(1.dp, ZimbaForestGreen)
                    ) {
                        Text("+ Tap", color = ZimbaNeonGreen, fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            events.add(
                                MacroEvent(
                                    macroId = 0L,
                                    order = events.size,
                                    type = MacroEventType.SWIPE,
                                    x1 = 0.7f,
                                    y1 = 0.6f,
                                    x2 = 0.7f,
                                    y2 = 0.4f,
                                    durationMs = 60L,
                                    delayBeforeMs = 40L
                                )
                            )
                        },
                        border = BorderStroke(1.dp, ZimbaForestGreen)
                    ) {
                        Text("+ Swipe", color = ZimbaNeonGreen, fontSize = 11.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val macro = Macro(
                        name = name.trim().ifBlank { "Custom Macro" },
                        triggerKey = triggerKey.trim().ifBlank { nextKey },
                        loop = loop,
                        maxIterations = maxIter
                    )
                    onConfirm(macro, events.toList())
                },
                colors = ButtonDefaults.buttonColors(containerColor = ZimbaForestGreen, contentColor = Color.Black)
            ) {
                Text("Save Macro", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ZimbaLightGreen)
            }
        }
    )
}
