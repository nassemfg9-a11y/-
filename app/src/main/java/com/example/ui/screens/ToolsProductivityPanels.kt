package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.NoteEntity
import com.example.data.ReminderEntity
import com.example.data.TodoItemEntity
import com.example.domain.LocalAppStrings
import com.example.domain.TextToolMode
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FirebaseRequiredBanner
import com.example.ui.components.SamplePreviewBadge
import java.text.DateFormat
import java.util.Date

@Composable
fun NotesToolPanel(
    notes: List<NoteEntity>,
    onAddNote: (String, String, String) -> Unit,
    onDeleteNote: (NoteEntity) -> Unit
) {
    val s = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(s.noteTitleHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text(s.noteBodyHint) },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text(s.noteCategoryHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onAddNote(title, body, category.ifBlank { if (s.isArabic) "عام" else "General" })
                            title = ""
                            body = ""
                            category = ""
                        },
                        enabled = title.isNotBlank() || body.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.addNote)
                    }
                }
            }
        }
        if (notes.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.NoteAlt,
                    title = if (s.isArabic) "لا توجد ملاحظات بعد" else "No notes yet",
                    subtitle = if (s.isArabic) "أضف ملاحظة أو اطلب من نفّذ حفظها بالأمر الصوتي." else "Add a note here or ask NAFETH via chat."
                )
            }
        } else {
            items(notes, key = { it.id }) { note ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(note.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(note.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                            if (note.body.isNotBlank()) {
                                Text(note.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = { onDeleteNote(note) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TodosToolPanel(
    todos: List<TodoItemEntity>,
    onAddTodo: (String) -> Unit,
    onToggleTodo: (TodoItemEntity) -> Unit,
    onDeleteTodo: (TodoItemEntity) -> Unit
) {
    val s = LocalAppStrings.current
    var draft by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text(s.addTodoHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onAddTodo(draft)
                        draft = ""
                    },
                    enabled = draft.isNotBlank(),
                    modifier = Modifier.heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = s.addTodoHint)
                }
            }
        }
        if (todos.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.TaskAlt,
                    title = if (s.isArabic) "قائمة المهام فارغة" else "No tasks yet",
                    subtitle = if (s.isArabic) "أضف مهمة يومية وتابع إنجازها." else "Add a daily task and track completion."
                )
            }
        } else {
            items(todos, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = item.isDone, onCheckedChange = { onToggleTodo(item) })
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = if (item.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onDeleteTodo(item) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RemindersToolPanel(
    reminders: List<ReminderEntity>,
    onAddReminder: (String, Int) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit
) {
    val s = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var delayMinutes by remember { mutableIntStateOf(15) }
    val options = listOf(5, 15, 30, 60)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(s.reminderTitleHint) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(s.reminderDelayLabel, style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        options.forEach { mins ->
                            FilterChip(
                                selected = delayMinutes == mins,
                                onClick = { delayMinutes = mins },
                                label = { Text("$mins m") }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            onAddReminder(title, delayMinutes)
                            title = ""
                        },
                        enabled = title.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.addReminder)
                    }
                }
            }
        }
        if (reminders.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.Alarm,
                    title = if (s.isArabic) "لا توجد تذكيرات" else "No reminders scheduled",
                    subtitle = if (s.isArabic) "أنشئ تذكيرًا محليًا ليصلك إشعار النظام." else "Create a local reminder to receive a notification."
                )
            }
        } else {
            items(reminders, key = { it.id }) { rem ->
                val formatted = remember(rem.triggerAtMillis) {
                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(rem.triggerAtMillis))
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rem.title, style = MaterialTheme.typography.titleSmall)
                            Text(formatted, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteReminder(rem) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = s.delete, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UrlOpenerPanel(onOpenUrl: (String) -> Unit) {
    val s = LocalAppStrings.current
    var url by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text(s.openUrlHint) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { onOpenUrl(url) },
            enabled = url.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
        ) {
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(s.openUrlBtn)
        }
    }
}

@Composable
fun AiTextToolPanel(
    defaultMode: TextToolMode,
    showTranslateToggle: Boolean,
    isLoading: Boolean,
    output: String?,
    onRun: (TextToolMode, String) -> Unit,
    onCopied: () -> Unit
) {
    val s = LocalAppStrings.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var input by remember { mutableStateOf("") }
    var activeMode by remember(defaultMode) { mutableStateOf(defaultMode) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { FirebaseRequiredBanner(compact = false) }
        if (showTranslateToggle) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = activeMode == TextToolMode.TRANSLATE_AR_TO_EN,
                        onClick = { activeMode = TextToolMode.TRANSLATE_AR_TO_EN },
                        label = { Text("العربية ← English") }
                    )
                    FilterChip(
                        selected = activeMode == TextToolMode.TRANSLATE_EN_TO_AR,
                        onClick = { activeMode = TextToolMode.TRANSLATE_EN_TO_AR },
                        label = { Text("English ← العربية") }
                    )
                }
            }
        }
        item {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text(s.aiInputHint) },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Button(
                onClick = { onRun(activeMode, input) },
                enabled = input.isNotBlank() && !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Text(s.runAiTool)
                }
            }
        }
        if (!output.isNullOrBlank()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SamplePreviewBadge()
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(output))
                                onCopied()
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = s.copy)
                            }
                        }
                        Text(output, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
