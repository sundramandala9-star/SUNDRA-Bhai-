package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AssistantLanguage
import com.example.data.AssistantPreferences
import com.example.data.AssistantState
import com.example.data.ChatMessage
import com.example.data.ResearchSynthesis
import com.example.data.StreamState
import com.example.ui.components.HudPanel
import com.example.ui.theme.LocalHudPalette

@Composable
fun TypeScreen(
    messagesState: StreamState<List<ChatMessage>>,
    streamingReply: String,
    assistantState: AssistantState,
    preferences: AssistantPreferences,
    researchResult: ResearchSynthesis?,
    onSendPrompt: (String) -> Unit,
    onSpeakMessage: (String) -> Unit,
    onToggleResearchMode: (Boolean) -> Unit,
    onWebSearch: (String) -> Unit
) {
    val palette = LocalHudPalette.current
    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val messages = (messagesState as? StreamState.Success)?.data.orEmpty()
    LaunchedEffect(messages.size, streamingReply.isNotEmpty()) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        // Mode switcher matching research_fab83d05.jpg node analysis mode
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = !preferences.researchMode,
                onClick = { onToggleResearchMode(false) },
                label = { Text("DIALOGUE", style = MaterialTheme.typography.labelLarge) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.primaryGlow.copy(alpha = 0.22f),
                    selectedLabelColor = palette.primaryGlow,
                    labelColor = palette.textSecondary
                ),
                modifier = Modifier.height(48.dp)
            )
            FilterChip(
                selected = preferences.researchMode,
                onClick = { onToggleResearchMode(true) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Hub,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                label = { Text("NODE ANALYSIS", style = MaterialTheme.typography.labelLarge) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.warning.copy(alpha = 0.22f),
                    selectedLabelColor = palette.warning,
                    selectedLeadingIconColor = palette.warning,
                    labelColor = palette.textSecondary
                ),
                modifier = Modifier.height(48.dp)
            )
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { if (inputText.isNotBlank()) onWebSearch(inputText) },
                modifier = Modifier.testTag("web_search_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Public,
                    contentDescription = "Search web",
                    tint = palette.primaryGlow
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Main feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Research Node Graph Panel (inspired directly by research_fab83d05.jpg)
            if (researchResult != null && preferences.researchMode) {
                item(key = "research_node_panel") {
                    ResearchNodeGraph(synthesis = researchResult)
                }
            }

            when (messagesState) {
                is StreamState.Loading -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = palette.primaryGlow)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Syncing neural dialogue...",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
                is StreamState.Error -> {
                    item {
                        HudPanel(accentColor = palette.error) {
                            Text(
                                text = messagesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.error
                            )
                        }
                    }
                }
                is StreamState.Success -> {
                    if (messages.isEmpty() && streamingReply.isBlank()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                HudPanel(title = "ITACHI AI Terminal") {
                                    Text(
                                        text = if (preferences.language == AssistantLanguage.HINDI)
                                            "हिंदी या अंग्रेज़ी में कुछ भी पूछें, या 'Turn on flashlight', 'Check battery', या 'Calculate 24 * 8' टाइप करें।"
                                        else
                                            "Ask ITACHI anything in English or Hindi, switch to NODE ANALYSIS for multi-perspective synthesis, or type a device command.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val prompts = if (preferences.language == AssistantLanguage.HINDI) {
                                        listOf("मेरी बैटरी कितनी है?", "अभी समय क्या है?", "एक स्मार्ट दिनचर्या सुझाओ")
                                    } else {
                                        listOf("Check my battery", "What time is it?", "Calculate 45 * 12", "Plan a focused afternoon")
                                    }
                                    prompts.forEach { suggestion ->
                                        AssistChip(
                                            onClick = { onSendPrompt(suggestion) },
                                            label = { Text(suggestion, style = MaterialTheme.typography.labelLarge) },
                                            modifier = Modifier.height(48.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(messages, key = { it.id.ifBlank { "${it.role}_${it.text.hashCode()}" } }) { msg ->
                            val isModel = msg.role == "model"
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = if (isModel) Alignment.CenterStart else Alignment.CenterEnd
                            ) {
                                HudPanel(
                                    title = if (isModel) "ITACHI" else "YOU",
                                    trailing = if (msg.sourceCount != null) "${msg.sourceCount} nodes" else msg.language.uppercase(),
                                    accentColor = if (isModel) palette.primaryGlow else palette.secondaryGlow.copy(alpha = 0.7f),
                                    contentPadding = 12.dp,
                                    modifier = Modifier.fillMaxWidth(if (isModel) 0.94f else 0.84f)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = palette.textPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isModel) {
                                            IconButton(onClick = { onSpeakMessage(msg.text) }) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                    contentDescription = "Read reply aloud",
                                                    tint = palette.primaryGlow,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (streamingReply.isNotBlank()) {
                item(key = "streaming_bubble") {
                    HudPanel(
                        title = "ITACHI",
                        trailing = "STREAMING",
                        trailingColor = palette.online,
                        contentPadding = 12.dp
                    ) {
                        Text(
                            text = streamingReply,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary
                        )
                    }
                }
            } else if (assistantState == AssistantState.THINKING) {
                item(key = "thinking_bubble") {
                    HudPanel(
                        title = "ITACHI",
                        trailing = "THINKING",
                        trailingColor = palette.warning,
                        accentColor = palette.warning,
                        contentPadding = 12.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = palette.warning,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = if (preferences.researchMode) "Synthesizing perspective nodes..." else "Processing query...",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Prompt composer bar
        Surface(
            shape = CutCornerShape(10.dp),
            color = palette.panelStrong,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = if (preferences.language == AssistantLanguage.HINDI)
                                "ITACHI से हिंदी या English में पूछें..."
                            else "Message ITACHI AI...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            val trimmed = inputText.trim()
                            if (trimmed.isNotEmpty()) {
                                onSendPrompt(trimmed)
                                inputText = ""
                            }
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.primaryGlow.copy(alpha = 0.6f),
                        unfocusedBorderColor = palette.dimGlow.copy(alpha = 0.3f),
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        cursorColor = palette.primaryGlow
                    ),
                    shape = CutCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field")
                )
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = {
                        val trimmed = inputText.trim()
                        if (trimmed.isNotEmpty()) {
                            onSendPrompt(trimmed)
                            inputText = ""
                        }
                    },
                    modifier = Modifier.testTag("send_message_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.cd_send_message),
                        tint = palette.primaryGlow
                    )
                }
            }
        }
    }
}

@Composable
private fun ResearchNodeGraph(synthesis: ResearchSynthesis) {
    val palette = LocalHudPalette.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "SYNTHESIS GRAPH",
            style = MaterialTheme.typography.titleSmall,
            color = palette.warning
        )
        synthesis.sources.forEach { node ->
            HudPanel(
                title = node.sourceTitle,
                trailing = if (node.highlighted) "DIVERGENT" else "SOURCE",
                trailingColor = if (node.highlighted) palette.warning else palette.primaryGlow,
                accentColor = if (node.highlighted) palette.warning else palette.primaryGlow,
                contentPadding = 10.dp
            ) {
                Text(
                    text = node.finding,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary
                )
            }
        }

        // Connector line linking source nodes into final conclusion card
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
        ) {
            val midX = size.width / 2f
            drawLine(
                color = palette.primaryGlow.copy(alpha = 0.7f),
                start = Offset(midX, 0f),
                end = Offset(midX, size.height),
                strokeWidth = 2.dp.toPx()
            )
            drawCircle(
                color = palette.warning,
                radius = 3.5.dp.toPx(),
                center = Offset(midX, size.height / 2f)
            )
        }

        HudPanel(
            title = synthesis.query,
            trailing = synthesis.agreementNote,
            trailingColor = palette.online,
            accentColor = palette.secondaryGlow,
            contentPadding = 12.dp
        ) {
            Text(
                text = synthesis.summary,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary
            )
        }
    }
}
