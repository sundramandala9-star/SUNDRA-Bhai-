package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.MemoryFact
import com.example.data.StreamState
import com.example.ui.components.HudPanel
import com.example.ui.theme.LocalHudPalette
import com.google.firebase.auth.FirebaseUser

@Composable
fun AccountsScreen(
    user: FirebaseUser?,
    memoriesState: StreamState<List<MemoryFact>>,
    messageCount: Int,
    taskCount: Int,
    noteCount: Int,
    onAddMemory: (content: String, category: String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val palette = LocalHudPalette.current
    val scroll = rememberScrollState()
    var showAddMemory by remember { mutableStateOf(false) }

    val memories = (memoriesState as? StreamState.Success)?.data.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Connected Google Account profile card
        HudPanel(
            title = "Connected Account",
            trailing = "SYNCED",
            trailingColor = palette.online
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (user?.photoUrl != null) {
                    AsyncImage(
                        model = user.photoUrl,
                        contentDescription = stringResource(R.string.cd_user_avatar),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = palette.primaryGlow,
                        modifier = Modifier.size(44.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user?.displayName ?: "ITACHI Operator",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Text(
                        text = user?.email ?: "Verified Google Account",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SyncStat("Chats", messageCount.toString())
                SyncStat("Tasks", taskCount.toString())
                SyncStat("Notes", noteCount.toString())
                SyncStat("Memory", memories.size.toString())
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onSignOut,
                shape = CutCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = palette.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("SIGN OUT", style = MaterialTheme.typography.titleSmall, color = palette.error)
            }
        }

        // User-controlled AI Memory manager
        HudPanel(
            title = "AI Memory Control",
            trailing = "${memories.size} facts",
            trailingColor = palette.primaryGlow
        ) {
            Text(
                text = "You control every memory ITACHI keeps. Delete any item instantly to clear it from future prompts.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { showAddMemory = true },
                shape = CutCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryGlow,
                    contentColor = palette.background
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_memory_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("ADD MEMORY FACT", style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(10.dp))
            if (memories.isEmpty()) {
                Text(
                    "No custom memories stored yet. Add preferences like your preferred language, city, or routines.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    memories.forEach { fact ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Psychology,
                                contentDescription = null,
                                tint = palette.warning,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    fact.category.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.warning
                                )
                                Text(
                                    fact.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textPrimary
                                )
                            }
                            IconButton(onClick = { onDeleteMemory(fact.id) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Delete memory",
                                    tint = palette.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Privacy & security statement
        HudPanel(title = "Privacy & Security") {
            Text(
                "• AI calls use Firebase AI Logic with App Check attestation — no API key is embedded in the APK.\n" +
                    "• Microphone activates only when you tap Talk or explicitly enable Wake Word mode.\n" +
                    "• All tasks, notes, messages, and memories are isolated to your Google account ID.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }

        Spacer(Modifier.height(14.dp))
    }

    if (showAddMemory) {
        AddMemoryDialog(
            onDismiss = { showAddMemory = false },
            onSave = { content, category ->
                onAddMemory(content, category)
                showAddMemory = false
            }
        )
    }
}

@Composable
private fun SyncStat(label: String, value: String) {
    val palette = LocalHudPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = palette.primaryGlow)
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
    }
}

@Composable
private fun AddMemoryDialog(
    onDismiss: () -> Unit,
    onSave: (content: String, category: String) -> Unit
) {
    var content by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("preference") }
    val palette = LocalHudPalette.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelStrong,
        title = { Text("Add AI Memory", style = MaterialTheme.typography.headlineSmall, color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Remember this...") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("preference", "fact", "goal").forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.uppercase()) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (content.isNotBlank()) onSave(content, category) },
                enabled = content.isNotBlank()
            ) { Text("SAVE") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL") }
        }
    )
}
