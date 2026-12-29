package com.example.data

import kotlinx.coroutines.flow.Flow

class LocalDataRepository(private val database: NafethDatabase) {
    private val taskDao = database.taskRecordDao()
    private val chatDao = database.chatMessageDao()
    private val noteDao = database.noteDao()
    private val todoDao = database.todoDao()
    private val reminderDao = database.reminderDao()

    val taskRecords: Flow<List<TaskRecordEntity>> = taskDao.observeAll()
    val chatMessages: Flow<List<ChatMessageEntity>> = chatDao.observeAll()
    val notes: Flow<List<NoteEntity>> = noteDao.observeAll()
    val todos: Flow<List<TodoItemEntity>> = todoDao.observeAll()
    val reminders: Flow<List<ReminderEntity>> = reminderDao.observeAll()

    suspend fun saveTaskRecord(record: TaskRecordEntity): Long = taskDao.insert(record)
    suspend fun deleteTaskRecord(id: Long) = taskDao.deleteById(id)
    suspend fun clearTaskHistory() = taskDao.clearAll()

    suspend fun saveChatMessage(message: ChatMessageEntity): Long = chatDao.insert(message)
    suspend fun updateChatMessagePlan(id: Long, planJson: String) = chatDao.updatePlan(id, planJson)
    suspend fun clearChatHistory() = chatDao.clearAll()

    suspend fun addNote(title: String, body: String, category: String): Long =
        noteDao.insert(NoteEntity(title = title, body = body, category = category))

    suspend fun updateNote(note: NoteEntity) =
        noteDao.update(note.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteNote(note: NoteEntity) = noteDao.delete(note)

    suspend fun addTodo(title: String, priority: String = "NORMAL"): Long =
        todoDao.insert(TodoItemEntity(title = title, priority = priority))

    suspend fun toggleTodo(id: Long, isDone: Boolean) = todoDao.setDone(id, isDone)
    suspend fun deleteTodo(todo: TodoItemEntity) = todoDao.delete(todo)

    suspend fun addReminder(title: String, notes: String, triggerAtMillis: Long): Long =
        reminderDao.insert(ReminderEntity(title = title, notes = notes, triggerAtMillis = triggerAtMillis))

    suspend fun setReminderActive(id: Long, active: Boolean) = reminderDao.setActive(id, active)
    suspend fun deleteReminder(reminder: ReminderEntity) = reminderDao.delete(reminder)
}
