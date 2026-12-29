package com.example.ai

import com.example.domain.AiAgentReply
import com.example.domain.AiTextToolResult
import com.example.domain.TextToolMode

/**
 * Single AI interface through which all generative/agent calls are routed.
 * Currently backed by [SampleAiRepository] because Firebase AI Logic setup was declined.
 * When Firebase AI Logic is enabled, swap this implementation with a Gemini Function-Calling repository
 * without touching ViewModels or UI screens.
 */
interface AiRepository {
    val isLiveModelConnected: Boolean

    suspend fun analyzeCommand(
        command: String,
        isArabic: Boolean,
        hasPickedFolder: Boolean
    ): AiAgentReply

    suspend fun runTextTool(
        mode: TextToolMode,
        inputText: String,
        isArabic: Boolean
    ): AiTextToolResult
}
