package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "task_records")
data class TaskRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val command: String,
    val title: String,
    val summary: String,
    val status: String, // COMPLETED, NEEDS_ACTION, CANCELLED, FAILED, PENDING_APPROVAL
    val stepsSummary: String, // Newline-separated "status|title|detail"
    val toolNames: String, // Comma-separated tool names
    val isPlaceholderAi: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // USER, AGENT, SYSTEM
    val content: String,
    val planJson: String? = null, // Serialized ExecutionPlan using org.json
    val isPlaceholderAi: Boolean = false,
    val needsClarification: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val category: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "todos")
data class TodoItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val isDone: Boolean = false,
    val priority: String = "NORMAL", // HIGH, NORMAL, LOW
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val triggerAtMillis: Long,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
