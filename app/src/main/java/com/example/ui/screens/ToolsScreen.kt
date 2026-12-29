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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.NoteEntity
import com.example.data.ReminderEntity
import com.example.data.TodoItemEntity
import com.example.domain.DeviceSnapshot
import com.example.domain.FolderScanResult
import com.example.domain.InstalledAppInfo
import com.example.domain.LocalAppStrings
import com.example.domain.TextToolMode
import com.example.ui.theme.NavyVoid
import androidx.activity.compose.BackHandler

enum class ActiveTool {
    NONE,
    FILES,
    APPS,
    DEVICE,
    SETTINGS_SHORTCUTS,
    NOTES,
    TODOS,
    REMINDERS,
    URL,
    AI_WRITE,
    AI_SUMMARIZE,
    AI_TRANSLATE
}

private data class ToolTileSpec(
    val tool: ActiveTool,
    val title: String,
    val desc: String,
    val icon: ImageVector,
    val isAiPreview: Boolean = false
)

@Composable
fun ToolsScreen(
    deviceSnapshot: DeviceSnapshot,
    optimizationTips: List<String>,
    folderScan: FolderScanResult?,
    isScanningFolder: Boolean,
    installedApps: List<InstalledAppInfo>,
    notes: List<NoteEntity>,
    todos: List<TodoItemEntity>,
    reminders: List<ReminderEntity>,
    aiToolLoading: Boolean,
    aiToolOutput: String?,
    onPickFolder: () -> Unit,
    onRescanFolder: () -> Unit,
    onOrganizeFolder: () -> Unit,
    onOpenApp: (String) -> Unit,
    onRefreshApps: () -> Unit,
    onRefreshDevice: () -> Unit,
    onOpenSystemSetting: (String) -> Unit,
    onAddNote: (String, String, String) -> Unit,
    onDeleteNote: (NoteEntity) -> Unit,
    onAddTodo: (String) -> Unit,
    onToggleTodo: (TodoItemEntity) -> Unit,
    onDeleteTodo: (TodoItemEntity) -> Unit,
    onAddReminder: (String, Int) -> Unit,
    onDeleteReminder: (ReminderEntity) -> Unit,
    onOpenUrl: (String) -> Unit,
    onRunAiTool: (TextToolMode, String) -> Unit,
    onClearAiOutput: () -> Unit,
    onCopyToast: (String) -> Unit
) {
    val s = LocalAppStrings.current
    var activeTool by remember { mutableStateOf(ActiveTool.NONE) }

    BackHandler(enabled = activeTool != ActiveTool.NONE) {
        onClearAiOutput()
        activeTool = ActiveTool.NONE
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            if (activeTool == ActiveTool.NONE) {
                ToolsCatalogView(
                    onSelectTool = {
                        onClearAiOutput()
                        activeTool = it
                    }
                )
            } else {
                // Sub-tool header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            onClearAiOutput()
                            activeTool = ActiveTool.NONE
                        },
                        modifier = Modifier.testTag("tool_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = s.back)
                    }
                    Text(
                        text = when (activeTool) {
                            ActiveTool.FILES -> s.toolFilesTitle
                            ActiveTool.APPS -> s.toolAppsTitle
                            ActiveTool.DEVICE -> s.toolDeviceTitle
                            ActiveTool.SETTINGS_SHORTCUTS -> s.toolSettingsTitle
                            ActiveTool.NOTES -> s.toolNotesTitle
                            ActiveTool.TODOS -> s.toolTodosTitle
                            ActiveTool.REMINDERS -> s.toolRemindersTitle
                            ActiveTool.URL -> s.toolUrlTitle
                            ActiveTool.AI_WRITE -> s.toolAiWriteTitle
                            ActiveTool.AI_SUMMARIZE -> s.toolAiSummarizeTitle
                            ActiveTool.AI_TRANSLATE -> s.toolAiTranslateTitle
                            ActiveTool.NONE -> s.toolsTitle
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                when (activeTool) {
                    ActiveTool.FILES -> FilesOrganizerPanel(
                        folderScan = folderScan,
                        isScanning = isScanningFolder,
                        onPickFolder = onPickFolder,
                        onRescan = onRescanFolder,
                        onOrganize = onOrganizeFolder
                    )
                    ActiveTool.APPS -> InstalledAppsPanel(
                        apps = installedApps,
                        onRefresh = onRefreshApps,
                        onOpenApp = onOpenApp
                    )
                    ActiveTool.DEVICE -> DeviceInfoPanel(
                        snapshot = deviceSnapshot,
                        tips = optimizationTips,
                        onRefresh = onRefreshDevice,
                        onOpenStorageSettings = { onOpenSystemSetting("storage") }
                    )
                    ActiveTool.SETTINGS_SHORTCUTS -> SystemSettingsPanel(
                        onOpenSetting = onOpenSystemSetting
                    )
                    ActiveTool.NOTES -> NotesToolPanel(
                        notes = notes,
                        onAddNote = onAddNote,
                        onDeleteNote = onDeleteNote
                    )
                    ActiveTool.TODOS -> TodosToolPanel(
                        todos = todos,
                        onAddTodo = onAddTodo,
                        onToggleTodo = onToggleTodo,
                        onDeleteTodo = onDeleteTodo
                    )
                    ActiveTool.REMINDERS -> RemindersToolPanel(
                        reminders = reminders,
                        onAddReminder = onAddReminder,
                        onDeleteReminder = onDeleteReminder
                    )
                    ActiveTool.URL -> UrlOpenerPanel(onOpenUrl = onOpenUrl)
                    ActiveTool.AI_WRITE -> AiTextToolPanel(
                        defaultMode = TextToolMode.WRITE,
                        showTranslateToggle = false,
                        isLoading = aiToolLoading,
                        output = aiToolOutput,
                        onRun = onRunAiTool,
                        onCopied = { onCopyToast(s.copiedMsg) }
                    )
                    ActiveTool.AI_SUMMARIZE -> AiTextToolPanel(
                        defaultMode = TextToolMode.SUMMARIZE,
                        showTranslateToggle = false,
                        isLoading = aiToolLoading,
                        output = aiToolOutput,
                        onRun = onRunAiTool,
                        onCopied = { onCopyToast(s.copiedMsg) }
                    )
                    ActiveTool.AI_TRANSLATE -> AiTextToolPanel(
                        defaultMode = TextToolMode.TRANSLATE_AR_TO_EN,
                        showTranslateToggle = true,
                        isLoading = aiToolLoading,
                        output = aiToolOutput,
                        onRun = onRunAiTool,
                        onCopied = { onCopyToast(s.copiedMsg) }
                    )
                    ActiveTool.NONE -> Unit
                }
            }
        }
    }
}

