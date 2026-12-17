package com.zimba.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zimba.app.LocaleManager
import com.zimba.app.ui.theme.JetBrainsMonoFontFamily
import com.zimba.app.ui.theme.ZimbaCardBorder
import com.zimba.app.ui.theme.ZimbaCardSurface
import com.zimba.app.ui.theme.ZimbaCharcoal
import com.zimba.app.ui.theme.ZimbaForestGreen
import com.zimba.app.ui.theme.ZimbaLightGreen
import com.zimba.app.ui.theme.ZimbaNeonGreen

@Composable
fun AboutScreen(
    modifier: Modifier = Modifier
) {
    val strings = LocaleManager.rememberStrings()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ZimbaCharcoal)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = strings.aboutTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White
        )

        // Hero Identity Card
        Surface(
            color = Color(0xFF0B140B),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(
                1.5.dp,
                Brush.linearGradient(listOf(ZimbaNeonGreen, ZimbaForestGreen))
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(Color.Black, RoundedCornerShape(16.dp))
                        .border(2.dp, ZimbaNeonGreen, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Z",
                        color = ZimbaNeonGreen,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Column {
                    Text(
                        text = "ZIMBA GAME SPACE",
                        style = MaterialTheme.typography.titleLarge,
                        color = ZimbaNeonGreen
                    )
                    Text(
                        text = "Version 1.0.7 • Green Performance Edition",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = ZimbaLightGreen
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Android Performance & Display Optimizer",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Legal & Anti-Detection Disclaimer
        Card(
            colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
            border = BorderStroke(1.dp, ZimbaForestGreen),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = ZimbaNeonGreen
                    )
                    Text(
                        text = strings.aboutDisclaimerTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = ZimbaNeonGreen
                    )
                }
                Text(
                    text = strings.aboutDisclaimer,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White
                )
                Text(
                    text = strings.aboutSafetySub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZimbaLightGreen
                )
            }
        }

        // Credits & Stack
        Card(
            colors = CardDefaults.cardColors(containerColor = ZimbaCardSurface),
            border = BorderStroke(1.dp, ZimbaCardBorder),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.aboutCreditsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                CreditRow("Privilege Engine", "Rikka Shizuku API 13.1.5")
                CreditRow("UI Toolkit", "Jetpack Compose + Material 3")
                CreditRow("Telemetry", "SurfaceFlinger / gfxinfo / Choreographer")
                CreditRow("Thermal & Ping", "sysfs thermal_zone / Battery / ICMP 8.8.8.8")
                CreditRow("Display Tuning", "Android settings, zen_mode, wm size")
            }
        }
    }
}

@Composable
private fun CreditRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = ZimbaLightGreen, fontSize = 13.sp)
        Text(
            text = value,
            color = Color.White,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp
        )
    }
}
