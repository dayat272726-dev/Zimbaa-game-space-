package com.zimba.lab

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zimba.app.ui.theme.JetBrainsMonoFontFamily
import com.zimba.app.ui.theme.ZimbaAmberAlert
import com.zimba.app.ui.theme.ZimbaCardBorder
import com.zimba.app.ui.theme.ZimbaCardElevated
import com.zimba.app.ui.theme.ZimbaCardSurface
import com.zimba.app.ui.theme.ZimbaCharcoal
import com.zimba.app.ui.theme.ZimbaErrorRed
import com.zimba.app.ui.theme.ZimbaForestGreen
import com.zimba.app.ui.theme.ZimbaLightGreen
import com.zimba.app.ui.theme.ZimbaNeonGreen
import com.zimba.app.ui.theme.ZimbaTheme
import com.zimba.gamespace.GameAppInfo
import com.zimba.gamespace.GameListManager
import com.zimba.gamespace.PerGameSettingsRepository
import com.zimba.gamespace.TouchProfile
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

enum class LabMode(val label: String) {
    TOUCH_CANVAS("Touch & Multi"),
    DEAD_ZONE("Dead Zone"),
    GHOST_TOUCH("Ghost Scan"),
    PROFILES("Profiles")
}

private data class ActivePointer(
    val id: Long,
    val x: Float,
    val y: Float
)

/**
 * Full-screen Edge-to-Edge Touch Diagnostics Activity for unobstructed touchscreen testing.
 */
class TouchTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZimbaTheme {
                Scaffold(
                    containerColor = ZimbaCharcoal,
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { finish() },
                                modifier = Modifier.testTag("touch_lab_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = ZimbaNeonGreen
                                )
                            }
                            Text(
                                text = "FULLSCREEN TOUCH LAB",
                                style = MaterialTheme.typography.titleMedium,
                                color = ZimbaNeonGreen
                            )
                        }
                        GameLabContent(isFullscreen = true)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameLabContent(
    isFullscreen: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settingsVersion by PerGameSettingsRepository.settingsVersion.collectAsState()

    var selectedMode by remember { mutableStateOf(LabMode.TOUCH_CANVAS) }
    val activePointers = remember { mutableStateMapOf<Long, ActivePointer>() }
    val trailPoints = remember { mutableStateListOf<Offset>() }

    var maxPointersSeen by remember { mutableIntStateOf(0) }
    var lastEventNanos by remember { mutableLongStateOf(0L) }
    var estimatedHz by remember { mutableIntStateOf(0) }
    var peakHz by remember { mutableIntStateOf(0) }
    var lastTouchX by remember { mutableIntStateOf(0) }
    var lastTouchY by remember { mutableIntStateOf(0) }

    // Dead Zone Grid (8 cols x 10 rows = 80 cells)
    val gridCols = 8
    val gridRows = 10
    val touchedCells = remember { mutableStateMapOf<Int, Boolean>() }

    // Ghost Touch Scanner
    var ghostScanActive by remember { mutableStateOf(false) }
    var ghostCountdownSec by remember { mutableIntStateOf(5) }
    var ghostEventsCount by remember { mutableIntStateOf(0) }
    val ghostLogs = remember { mutableStateListOf<String>() }

    // Touch Profiles
    var installedGames by remember { mutableStateOf<List<GameAppInfo>>(emptyList()) }
    var profileLabel by remember { mutableStateOf("") }
    var selectedGamePkg by remember { mutableStateOf("com.dts.freefiremax") }
    var saveFeedback by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        runCatching {
            installedGames = GameListManager.loadInstalledGames(context.applicationContext)
            if (installedGames.isNotEmpty()) {
                selectedGamePkg = installedGames.first().packageName
            }
        }.onFailure { t ->
            android.util.Log.e("Zimba", "GameLabContent: loadInstalledGames failed", t)
        }
    }

    val savedProfiles = remember(settingsVersion) {
        PerGameSettingsRepository.getTouchProfiles(context)
    }

    LaunchedEffect(ghostScanActive) {
        if (ghostScanActive) {
            ghostCountdownSec = 5
            while (ghostCountdownSec > 0 && ghostScanActive) {
                delay(1000L)
                ghostCountdownSec--
            }
            ghostScanActive = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Row (only in tab mode)
        if (!isFullscreen) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "GAME LAB",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Text(
                        text = "Touchscreen, Dead Zone & Polling Diagnostics",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZimbaLightGreen
                    )
                }
                OutlinedButton(
                    onClick = {
                        context.startActivity(Intent(context, TouchTestActivity::class.java))
                    },
                    border = BorderStroke(1.dp, ZimbaForestGreen),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ZimbaNeonGreen),
                    modifier = Modifier.testTag("launch_fullscreen_lab_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Fullscreen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Fullscreen", fontSize = 12.sp)
                }
            }
        }

        // Live Telemetry Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LabStatPill(
                label = "SAMPLING",
                value = "${estimatedHz}Hz (Peak $peakHz)",
                modifier = Modifier.weight(1.3f)
            )
            LabStatPill(
                label = "POINTERS",
                value = "${activePointers.size} (Max $maxPointersSeen)",
                modifier = Modifier.weight(1f)
            )
            LabStatPill(
                label = "COORDS",
                value = "$lastTouchX,$lastTouchY",
                modifier = Modifier.weight(1f)
            )
        }

        // Mode Selector Chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LabMode.entries.forEach { mode ->
                FilterChip(
                    selected = selectedMode == mode,
                    onClick = { selectedMode = mode },
                    label = { Text(mode.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ZimbaForestGreen,
                        selectedLabelColor = Color.Black,
                        containerColor = ZimbaCardSurface,
                        labelColor = ZimbaLightGreen
                    ),
                    modifier = Modifier.testTag("lab_mode_${mode.name.lowercase()}")
                )
            }
        }

        // Main Interactive Area
        when (selectedMode) {
            LabMode.TOUCH_CANVAS -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color(0xFF0A0F0A), RoundedCornerShape(16.dp))
                        .border(1.5.dp, ZimbaForestGreen, RoundedCornerShape(16.dp))
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val nowNs = SystemClock.elapsedRealtimeNanos()
                                    if (event.type == PointerEventType.Move || event.type == PointerEventType.Press) {
                                        if (lastEventNanos > 0L) {
                                            val deltaNs = nowNs - lastEventNanos
                                            if (deltaNs in 500_000L..250_000_000L) {
                                                val hz = (1_000_000_000.0 / deltaNs).roundToInt().coerceIn(1, 1000)
                                                estimatedHz = hz
                                                if (hz > peakHz) peakHz = hz
                                            }
                                        }
                                        lastEventNanos = nowNs
                                    }

                                    activePointers.clear()
                                    event.changes.forEach { change ->
                                        if (change.pressed) {
                                            activePointers[change.id.value] = ActivePointer(
                                                id = change.id.value,
                                                x = change.position.x,
                                                y = change.position.y
                                            )
                                            lastTouchX = change.position.x.roundToInt()
                                            lastTouchY = change.position.y.roundToInt()
                                            trailPoints.add(change.position)
                                            if (trailPoints.size > 140) {
                                                trailPoints.removeAt(0)
                                            }
                                        }
                                    }
                                    if (activePointers.size > maxPointersSeen) {
                                        maxPointersSeen = activePointers.size
                                    }
                                }
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Subtle tactical grid
                        val step = 48.dp.toPx()
                        var x = step
                        while (x < size.width) {
                            drawLine(
                                color = Color(0x1A69F0AE),
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 1f
                            )
                            x += step
                        }
                        var y = step
                        while (y < size.height) {
                            drawLine(
                                color = Color(0x1A69F0AE),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1f
                            )
                            y += step
                        }

                        // Trail dots
                        trailPoints.forEachIndexed { idx, pt ->
                            val alpha = (idx + 1) / trailPoints.size.toFloat()
                            drawCircle(
                                color = ZimbaForestGreen.copy(alpha = alpha * 0.55f),
                                radius = 5.dp.toPx(),
                                center = pt
                            )
                        }

                        // Active Multi-Touch Rings + Crosshairs
                        val pointerColors = listOf(
                            ZimbaNeonGreen,
                            ZimbaForestGreen,
                            Color(0xFF00E5FF),
                            Color(0xFFB9F6CA),
                            Color(0xFF76FF03)
                        )
                        activePointers.values.forEachIndexed { idx, ptr ->
                            val color = pointerColors[idx % pointerColors.size]
                            drawLine(
                                color = color.copy(alpha = 0.45f),
                                start = Offset(ptr.x, 0f),
                                end = Offset(ptr.x, size.height),
                                strokeWidth = 1.5f
                            )
                            drawLine(
                                color = color.copy(alpha = 0.45f),
                                start = Offset(0f, ptr.y),
                                end = Offset(size.width, ptr.y),
                                strokeWidth = 1.5f
                            )
                            drawCircle(
                                color = color.copy(alpha = 0.22f),
                                radius = 38.dp.toPx(),
                                center = Offset(ptr.x, ptr.y)
                            )
                            drawCircle(
                                color = color,
                                radius = 22.dp.toPx(),
                                center = Offset(ptr.x, ptr.y),
                                style = Stroke(width = 3.dp.toPx())
                            )
                        }
                    }

                    if (activePointers.isEmpty() && trailPoints.isEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.TouchApp,
                                contentDescription = null,
                                tint = ZimbaNeonGreen.copy(alpha = 0.6f),
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Touch or swipe with multiple fingers",
                                color = ZimbaLightGreen.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            trailPoints.clear()
                            maxPointersSeen = 0
                            peakHz = 0
                            estimatedHz = 0
                        },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp),
                        border = BorderStroke(1.dp, ZimbaCardBorder)
                    ) {
                        Text("Clear", color = ZimbaLightGreen, fontSize = 11.sp)
                    }
                }
            }

            LabMode.DEAD_ZONE -> {
                val registeredCount = touchedCells.count { it.value }
                val totalCells = gridCols * gridRows
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Swipe across every cell ($registeredCount / $totalCells registered)",
                            color = ZimbaLightGreen,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp
                        )
                        OutlinedButton(
                            onClick = { touchedCells.clear() },
                            border = BorderStroke(1.dp, ZimbaCardBorder)
                        ) {
                            Text("Reset Grid", color = ZimbaNeonGreen, fontSize = 11.sp)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(Color(0xFF0A0F0A), RoundedCornerShape(16.dp))
                            .border(1.5.dp, ZimbaForestGreen, RoundedCornerShape(16.dp))
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        event.changes.forEach { change ->
                                            if (change.pressed) {
                                                val col = ((change.position.x / w) * gridCols).toInt()
                                                    .coerceIn(0, gridCols - 1)
                                                val row = ((change.position.y / h) * gridRows).toInt()
                                                    .coerceIn(0, gridRows - 1)
                                                touchedCells[row * gridCols + col] = true
                                            }
                                        }
                                    }
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cellW = size.width / gridCols
                            val cellH = size.height / gridRows
                            for (r in 0 until gridRows) {
                                for (c in 0 until gridCols) {
                                    val idx = r * gridCols + c
                                    val hit = touchedCells[idx] == true
                                    val topLeft = Offset(c * cellW + 2f, r * cellH + 2f)
                                    val cellSize = Size(cellW - 4f, cellH - 4f)
                                    if (hit) {
                                        drawRect(
                                            color = ZimbaForestGreen.copy(alpha = 0.55f),
                                            topLeft = topLeft,
                                            size = cellSize
                                        )
                                        drawRect(
                                            color = ZimbaNeonGreen,
                                            topLeft = topLeft,
                                            size = cellSize,
                                            style = Stroke(width = 1.5f)
                                        )
                                    } else {
                                        drawRect(
                                            color = ZimbaAmberAlert.copy(alpha = 0.14f),
                                            topLeft = topLeft,
                                            size = cellSize
                                        )
                                        drawRect(
                                            color = ZimbaAmberAlert.copy(alpha = 0.45f),
                                            topLeft = topLeft,
                                            size = cellSize,
                                            style = Stroke(
                                                width = 1.2f,
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LabMode.GHOST_TOUCH -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
                        border = BorderStroke(1.dp, ZimbaCardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (ghostScanActive) {
                                    "Scanning... Do NOT touch the screen (${ghostCountdownSec}s)"
                                } else {
                                    "Ghost Touch Detector"
                                },
                                color = if (ghostScanActive) ZimbaNeonGreen else Color.White,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Detects phantom touches registered when the screen is untouched.",
                                color = ZimbaLightGreen,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(
                                onClick = {
                                    ghostLogs.clear()
                                    ghostEventsCount = 0
                                    ghostScanActive = true
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ZimbaForestGreen,
                                    contentColor = Color.Black
                                )
                            ) {
                                Icon(Icons.Filled.Visibility, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (ghostScanActive) "Scanning..." else "Start 5s Ghost Scan")
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(Color(0xFF0A0F0A), RoundedCornerShape(16.dp))
                            .border(
                                1.5.dp,
                                if (ghostEventsCount > 0) ZimbaErrorRed else ZimbaForestGreen,
                                RoundedCornerShape(16.dp)
                            )
                            .pointerInput(ghostScanActive) {
                                if (!ghostScanActive) return@pointerInput
                                awaitPointerEventScope {
                                    while (ghostScanActive) {
                                        val event = awaitPointerEvent()
                                        if (event.type == PointerEventType.Press) {
                                            event.changes.forEach { change ->
                                                ghostEventsCount++
                                                ghostLogs.add(
                                                    0,
                                                    "Ghost #${ghostEventsCount} at (${change.position.x.roundToInt()}, ${change.position.y.roundToInt()})"
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            .padding(14.dp)
                    ) {
                        if (ghostLogs.isEmpty()) {
                            Text(
                                text = if (ghostScanActive) {
                                    "Hands off screen — monitoring sensor..."
                                } else {
                                    "Detected phantom events: $ghostEventsCount"
                                },
                                color = ZimbaLightGreen,
                                fontFamily = JetBrainsMonoFontFamily,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(ghostLogs) { log ->
                                    Text(
                                        text = log,
                                        color = ZimbaErrorRed,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LabMode.PROFILES -> {
                var dropdownExpanded by remember { mutableStateOf(false) }
                val dateFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.US) }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
                        border = BorderStroke(1.dp, ZimbaCardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Save Touch Profile (Local)",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            OutlinedTextField(
                                value = profileLabel,
                                onValueChange = { profileLabel = it },
                                label = { Text("Profile Label (e.g. Fast Claw 120Hz)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("touch_profile_label_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ZimbaNeonGreen,
                                    unfocusedBorderColor = ZimbaCardBorder,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                )
                            )

                            Box {
                                OutlinedButton(
                                    onClick = { dropdownExpanded = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    border = BorderStroke(1.dp, ZimbaCardBorder)
                                ) {
                                    val gameTitle = installedGames
                                        .firstOrNull { it.packageName == selectedGamePkg }
                                        ?.label ?: selectedGamePkg
                                    Text(
                                        text = "Game: $gameTitle",
                                        color = ZimbaLightGreen,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                DropdownMenu(
                                    expanded = dropdownExpanded,
                                    onDismissRequest = { dropdownExpanded = false },
                                    modifier = Modifier.background(ZimbaCardElevated)
                                ) {
                                    if (installedGames.isEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("com.dts.freefiremax", color = Color.White) },
                                            onClick = {
                                                selectedGamePkg = "com.dts.freefiremax"
                                                dropdownExpanded = false
                                            }
                                        )
                                    } else {
                                        installedGames.forEach { game ->
                                            DropdownMenuItem(
                                                text = { Text(game.label, color = Color.White) },
                                                onClick = {
                                                    selectedGamePkg = game.packageName
                                                    dropdownExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val label = profileLabel.trim().ifBlank { "Touch Calibration" }
                                    val deadZones = (gridCols * gridRows) - touchedCells.count { it.value }
                                    PerGameSettingsRepository.saveTouchProfile(
                                        context,
                                        TouchProfile(
                                            id = UUID.randomUUID().toString(),
                                            label = label,
                                            gamePackage = selectedGamePkg,
                                            estimatedHz = peakHz.coerceAtLeast(estimatedHz),
                                            deadZonesDetected = if (touchedCells.isEmpty()) 0 else deadZones,
                                            ghostTouchesDetected = ghostEventsCount,
                                            timestampMs = System.currentTimeMillis()
                                        )
                                    )
                                    profileLabel = ""
                                    saveFeedback = "Saved touch profile for $selectedGamePkg"
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_touch_profile_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ZimbaForestGreen,
                                    contentColor = Color.Black
                                )
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Profile (${peakHz.coerceAtLeast(estimatedHz)} Hz)")
                            }
                            if (saveFeedback.isNotBlank()) {
                                Text(saveFeedback, color = ZimbaNeonGreen, fontSize = 12.sp)
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(savedProfiles, key = { it.id }) { profile ->
                            Surface(
                                color = ZimbaCardSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, ZimbaCardBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = profile.label,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = profile.gamePackage,
                                            color = ZimbaLightGreen,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${profile.estimatedHz}Hz • ${dateFmt.format(Date(profile.timestampMs))}",
                                            color = ZimbaNeonGreen,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 11.sp
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            PerGameSettingsRepository.deleteTouchProfile(context, profile.id)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Delete Touch Profile",
                                            tint = ZimbaLightGreen
                                        )
                                    }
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
private fun LabStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = ZimbaCardSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ZimbaCardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                color = ZimbaLightGreen.copy(alpha = 0.7f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = value,
                color = ZimbaNeonGreen,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
