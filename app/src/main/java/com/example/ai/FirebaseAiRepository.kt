package com.example.ai

import android.util.Log
import com.example.domain.AgentTool
import com.example.domain.AiAgentReply
import com.example.domain.AiTextToolResult
import com.example.domain.ExecutionPlan
import com.example.domain.PlanStep
import com.example.domain.TextToolMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "FirebaseAiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

/**
 * Live Gemini AI repository powered by Firebase AI Logic (`Firebase.ai`) and App Check.
 * Zero API keys are embedded in client code. Uses structured JSON tool-calling plans
 * with split-timeout automatic failover (gemini-4-hydrogen LOW -> gemini-3.5-flash-lite MINIMAL).
 */
class FirebaseAiRepository : AiRepository {
    override val isLiveModelConnected: Boolean = true

    private val agentPlanSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(
                description = "Friendly, concise response in the user's language (Arabic Egyptian/MSA or English)"
            ),
            "needsClarification" to Schema.boolean(
                description = "True if the user's request is ambiguous and needs follow-up clarification"
            ),
            "goalTitle" to Schema.string(
                description = "Short title describing the planned goal",
                nullable = true
            ),
            "intentSummary" to Schema.string(
                description = "Brief explanation of how the task will be broken down and executed",
                nullable = true
            ),
            "requiresApproval" to Schema.boolean(
                description = "True if any step is sensitive (organizing/moving files, scheduling reminders, opening URLs)"
            ),
            "steps" to Schema.array(
                description = "Ordered list of real Android tool calls to execute. Empty if conversational/clarification only.",
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short action step title"),
                        "description" to Schema.string(description = "What this step will actually do"),
                        "tool" to Schema.enumeration(
                            values = AgentTool.entries.map { it.toolId },
                            description = "Exact tool ID to invoke"
                        ),
                        "paramTarget" to Schema.string(
                            description = "For open_settings: wifi|bluetooth|storage|battery|display|sound|language|main",
                            nullable = true
                        ),
                        "paramQuery" to Schema.string(
                            description = "For open_app: app name or keyword",
                            nullable = true
                        ),
                        "paramUrl" to Schema.string(
                            description = "For open_url: full https:// or http:// URL",
                            nullable = true
                        ),
                        "paramTitle" to Schema.string(
                            description = "For create_note, create_todo, create_reminder: concise title",
                            nullable = true
                        ),
                        "paramBody" to Schema.string(
                            description = "For create_note: full body text",
                            nullable = true
                        ),
                        "paramCategory" to Schema.string(
                            description = "For create_note: category name",
                            nullable = true
                        ),
                        "paramMinutes" to Schema.string(
                            description = "For create_reminder: positive integer delay in minutes as string",
                            nullable = true
                        )
                    ),
                    optionalProperties = listOf(
                        "paramTarget",
                        "paramQuery",
                        "paramUrl",
                        "paramTitle",
                        "paramBody",
                        "paramCategory",
                        "paramMinutes"
                    )
                )
            )
        ),
        optionalProperties = listOf("goalTitle", "intentSummary")
    )

    private val agentSystemInstruction = content {
        text(
            """
            You are NAFETH (نفّذ), a smart personal AI task-execution agent on Android.
            You understand Egyptian Arabic, Modern Standard Arabic, and English fluently.
            Your job is NOT just to chat — analyze what the user wants, break complex requests into ordered tool steps, and propose a clear execution plan using ONLY the allowed tool IDs:
            - scan_files: inspect and categorize files inside the user's selected SAF folder
            - detect_duplicates: find potential duplicate files (never auto-delete!)
            - organize_files: move files into category subfolders inside the picked SAF folder (sensitive: requiresApproval=true)
            - device_info: read real RAM, storage, battery, Android version, and optimization tips
            - open_settings: open official Android Settings screen (paramTarget: wifi, bluetooth, storage, battery, display, sound, language, main)
            - open_app: search and launch an installed visible app (paramQuery)
            - open_url: validate and open a web URL (paramUrl, must start with http:// or https://; sensitive: requiresApproval=true)
            - create_note: save a local note (paramTitle, paramBody, paramCategory)
            - create_todo: add a task to local checklist (paramTitle)
            - create_reminder: schedule a local notification reminder (paramTitle, paramMinutes; sensitive: requiresApproval=true)

            Safety & honesty rules:
            1. Never claim you can toggle protected system settings directly — use open_settings so the user completes the change.
            2. Never claim files will be auto-deleted or shared.
            3. Always set requiresApproval=true if the plan contains organize_files, create_reminder, or open_url.
            4. If the request is ambiguous or lacks needed info, set needsClarification=true and leave steps empty.
            5. Respond concisely in the same language as the user (or app language if unclear).
            """.trimIndent()
        )
    }

    private fun plannerConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = agentPlanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryPlannerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = plannerConfig(ThinkingLevel.LOW),
            systemInstruction = agentSystemInstruction
        )
    }

    private val fallbackPlannerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = plannerConfig(ThinkingLevel.MINIMAL),
            systemInstruction = agentSystemInstruction
        )
    }

    private val primaryTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = textConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = textConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override suspend fun analyzeCommand(
        command: String,
        isArabic: Boolean,
        hasPickedFolder: Boolean
    ): AiAgentReply {
        val contextHint = buildString {
            appendLine("App language: ${if (isArabic) "Arabic" else "English"}")
            appendLine("User has selected a SAF storage folder: $hasPickedFolder")
            append("User command: $command")
        }

        return try {
            val rawJson = runWithFallback(primaryPlannerModel, fallbackPlannerModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(contextHint).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                return AiAgentReply(
                    message = if (isArabic) "أعاد نموذج الذكاء الاصطناعي استجابة فارغة. حاول مرة أخرى."
                    else "The AI model returned an empty response. Please try again.",
                    isPlaceholder = false
                )
            }

            parsePlanReply(rawJson, command, isArabic)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Command planning timed out", e)
            AiAgentReply(
                message = if (isArabic) "انتهت مهلة الاتصال بنموذج Gemini. يرجى المحاولة مرة أخرى."
                else "Gemini request timed out. Please try again.",
                isPlaceholder = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Command planning failed", e)
            val errDetail = e.localizedMessage ?: "Unknown AI error"
            AiAgentReply(
                message = if (isArabic) "تعذّر الاتصال بنموذج Gemini عبر Firebase AI Logic: $errDetail"
                else "Failed to reach Gemini via Firebase AI Logic: $errDetail",
                isPlaceholder = false
            )
        }
    }

    private fun parsePlanReply(
        rawJson: String,
        originalCommand: String,
        isArabic: Boolean
    ): AiAgentReply {
        val root = JSONObject(rawJson)
        val reply = root.optString("reply").ifBlank {
            if (isArabic) "تم تحليل طلبك." else "Your request has been analyzed."
        }
        val needsClarification = root.optBoolean("needsClarification", false)
        val requiresApproval = root.optBoolean("requiresApproval", true)
        val stepsArr = root.optJSONArray("steps") ?: JSONArray()

        val steps = buildList {
            for (i in 0 until stepsArr.length()) {
                val item = stepsArr.optJSONObject(i) ?: continue
                val tool = AgentTool.fromId(item.optString("tool"))
                val params = buildMap<String, String> {
                    item.optString("paramTarget").takeIf { it.isNotBlank() }?.let { put("target", it) }
                    item.optString("paramQuery").takeIf { it.isNotBlank() }?.let { put("query", it) }
                    item.optString("paramUrl").takeIf { it.isNotBlank() }?.let { put("url", it) }
                    item.optString("paramTitle").takeIf { it.isNotBlank() }?.let { put("title", it) }
                    item.optString("paramBody").takeIf { it.isNotBlank() }?.let { put("body", it) }
                    item.optString("paramCategory").takeIf { it.isNotBlank() }?.let { put("category", it) }
                    item.optString("paramMinutes").takeIf { it.isNotBlank() }?.let { put("minutes", it) }
                }
                add(
                    PlanStep(
                        id = "s_${i}_${UUID.randomUUID().toString().take(4)}",
                        title = item.optString("title").ifBlank { tool.toolId },
                        description = item.optString("description"),
                        tool = tool,
                        parameters = params
                    )
                )
            }
        }

        val plan = if (steps.isNotEmpty() && !needsClarification) {
            ExecutionPlan(
                planId = "plan_${UUID.randomUUID().toString().take(8)}",
                originalCommand = originalCommand,
                goalTitle = root.optString("goalTitle").takeIf { it.isNotBlank() }
                    ?: if (isArabic) "خطة تنفيذ (${steps.size} خطوات)" else "Execution Plan (${steps.size} step(s))",
                intentSummary = root.optString("intentSummary").takeIf { it.isNotBlank() } ?: reply,
                requiresApproval = requiresApproval || steps.any { it.tool.sensitive },
                steps = steps
            )
        } else {
            null
        }

        return AiAgentReply(
            message = reply,
            plan = plan,
            needsClarification = needsClarification,
            isPlaceholder = false
        )
    }

    override suspend fun runTextTool(
        mode: TextToolMode,
        inputText: String,
        isArabic: Boolean
    ): AiTextToolResult {
        val clean = inputText.trim()
        if (clean.isBlank()) {
            return AiTextToolResult(
                outputText = if (isArabic) "الرجاء إدخال نص أولًا." else "Please enter some text first.",
                isPlaceholder = false
            )
        }

        val prompt = when (mode) {
            TextToolMode.WRITE -> if (isArabic) {
                "اكتب نصًا احترافيًا وواضحًا ومنظمًا بناءً على الطلب التالي. أعد النص النهائي فقط:\n$clean"
            } else {
                "Write a clear, polished, professional message/draft based on the following request. Return only the final text:\n$clean"
            }
            TextToolMode.SUMMARIZE -> if (isArabic) {
                "لخّص النص التالي في نقاط مختصرة وواضحة باللغة العربية:\n$clean"
            } else {
                "Summarize the following text into clear, concise bullet points:\n$clean"
            }
            TextToolMode.TRANSLATE_AR_TO_EN ->
                "Translate the following Arabic text into natural, accurate English. Return only the translation:\n$clean"
            TextToolMode.TRANSLATE_EN_TO_AR ->
                "ترجم النص الإنجليزي التالي إلى عربية طبيعية ودقيقة. أعد الترجمة فقط:\n$clean"
        }

        return try {
            val output = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString().trim()
            }
            if (output.isBlank()) {
                AiTextToolResult(
                    outputText = if (isArabic) "لم يُعد النموذج أي نص. حاول مرة أخرى."
                    else "Model returned an empty response. Please try again.",
                    isPlaceholder = false
                )
            } else {
                AiTextToolResult(outputText = output, isPlaceholder = false)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Text tool timed out", e)
            AiTextToolResult(
                outputText = if (isArabic) "انتهت مهلة الاتصال بنموذج Gemini. يرجى المحاولة مرة أخرى."
                else "Gemini request timed out. Please try again.",
                isPlaceholder = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Text tool failed", e)
            val errDetail = e.localizedMessage ?: "Unknown AI error"
            AiTextToolResult(
                outputText = if (isArabic) "تعذّر تنفيذ الأداة عبر Firebase AI Logic: $errDetail"
                else "Failed via Firebase AI Logic: $errDetail",
                isPlaceholder = false
            )
        }
    }
}
