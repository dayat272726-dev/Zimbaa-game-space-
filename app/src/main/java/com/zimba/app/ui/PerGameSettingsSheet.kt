package com.zimba.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zimba.app.ui.theme.JetBrainsMonoFontFamily
import com.zimba.app.ui.theme.ZimbaCardBorder
import com.zimba.app.ui.theme.ZimbaCardElevated
import com.zimba.app.ui.theme.ZimbaCardSurface
import com.zimba.app.ui.theme.ZimbaCharcoal
import com.zimba.app.ui.theme.ZimbaForestGreen
import com.zimba.app.ui.theme.ZimbaLightGreen
import com.zimba.app.ui.theme.ZimbaNeonGreen
import com.zimba.gamespace.ColorMode
import com.zimba.gamespace.GameAppInfo
import com.zimba.gamespace.PerGameSettings
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PerGameSettingsSheet(
    game: GameAppInfo,
    initialSettings: PerGameSettings,
    onDismiss: () -> Unit,
    onSaveSettings: (PerGameSettings) -> Unit,
    onPlayGame: (PerGameSettings) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var settings by remember(game.packageName) { mutableStateOf(initialSettings) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ZimbaCharcoal,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = game.label,
                        style = MaterialTheme.typography.titleLarge,
                        color = ZimbaNeonGreen
                    )
                    Text(
                        text = game.packageName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZimbaLightGreen.copy(alpha = 0.7f),
                        fontFamily = JetBrainsMonoFontFamily
                    )
                }
                Switch(
                    checked = settings.boostEnabled,
                    onCheckedChange = {
                        settings = settings.copy(boostEnabled = it)
                        onSaveSettings(settings)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = ZimbaForestGreen,
                        uncheckedTrackColor = ZimbaCardElevated
                    )
                )
            }

            // Refresh Rate
            SettingSectionLabel("Refresh Rate (peak / min Hz)")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(60, 90, 120).forEach { hz ->
                    GreenChoiceChip(
                        label = "${hz}Hz",
                        selected = settings.refreshRateHz == hz,
                        onClick = {
                            settings = settings.copy(refreshRateHz = hz)
                            onSaveSettings(settings)
                        }
                    )
                }
            }

            // FPS Limit
            SettingSectionLabel("FPS Limit (settings global fps_limit)")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30 to "30", 45 to "45", 60 to "60", 90 to "90", 0 to "Unlimited").forEach { (fps, label) ->
                    GreenChoiceChip(
                        label = label,
                        selected = settings.fpsLimit == fps,
                        onClick = {
                            settings = settings.copy(fpsLimit = fps)
                            onSaveSettings(settings)
                        }
                    )
                }
            }

            // Resolution Scale
            SettingSectionLabel("Resolution Scale (wm size & density)")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.5f to "0.5x", 0.75f to "0.75x", 1.0f to "1.0x").forEach { (scale, label) ->
                    GreenChoiceChip(
                        label = label,
                        selected = settings.resolutionScale == scale,
                        onClick = {
                            settings = settings.copy(resolutionScale = scale)
                            onSaveSettings(settings)
                        }
                    )
                }
            }

            // Color Mode
            SettingSectionLabel("Display Color Mode")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColorMode.entries.forEach { mode ->
                    GreenChoiceChip(
                        label = mode.label,
                        selected = settings.colorMode == mode,
                        onClick = {
                            settings = settings.copy(colorMode = mode)
                            onSaveSettings(settings)
                        }
                    )
                }
            }

            // DND Toggle
            Surface(
                color = ZimbaCardSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ZimbaCardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsOff,
                            contentDescription = null,
                            tint = ZimbaNeonGreen
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Block Notifications on Launch", color = Color.White, fontSize = 14.sp)
                            Text("Sets zen_mode=1 while playing", color = ZimbaLightGreen, fontSize = 11.sp)
                        }
                    }
                    Switch(
                        checked = settings.dndOnLaunch,
                        onCheckedChange = {
                            settings = settings.copy(dndOnLaunch = it)
                            onSaveSettings(settings)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = ZimbaForestGreen,
                            uncheckedTrackColor = ZimbaCardElevated
                        )
                    )
                }
            }

            // Beta Feature: Light Texture (+ FF Max localConfig.json)
            Surface(
                color = ZimbaCardSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ZimbaCardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Layers,
                                contentDescription = null,
                                tint = ZimbaNeonGreen
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Light Texture", color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    BetaPill()
                                }
                                Text(
                                    text = if (game.isFfMax) {
                                        "Writes low-res Minecraft-style localConfig.json preset via Shizuku"
                                    } else {
                                        "Low-complexity shader config preset via localConfig.json"
                                    },
                                    color = ZimbaLightGreen,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Switch(
                            checked = settings.lightTextureBeta,
                            onCheckedChange = {
                                settings = settings.copy(lightTextureBeta = it)
                                onSaveSettings(settings)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = ZimbaForestGreen,
                                uncheckedTrackColor = ZimbaCardElevated
                            )
                        )
                    }

                    if (game.isFfMax) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Neck Lock Config Flag", color = Color.White, fontSize = 13.sp)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    BetaPill()
                                }
                                Text(
                                    text = "File-only boolean field in localConfig.json (no native patching)",
                                    color = ZimbaLightGreen.copy(alpha = 0.75f),
                                    fontSize = 11.sp
                                )
                            }
                            Switch(
                                checked = settings.neckLockBeta,
                                onCheckedChange = {
                                    settings = settings.copy(neckLockBeta = it)
                                    onSaveSettings(settings)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.Black,
                                    checkedTrackColor = ZimbaForestGreen,
                                    uncheckedTrackColor = ZimbaCardElevated
                                )
                            )
                        }
                    }
                }
            }

            // Beta Feature: 5-Band Sound Equalizer
            Surface(
                color = ZimbaCardSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ZimbaCardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = ZimbaNeonGreen
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("5-Band Game Equalizer", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.width(6.dp))
                            BetaPill()
                        }
                        Switch(
                            checked = settings.eqEnabledBeta,
                            onCheckedChange = {
                                settings = settings.copy(eqEnabledBeta = it)
                                onSaveSettings(settings)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.Black,
                                checkedTrackColor = ZimbaForestGreen,
                                uncheckedTrackColor = ZimbaCardElevated
                            )
                        )
                    }

                    if (settings.eqEnabledBeta) {
                        val bandLabels = listOf("Bass (60Hz)", "Low-Mid", "Mid", "High-Mid", "Treble (14k)")
                        bandLabels.forEachIndexed { idx, bandName ->
                            val value = settings.eqBands.getOrElse(idx) { 0f }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = bandName,
                                    color = ZimbaLightGreen,
                                    fontSize = 11.sp,
                                    modifier = Modifier.width(82.dp)
                                )
                                Slider(
                                    value = value,
                                    onValueChange = { newVal ->
                                        val updated = settings.eqBands.toMutableList()
                                        updated[idx] = newVal
                                        settings = settings.copy(eqBands = updated)
                                        onSaveSettings(settings)
                                    },
                                    valueRange = -12f..12f,
                                    modifier = Modifier.weight(1f),
                                    colors = SliderDefaults.colors(
                                        thumbColor = ZimbaNeonGreen,
                                        activeTrackColor = ZimbaForestGreen,
                                        inactiveTrackColor = ZimbaCardElevated
                                    )
                                )
                                Text(
                                    text = "${value.roundToInt()}dB",
                                    color = ZimbaNeonGreen,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    modifier = Modifier.width(42.dp)
                                )
                            }
                        }
                    }
                }
            }

            // PLAY Button
            Button(
                onClick = { onPlayGame(settings.copy(boostEnabled = true)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("sheet_play_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ZimbaForestGreen,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "PLAY WITH ZIMBA BOOST",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}

@Composable
private fun SettingSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = ZimbaLightGreen
    )
}

@Composable
private fun GreenChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = ZimbaForestGreen,
            selectedLabelColor = Color.Black,
            containerColor = ZimbaCardSurface,
            labelColor = ZimbaLightGreen
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = ZimbaCardBorder,
            selectedBorderColor = ZimbaNeonGreen
        )
    )
}

@Composable
private fun BetaPill() {
    Surface(
        color = Color(0xFF173D22),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, ZimbaForestGreen)
    ) {
        Text(
            text = "BETA",
            color = ZimbaNeonGreen,
            fontSize = 9.sp,
            fontFamily = JetBrainsMonoFontFamily,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
