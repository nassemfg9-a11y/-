package com.example.domain

import android.graphics.drawable.Drawable
import org.json.JSONArray
import org.json.JSONObject

/**
 * Function / Tool Calling declarations exposed to the AI Agent layer.
 */
enum class AgentTool(
    val toolId: String,
    val sensitive: Boolean,
    val requiresUserActionIfRestricted: Boolean
) {
    SCAN_FILES("scan_files", sensitive = false, requiresUserActionIfRestricted = false),
    ORGANIZE_FILES("organize_files", sensitive = true, requiresUserActionIfRestricted = true),
    DETECT_DUPLICATES("detect_duplicates", sensitive = false, requiresUserActionIfRestricted = false),
    DEVICE_INFO("device_info", sensitive = false, requiresUserActionIfRestricted = false),
    OPEN_SETTINGS("open_settings", sensitive = false, requiresUserActionIfRestricted = true),
    OPEN_APP("open_app", sensitive = false, requiresUserActionIfRestricted = false),
    OPEN_URL("open_url", sensitive = true, requiresUserActionIfRestricted = false),
    CREATE_NOTE("create_note", sensitive = false, requiresUserActionIfRestricted = false),
    CREATE_TODO("create_todo", sensitive = false, requiresUserActionIfRestricted = false),
    CREATE_REMINDER("create_reminder", sensitive = true, requiresUserActionIfRestricted = false),
    AI_TEXT_HELP("ai_text_help", sensitive = false, requiresUserActionIfRestricted = false);

    companion object {
        fun fromId(id: String): AgentTool =
            entries.firstOrNull { it.toolId == id } ?: AI_TEXT_HELP
    }
}

enum class PlanState {
    AWAITING_APPROVAL,
    EXECUTING,
    COMPLETED,
    PARTIAL_OR_NEEDS_ACTION,
    CANCELLED,
    FAILED
}

enum class StepStatus {
    PENDING,
    RUNNING,
    SUCCEEDED,
    NEEDS_USER_ACTION,
    SKIPPED,
    FAILED
}

data class PlanStep(
    val id: String,
    val title: String,
    val description: String,
    val tool: AgentTool,
    val parameters: Map<String, String> = emptyMap(),
    val status: StepStatus = StepStatus.PENDING,
    val resultMessage: String? = null
)

data class ExecutionPlan(
    val planId: String,
    val originalCommand: String,
    val goalTitle: String,
    val intentSummary: String,
    val requiresApproval: Boolean,
    val steps: List<PlanStep>,
    val state: PlanState = if (requiresApproval) PlanState.AWAITING_APPROVAL else PlanState.EXECUTING,
    val finalOutcome: String? = null
) {
    fun toJsonString(): String {
        val root = JSONObject()
        root.put("planId", planId)
        root.put("originalCommand", originalCommand)
        root.put("goalTitle", goalTitle)
        root.put("intentSummary", intentSummary)
        root.put("requiresApproval", requiresApproval)
        root.put("state", state.name)
        if (finalOutcome != null) root.put("finalOutcome", finalOutcome)
        val stepsArr = JSONArray()
        steps.forEach { step ->
            val obj = JSONObject()
            obj.put("id", step.id)
            obj.put("title", step.title)
            obj.put("description", step.description)
            obj.put("tool", step.tool.toolId)
            obj.put("status", step.status.name)
            if (step.resultMessage != null) obj.put("resultMessage", step.resultMessage)
            val paramsObj = JSONObject()
            step.parameters.forEach { (k, v) -> paramsObj.put(k, v) }
            obj.put("parameters", paramsObj)
            stepsArr.put(obj)
        }
        root.put("steps", stepsArr)
        return root.toString()
    }

    companion object {
        fun fromJsonString(json: String?): ExecutionPlan? {
            if (json.isNullOrBlank()) return null
            return runCatching {
                val root = JSONObject(json)
                val stepsArr = root.optJSONArray("steps") ?: JSONArray()
                val steps = buildList {
                    for (i in 0 until stepsArr.length()) {
                        val obj = stepsArr.getJSONObject(i)
                        val paramsObj = obj.optJSONObject("parameters") ?: JSONObject()
                        val paramsMap = buildMap<String, String> {
                            val keys = paramsObj.keys()
                            while (keys.hasNext()) {
                                val key = keys.next()
                                put(key, paramsObj.optString(key))
                            }
                        }
                        add(
                            PlanStep(
                                id = obj.optString("id"),
                                title = obj.optString("title"),
                                description = obj.optString("description"),
                                tool = AgentTool.fromId(obj.optString("tool")),
                                parameters = paramsMap,
                                status = runCatching {
                                    StepStatus.valueOf(obj.optString("status", StepStatus.PENDING.name))
                                }.getOrDefault(StepStatus.PENDING),
                                resultMessage = obj.optString("resultMessage").takeIf { it.isNotEmpty() }
                            )
                        )
                    }
                }
                ExecutionPlan(
                    planId = root.optString("planId"),
                    originalCommand = root.optString("originalCommand"),
                    goalTitle = root.optString("goalTitle"),
                    intentSummary = root.optString("intentSummary"),
                    requiresApproval = root.optBoolean("requiresApproval", true),
                    steps = steps,
                    state = runCatching {
                        PlanState.valueOf(root.optString("state", PlanState.AWAITING_APPROVAL.name))
                    }.getOrDefault(PlanState.AWAITING_APPROVAL),
                    finalOutcome = root.optString("finalOutcome").takeIf { it.isNotEmpty() }
                )
            }.getOrNull()
        }
    }
}

enum class TaskStatusFilter {
    ALL,
    COMPLETED,
    NEEDS_ACTION,
    CANCELLED,
    FAILED
}

enum class FileCategory(val folderName: String) {
    IMAGES("Images"),
    VIDEOS("Videos"),
    AUDIO("Audio"),
    DOCUMENTS("Documents"),
    DOWNLOADS("Archives_Other")
}

data class FileEntry(
    val uriString: String,
    val documentId: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val category: FileCategory,
    val isDirectory: Boolean
)

data class DuplicateGroup(
    val signature: String,
    val displayName: String,
    val sizeBytes: Long,
    val entries: List<FileEntry>
)

data class FolderScanResult(
    val folderName: String,
    val folderUri: String,
    val files: List<FileEntry>,
    val categoryCounts: Map<FileCategory, Int>,
    val categoryBytes: Map<FileCategory, Long>,
    val duplicateGroups: List<DuplicateGroup>,
    val totalBytes: Long,
    val supportsMove: Boolean,
    val error: String? = null
)

data class DeviceSnapshot(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val storageTotalBytes: Long,
    val storageFreeBytes: Long,
    val storageUsedBytes: Long,
    val ramTotalBytes: Long,
    val ramAvailableBytes: Long,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val networkStatus: String,
    val localeSummary: String
)

data class InstalledAppInfo(
    val label: String,
    val packageName: String,
    val icon: Drawable?
)

enum class TextToolMode {
    WRITE,
    SUMMARIZE,
    TRANSLATE_AR_TO_EN,
    TRANSLATE_EN_TO_AR
}

data class AiAgentReply(
    val message: String,
    val plan: ExecutionPlan? = null,
    val needsClarification: Boolean = false,
    val isPlaceholder: Boolean = true
)

data class AiTextToolResult(
    val outputText: String,
    val isPlaceholder: Boolean = true
)
