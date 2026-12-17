package com.zimba.app.ui

import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zimba.app.LocalZimbaErrorReporter
import com.zimba.app.ui.theme.JetBrainsMonoFontFamily
import com.zimba.app.ui.theme.ZimbaCardBorder
import com.zimba.app.ui.theme.ZimbaCardElevated
import com.zimba.app.ui.theme.ZimbaCardSurface
import com.zimba.app.ui.theme.ZimbaCharcoal
import com.zimba.app.ui.theme.ZimbaErrorRed
import com.zimba.app.ui.theme.ZimbaForestGreen
import com.zimba.app.ui.theme.ZimbaLightGreen
import com.zimba.app.ui.theme.ZimbaNeonGreen
import com.zimba.shizuku.PrivilegeState
import com.zimba.shizuku.ShizukuHelper

@Composable
fun ConnectionStatusPill(
    privilegeState: PrivilegeState,
    modifier: Modifier = Modifier
) {
    val active = privilegeState.isConnected
    val dotColor = if (active) ZimbaNeonGreen else ZimbaErrorRed
    val label = if (active) {
        "Connected • ${privilegeState.privilegeMode.label}"
    } else {
        "Inactive"
    }

    Surface(
        modifier = modifier.testTag("connection_status_pill"),
        color = if (active) Color(0xFF132D19) else Color(0xFF2B1616),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, if (active) ZimbaForestGreen else ZimbaErrorRed.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = if (active) ZimbaLightGreen else Color(0xFFFFCDD2),
                fontSize = 11.sp,
                fontFamily = JetBrainsMonoFontFamily
            )
        }
    }
}

@Composable
fun OnboardingScreen(
    privilegeState: PrivilegeState,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val errorReporter = LocalZimbaErrorReporter.current

    LaunchedEffect(Unit) {
        runCatching {
            Log.d("Zimba", "OnboardingScreen entered (connected=${privilegeState.isConnected})")
            ShizukuHelper.refreshState(context.applicationContext)
        }.onFailure { t ->
            errorReporter("OnboardingScreen.LaunchedEffect", t)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ZimbaCharcoal)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "WELCOME TO ZIMBA",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ZimbaNeonGreen
                )
                Text(
                    text = "Privilege Engine Setup",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZimbaLightGreen
                )
            }
            ConnectionStatusPill(privilegeState)
        }

        Text(
            text = "Zimba tunes refresh rate, resolution scale, FPS limits, and background apps via documented Android system shells. Choose one of three activation methods:",
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White
        )

        // Method 1: Shizuku (Recommended)
        ActivationMethodCard(
            icon = Icons.Filled.Security,
            title = "1. Shizuku (Recommended)",
            badge = if (privilegeState.isBinderAlive) "RUNNING" else "NOT RUNNING",
            badgeActive = privilegeState.isBinderAlive,
            description = "Run privileged shell tuning without rooting your phone. Requires the Shizuku app running in the background.",
            actionContent = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            runCatching {
                                ShizukuHelper.requestPermission()
                                ShizukuHelper.refreshState(context.applicationContext)
                            }.onFailure { t ->
                                errorReporter("OnboardingScreen.grantShizuku", t)
                            }
                        },
                        enabled = privilegeState.isBinderAlive && !privilegeState.hasPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZimbaForestGreen,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier.testTag("onboarding_request_shizuku_button")
                    ) {
                        Text(
                            if (privilegeState.hasPermission) "Permission Granted" else "Grant Shizuku"
                        )
                    }

                    if (privilegeState.shizukuInstalled) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.packageManager
                                        .getLaunchIntentForPackage(ShizukuHelper.SHIZUKU_PACKAGE)
                                        ?.let { context.startActivity(it) }
                                }.onFailure { t ->
                                    errorReporter("OnboardingScreen.openShizuku", t)
                                }
                            },
                            border = BorderStroke(1.dp, ZimbaForestGreen),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ZimbaNeonGreen)
                        ) {
                            Text("Open Shizuku")
                        }
                    }
                }
            }
        )

        // Method 2: Wireless Debugging
        ActivationMethodCard(
            icon = Icons.Filled.Wifi,
            title = "2. Wireless Debugging (No PC)",
            badge = "ANDROID 11+",
            badgeActive = true,
            description = "If Shizuku is not running, start it directly on-device via Developer Options → Wireless Debugging:",
            actionContent = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val steps = listOf(
                        "1. Enable Developer Options (Settings → About Phone → tap Build Number 7x).",
                        "2. Open Developer Options and enable Wireless Debugging.",
                        "3. Open Shizuku → Start via Wireless Debugging → Pair with pairing code.",
                        "4. Return here and tap Grant Shizuku."
                    )
                    steps.forEach { step ->
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZimbaLightGreen
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            try {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                                )
                            } catch (t: Throwable) {
                                Log.e("Zimba", "OnboardingScreen: dev options unavailable, trying settings", t)
                                try {
                                    context.startActivity(Intent(Settings.ACTION_SETTINGS))
                                } catch (fallbackErr: Throwable) {
                                    errorReporter("OnboardingScreen.openSettings", fallbackErr)
                                }
                            }
                        },
                        border = BorderStroke(1.dp, ZimbaForestGreen),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ZimbaNeonGreen)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeveloperMode,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open Developer Options")
                    }
                }
            }
        )

        // Method 3: Root
        ActivationMethodCard(
            icon = Icons.Filled.AdminPanelSettings,
            title = "3. Direct Root (su)",
            badge = if (privilegeState.isRootAvailable) "SU FOUND" else "NO ROOT",
            badgeActive = privilegeState.isRootAvailable,
            description = "Optional fallback for rooted devices (Magisk / KernelSU) when Shizuku is not running.",
            actionContent = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Use Root fallback if Shizuku inactive",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = privilegeState.useRootFallback,
                        onCheckedChange = { enabled ->
                            runCatching {
                                ShizukuHelper.setUseRootFallback(enabled)
                            }.onFailure { t ->
                                errorReporter("OnboardingScreen.rootFallback", t)
                            }
                        },
                        enabled = privilegeState.isRootAvailable,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = ZimbaForestGreen,
                            uncheckedTrackColor = ZimbaCardElevated
                        )
                    )
                }
            }
        )

        Spacer(modifier = Modifier.height(6.dp))

        Button(
            onClick = {
                runCatching {
                    onContinue()
                }.onFailure { t ->
                    errorReporter("OnboardingScreen.onContinue", t)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("onboarding_continue_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = ZimbaForestGreen,
                contentColor = Color.Black
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (privilegeState.isConnected) "Launch Zimba Game Space" else "Continue (Configure Later)",
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ActivationMethodCard(
    icon: ImageVector,
    title: String,
    badge: String,
    badgeActive: Boolean,
    description: String,
    actionContent: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
        border = BorderStroke(1.dp, ZimbaCardBorder),
        shape = RoundedCornerShape(16.dp)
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
                        imageVector = icon,
                        contentDescription = null,
                        tint = ZimbaNeonGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
                Surface(
                    color = if (badgeActive) Color(0xFF14381E) else Color(0xFF282828),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = badge,
                        color = if (badgeActive) ZimbaNeonGreen else ZimbaLightGreen.copy(alpha = 0.6f),
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMonoFontFamily,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
            actionContent()
        }
    }
}
