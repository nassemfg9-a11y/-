package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TaskRecordEntity::class,
        ChatMessageEntity::class,
        NoteEntity::class,
        TodoItemEntity::class,
        ReminderEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NafethDatabase : RoomDatabase() {
    abstract fun taskRecordDao(): TaskRecordDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun noteDao(): NoteDao
    abstract fun todoDao(): TodoDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        @Volatile
        private var instance: NafethDatabase? = null

        fun getInstance(context: Context): NafethDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    NafethDatabase::class.java,
                    "nafeth_local.db"
                ).build().also { instance = it }
            }
        }
    }
}
