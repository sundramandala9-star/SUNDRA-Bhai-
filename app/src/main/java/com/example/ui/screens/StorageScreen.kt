package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.SystemTelemetry
import com.example.data.local.OfflineCommandLog
import com.example.ui.components.HudPanel
import com.example.ui.components.MetricRow
import com.example.ui.components.StoragePillarsChart
import com.example.ui.theme.LocalHudPalette

@Composable
fun StorageScreen(
    telemetry: SystemTelemetry,
    offlineLogs: List<OfflineCommandLog>,
    onClearOfflineLogs: () -> Unit
) {
    val palette = LocalHudPalette.current
    val scroll = rememberScrollState()
    val freeGb = String.format("%.1f GB free", telemetry.storageFreeBytes / 1_073_741_824.0)
    val totalGb = String.format("%.1f GB total", telemetry.storageTotalBytes / 1_073_741_824.0)
    val usedPct = (telemetry.storageUsedBytes.toFloat() / telemetry.storageTotalBytes.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 3D Vertical Holographic Storage Pillars matching reference cockpit screenshot
        HudPanel(
            title = "Storage Array",
            trailing = freeGb,
            trailingColor = if ((telemetry.storageFreeBytes / 1_073_741_824.0) < 2.0) palette.warning else palette.online
        ) {
            StoragePillarsChart(buckets = telemetry.storageBuckets)
            Spacer(Modifier.height(10.dp))
            MetricRow(
                label = "Internal Volume ($totalGb)",
                valueText = "${(usedPct * 100).toInt()}% used",
                fraction = usedPct,
                accentColor = if (usedPct > 0.85f) palette.warning else palette.primaryGlow
            )
        }

        // Detailed bucket breakdown
        HudPanel(title = "Partition Breakdown") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                telemetry.storageBuckets.forEach { bucket ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(bucket.label, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                            Text("Sector ${bucket.code}", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                        }
                        Text(
                            text = String.format("%.2f GB", bucket.freeGb),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (bucket.warning) palette.warning else palette.primaryGlow
                        )
                    }
                }
            }
        }

        // Local Room offline command cache log
        HudPanel(
            title = "Offline Command Cache",
            trailing = "${offlineLogs.size} logs"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Stored securely on-device via Room SQLite.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClearOfflineLogs) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = "Clear offline command logs",
                        tint = palette.warning
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            if (offlineLogs.isEmpty()) {
                Text(
                    "Try offline commands like \"Turn on flashlight\", \"Check battery\", or \"Open camera\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    offlineLogs.take(10).forEach { log ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = log.commandText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = log.actionTaken,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.primaryGlow
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
    }
}
