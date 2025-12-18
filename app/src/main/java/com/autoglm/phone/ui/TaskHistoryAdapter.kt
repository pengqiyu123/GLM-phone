package com.autoglm.phone.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.autoglm.phone.R
import com.autoglm.phone.data.TaskHistory
import com.autoglm.phone.data.TaskHistoryDatabase
import com.autoglm.phone.data.TaskStatus

class TaskHistoryAdapter(
    private val database: TaskHistoryDatabase,
    private val onItemClick: (TaskHistory) -> Unit
) : RecyclerView.Adapter<TaskHistoryAdapter.ViewHolder>() {

    private var tasks = listOf<TaskHistory>()

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val taskDescription: TextView = view.findViewById(R.id.text_task_description)
        val timestamp: TextView = view.findViewById(R.id.text_timestamp)
        val status: TextView = view.findViewById(R.id.text_status)
        val logPreview: TextView = view.findViewById(R.id.text_log_preview)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_task_history, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val task = tasks[position]
        
        holder.taskDescription.text = task.taskDescription
        holder.timestamp.text = database.formatTimestamp(task.timestamp)
        
        // 设置状态图标
        holder.status.text = when (task.status) {
            TaskStatus.SUCCESS -> "✅"
            TaskStatus.FAILED -> "❌"
            TaskStatus.STOPPED -> "⏹️"
        }
        
        // 日志预览（取前3行）
        val logLines = task.logOutput.lines().take(3).joinToString("\n")
        holder.logPreview.text = logLines.ifEmpty { "无日志输出" }
        
        holder.itemView.setOnClickListener {
            onItemClick(task)
        }
    }

    override fun getItemCount() = tasks.size

    fun updateTasks(newTasks: List<TaskHistory>) {
        tasks = newTasks
        notifyDataSetChanged()
    }
}
