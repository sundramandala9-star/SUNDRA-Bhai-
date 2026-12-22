package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.NoteItem
import com.example.data.StreamState
import com.example.data.TaskItem
import com.example.ui.components.HudPanel
import com.example.ui.theme.LocalHudPalette

@Composable
fun TodayScreen(
    tasksState: StreamState<List<TaskItem>>,
    notesState: StreamState<List<NoteItem>>,
    onAddTask: (title: String, detail: String, timeLabel: String, sortOrder: Long, priority: String) -> Unit,
    onUpdateTask: (taskId: String, title: String, detail: String, timeLabel: String, sortOrder: Long, priority: String) -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onDeleteTask: (String) -> Unit,
    onAddTaskToCalendar: (TaskItem) -> Unit,
    onOpenCalendar: () -> Unit,
    onAddNote: (title: String, content: String) -> Unit,
    onUpdateNote: (noteId: String, title: String, content: String) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    val palette = LocalHudPalette.current
    var showTasksTab by remember { mutableStateOf(true) }
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var showAddNoteDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteItem?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = showTasksTab,
                onClick = { showTasksTab = true },
                label = { Text("TIMELINE", style = MaterialTheme.typography.labelLarge) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.primaryGlow.copy(alpha = 0.22f),
                    selectedLabelColor = palette.primaryGlow,
                    labelColor = palette.textSecondary
                ),
                modifier = Modifier.height(48.dp)
            )
            FilterChip(
                selected = !showTasksTab,
                onClick = { showTasksTab = false },
                label = { Text("NOTES", style = MaterialTheme.typography.labelLarge) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.primaryGlow.copy(alpha = 0.22f),
                    selectedLabelColor = palette.primaryGlow,
                    labelColor = palette.textSecondary
                ),
                modifier = Modifier.height(48.dp)
            )
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = onOpenCalendar,
                modifier = Modifier.testTag("open_calendar_button")
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = "Open device calendar",
                    tint = palette.primaryGlow
                )
            }
            Button(
                onClick = { if (showTasksTab) showAddTaskDialog = true else showAddNoteDialog = true },
                shape = CutCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryGlow,
                    contentColor = palette.background
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("today_add_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (showTasksTab) "TASK" else "NOTE", style = MaterialTheme.typography.titleSmall)
            }
        }

        Spacer(Modifier.height(10.dp))

        if (showTasksTab) {
            when (tasksState) {
                is StreamState.Loading -> LoadingHudPlaceholder()
                is StreamState.Error -> HudPanel(accentColor = palette.error) {
                    Text(tasksState.message, color = palette.error, style = MaterialTheme.typography.bodyMedium)
                }
                is StreamState.Success -> {
                    if (tasksState.data.isEmpty()) {
                        HudPanel(title = "Today Timeline") {
                            Text(
                                "No reminders or tasks scheduled yet. Tap + TASK to add your first daily mission.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(tasksState.data, key = { it.id }) { task ->
                                val barColor = if (task.priority == "high") palette.warning else palette.primaryGlow
                                HudPanel(
                                    accentColor = if (task.completed) palette.online else barColor,
                                    contentPadding = 12.dp
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        // Glowing vertical timeline indicator matching reference TODAY card
                                        Canvas(
                                            modifier = Modifier
                                                .width(10.dp)
                                                .height(44.dp)
                                                .padding(top = 4.dp)
                                        ) {
                                            drawLine(
                                                color = if (task.completed) palette.online else barColor,
                                                start = Offset(size.width / 2f, 0f),
                                                end = Offset(size.width / 2f, size.height),
                                                strokeWidth = 3.dp.toPx()
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            if (task.timeLabel.isNotBlank()) {
                                                Text(
                                                    text = task.timeLabel.uppercase(),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (task.priority == "high") palette.warning else palette.primaryGlow
                                                )
                                            }
                                            Text(
                                                text = task.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (task.completed) palette.textSecondary else palette.textPrimary,
                                                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                            )
                                            if (task.detail.isNotBlank()) {
                                                Text(
                                                    text = task.detail,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = palette.textSecondary
                                                )
                                            }
                                        }
                                        Row {
                                            IconButton(onClick = { onToggleTask(task) }) {
                                                Icon(
                                                    imageVector = if (task.completed) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                                    contentDescription = "Toggle task completion",
                                                    tint = if (task.completed) palette.online else palette.primaryGlow
                                                )
                                            }
                                            IconButton(onClick = { editingTask = task }) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = "Edit task",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(onClick = { onAddTaskToCalendar(task) }) {
                                                Icon(
                                                    imageVector = Icons.Default.EventAvailable,
                                                    contentDescription = "Add task to Calendar",
                                                    tint = palette.primaryGlow,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(onClick = { onDeleteTask(task.id) }) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Delete task",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(18.dp)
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
        } else {
            when (notesState) {
                is StreamState.Loading -> LoadingHudPlaceholder()
                is StreamState.Error -> HudPanel(accentColor = palette.error) {
                    Text(notesState.message, color = palette.error, style = MaterialTheme.typography.bodyMedium)
                }
                is StreamState.Success -> {
                    if (notesState.data.isEmpty()) {
                        HudPanel(title = "Notes Archive") {
                            Text(
                                "No notes saved yet. Tap + NOTE to store ideas synced securely to your account.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(notesState.data, key = { it.id }) { note ->
                                HudPanel(
                                    title = note.title,
                                    contentPadding = 12.dp
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = note.content.ifBlank { "—" },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Row {
                                            IconButton(onClick = { editingNote = note }) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = "Edit note",
                                                    tint = palette.primaryGlow,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(onClick = { onDeleteNote(note.id) }) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = "Delete note",
                                                    tint = palette.textSecondary,
                                                    modifier = Modifier.size(18.dp)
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
        }
    }

    if (showAddTaskDialog || editingTask != null) {
        val current = editingTask
        TaskEditorDialog(
            initial = current,
            onDismiss = {
                showAddTaskDialog = false
                editingTask = null
            },
            onSave = { title, detail, timeLabel, isHigh ->
                val sortOrder = timeLabel.filter { it.isDigit() }.take(4).toLongOrNull() ?: 900L
                val priority = if (isHigh) "high" else "normal"
                if (current == null) {
                    onAddTask(title, detail, timeLabel, sortOrder, priority)
                } else {
                    onUpdateTask(current.id, title, detail, timeLabel, sortOrder, priority)
                }
                showAddTaskDialog = false
                editingTask = null
            }
        )
    }

    if (showAddNoteDialog || editingNote != null) {
        val current = editingNote
        NoteEditorDialog(
            initial = current,
            onDismiss = {
                showAddNoteDialog = false
                editingNote = null
            },
            onSave = { title, content ->
                if (current == null) {
                    onAddNote(title, content)
                } else {
                    onUpdateNote(current.id, title, content)
                }
                showAddNoteDialog = false
                editingNote = null
            }
        )
    }
}

@Composable
private fun LoadingHudPlaceholder() {
    val palette = LocalHudPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(color = palette.primaryGlow)
    }
}

@Composable
private fun TaskEditorDialog(
    initial: TaskItem?,
    onDismiss: () -> Unit,
    onSave: (title: String, detail: String, timeLabel: String, isHigh: Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var detail by remember { mutableStateOf(initial?.detail.orEmpty()) }
    var timeLabel by remember { mutableStateOf(initial?.timeLabel?.ifBlank { "5:30 PM" } ?: "5:30 PM") }
    var highPriority by remember { mutableStateOf(initial?.priority == "high") }
    val palette = LocalHudPalette.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelStrong,
        title = {
            Text(
                if (initial == null) "New Reminder / Task" else "Edit Task",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = timeLabel,
                    onValueChange = { timeLabel = it },
                    label = { Text("Time Slot (e.g. 5:30 PM)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = detail,
                    onValueChange = { detail = it },
                    label = { Text("Details (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                FilterChip(
                    selected = highPriority,
                    onClick = { highPriority = !highPriority },
                    label = { Text("High Priority") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onSave(title, detail, timeLabel, highPriority) },
                enabled = title.isNotBlank()
            ) { Text("SAVE") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL") }
        }
    )
}

@Composable
private fun NoteEditorDialog(
    initial: NoteItem?,
    onDismiss: () -> Unit,
    onSave: (title: String, content: String) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember { mutableStateOf(initial?.content.orEmpty()) }
    val palette = LocalHudPalette.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelStrong,
        title = {
            Text(
                if (initial == null) "New Note" else "Edit Note",
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Heading") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Content") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onSave(title, content) },
                enabled = title.isNotBlank()
            ) { Text("SAVE") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL") }
        }
    )
}
