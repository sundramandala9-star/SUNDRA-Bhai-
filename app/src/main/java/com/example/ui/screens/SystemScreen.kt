package com.example.ui.screens

import android.view.KeyEvent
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.InstalledAppEntry
import com.example.data.SystemTelemetry
import com.example.ui.components.CpuIsometricChart
import com.example.ui.components.HudPanel
import com.example.ui.components.MetricRow
import com.example.ui.theme.LocalHudPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemScreen(
    telemetry: SystemTelemetry,
    installedApps: List<InstalledAppEntry>,
    onToggleFlashlight: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenSettings: () -> Unit,
    onMediaKey: (Int) -> Unit,
    onRunSpeedTest: () -> Unit,
    onLaunchApp: (InstalledAppEntry) -> Unit
) {
    val palette = LocalHudPalette.current
    val scroll = rememberScrollState()
    var appFilter by remember { mutableStateOf("") }
    val filteredApps = remember(installedApps, appFilter) {
        if (appFilter.isBlank()) installedApps.take(18)
        else installedApps.filter { it.label.contains(appFilter.trim(), ignoreCase = true) }.take(24)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Isometric CPU Cores card matching reference cockpit screenshot
        HudPanel(
            title = "Processor Cores",
            trailing = "${telemetry.cpuCoreCount} threads",
            trailingColor = palette.primaryGlow
        ) {
            CpuIsometricChart(history = telemetry.cpuCoreLoads)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Height is load, depth is recent sample intervals.",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
        }

        // Detailed telemetry metrics
        HudPanel(
            title = "Live Diagnostics",
            trailing = telemetry.networkLabel,
            trailingColor = if (telemetry.networkConnected) palette.online else palette.warning
        ) {
            MetricRow(
                label = "CPU Usage",
                valueText = "${telemetry.cpuUsagePercent}%",
                fraction = telemetry.cpuUsagePercent / 100f
            )
            Spacer(Modifier.height(10.dp))
            MetricRow(
                label = "RAM (${telemetry.ramUsedMb} / ${telemetry.ramTotalMb} MB)",
                valueText = "${telemetry.ramPercent}%",
                fraction = telemetry.ramPercent / 100f
            )
            Spacer(Modifier.height(10.dp))
            MetricRow(
                label = "Battery (${telemetry.batteryTempC}°C${if (telemetry.batteryCharging) " • Charging" else ""})",
                valueText = "${telemetry.batteryPercent}%",
                fraction = telemetry.batteryPercent / 100f,
                accentColor = if (telemetry.batteryPercent <= 20) palette.warning else palette.online
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                InfoKV("Device", telemetry.deviceModel)
                InfoKV("Android", "${telemetry.androidVersion} (API ${telemetry.apiLevel})")
                InfoKV("Board", telemetry.hardwareBoard)
            }
        }

        // Internet speed test panel
        HudPanel(
            title = "Network Speed",
            trailing = if (telemetry.measuredDownloadMbps != null) "${telemetry.measuredDownloadMbps} Mbps" else "Ready",
            trailingColor = palette.primaryGlow
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (telemetry.measuredDownloadMbps != null)
                            "Measured Download: ${telemetry.measuredDownloadMbps} Mbps"
                        else "Link Capacity: ${telemetry.linkDownKbps / 1000} Mbps down",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Status: ${telemetry.networkLabel}" +
                            (telemetry.measuredPingMs?.let { "  •  Ping: ${it} ms" } ?: ""),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                }
                Button(
                    onClick = onRunSpeedTest,
                    enabled = !telemetry.measuringSpeed,
                    shape = CutCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryGlow,
                        contentColor = palette.background
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("speed_test_button")
                ) {
                    if (telemetry.measuringSpeed) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = palette.background,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Default.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("TEST", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        // Phone hardware controls deck
        HudPanel(title = "Android Controls") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onToggleFlashlight,
                    shape = CutCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (telemetry.flashlightOn) palette.warning else palette.panelStrong,
                        contentColor = if (telemetry.flashlightOn) palette.background else palette.primaryGlow
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("system_flashlight_button")
                ) {
                    Icon(
                        Icons.Default.FlashlightOn,
                        contentDescription = stringResource(R.string.cd_flashlight),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (telemetry.flashlightOn) "ON" else "TORCH", style = MaterialTheme.typography.titleSmall)
                }
                OutlinedButton(
                    onClick = onOpenCamera,
                    shape = CutCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "Open Camera", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("CAM", style = MaterialTheme.typography.titleSmall)
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = CutCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Open Settings", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("SYS", style = MaterialTheme.typography.titleSmall)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Media", style = MaterialTheme.typography.labelLarge, color = palette.textSecondary)
                IconButton(onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS) }) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Previous track", tint = palette.primaryGlow)
                }
                IconButton(onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }) {
                    Icon(Icons.Default.Pause, contentDescription = "Play or pause media", tint = palette.primaryGlow)
                }
                IconButton(onClick = { onMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT) }) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next track", tint = palette.primaryGlow)
                }
            }
        }

        // Installed app launcher deck
        if (installedApps.isNotEmpty()) {
            HudPanel(title = "Launch Applications", trailing = "${installedApps.size} apps") {
                OutlinedTextField(
                    value = appFilter,
                    onValueChange = { appFilter = it },
                    label = { Text("Search installed apps") },
                    singleLine = true,
                    shape = CutCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filteredApps.forEach { app ->
                        Surface(
                            onClick = { onLaunchApp(app) },
                            shape = CutCornerShape(6.dp),
                            color = palette.panelStrong,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Apps,
                                    contentDescription = app.label,
                                    tint = palette.primaryGlow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun InfoKV(label: String, value: String) {
    val palette = LocalHudPalette.current
    Column(horizontalAlignment = Alignment.Start) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        Text(value.take(16), style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
    }
}