@Composable
private fun ToolsCatalogView(onSelectTool: (ActiveTool) -> Unit) {
    val s = LocalAppStrings.current
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_tools_banner)
    } else null

    val deviceTools = listOf(
        ToolTileSpec(ActiveTool.FILES, s.toolFilesTitle, s.toolFilesDesc, Icons.Rounded.FolderOpen),
        ToolTileSpec(ActiveTool.APPS, s.toolAppsTitle, s.toolAppsDesc, Icons.Rounded.Apps),
        ToolTileSpec(ActiveTool.DEVICE, s.toolDeviceTitle, s.toolDeviceDesc, Icons.Rounded.Memory),
        ToolTileSpec(ActiveTool.SETTINGS_SHORTCUTS, s.toolSettingsTitle, s.toolSettingsDesc, Icons.Rounded.Settings)
    )
    val productivityTools = listOf(
        ToolTileSpec(ActiveTool.NOTES, s.toolNotesTitle, s.toolNotesDesc, Icons.AutoMirrored.Rounded.NoteAdd),
        ToolTileSpec(ActiveTool.TODOS, s.toolTodosTitle, s.toolTodosDesc, Icons.Rounded.Checklist),
        ToolTileSpec(ActiveTool.REMINDERS, s.toolRemindersTitle, s.toolRemindersDesc, Icons.Rounded.Alarm),
        ToolTileSpec(ActiveTool.URL, s.toolUrlTitle, s.toolUrlDesc, Icons.Rounded.Link)
    )
    val aiTools = listOf(
        ToolTileSpec(ActiveTool.AI_WRITE, s.toolAiWriteTitle, s.toolAiWriteDesc, Icons.Rounded.Description, isAiPreview = true),
        ToolTileSpec(ActiveTool.AI_SUMMARIZE, s.toolAiSummarizeTitle, s.toolAiSummarizeDesc, Icons.Rounded.Summarize, isAiPreview = true),
        ToolTileSpec(ActiveTool.AI_TRANSLATE, s.toolAiTranslateTitle, s.toolAiTranslateDesc, Icons.Rounded.Translate, isAiPreview = true)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 7.5f)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                AsyncImage(
                    model = R.drawable.img_tools_banner,
                    contentDescription = s.toolsTitle,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(NavyVoid.copy(alpha = 0.88f), NavyVoid.copy(alpha = 0.35f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(18.dp)
                ) {
                    Text(
                        text = s.toolsTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Text(
                        text = s.toolsSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.82f)
                    )
                }
            }
        }

        item {
            Text(
                text = if (s.isArabic) "إدارة الهاتف والملفات" else "Device & Storage",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        items(deviceTools) { spec -> ToolListCard(spec, onClick = { onSelectTool(spec.tool) }) }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (s.isArabic) "أدوات الإنتاجية المحلية" else "Local Productivity",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        items(productivityTools) { spec -> ToolListCard(spec, onClick = { onSelectTool(spec.tool) }) }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (s.isArabic) "أدوات النصوص الذكية (Gemini)" else "AI Text Tools (Gemini)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        items(aiTools) { spec -> ToolListCard(spec, onClick = { onSelectTool(spec.tool) }) }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ToolListCard(spec: ToolTileSpec, onClick: () -> Unit) {
    val s = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("tool_card_${spec.tool.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        spec.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (spec.isAiPreview) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = s.firebaseSampleBadge,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = spec.desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
