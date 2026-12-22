package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AssistantLanguage
import com.example.data.AssistantPreferences
import com.example.data.AssistantState
import com.example.data.ChatMessage
import com.example.data.SystemTelemetry
import com.example.data.TaskItem
import com.example.data.WeatherSnapshot
import com.example.ui.components.AudioWaveformBar
import com.example.ui.components.CpuIsometricChart
import com.example.ui.components.CrosshairCornerFrame
import com.example.ui.components.HudPanel
import com.example.ui.components.ItachiReactor
import com.example.ui.components.MetricRow
import com.example.ui.theme.LocalHudPalette

@Composable
fun TalkScreen(
    assistantState: AssistantState,
    micActive: Boolean,
    amplitude: Float,
    liveTranscript: String,
    streamingReply: String,
    lastModelReply: ChatMessage?,
    tasksPreview: List<TaskItem>,
    accountLabel: String,
    telemetry: SystemTelemetry,
    preferences: AssistantPreferences,
    weather: WeatherSnapshot?,
    weatherLoading: Boolean,
    weatherError: String?,
    statusBanner: String?,
    onToggleMic: () -> Unit,
    onInterrupt: () -> Unit,
    onToggleLanguage: () -> Unit,
    onQuickCommand: (String) -> Unit,
    onToggleFlashlight: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenCalendar: () -> Unit,
    onSaveWeatherCity: (String) -> Unit,
    onRefreshWeather: () -> Unit,
    onDismissBanner: () -> Unit
) {
    val palette = LocalHudPalette.current
    var showCityDialog by remember { mutableStateOf(false) }
    val freeGb = String.format("%.1f GB", telemetry.storageFreeBytes / 1_073_741_824.0)
    val totalGb = String.format("%.0f GB", telemetry.storageTotalBytes / 1_073_741_824.0)

    val voiceCard: @Composable (Modifier) -> Unit = { mod ->
        HudPanel(
            title = if (preferences.wakeWordEnabled) "Voice Assistant • Hey ITACHI" else "Voice Assistant",
            trailing = if (micActive) "LIVE" else assistantState.hudLabel,
            trailingColor = if (micActive) palette.online else palette.primaryGlow,
            modifier = mod
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .border(
                            width = 2.dp,
                            color = if (micActive) palette.error else palette.secondaryGlow,
                            shape = CircleShape
                        )
                        .background(if (micActive) palette.error.copy(alpha = 0.2f) else palette.primaryGlow.copy(alpha = 0.14f))
                        .clickable { onToggleMic() }
                        .testTag("mic_toggle_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (micActive) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = stringResource(R.string.cd_mic_button),
                        tint = if (micActive) palette.error else palette.secondaryGlow,
                        modifier = Modifier.size(22.dp)
                    )
                }
                AudioWaveformBar(
                    state = assistantState,
                    amplitude = amplitude,
                    modifier = Modifier.weight(1f)
                )
                if (assistantState == AssistantState.SPEAKING || assistantState == AssistantState.THINKING) {
                    OutlinedButton(
                        onClick = onInterrupt,
                        shape = CutCornerShape(6.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("interrupt_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = "Interrupt ITACHI",
                            tint = palette.warning,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val displayText = when {
                streamingReply.isNotBlank() -> streamingReply
                liveTranscript.isNotBlank() && assistantState == AssistantState.LISTENING -> "\"$liveTranscript\""
                lastModelReply != null -> lastModelReply.text
                preferences.language == AssistantLanguage.HINDI ->
                    "नमस्ते, मैं ITACHI हूँ। माइक या रिएक्टर दबाएँ।"
                else -> "Tap the reactor or mic to speak with ITACHI in English or Hindi."
            }
            Text(
                text = displayText,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary,
                textAlign = TextAlign.Start,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    val systemCard: @Composable (Modifier) -> Unit = { mod ->
        HudPanel(
            title = "System Status",
            trailing = telemetry.networkLabel,
            trailingColor = if (telemetry.networkConnected) palette.online else palette.warning,
            modifier = mod
        ) {
            MetricRow("Processor (${telemetry.cpuCoreCount})", "${telemetry.cpuUsagePercent}%", telemetry.cpuUsagePercent / 100f)
            Spacer(Modifier.height(8.dp))
            MetricRow("Memory", "${telemetry.ramPercent}%", telemetry.ramPercent / 100f)
            Spacer(Modifier.height(8.dp))
            MetricRow(
                "Battery${if (telemetry.batteryCharging) " ⚡" else ""}",
                "${telemetry.batteryPercent}%",
                telemetry.batteryPercent / 100f,
                accentColor = if (telemetry.batteryPercent <= 20) palette.warning else palette.secondaryGlow
            )
            Spacer(Modifier.height(8.dp))
            MetricRow(
                "Storage",
                "$freeGb free",
                (telemetry.storageUsedBytes.toFloat() / telemetry.storageTotalBytes.toFloat()).coerceIn(0f, 1f),
                accentColor = palette.primaryGlow
            )
        }
    }

    val coresCard: @Composable (Modifier) -> Unit = { mod ->
        HudPanel(
            title = "Processor Cores",
            trailing = "${telemetry.cpuCoreCount} threads",
            trailingColor = palette.textSecondary,
            modifier = mod
        ) {
            CpuIsometricChart(history = telemetry.cpuCoreLoads, modifier = Modifier.height(116.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Height is load, depth is the last seconds",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
    }

    val todayCard: @Composable (Modifier) -> Unit = { mod ->
        HudPanel(
            title = "Today",
            trailing = if (tasksPreview.isEmpty()) "No tasks" else "${tasksPreview.size} items",
            trailingColor = palette.primaryGlow,
            modifier = mod
        ) {
            if (tasksPreview.isEmpty()) {
                Text(
                    "No reminders scheduled yet. Add tasks in the Today tab.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tasksPreview.take(3).forEach { task ->
                        Row(verticalAlignment = Alignment.Top) {
                            Canvas(
                                modifier = Modifier
                                    .width(8.dp)
                                    .height(38.dp)
                                    .padding(top = 4.dp)
                            ) {
                                drawLine(
                                    color = if (task.completed) palette.online else palette.secondaryGlow,
                                    start = Offset(size.width / 2f, 0f),
                                    end = Offset(size.width / 2f, size.height),
                                    strokeWidth = 3.dp.toPx()
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                if (task.timeLabel.isNotBlank()) {
                                    Text(
                                        task.timeLabel.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                                Text(
                                    task.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (task.detail.isNotBlank()) {
                                    Text(
                                        task.detail,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideCockpit = maxWidth >= 760.dp

        if (isWideCockpit) {
            // Exact 3-column Golden Neon Cockpit matching deep-focus_e212a456.jpg
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left telemetry column
                Column(
                    modifier = Modifier
                        .weight(0.28f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    systemCard(Modifier.fillMaxWidth())
                    coresCard(Modifier.fillMaxWidth())
                    voiceCard(Modifier.fillMaxWidth())
                }

                // Center hero golden reactor
                Column(
                    modifier = Modifier.weight(0.44f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CrosshairCornerFrame(modifier = Modifier.padding(10.dp)) {
                        ItachiReactor(
                            state = assistantState,
                            amplitude = amplitude,
                            onClick = {
                                if (assistantState == AssistantState.SPEAKING || assistantState == AssistantState.THINKING) {
                                    onInterrupt()
                                } else {
                                    onToggleMic()
                                }
                            },
                            modifier = Modifier
                                .size(310.dp)
                                .padding(8.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onToggleLanguage,
                        shape = CutCornerShape(6.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("language_toggle_button")
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null, tint = palette.primaryGlow, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (preferences.language == AssistantLanguage.HINDI) "हिन्दी • ${assistantState.hudLabel}" else "EN • ${assistantState.hudLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                    }
                }

                // Right schedule / accounts / weather column
                Column(
                    modifier = Modifier
                        .weight(0.28f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    todayCard(Modifier.fillMaxWidth())
                    HudPanel(
                        title = "Accounts",
                        trailing = "SYNCED",
                        trailingColor = palette.online,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = accountLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                    HudPanel(
                        title = "Live Weather",
                        trailing = weather?.city ?: "Set City",
                        trailingColor = if (weather != null) palette.online else palette.warning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCityDialog = true }
                    ) {
                        if (weather != null) {
                            Text(
                                "${weather.temperatureC}°C • ${weather.condition}",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.primaryGlow
                            )
                            Text(
                                "Humidity ${weather.humidityPercent}% • Wind ${weather.windKmh} km/h",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        } else {
                            Text(
                                "Tap to set city for live weather",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }
        } else {
            // Compact vertical handheld Golden Neon cockpit
            val scroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedVisibility(visible = !statusBanner.isNullOrBlank()) {
                    HudPanel(
                        accentColor = palette.error,
                        contentPadding = 10.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .clickable { onDismissBanner() }
                    ) {
                        Text(
                            text = statusBanner.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.error
                        )
                    }
                }

                // State + language header strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = CutCornerShape(6.dp), color = palette.panelStrong) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (assistantState) {
                                            AssistantState.ERROR -> palette.error
                                            AssistantState.THINKING -> palette.warning
                                            AssistantState.LISTENING, AssistantState.SPEAKING -> palette.online
                                            AssistantState.IDLE -> palette.primaryGlow
                                        }
                                    )
                            )
                            Text(
                                text = "STATE: ${assistantState.hudLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onToggleLanguage,
                        shape = CutCornerShape(6.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("language_toggle_button")
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null, tint = palette.primaryGlow, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (preferences.language == AssistantLanguage.HINDI) "हिन्दी" else "EN",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Central Hero Golden Reactor
                CrosshairCornerFrame(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                    ItachiReactor(
                        state = assistantState,
                        amplitude = amplitude,
                        onClick = {
                            if (assistantState == AssistantState.SPEAKING || assistantState == AssistantState.THINKING) {
                                onInterrupt()
                            } else {
                                onToggleMic()
                            }
                        },
                        modifier = Modifier
                            .size(236.dp)
                            .padding(6.dp)
                    )
                }

                Spacer(Modifier.height(8.dp))

                voiceCard(Modifier.fillMaxWidth())

                Spacer(Modifier.height(10.dp))

                systemCard(Modifier.fillMaxWidth())

                Spacer(Modifier.height(10.dp))

                coresCard(Modifier.fillMaxWidth())

                Spacer(Modifier.height(10.dp))

                // Compact Weather Card
                HudPanel(
                    title = "Live Weather",
                    trailing = weather?.city ?: "Set City",
                    trailingColor = if (weather != null) palette.online else palette.warning,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            when {
                                weatherLoading -> {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = palette.primaryGlow, strokeWidth = 2.dp)
                                        Text("Fetching live conditions...", style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
                                    }
                                }
                                weather != null -> {
                                    val condLabel = if (preferences.language == AssistantLanguage.HINDI) weather.conditionHi else weather.condition
                                    Text("${weather.temperatureC}°C • $condLabel", style = MaterialTheme.typography.headlineSmall, color = palette.primaryGlow)
                                    Text(
                                        "Feels ${weather.feelsLikeC}°C • H:${weather.highC}° L:${weather.lowC}° • Humidity ${weather.humidityPercent}% • Wind ${weather.windKmh} km/h",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.textSecondary
                                    )
                                }
                                !weatherError.isNullOrBlank() -> Text(weatherError, style = MaterialTheme.typography.bodyMedium, color = palette.error)
                                else -> Text(
                                    if (preferences.language == AssistantLanguage.HINDI)
                                        "लाइव तापमान और मौसम देखने के लिए अपना शहर सेट करें।"
                                    else "Set your city to stream live temperature, humidity, and wind.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        Row {
                            if (weather != null || preferences.weatherCity.isNotBlank()) {
                                IconButton(onClick = onRefreshWeather) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Refresh weather", tint = palette.primaryGlow)
                                }
                            }
                            IconButton(
                                onClick = { showCityDialog = true },
                                modifier = Modifier.testTag("weather_city_button")
                            ) {
                                Icon(Icons.Default.EditLocationAlt, contentDescription = "Set weather city", tint = palette.warning)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Quick Android control chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickHudChip(if (telemetry.flashlightOn) "Torch ON" else "Torch", Icons.Default.FlashlightOn, telemetry.flashlightOn, onToggleFlashlight)
                    QuickHudChip("Camera", Icons.Default.CameraAlt, onClick = onOpenCamera)
                    QuickHudChip("Calendar", Icons.Default.CalendarMonth, onClick = onOpenCalendar)
                    QuickHudChip("Battery", Icons.Default.BatteryChargingFull) { onQuickCommand("Check my battery status") }
                    QuickHudChip("Storage", Icons.Default.Storage) { onQuickCommand("Check storage space") }
                    QuickHudChip("Weather", Icons.Default.WbSunny) {
                        if (weather != null) {
                            onQuickCommand(
                                if (preferences.language == AssistantLanguage.HINDI)
                                    "${weather.city} में अभी के मौसम का संक्षिप्त विवरण दो।"
                                else "Give me a quick briefing on the live weather in ${weather.city}."
                            )
                        } else {
                            showCityDialog = true
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showCityDialog) {
        WeatherCityDialog(
            initialCity = preferences.weatherCity,
            onDismiss = { showCityDialog = false },
            onSave = { city ->
                onSaveWeatherCity(city)
                showCityDialog = false
            }
        )
    }
}

@Composable
private fun WeatherCityDialog(
    initialCity: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val palette = LocalHudPalette.current
    var city by remember { mutableStateOf(initialCity) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelStrong,
        title = { Text("Weather Location", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary) },
        text = {
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text("City name (e.g. Mumbai, Tokyo)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (city.isNotBlank()) onSave(city) },
                enabled = city.isNotBlank()
            ) { Text("FETCH") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL") }
        }
    )
}

@Composable
private fun QuickHudChip(
    label: String,
    icon: ImageVector,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalHudPalette.current
    Surface(
        onClick = onClick,
        shape = CutCornerShape(8.dp),
        color = if (active) palette.primaryGlow else palette.panelStrong,
        modifier = Modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) palette.background else palette.primaryGlow,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) palette.background else palette.textPrimary
            )
        }
    }
}
