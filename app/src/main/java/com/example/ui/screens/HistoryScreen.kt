package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.TaskRecordEntity
import com.example.domain.LocalAppStrings
import com.example.domain.TaskStatusFilter
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SamplePreviewBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.taskStatusColor
import com.example.ui.components.taskStatusIcon
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryScreen(
    records: List<TaskRecordEntity>,
    onRerun: (String) -> Unit,
    onDeleteRecord: (Long) -> Unit,
    onClearAll: () -> Unit
) {
    val s = LocalAppStrings.current
    var filter by remember { mutableStateOf(TaskStatusFilter.ALL) }
    var search by remember { mutableStateOf("") }
    var expandedId by remember { mutableStateOf<Long?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(s.clearHistoryConfirmTitle) },
            text = { Text(s.clearHistoryConfirmBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAll()
                        showClearConfirm = false
                    },
                    modifier = Modifier.testTag("confirm_clear_history_button")
                ) {
                    Text(s.delete, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(s.cancel) }
            }
        )
    }

    val filtered = remember(records, filter, search) {
        records.filter { rec ->
            val matchesFilter = when (filter) {
                TaskStatusFilter.ALL -> true
                TaskStatusFilter.COMPLETED -> rec.status == "COMPLETED"
                TaskStatusFilter.NEEDS_ACTION -> rec.status == "NEEDS_ACTION"
                TaskStatusFilter.CANCELLED -> rec.status == "CANCELLED"
                TaskStatusFilter.FAILED -> rec.status == "FAILED"
            }
            val matchesSearch = search.isBlank() ||
                rec.command.contains(search, ignoreCase = true) ||
                rec.summary.contains(search, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.historyTitle, style = MaterialTheme.typography.headlineSmall)
                        Text(s.historySubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (records.isNotEmpty()) {
                        IconButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.testTag("clear_history_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = s.clearHistory)
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(s.searchFilesHint) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val chips = listOf(
                        TaskStatusFilter.ALL to s.filterAll,
                        TaskStatusFilter.COMPLETED to s.filterCompleted,
                        TaskStatusFilter.NEEDS_ACTION to s.filterNeedsAction,
                        TaskStatusFilter.CANCELLED to s.filterCancelled,
                        TaskStatusFilter.FAILED to s.filterFailed
                    )
                    items(chips) { (itemFilter, label) ->
                        FilterChip(
                            selected = filter == itemFilter,
                            onClick = { filter = itemFilter },
                            label = { Text(label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        EmptyStateView(
                            icon = Icons.Rounded.History,
                            title = s.noTasksYet,
                            subtitle = s.noTasksHint
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { rec ->
                    val statusColor = taskStatusColor(rec.status, MaterialTheme.colorScheme.onSurfaceVariant)
                    val isExpanded = expandedId == rec.id
                    val formattedTime = remember(rec.timestamp) {
                        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(rec.timestamp))
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedId = if (isExpanded) null else rec.id }
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(taskStatusIcon(rec.status), contentDescription = null, tint = statusColor)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.command, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                                    Text(formattedTime, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(
                                    label = when (rec.status) {
                                        "COMPLETED" -> s.filterCompleted
                                        "NEEDS_ACTION" -> s.filterNeedsAction
                                        "CANCELLED" -> s.filterCancelled
                                        else -> s.filterFailed
                                    },
                                    color = statusColor
                                )
                            }
                            Text(rec.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (rec.isPlaceholderAi) {
                                SamplePreviewBadge()
                            }
                            if (isExpanded) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                rec.stepsSummary.lines().filter { it.isNotBlank() }.forEach { line ->
                                    val parts = line.split("|")
                                    val title = parts.getOrNull(1).orEmpty()
                                    val detail = parts.getOrNull(2).orEmpty()
                                    Column(modifier = Modifier.padding(vertical = 2.dp)) {
                                        Text("• $title", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                                        if (detail.isNotBlank()) {
                                            Text("  $detail", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = { onDeleteRecord(rec.id) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.delete, color = MaterialTheme.colorScheme.error)
                                    }
                                    TextButton(
                                        onClick = { onRerun(rec.command) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.rerunCommand)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}
