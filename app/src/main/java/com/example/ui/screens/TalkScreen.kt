package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AssistantLanguage
import com.example.data.AssistantPreferences
import com.example.data.AssistantState
import com.example.data.ChatMessage
import com.example.data.SystemTelemetry
import com.example.data.WeatherSnapshot
import com.example.ui.components.AudioWaveformBar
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
    val scroll = rememberScrollState()
    var showCityDialog by remember { mutableStateOf(false) }
    val freeGb = String.format("%.1f GB", telemetry.storageFreeBytes / 1_073_741_824.0)
    val totalGb = String.format("%.0f GB", telemetry.storageTotalBytes / 1_073_741_824.0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Optional error/status banner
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

        // State readout + Language toggle strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CutCornerShape(6.dp),
                color = palette.panelStrong
            ) {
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
                modifier = Modifier.testTag("language_toggle_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = null,
                    tint = palette.primaryGlow,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (preferences.language == AssistantLanguage.HINDI) "हिन्दी" else "EN",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Central Animated Holographic ITACHI AI Reactor
        CrosshairCornerFrame(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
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
                    .size(226.dp)
                    .padding(6.dp)
            )
        }

        Spacer(Modifier.height(8.dp))

        // Live Audio Waveform + Active Reply Card
        HudPanel(
            title = if (preferences.wakeWordEnabled) "Voice Core • \"Hey ITACHI\"" else "Voice Assistant",
            trailing = if (micActive) "LIVE" else assistantState.hudLabel,
            trailingColor = if (micActive) palette.online else palette.primaryGlow,
            modifier = Modifier.fillMaxWidth()
        ) {
            AudioWaveformBar(
                state = assistantState,
                amplitude = amplitude
            )
            Spacer(Modifier.height(8.dp))

            val displayText = when {
                streamingReply.isNotBlank() -> streamingReply
                liveTranscript.isNotBlank() && assistantState == AssistantState.LISTENING -> "\"$liveTranscript\""
                lastModelReply != null -> lastModelReply.text
                preferences.language == AssistantLanguage.HINDI ->
                    "नमस्ते, मैं ITACHI हूँ। माइक दबाएँ या नीचे से कोई कमांड चुनें।"
                else -> "Tap the reactor or microphone to speak with ITACHI in English or Hindi."
            }

            Text(
                text = displayText,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary,
                textAlign = TextAlign.Start,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onToggleMic,
                    shape = CutCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (micActive) palette.error else palette.primaryGlow,
                        contentColor = palette.background
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("mic_toggle_button")
                ) {
                    Icon(
                        imageVector = if (micActive) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = stringResource(R.string.cd_mic_button),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (micActive) "STOP" else "TALK",
                        style = MaterialTheme.typography.titleSmall
                    )
                }

                if (assistantState == AssistantState.SPEAKING || assistantState == AssistantState.THINKING) {
                    OutlinedButton(
                        onClick = onInterrupt,
                        shape = CutCornerShape(8.dp),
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
                        Spacer(Modifier.width(4.dp))
                        Text("HALT", style = MaterialTheme.typography.titleSmall, color = palette.warning)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Compact cockpit SYSTEM STATUS card matching reference aesthetic
        HudPanel(
            title = "System Status",
            trailing = telemetry.networkLabel,
            trailingColor = if (telemetry.networkConnected) palette.online else palette.warning,
            modifier = Modifier.fillMaxWidth()
        ) {
            MetricRow(
                label = "Processor (${telemetry.cpuCoreCount} cores)",
                valueText = "${telemetry.cpuUsagePercent}%",
                fraction = telemetry.cpuUsagePercent / 100f
            )
            Spacer(Modifier.height(8.dp))
            MetricRow(
                label = "Memory",
                valueText = "${telemetry.ramPercent}%",
                fraction = telemetry.ramPercent / 100f
            )
            Spacer(Modifier.height(8.dp))
            MetricRow(
                label = "Battery${if (telemetry.batteryCharging) " ⚡" else ""}",
                valueText = "${telemetry.batteryPercent}%",
                fraction = telemetry.batteryPercent / 100f,
                accentColor = if (telemetry.batteryPercent <= 20) palette.warning else palette.online
            )
            Spacer(Modifier.height(8.dp))
            MetricRow(
                label = "Storage",
                valueText = "$freeGb / $totalGb",
                fraction = (telemetry.storageUsedBytes.toFloat() / telemetry.storageTotalBytes.toFloat()).coerceIn(0f, 1f),
                accentColor = if ((telemetry.storageFreeBytes / 1_073_741_824.0) < 2.0) palette.warning else null
            )
        }

        Spacer(Modifier.height(12.dp))

        // Live Weather Telemetry Card (Open-Meteo, no API key required)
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = palette.primaryGlow,
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "Fetching live conditions...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary
                                )
                            }
                        }
                        weather != null -> {
                            val condLabel = if (preferences.language == AssistantLanguage.HINDI) {
                                weather.conditionHi
                            } else weather.condition
                            Text(
                                text = "${weather.temperatureC}°C • $condLabel",
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.primaryGlow
                            )
                            Text(
                                text = "Feels ${weather.feelsLikeC}°C  •  H:${weather.highC}° L:${weather.lowC}°  •  Humidity ${weather.humidityPercent}%  •  Wind ${weather.windKmh} km/h",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                        !weatherError.isNullOrBlank() -> {
                            Text(
                                text = weatherError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.error
                            )
                        }
                        else -> {
                            Text(
                                text = if (preferences.language == AssistantLanguage.HINDI)
                                    "लाइव तापमान और मौसम देखने के लिए अपना शहर सेट करें।"
                                else "Set your city to stream live temperature, humidity, and wind.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
                Row {
                    if (weather != null || preferences.weatherCity.isNotBlank()) {
                        IconButton(onClick = onRefreshWeather) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh weather",
                                tint = palette.primaryGlow
                            )
                        }
                    }
                    IconButton(
                        onClick = { showCityDialog = true },
                        modifier = Modifier.testTag("weather_city_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.EditLocationAlt,
                            contentDescription = "Set weather city",
                            tint = palette.warning
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Quick real Android action chips row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickHudChip(
                label = if (telemetry.flashlightOn) "Torch ON" else "Torch",
                icon = Icons.Default.FlashlightOn,
                active = telemetry.flashlightOn,
                onClick = onToggleFlashlight
            )
            QuickHudChip(
                label = "Camera",
                icon = Icons.Default.CameraAlt,
                onClick = onOpenCamera
            )
            QuickHudChip(
                label = "Calendar",
                icon = Icons.Default.CalendarMonth,
                onClick = onOpenCalendar
            )
            QuickHudChip(
                label = "Battery",
                icon = Icons.Default.BatteryChargingFull,
                onClick = { onQuickCommand("Check my battery status") }
            )
            QuickHudChip(
                label = "Storage",
                icon = Icons.Default.Storage,
                onClick = { onQuickCommand("Check storage space") }
            )
            QuickHudChip(
                label = "Weather",
                icon = Icons.Default.WbSunny,
                onClick = {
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
            )
        }

        Spacer(Modifier.height(16.dp))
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
