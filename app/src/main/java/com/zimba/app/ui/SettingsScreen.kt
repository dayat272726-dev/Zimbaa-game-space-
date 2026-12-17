package com.zimba.app.ui

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.zimba.app.AppLanguage
import com.zimba.app.LocaleManager
import com.zimba.app.ui.theme.JetBrainsMonoFontFamily
import com.zimba.app.ui.theme.ZimbaCardBorder
import com.zimba.app.ui.theme.ZimbaCardElevated
import com.zimba.app.ui.theme.ZimbaCardSurface
import com.zimba.app.ui.theme.ZimbaCharcoal
import com.zimba.app.ui.theme.ZimbaForestGreen
import com.zimba.app.ui.theme.ZimbaLightGreen
import com.zimba.app.ui.theme.ZimbaNeonGreen
import com.zimba.gamespace.BackgroundAppInfo
import com.zimba.gamespace.ColorMode
import com.zimba.gamespace.GameListManager
import com.zimba.gamespace.PerGameSettingsRepository
import com.zimba.service.FloatingService
import com.zimba.service.ZimbaTouchService
import com.zimba.shizuku.PrivilegeState
import com.zimba.shizuku.ShizukuHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    privilegeState: PrivilegeState,
    onOpenActivationGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsVersion by PerGameSettingsRepository.settingsVersion.collectAsState()
    val currentLanguage by LocaleManager.language.collectAsState()
    val strings = LocaleManager.rememberStrings()

    var defaultSettings by remember(settingsVersion) {
        mutableStateOf(PerGameSettingsRepository.getDefaultSettings(context))
    }
    var statusMessage by remember { mutableStateOf("") }
    var showKillPicker by remember { mutableStateOf(false) }
    var launchableApps by remember { mutableStateOf<List<BackgroundAppInfo>>(emptyList()) }
    var killSelection by remember(settingsVersion) {
        mutableStateOf(PerGameSettingsRepository.getKillPackages(context))
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        statusMessage = if (granted) "Notification permission granted" else "Notification permission denied"
    }

    val overlayGranted = remember(settingsVersion) {
        runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
    }
    val usageStatsGranted = remember(settingsVersion) { hasUsageStatsPermission(context) }
    val notifGranted = remember(settingsVersion) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            }.getOrDefault(false)
        } else {
            true
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ZimbaCharcoal)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = strings.settingsTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White
        )

        // Language Switcher Card (Indonesia / English)
        Card(
            colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
            border = BorderStroke(1.dp, ZimbaCardBorder),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Language, contentDescription = null, tint = ZimbaNeonGreen)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.languageTitle, style = MaterialTheme.typography.titleMedium, color = Color.White)
                }
                Text(strings.languageSubtitle, color = ZimbaLightGreen, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = currentLanguage == lang,
                            onClick = { LocaleManager.setLanguage(context, lang) },
                            label = {
                                Text(
                                    text = lang.displayName,
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ZimbaForestGreen,
                                selectedLabelColor = Color.Black,
                                containerColor = ZimbaCardElevated,
                                labelColor = ZimbaLightGreen
                            ),
                            modifier = Modifier.testTag("lang_${lang.code}_chip")
                        )
                    }
                }
            }
        }

        // Activation & Privilege Status Card
        Card(
            colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
            border = BorderStroke(1.dp, ZimbaCardBorder),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = ZimbaNeonGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.privilegeStatus, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                    ConnectionStatusPill(privilegeState)
                }

                Text(
                    text = "${strings.lastShellStatus}: ${privilegeState.lastResultSummary}",
                    color = ZimbaLightGreen,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val ok = ShizukuHelper.requestPermission()
                            if (!ok) {
                                statusMessage = "Shizuku not running — open Activation Guide"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZimbaForestGreen,
                            contentColor = Color.Black
                        )
                    ) {
                        Text(strings.grantShizuku, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onOpenActivationGuide,
                        border = BorderStroke(1.dp, ZimbaForestGreen)
                    ) {
                        Text(strings.activationGuide, color = ZimbaNeonGreen, fontSize = 12.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${strings.rootFallback} (${if (privilegeState.isRootAvailable) "su available" else "no su"})",
                        color = Color.White,
                        fontSize = 13.sp
                    )
                    Switch(
                        checked = privilegeState.useRootFallback,
                        onCheckedChange = { ShizukuHelper.setUseRootFallback(it) },
                        enabled = privilegeState.isRootAvailable,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = ZimbaForestGreen,
                            uncheckedTrackColor = ZimbaCardElevated
                        )
                    )
                }
            }
        }

        // Android System Permissions Card
        Card(
            colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
            border = BorderStroke(1.dp, ZimbaCardBorder),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(strings.requiredPermissions, style = MaterialTheme.typography.titleMedium, color = Color.White)
                PermissionRow(
                    title = "Floating Overlay (SYSTEM_ALERT_WINDOW)",
                    granted = overlayGranted,
                    badgeLabel = strings.grantedLabel,
                    grantLabel = strings.grantBtn,
                    onGrantClick = {
                        try {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        } catch (t: Throwable) {
                            Log.e("Zimba", "SettingsScreen: failed opening overlay settings", t)
                        }
                    }
                )
                PermissionRow(
                    title = "Game Exit Detection (PACKAGE_USAGE_STATS)",
                    granted = usageStatsGranted,
                    badgeLabel = strings.grantedLabel,
                    grantLabel = strings.grantBtn,
                    onGrantClick = {
                        try {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        } catch (t: Throwable) {
                            Log.e("Zimba", "SettingsScreen: failed opening usage access settings", t)
                        }
                    }
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    PermissionRow(
                        title = "Session Alerts (POST_NOTIFICATIONS)",
                        granted = notifGranted,
                        badgeLabel = strings.grantedLabel,
                        grantLabel = strings.grantBtn,
                        onGrantClick = {
                            try {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } catch (t: Throwable) {
                                Log.e("Zimba", "SettingsScreen: failed launching notification permission", t)
                            }
                        }
                    )
                }
                val accConnected by ZimbaTouchService.isConnected.collectAsState()
                val shizukuReady = privilegeState.isConnected
                PermissionRow(
                    title = strings.touchEnginePermTitle,
                    granted = accConnected || shizukuReady,
                    badgeLabel = if (shizukuReady && !accConnected) strings.grantedShizukuLabel else strings.grantedLabel,
                    grantLabel = strings.grantBtn,
                    onGrantClick = {
                        try {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        } catch (t: Throwable) {
                            Log.e("Zimba", "SettingsScreen: failed opening accessibility settings", t)
                        }
                    }
                )
            }
        }

        // Background App Killer List
        Card(
            colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
            border = BorderStroke(1.dp, ZimbaCardBorder),
            shape = RoundedCornerShape(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = ZimbaNeonGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.bgKillerTitle, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                    Text(
                        text = if (killSelection.isEmpty()) {
                            "Default: all non-system apps except current game"
                        } else {
                            "${killSelection.size} custom apps selected for am force-stop"
                        },
                        color = ZimbaLightGreen,
                        fontSize = 12.sp
                    )
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            launchableApps = GameListManager.loadAllLaunchableApps(context)
                            showKillPicker = true
                        }
                    },
                    border = BorderStroke(1.dp, ZimbaForestGreen)
                ) {
                    Text("Select", color = ZimbaNeonGreen, fontSize = 12.sp)
                }
            }
        }

        // Default Per-Game Overrides
        Card(
            colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
            border = BorderStroke(1.dp, ZimbaCardBorder),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Tune, contentDescription = null, tint = ZimbaNeonGreen)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.defaultOverridesTitle, style = MaterialTheme.typography.titleMedium, color = Color.White)
                }

                Text("Default Refresh Rate", color = ZimbaLightGreen, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(60, 90, 120).forEach { hz ->
                        FilterChip(
                            selected = defaultSettings.refreshRateHz == hz,
                            onClick = {
                                val updated = defaultSettings.copy(refreshRateHz = hz)
                                defaultSettings = updated
                                PerGameSettingsRepository.saveDefaultSettings(context, updated)
                            },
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

                Text("Default FPS Limit", color = ZimbaLightGreen, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30 to "30", 45 to "45", 60 to "60", 90 to "90", 0 to "Unlimited").forEach { (fps, label) ->
                        FilterChip(
                            selected = defaultSettings.fpsLimit == fps,
                            onClick = {
                                val updated = defaultSettings.copy(fpsLimit = fps)
                                defaultSettings = updated
                                PerGameSettingsRepository.saveDefaultSettings(context, updated)
                            },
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

                Text("Default Resolution Scale", color = ZimbaLightGreen, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.5f to "0.5x", 0.75f to "0.75x", 1.0f to "1.0x").forEach { (scale, label) ->
                        FilterChip(
                            selected = defaultSettings.resolutionScale == scale,
                            onClick = {
                                val updated = defaultSettings.copy(resolutionScale = scale)
                                defaultSettings = updated
                                PerGameSettingsRepository.saveDefaultSettings(context, updated)
                            },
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

                Text("Default Color Mode", color = ZimbaLightGreen, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorMode.entries.forEach { mode ->
                        FilterChip(
                            selected = defaultSettings.colorMode == mode,
                            onClick = {
                                val updated = defaultSettings.copy(colorMode = mode)
                                defaultSettings = updated
                                PerGameSettingsRepository.saveDefaultSettings(context, updated)
                            },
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

        // Restore All Settings Action
        Button(
            onClick = {
                scope.launch {
                    if (FloatingService.isRunningFlow.value) {
                        FloatingService.stopAndRestore(context)
                    } else {
                        GameListManager.restoreOriginalSettings(context, showNotification = false)
                    }
                    statusMessage = strings.settingsRestoredMsg
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("restore_all_settings_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = ZimbaForestGreen,
                contentColor = Color.Black
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Filled.Restore, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.restoreAllSettings, fontWeight = FontWeight.Bold)
        }

        if (statusMessage.isNotBlank()) {
            Text(
                text = statusMessage,
                color = ZimbaNeonGreen,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp
            )
        }
    }

    if (showKillPicker) {
        AlertDialog(
            onDismissRequest = { showKillPicker = false },
            containerColor = ZimbaCardSurface,
            title = { Text("Apps to Force-Stop", color = ZimbaNeonGreen) },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(launchableApps, key = { it.packageName }) { app ->
                        val checked = app.packageName in killSelection
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val next = killSelection.toMutableSet()
                                    if (!next.add(app.packageName)) next.remove(app.packageName)
                                    killSelection = next
                                    PerGameSettingsRepository.setKillPackages(context, next)
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    val next = killSelection.toMutableSet()
                                    if (!next.add(app.packageName)) next.remove(app.packageName)
                                    killSelection = next
                                    PerGameSettingsRepository.setKillPackages(context, next)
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
                TextButton(onClick = { showKillPicker = false }) {
                    Text("Done", color = ZimbaNeonGreen)
                }
            }
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    badgeLabel: String,
    grantLabel: String,
    onGrantClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = if (granted) ZimbaLightGreen else Color.White,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        if (granted) {
            Surface(
                color = Color(0xFF133B1C),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = badgeLabel,
                    color = ZimbaNeonGreen,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        } else {
            OutlinedButton(
                onClick = onGrantClick,
                border = BorderStroke(1.dp, ZimbaForestGreen)
            ) {
                Text(grantLabel, color = ZimbaNeonGreen, fontSize = 11.sp)
            }
        }
    }
}

private fun hasUsageStatsPermission(context: Context): Boolean {
    return try {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        mode == AppOpsManager.MODE_ALLOWED
    } catch (_: Throwable) {
        false
    }
}
