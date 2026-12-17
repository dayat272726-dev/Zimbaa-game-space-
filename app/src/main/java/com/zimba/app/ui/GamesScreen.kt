package com.zimba.app.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zimba.app.LocaleManager
import com.zimba.app.ui.theme.JetBrainsMonoFontFamily
import com.zimba.app.ui.theme.ZimbaCardBorder
import com.zimba.app.ui.theme.ZimbaCardElevated
import com.zimba.app.ui.theme.ZimbaCardSurface
import com.zimba.app.ui.theme.ZimbaCharcoal
import com.zimba.app.ui.theme.ZimbaForestGreen
import com.zimba.app.ui.theme.ZimbaLightGreen
import com.zimba.app.ui.theme.ZimbaNeonGreen
import com.zimba.data.TouchSettingsManager
import com.zimba.gamespace.BackgroundAppInfo
import com.zimba.gamespace.GameAppInfo
import com.zimba.gamespace.GameListManager
import com.zimba.gamespace.PerGameSettingsRepository
import com.zimba.monitor.PerformanceMetrics
import com.zimba.monitor.PerformanceMonitor
import com.zimba.shizuku.PrivilegeState
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GamesScreen(
    privilegeState: PrivilegeState,
    onOpenActivationGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocaleManager.rememberStrings()
    val metrics by PerformanceMonitor.metrics.collectAsState()
    val settingsVersion by PerGameSettingsRepository.settingsVersion.collectAsState()
    val activeBoostPkg by PerGameSettingsRepository.activeBoostPackage.collectAsState()
    val touchSettings by TouchSettingsManager.settingsFlow.collectAsState()

    var games by remember { mutableStateOf<List<GameAppInfo>>(emptyList()) }
    var selectedGameForSheet by remember { mutableStateOf<GameAppInfo?>(null) }
    var readyToPlayGame by remember { mutableStateOf<GameAppInfo?>(null) }
    var showGameSpaceConsole by remember { mutableStateOf(false) }
    var showAddAppDialog by remember { mutableStateOf(false) }
    var allLaunchableApps by remember { mutableStateOf<List<BackgroundAppInfo>>(emptyList()) }
    var statusBanner by remember { mutableStateOf("") }

    val playerId = remember {
        runCatching {
            val raw = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
                ?: "1EC39B43"
            raw.takeLast(8).uppercase(Locale.US)
        }.onFailure { t ->
            Log.e("Zimba", "GamesScreen: failed reading ANDROID_ID", t)
        }.getOrDefault("1EC39B43")
    }

    LaunchedEffect(settingsVersion) {
        runCatching {
            games = GameListManager.loadInstalledGames(context.applicationContext)
        }.onFailure { t ->
            Log.e("Zimba", "GamesScreen: loadInstalledGames failed", t)
        }
    }

    if (showGameSpaceConsole) {
        BackHandler { showGameSpaceConsole = false }
        GameSpaceConsoleScreen(
            games = games,
            onBack = { showGameSpaceConsole = false },
            onLaunchGame = { game ->
                scope.launch {
                    runCatching {
                        val res = GameListManager.activateBoostAndLaunch(context, game.packageName)
                        statusBanner = res.getOrElse { it.message ?: "Launch error" }
                    }.onFailure { t ->
                        Log.e("Zimba", "GamesScreen: GameSpaceConsole launch failed", t)
                        statusBanner = t.message ?: "Launch error"
                    }
                }
            }
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ZimbaCharcoal)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Zayon-inspired Home Header in Zimba Green
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black)
                        .border(1.5.dp, ZimbaNeonGreen, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Z", color = ZimbaNeonGreen, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                }
                Column {
                    Text(
                        text = "TOUCH OPTIMIZE",
                        color = ZimbaLightGreen.copy(alpha = 0.7f),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 9.sp,
                        letterSpacing = 1.2.sp
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "ZIMBA",
                            style = MaterialTheme.typography.titleLarge,
                            color = ZimbaNeonGreen,
                            letterSpacing = 2.sp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "v1.0.7",
                            color = ZimbaLightGreen.copy(alpha = 0.6f),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 10.sp
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "ID $playerId",
                    color = ZimbaLightGreen.copy(alpha = 0.75f),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp
                )
                Box(modifier = Modifier.clickable { onOpenActivationGuide() }) {
                    ConnectionStatusPill(privilegeState)
                }
            }
        }

        // "Masuk ke Game Space" Card (matching Video 1)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showGameSpaceConsole = true }
                .testTag("enter_game_space_card"),
            color = ZimbaCardSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                Brush.horizontalGradient(listOf(ZimbaForestGreen, ZimbaNeonGreen.copy(alpha = 0.5f)))
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color(0xFF13381B), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.RocketLaunch, contentDescription = null, tint = ZimbaNeonGreen)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(strings.enterGameSpaceTop, color = ZimbaLightGreen, fontSize = 11.sp)
                        Text(strings.enterGameSpaceTitle, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(ZimbaForestGreen),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Enter Game Space",
                        tint = Color.Black
                    )
                }
            }
        }

        // Live Telemetry Banner
        LiveTelemetryCard(metrics = metrics)

        if (statusBanner.isNotBlank()) {
            Text(
                text = statusBanner,
                color = ZimbaNeonGreen,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp
            )
        }

        // Library Header + Add Game button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${strings.gameLibrary} (${games.size})",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            OutlinedButton(
                onClick = {
                    scope.launch {
                        allLaunchableApps = GameListManager.loadAllLaunchableApps(context)
                        showAddAppDialog = true
                    }
                },
                border = BorderStroke(1.dp, ZimbaCardBorder),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ZimbaNeonGreen),
                modifier = Modifier.testTag("add_game_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.addApp, fontSize = 12.sp)
            }
        }

        if (games.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SportsEsports,
                        contentDescription = null,
                        tint = ZimbaForestGreen,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = strings.noGamesTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = strings.noGamesSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZimbaLightGreen
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(164.dp),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(games, key = { it.packageName }) { game ->
                    val gameSettings = remember(settingsVersion, game.packageName) {
                        PerGameSettingsRepository.getGameSettings(context, game.packageName)
                    }
                    val isCurrentlyBoosted = activeBoostPkg == game.packageName
                    GameGridCard(
                        game = game,
                        playLabel = strings.playBtn,
                        boostEnabled = gameSettings.boostEnabled || isCurrentlyBoosted,
                        isRunningBoost = isCurrentlyBoosted,
                        refreshRateHz = gameSettings.refreshRateHz,
                        onCardClick = { selectedGameForSheet = game },
                        onToggleBoost = { enabled ->
                            PerGameSettingsRepository.saveGameSettings(
                                context,
                                gameSettings.copy(boostEnabled = enabled)
                            )
                            if (enabled) {
                                readyToPlayGame = game
                            }
                        },
                        onPlayClick = { readyToPlayGame = game }
                    )
                }
            }
        }
    }

    // "SIAP DIMAINKAN" Pre-Launch Bottom Sheet (matching Video 1!)
    readyToPlayGame?.let { game ->
        var useGameSpaceMode by remember { mutableStateOf(true) }
        ModalBottomSheet(
            onDismissRequest = { readyToPlayGame = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = ZimbaCharcoal,
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = strings.readyToPlay,
                    color = ZimbaLightGreen.copy(alpha = 0.7f),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(game.label, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    OutlinedButton(
                        onClick = {
                            readyToPlayGame = null
                            selectedGameForSheet = game
                        },
                        border = BorderStroke(1.dp, ZimbaCardBorder)
                    ) {
                        Icon(Icons.Filled.Tune, contentDescription = null, tint = ZimbaNeonGreen, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.tuningBtn, color = ZimbaNeonGreen, fontSize = 12.sp)
                    }
                }

                // Mode Cards: Game Space vs Direct
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { useGameSpaceMode = true },
                        color = if (useGameSpaceMode) Color(0xFF14351C) else ZimbaCardSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, if (useGameSpaceMode) ZimbaNeonGreen else ZimbaCardBorder)
                    ) {
                        Text(
                            text = strings.modeGameSpace,
                            color = if (useGameSpaceMode) ZimbaNeonGreen else Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { useGameSpaceMode = false },
                        color = if (!useGameSpaceMode) Color(0xFF14351C) else ZimbaCardSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, if (!useGameSpaceMode) ZimbaNeonGreen else ZimbaCardBorder)
                    ) {
                        Text(
                            text = strings.modeDirect,
                            color = if (!useGameSpaceMode) ZimbaNeonGreen else Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                // Active features badges
                Text(
                    text = strings.activeFeatures,
                    color = ZimbaLightGreen.copy(alpha = 0.7f),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActiveFeatureChip("Touch Optimize")
                    ActiveFeatureChip("Overlay HUD")
                    if (touchSettings.autodragEnabled) ActiveFeatureChip("Auto Drag")
                    if (touchSettings.sensitivityEnabled) ActiveFeatureChip("Sensitivity")
                    if (touchSettings.macroOverlayVisible) ActiveFeatureChip("Macro")
                }

                Button(
                    onClick = {
                        readyToPlayGame = null
                        if (useGameSpaceMode) {
                            val canDraw = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
                            if (!canDraw) {
                                statusBanner = "Grant Overlay permission for Floating HUD"
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                    )
                                }.onFailure { t ->
                                    Log.e("Zimba", "GamesScreen: failed opening overlay permission", t)
                                }
                            } else {
                                scope.launch {
                                    runCatching {
                                        val res = GameListManager.activateBoostAndLaunch(context, game.packageName)
                                        statusBanner = res.getOrElse { it.message ?: "Launch error" }
                                    }.onFailure { t ->
                                        Log.e("Zimba", "GamesScreen: activateBoostAndLaunch failed", t)
                                        statusBanner = t.message ?: "Launch error"
                                    }
                                }
                            }
                        } else {
                            runCatching {
                                context.packageManager.getLaunchIntentForPackage(game.packageName)?.let {
                                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(it)
                                }
                            }.onFailure { t ->
                                Log.e("Zimba", "GamesScreen: direct game launch failed", t)
                                statusBanner = t.message ?: "Launch error"
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("launch_ready_play_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ZimbaForestGreen, contentColor = Color.Black),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (useGameSpaceMode) strings.playViaGameSpace else strings.playDirect,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    selectedGameForSheet?.let { game ->
        val current = PerGameSettingsRepository.getGameSettings(context, game.packageName)
        PerGameSettingsSheet(
            game = game,
            initialSettings = current,
            onDismiss = { selectedGameForSheet = null },
            onSaveSettings = { updated ->
                PerGameSettingsRepository.saveGameSettings(context, updated)
            },
            onPlayGame = { updated ->
                PerGameSettingsRepository.saveGameSettings(context, updated)
                selectedGameForSheet = null
                scope.launch {
                    runCatching {
                        val res = GameListManager.activateBoostAndLaunch(context, game.packageName)
                        statusBanner = res.getOrElse { it.message ?: "Launch error" }
                    }.onFailure { t ->
                        Log.e("Zimba", "GamesScreen: PerGameSettingsSheet play failed", t)
                        statusBanner = t.message ?: "Launch error"
                    }
                }
            }
        )
    }

    if (showAddAppDialog) {
        val pinned = PerGameSettingsRepository.getPinnedPackages(context)
        AlertDialog(
            onDismissRequest = { showAddAppDialog = false },
            containerColor = ZimbaCardSurface,
            title = { Text("Pin App to Game Space", color = ZimbaNeonGreen) },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(allLaunchableApps, key = { it.packageName }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    PerGameSettingsRepository.togglePinnedPackage(context, app.packageName)
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = app.packageName in pinned,
                                onCheckedChange = {
                                    PerGameSettingsRepository.togglePinnedPackage(context, app.packageName)
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = ZimbaForestGreen,
                                    checkmarkColor = Color.Black
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(app.packageName, color = ZimbaLightGreen, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddAppDialog = false }) {
                    Text("Done", color = ZimbaNeonGreen)
                }
            }
        )
    }
}

@Composable
private fun ActiveFeatureChip(label: String) {
    Surface(
        color = Color(0xFF133319),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, ZimbaForestGreen)
    ) {
        Text(
            text = label,
            color = ZimbaNeonGreen,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun LiveTelemetryCard(metrics: PerformanceMetrics) {
    Surface(
        color = ZimbaCardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            Brush.horizontalGradient(listOf(ZimbaForestGreen, ZimbaNeonGreen.copy(alpha = 0.4f)))
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TelemetryStat("FPS", "${metrics.fps}", metrics.fpsSource, ZimbaNeonGreen)
            TelemetryStat(
                "TEMP",
                String.format(Locale.US, "%.1f°C", metrics.temperatureC),
                metrics.tempSource,
                if (metrics.isOverheating) Color(0xFFFF5252) else ZimbaLightGreen
            )
            TelemetryStat(
                "PING",
                if (metrics.pingMs >= 0) "${metrics.pingMs}ms" else "--",
                metrics.pingSource,
                ZimbaNeonGreen
            )
        }
    }
}

@Composable
private fun TelemetryStat(
    label: String,
    value: String,
    source: String,
    accent: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = ZimbaLightGreen.copy(alpha = 0.7f), fontSize = 10.sp)
        Text(
            text = value,
            color = accent,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
        Text(source, color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
    }
}

@Composable
private fun GameGridCard(
    game: GameAppInfo,
    playLabel: String,
    boostEnabled: Boolean,
    isRunningBoost: Boolean,
    refreshRateHz: Int,
    onCardClick: () -> Unit,
    onToggleBoost: (Boolean) -> Unit,
    onPlayClick: () -> Unit
) {
    val iconBitmap = remember(game.packageName) { drawableToBitmap(game.icon) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCardClick() }
            .testTag("game_card_${game.packageName}"),
        colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
        border = BorderStroke(
            width = if (boostEnabled) 1.5.dp else 1.dp,
            color = if (boostEnabled) ZimbaForestGreen else ZimbaCardBorder
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap.asImageBitmap(),
                        contentDescription = game.label,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ZimbaCardElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SportsEsports,
                            contentDescription = game.label,
                            tint = ZimbaNeonGreen
                        )
                    }
                }

                Surface(
                    color = if (boostEnabled) Color(0xFF133B1C) else ZimbaCardElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = if (boostEnabled) BorderStroke(1.dp, ZimbaNeonGreen) else null
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (boostEnabled) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = ZimbaNeonGreen,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = if (isRunningBoost) "BOOSTING" else if (boostEnabled) "BOOST ON" else game.categoryBadge,
                            color = if (boostEnabled) ZimbaNeonGreen else ZimbaLightGreen,
                            fontSize = 9.sp,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }
            }

            Text(
                text = game.label,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${refreshRateHz}Hz • Boost",
                    color = ZimbaLightGreen,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMonoFontFamily
                )
                Switch(
                    checked = boostEnabled,
                    onCheckedChange = onToggleBoost,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = ZimbaForestGreen,
                        uncheckedTrackColor = ZimbaCardElevated
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = onCardClick) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = "Configure ${game.label}",
                        tint = ZimbaLightGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Button(
                    onClick = onPlayClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("play_button_${game.packageName}"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZimbaForestGreen,
                        contentColor = Color.Black
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(playLabel, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

private fun drawableToBitmap(drawable: Drawable?): Bitmap? {
    if (drawable == null) return null
    return try {
        val rawW = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 96
        val rawH = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 96
        val w = rawW.coerceIn(48, 192)
        val h = rawH.coerceIn(48, 192)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bitmap
    } catch (t: Throwable) {
        Log.e("Zimba", "drawableToBitmap failed", t)
        null
    }
}
