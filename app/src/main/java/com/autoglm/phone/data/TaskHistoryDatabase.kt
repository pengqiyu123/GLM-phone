package com.autoglm.phone.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TaskHistoryDatabase(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "task_history.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_NAME = "task_history"
        
        private const val COLUMN_ID = "id"
        private const val COLUMN_TASK = "task_description"
        private const val COLUMN_TIMESTAMP = "timestamp"
        private const val COLUMN_STATUS = "status"
        private const val COLUMN_LOG = "log_output"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTable = """
            CREATE TABLE $TABLE_NAME (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_TASK TEXT NOT NULL,
                $COLUMN_TIMESTAMP INTEGER NOT NULL,
                $COLUMN_STATUS TEXT NOT NULL,
                $COLUMN_LOG TEXT NOT NULL
            )
        """.trimIndent()
        db.execSQL(createTable)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
    }

    fun insertTask(task: TaskHistory): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COLUMN_TASK, task.taskDescription)
            put(COLUMN_TIMESTAMP, task.timestamp)
            put(COLUMN_STATUS, task.status.name)
            put(COLUMN_LOG, task.logOutput)
        }
        return db.insert(TABLE_NAME, null, values)
    }

    fun getAllTasks(): List<TaskHistory> {
        val tasks = mutableListOf<TaskHistory>()
        val db = readableDatabase
        val cursor = db.query(
            TABLE_NAME,
            null,
            null,
            null,
            null,
            null,
            "$COLUMN_TIMESTAMP DESC"
        )

        cursor.use {
            while (it.moveToNext()) {
                val id = it.getLong(it.getColumnIndexOrThrow(COLUMN_ID))
                val taskDesc = it.getString(it.getColumnIndexOrThrow(COLUMN_TASK))
                val timestamp = it.getLong(it.getColumnIndexOrThrow(COLUMN_TIMESTAMP))
                val status = TaskStatus.valueOf(it.getString(it.getColumnIndexOrThrow(COLUMN_STATUS)))
                val log = it.getString(it.getColumnIndexOrThrow(COLUMN_LOG))
                
                tasks.add(TaskHistory(id, taskDesc, timestamp, status, log))
            }
        }
        return tasks
    }

    fun clearAllTasks() {
        val db = writableDatabase
        db.delete(TABLE_NAME, null, null)
    }

    fun formatTimestamp(timestamp: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }
}
