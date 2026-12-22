package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AssistantLanguage
import com.example.data.AssistantPreferences
import com.example.data.VoiceOption
import com.example.ui.components.HudPanel
import com.example.ui.theme.LocalHudPalette
import com.example.ui.theme.NeonThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: AssistantPreferences,
    availableVoices: List<VoiceOption>,
    onSetTheme: (NeonThemeMode) -> Unit,
    onSetLanguage: (AssistantLanguage) -> Unit,
    onSelectVoice: (String) -> Unit,
    onSetWakeWord: (Boolean) -> Unit,
    onSetAutoSpeak: (Boolean) -> Unit,
    onSetPitch: (Float) -> Unit,
    onSetRate: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onClearHistory: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenAppPermissions: () -> Unit
) {
    val palette = LocalHudPalette.current
    val context = LocalContext.current
    val scroll = rememberScrollState()

    val micGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED
    val cameraGranted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Theme switcher: Blue Neon & Golden Neon
        HudPanel(title = "HUD Visual Theme") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NeonThemeMode.entries.forEach { mode ->
                    val selected = preferences.themeMode == mode
                    Button(
                        onClick = { onSetTheme(mode) },
                        shape = CutCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) palette.primaryGlow else palette.panelStrong,
                            contentColor = if (selected) palette.background else palette.textPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("theme_${mode.name.lowercase()}")
                    ) {
                        Text(mode.label.uppercase(), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        // Language & Voice tuning
        HudPanel(title = "Voice & Language") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistantLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = preferences.language == lang,
                        onClick = { onSetLanguage(lang) },
                        label = { Text(lang.displayName, style = MaterialTheme.typography.labelLarge) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            SettingToggleRow(
                title = "Auto-Speak Responses",
                subtitle = "Read ITACHI replies aloud via TextToSpeech",
                checked = preferences.autoSpeak,
                onCheckedChange = onSetAutoSpeak
            )
            Spacer(Modifier.height(6.dp))
            SettingToggleRow(
                title = "Wake Word \"Hey ITACHI\"",
                subtitle = "Strips wake phrase when listening in foreground",
                checked = preferences.wakeWordEnabled,
                onCheckedChange = onSetWakeWord
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Voice Pitch: ${String.format("%.2fx", preferences.voicePitch)}",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary
            )
            Slider(
                value = preferences.voicePitch,
                onValueChange = onSetPitch,
                valueRange = 0.6f..1.5f
            )
            Text(
                text = "Speech Rate: ${String.format("%.2fx", preferences.speechRate)}",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textPrimary
            )
            Slider(
                value = preferences.speechRate,
                onValueChange = onSetRate,
                valueRange = 0.6f..1.5f
            )
            if (availableVoices.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Assistant Voice Profile",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = preferences.selectedVoiceName.isBlank(),
                        onClick = { onSelectVoice("") },
                        label = { Text("AUTO", style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.height(48.dp)
                    )
                    availableVoices.forEach { voice ->
                        FilterChip(
                            selected = preferences.selectedVoiceName == voice.name,
                            onClick = { onSelectVoice(voice.name) },
                            label = { Text(voice.displayLabel, style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onTestVoice,
                shape = CutCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("TEST ASSISTANT VOICE", style = MaterialTheme.typography.titleSmall)
            }
        }

        // Transparent Android Permissions
        HudPanel(title = "Permissions Status") {
            PermissionRow("Microphone (Voice Assistant)", micGranted)
            Spacer(Modifier.height(6.dp))
            PermissionRow("Camera (Optional Torch / Capture)", cameraGranted)
            if (!micGranted) {
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = onRequestMicPermission,
                    shape = CutCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("GRANT MICROPHONE", style = MaterialTheme.typography.titleSmall)
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenAppPermissions,
                shape = CutCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("MANAGE SYSTEM PERMISSIONS", style = MaterialTheme.typography.titleSmall)
            }
        }

        // APK Download & GitHub Integration
        HudPanel(title = "APK Download & GitHub") {
            val openUrl: (String) -> Unit = { url ->
                try {
                    val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    context.startActivity(viewIntent)
                } catch (_: Exception) {
                    Toast.makeText(context, "Could not open link", Toast.LENGTH_SHORT).show()
                }
            }
            Text(
                text = "Repo: sundramandala9-star/SUNDRA-Bhai-",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { openUrl("https://github.com/sundramandala9-star/SUNDRA-Bhai-/releases") },
                shape = CutCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryGlow,
                    contentColor = palette.background
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("download_apk_releases_button")
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("DOWNLOAD APK (RELEASES)", style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { openUrl("https://github.com/sundramandala9-star/SUNDRA-Bhai-/actions") },
                shape = CutCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("github_actions_builds_button")
            ) {
                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("APK BUILD HISTORY (ACTIONS)", style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { openUrl("https://github.com/sundramandala9-star/SUNDRA-Bhai-") },
                shape = CutCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_github_repo_button")
            ) {
                Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("OPEN GITHUB REPO", style = MaterialTheme.typography.titleSmall)
            }
        }

        // Data control
        HudPanel(title = "Conversation Data") {
            OutlinedButton(
                onClick = onClearHistory,
                shape = CutCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("clear_history_button")
            ) {
                Icon(
                    Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = palette.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("CLEAR CHAT HISTORY", style = MaterialTheme.typography.titleSmall, color = palette.error)
            }
        }

        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalHudPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean) {
    val palette = LocalHudPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
        Text(
            text = if (granted) "GRANTED" else "DENIED",
            style = MaterialTheme.typography.labelLarge,
            color = if (granted) palette.online else palette.warning
        )
    }
}
