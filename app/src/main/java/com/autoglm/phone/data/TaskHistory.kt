package com.autoglm.phone.data

data class TaskHistory(
    val id: Long = 0,
    val taskDescription: String,
    val timestamp: Long,
    val status: TaskStatus,
    val logOutput: String
)

enum class TaskStatus {
    SUCCESS,    // ✅ 成功
    FAILED,     // ❌ 失败
    STOPPED     // ⏹️ 已停止
}
