package com.zimba.app.ui

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.StatFs
import android.os.Environment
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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
import com.zimba.gamespace.ColorMode
import com.zimba.gamespace.GameAppInfo
import com.zimba.gamespace.GameListManager
import com.zimba.gamespace.PerGameSettingsRepository
import com.zimba.monitor.PerformanceMetrics
import com.zimba.monitor.PerformanceMonitor
import kotlinx.coroutines.launch
import java.util.Locale

private enum class ConsoleTab(val label: String, val icon: ImageVector) {
    GAMES("Pilih Game", Icons.Filled.SportsEsports),
    PERFORMANCE("Performa", Icons.Filled.Speed),
    BATTERY("Baterai", Icons.Filled.BatteryChargingFull),
    GRAPHICS("Grafis", Icons.Filled.Tune)
}

/**
 * Zayon-inspired Game Space Console in Zimba's Green theme (matching Video 1:
 * Pilih Game, Performa chart + RAM cleaner, Baterai thermal monitor, Grafis preset tuning).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameSpaceConsoleScreen(
    games: List<GameAppInfo>,
    onBack: () -> Unit,
    onLaunchGame: (GameAppInfo) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val metrics by PerformanceMonitor.metrics.collectAsState()

    var selectedTab by remember { mutableStateOf(ConsoleTab.GAMES) }
    var selectedGameIndex by remember { mutableIntStateOf(0) }
    val selectedGame = games.getOrNull(selectedGameIndex.coerceIn(0, (games.size - 1).coerceAtLeast(0)))

    val fpsHistory = remember { mutableStateListOf<Float>() }
    LaunchedEffect(metrics.lastUpdatedMs) {
        fpsHistory.add(metrics.fps.toFloat())
        if (fpsHistory.size > 30) fpsHistory.removeAt(0)
    }

    var cleanupStatus by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0A110B), ZimbaCharcoal))
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Console Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ZimbaNeonGreen)
                }
                Column {
                    Text(
                        text = "ZIMBA GAME SPACE",
                        color = ZimbaLightGreen.copy(alpha = 0.75f),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp
                    )
                    Text(
                        text = selectedTab.label,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                }
            }

            Surface(
                color = ZimbaCardSurface,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, ZimbaForestGreen)
            ) {
                Text(
                    text = String.format(Locale.US, "%.0f°C • %d FPS", metrics.temperatureC, metrics.fps),
                    color = if (metrics.isOverheating) ZimbaErrorRed else ZimbaNeonGreen,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Console Tab Icons Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ConsoleTab.entries.forEach { tab ->
                val active = selectedTab == tab
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedTab = tab },
                    color = if (active) Color(0xFF16381D) else ZimbaCardSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (active) ZimbaNeonGreen else ZimbaCardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (active) ZimbaNeonGreen else ZimbaLightGreen.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = tab.label,
                            color = if (active) ZimbaNeonGreen else ZimbaLightGreen,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Tab Body
        Box(modifier = Modifier.weight(1f)) {
            when (selectedTab) {
                ConsoleTab.GAMES -> ConsoleGamesTab(
                    context = context,
                    games = games,
                    selectedIndex = selectedGameIndex,
                    metrics = metrics,
                    onSelectGame = { selectedGameIndex = it },
                    onLaunch = onLaunchGame
                )
                ConsoleTab.PERFORMANCE -> ConsolePerformanceTab(
                    context = context,
                    metrics = metrics,
                    fpsHistory = fpsHistory,
                    cleanupStatus = cleanupStatus,
                    onCleanRam = {
                        scope.launch {
                            val killed = GameListManager.killBackgroundApps(
                                context,
                                selectedGame?.packageName.orEmpty()
                            )
                            cleanupStatus = if (killed > 0) {
                                "Dibebaskan • $killed aplikasi dihentikan"
                            } else {
                                "Aktifkan Shizuku untuk am force-stop otomatis"
                            }
                        }
                    }
                )
                ConsoleTab.BATTERY -> ConsoleBatteryTab(context = context, metrics = metrics)
                ConsoleTab.GRAPHICS -> ConsoleGraphicsTab(
                    context = context,
                    selectedGame = selectedGame
                )
            }
        }
    }
}

@Composable
private fun ConsoleGamesTab(
    context: Context,
    games: List<GameAppInfo>,
    selectedIndex: Int,
    metrics: PerformanceMetrics,
    onSelectGame: (Int) -> Unit,
    onLaunch: (GameAppInfo) -> Unit
) {
    val game = games.getOrNull(selectedIndex.coerceIn(0, (games.size - 1).coerceAtLeast(0)))
    val freeStoragePct = remember { readFreeStoragePercent() }
    val batteryPct = remember { readBatteryPercent(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (game == null) {
            Text("Belum ada game di Game Space. Tambahkan game di layar Home.", color = ZimbaLightGreen)
            return
        }

        // Featured Game Card (matching Video 1 00:10)
        Surface(
            color = ZimbaCardSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.5.dp, ZimbaForestGreen)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF0E1F12), Color(0xFF1A331F)))
                    )
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = Color(0xFF12381A),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ZimbaNeonGreen)
                ) {
                    Text(
                        text = game.categoryBadge,
                        color = ZimbaNeonGreen,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(game.label, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(game.packageName, color = ZimbaLightGreen, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    ConsoleMetricMini("SUHU", String.format(Locale.US, "%.0f°C", metrics.temperatureC))
                    ConsoleMetricMini("PING", if (metrics.pingMs >= 0) "${metrics.pingMs} ms" else "--")
                    ConsoleMetricMini("STORAGE", "$freeStoragePct%")
                    ConsoleMetricMini("BATERAI", "$batteryPct%")
                }

                Button(
                    onClick = { onLaunch(game) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ZimbaForestGreen, contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mainkan ${game.label}", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (games.size > 1) {
            Text("Pustaka Lainnya", color = ZimbaLightGreen, fontSize = 12.sp)
            games.forEachIndexed { idx, item ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectGame(idx) },
                    color = if (idx == selectedIndex) Color(0xFF18361E) else ZimbaCardSurface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (idx == selectedIndex) ZimbaNeonGreen else ZimbaCardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(item.label, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(item.categoryBadge, color = ZimbaNeonGreen, fontFamily = JetBrainsMonoFontFamily, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsolePerformanceTab(
    context: Context,
    metrics: PerformanceMetrics,
    fpsHistory: List<Float>,
    cleanupStatus: String,
    onCleanRam: () -> Unit
) {
    val memInfo = remember(metrics.lastUpdatedMs) { readMemoryInfo(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ConsoleStatBox("FPS", "${metrics.fps}", Modifier.weight(1f))
            ConsoleStatBox("RAM", "${memInfo.usedPct}%", Modifier.weight(1f))
            ConsoleStatBox("PING", if (metrics.pingMs >= 0) "${metrics.pingMs}ms" else "--", Modifier.weight(1f))
        }

        // FPS Live Line Chart (matching Video 1 00:12)
        Surface(
            color = ZimbaCardSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, ZimbaCardBorder)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("REAL-TIME FPS GRAPH", color = ZimbaLightGreen, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val points = if (fpsHistory.size < 2) listOf(60f, 60f) else fpsHistory
                    val path = Path()
                    points.forEachIndexed { idx, fps ->
                        val x = (idx / (points.size - 1).toFloat()) * size.width
                        val y = size.height - ((fps.coerceIn(0f, 120f) / 120f) * size.height)
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = ZimbaNeonGreen,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }

        // RAM Cleaner Card (matching Video 1 00:12 "Bersihkan RAM")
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
                    Column {
                        Text("Bersihkan RAM", color = Color.White, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${memInfo.usedGb} / ${memInfo.totalGb} GB terpakai",
                            color = ZimbaLightGreen,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp
                        )
                    }
                    Button(
                        onClick = onCleanRam,
                        colors = ButtonDefaults.buttonColors(containerColor = ZimbaForestGreen, contentColor = Color.Black)
                    ) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Bersihkan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
                if (cleanupStatus.isNotBlank()) {
                    Text(cleanupStatus, color = ZimbaNeonGreen, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ConsoleBatteryTab(
    context: Context,
    metrics: PerformanceMetrics
) {
    val batteryStats = remember(metrics.lastUpdatedMs) { readBatteryDetails(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = ZimbaCardSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, ZimbaCardBorder)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${batteryStats.levelPct}%",
                        style = MaterialTheme.typography.displaySmall,
                        color = ZimbaNeonGreen,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                    Surface(
                        color = if (metrics.isOverheating) Color(0x33FF5252) else Color(0xFF14381E),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (metrics.isOverheating) "Panas (>42°C)" else "Normal / Baik",
                            color = if (metrics.isOverheating) ZimbaErrorRed else ZimbaNeonGreen,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ConsoleMetricMini("SUHU", String.format(Locale.US, "%.1f°C", metrics.temperatureC))
                    ConsoleMetricMini("TEGANGAN", String.format(Locale.US, "%.2f V", batteryStats.voltageV))
                    ConsoleMetricMini("ARUS", "${batteryStats.currentMa} mA")
                }

                // Thermal Gauge 30°C - 50°C
                val frac = ((metrics.temperatureC - 30f) / 20f).coerceIn(0f, 1f)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                ) {
                    drawLine(
                        color = Color(0xFF223322),
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width, size.height / 2f),
                        strokeWidth = 6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        brush = Brush.horizontalGradient(listOf(ZimbaNeonGreen, ZimbaAmberAlert, ZimbaErrorRed)),
                        start = Offset(0f, size.height / 2f),
                        end = Offset(size.width * frac, size.height / 2f),
                        strokeWidth = 6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 6.dp.toPx(),
                        center = Offset(size.width * frac, size.height / 2f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("30°C Dingin", color = ZimbaLightGreen, fontSize = 10.sp)
                    Text("40°C Hangat", color = ZimbaAmberAlert, fontSize = 10.sp)
                    Text("50°C Kritis", color = ZimbaErrorRed, fontSize = 10.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConsoleGraphicsTab(
    context: Context,
    selectedGame: GameAppInfo?
) {
    val targetPkg = selectedGame?.packageName ?: "__default__"
    var settings by remember(targetPkg) {
        mutableStateOf(
            if (targetPkg == "__default__") {
                PerGameSettingsRepository.getDefaultSettings(context)
            } else {
                PerGameSettingsRepository.getGameSettings(context, targetPkg)
            }
        )
    }

    fun persist(next: com.zimba.gamespace.PerGameSettings) {
        settings = next
        if (targetPkg == "__default__") {
            PerGameSettingsRepository.saveDefaultSettings(context, next)
        } else {
            PerGameSettingsRepository.saveGameSettings(context, next)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
            border = BorderStroke(1.dp, ZimbaCardBorder),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Refresh Rate", color = ZimbaLightGreen, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(60, 90, 120).forEach { hz ->
                        FilterChip(
                            selected = settings.refreshRateHz == hz,
                            onClick = { persist(settings.copy(refreshRateHz = hz)) },
                            label = { Text("${hz}Hz", fontFamily = JetBrainsMonoFontFamily) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ZimbaForestGreen,
                                selectedLabelColor = Color.Black,
                                containerColor = ZimbaCardElevated,
                                labelColor = ZimbaLightGreen
                            )
                        )
                    }
                }

                Text("Resolusi Game", color = ZimbaLightGreen, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.5f to "50%", 0.75f to "75%", 1.0f to "100%").forEach { (scale, label) ->
                        FilterChip(
                            selected = settings.resolutionScale == scale,
                            onClick = { persist(settings.copy(resolutionScale = scale)) },
                            label = { Text(label, fontFamily = JetBrainsMonoFontFamily) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ZimbaForestGreen,
                                selectedLabelColor = Color.Black,
                                containerColor = ZimbaCardElevated,
                                labelColor = ZimbaLightGreen
                            )
                        )
                    }
                }

                Text("Batas FPS", color = ZimbaLightGreen, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30 to "30", 45 to "45", 60 to "60", 90 to "90", 0 to "Maks").forEach { (fps, label) ->
                        FilterChip(
                            selected = settings.fpsLimit == fps,
                            onClick = { persist(settings.copy(fpsLimit = fps)) },
                            label = { Text(label, fontFamily = JetBrainsMonoFontFamily) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ZimbaForestGreen,
                                selectedLabelColor = Color.Black,
                                containerColor = ZimbaCardElevated,
                                labelColor = ZimbaLightGreen
                            )
                        )
                    }
                }

                Text("Mode Warna", color = ZimbaLightGreen, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.colorMode == mode,
                            onClick = { persist(settings.copy(colorMode = mode)) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ZimbaForestGreen,
                                selectedLabelColor = Color.Black,
                                containerColor = ZimbaCardElevated,
                                labelColor = ZimbaLightGreen
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleMetricMini(label: String, value: String) {
    Column {
        Text(label, color = ZimbaLightGreen.copy(alpha = 0.65f), fontSize = 10.sp)
        Text(value, color = ZimbaNeonGreen, fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ConsoleStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = ZimbaCardSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ZimbaCardBorder)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, color = ZimbaLightGreen.copy(alpha = 0.7f), fontSize = 10.sp)
            Text(value, color = ZimbaNeonGreen, fontFamily = JetBrainsMonoFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private data class MemoryStats(val usedPct: Int, val usedGb: String, val totalGb: String)
private data class BatteryStats(val levelPct: Int, val voltageV: Float, val currentMa: Int)

private fun readMemoryInfo(context: Context): MemoryStats {
    return try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val total = mi.totalMem.coerceAtLeast(1L)
        val used = (total - mi.availMem).coerceAtLeast(0L)
        val pct = ((used * 100.0) / total).toInt().coerceIn(1, 100)
        MemoryStats(
            usedPct = pct,
            usedGb = String.format(Locale.US, "%.1f", used / 1_073_741_824.0),
            totalGb = String.format(Locale.US, "%.1f", total / 1_073_741_824.0)
        )
    } catch (_: Throwable) {
        MemoryStats(60, "3.6", "6.0")
    }
}

private fun readBatteryPercent(context: Context): Int {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    return bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it > 0 } ?: 50
}

private fun readBatteryDetails(context: Context): BatteryStats {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 50) ?: 50
    val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 3850) ?: 3850
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val currentUa = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
    return BatteryStats(
        levelPct = level,
        voltageV = voltageMv / 1000f,
        currentMa = currentUa / 1000
    )
}

private fun readFreeStoragePercent(): Int {
    return try {
        val stat = StatFs(Environment.getDataDirectory().path)
        ((stat.availableBlocksLong * 100.0) / stat.blockCountLong.coerceAtLeast(1L)).toInt()
    } catch (_: Throwable) {
        40
    }
}
