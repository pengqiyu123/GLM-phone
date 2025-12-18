package com.autoglm.phone.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.autoglm.phone.R
import com.autoglm.phone.agent.ActionHandler
import com.autoglm.phone.agent.PhoneAgent
import com.autoglm.phone.model.ModelClient
import com.autoglm.phone.model.ModelConfig
import com.autoglm.phone.service.AutoGLMService
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : AppCompatActivity() {

    private val prefs by lazy { getSharedPreferences("autoglm_config", MODE_PRIVATE) }
    private val activityScope: CoroutineScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    private var taskJob: Job? = null
    
    // 浮动窗口管理器
    private val floatingWindowManager by lazy { FloatingWindowManager(this) }
    
    // 页面容器
    private lateinit var contentFrame: FrameLayout
    private lateinit var bottomNavigation: BottomNavigationView
    
    // Welcome Fragment
    private var welcomeFragment: WelcomeFragment? = null
    
    // 配置页面的视图
    private var configView: View? = null
    private lateinit var baseUrlInput: EditText
    private lateinit var modelInput: EditText
    private lateinit var apiKeyInput: EditText
    private lateinit var btnSave: Button
    private lateinit var btnCheckAll: Button
    private lateinit var btnToggleApiKey: Button
    private lateinit var btnApiHelp: Button
    private lateinit var statusAccessibility: Button
    private lateinit var statusShizuku: Button
    private lateinit var statusScreenshot: Button
    private lateinit var statusOverlay: Button
    private lateinit var statusNetwork: Button
    private lateinit var statusApi: Button
    private lateinit var checkboxSaveScreenshot: android.widget.CheckBox
    private lateinit var btnOpenScreenshotFolder: Button
    private var isApiKeyVisible = false
    
    // 任务页面的视图
    private var taskView: View? = null
    private lateinit var taskInput: EditText
    private lateinit var logView: TextView
    private lateinit var logScrollView: ScrollView
    private lateinit var btnStart: Button
    private lateinit var btnStop: Button
    private lateinit var btnImeSettings: Button
    private lateinit var btnClearLog: Button
    private lateinit var emptyLogHint: TextView
    
    // 历史页面的视图
    private var historyView: View? = null
    private lateinit var historyAdapter: TaskHistoryAdapter
    private lateinit var historyDatabase: com.autoglm.phone.data.TaskHistoryDatabase
    private lateinit var btnClearHistory: Button
    private lateinit var emptyHistoryHint: TextView
    
    // Log management
    private val MAX_LOG_LINES = 500
    private val logLines = mutableListOf<String>()
    
    // MediaProjection 权限请求
    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val service = AutoGLMService.instance
            appendLog("📋 授权结果: resultCode=${result.resultCode}, data=${result.data}")
            android.util.Log.d("MainActivity", "MediaProjection授权成功: resultCode=${result.resultCode}, data=${result.data}")
            
            // 关键修复：从 Activity 的 Context 获取 MediaProjection
            try {
                val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as android.media.projection.MediaProjectionManager
                val mediaProjection = projectionManager.getMediaProjection(result.resultCode, result.data!!)
                android.util.Log.d("MainActivity", "从 Activity 获取 MediaProjection 成功: $mediaProjection")
                
                // 传递给 Service
                service?.screenshotManager?.setMediaProjection(mediaProjection)
                appendLog("✅ 截图权限已授予")
                android.util.Log.d("MainActivity", "MediaProjection 已传递给 Service")
                
                // 立即更新状态显示（如果配置页面已初始化）
                if (::statusScreenshot.isInitialized) {
                    statusScreenshot.text = "✅ 已授权"
                    statusScreenshot.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_green_dark))
                }
                
                // 不自动测试截图，等待用户手动点击"✅ 已授权"按钮
                appendLog("ℹ️ 截图权限已就绪，如需测试请勾选\"保存截图\"后点击\"✅ 已授权\"按钮")
            } catch (e: Exception) {
                appendLog("❌ 获取 MediaProjection 失败: ${e.message}")
                android.util.Log.e("MainActivity", "获取 MediaProjection 失败", e)
            }
        } else {
            appendLog("❌ 截图权限被拒绝: resultCode=${result.resultCode}")
            android.util.Log.e("MainActivity", "截图权限被拒绝: resultCode=${result.resultCode}")
            if (::statusScreenshot.isInitialized) {
                statusScreenshot.text = "❌ 未授权"
                statusScreenshot.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_red_dark))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        // 隐藏ActionBar
        supportActionBar?.hide()

        contentFrame = findViewById(R.id.content_frame)
        bottomNavigation = findViewById(R.id.bottom_navigation)
        
        // 初始化数据库
        historyDatabase = com.autoglm.phone.data.TaskHistoryDatabase(this)
        
        // 设置底部导航监听
        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_welcome -> {
                    showWelcomePage()
                    true
                }
                R.id.nav_config -> {
                    showConfigPage()
                    true
                }
                R.id.nav_task -> {
                    showTaskPage()
                    true
                }
                R.id.nav_history -> {
                    showHistoryPage()
                    true
                }
                else -> false
            }
        }
        
        // 检查首次启动
        checkFirstLaunch()
        
        // 默认显示欢迎页面
        showWelcomePage()
        
        // 检查悬浮窗权限
        checkOverlayPermission()
        
        // 自动请求截图权限（如果需要）
        autoRequestScreenshotPermission()
    }
    
    /**
     * 检查首次启动并显示使用声明对话框
     */
    private fun checkFirstLaunch() {
        val isFirstLaunch = prefs.getBoolean("is_first_launch", true)
        if (isFirstLaunch) {
            AlertDialog.Builder(this)
                .setTitle(R.string.first_launch_title)
                .setMessage(R.string.first_launch_message)
                .setPositiveButton(R.string.btn_understood) { _, _ ->
                    prefs.edit().putBoolean("is_first_launch", false).apply()
                }
                .setCancelable(false)
                .show()
        }
    }
    
    /**
     * 显示欢迎页面
     */
    private fun showWelcomePage() {
        // 每次都创建新的 Fragment 实例，避免空白问题
        welcomeFragment = WelcomeFragment()
        
        contentFrame.removeAllViews()
        supportFragmentManager.beginTransaction()
            .replace(R.id.content_frame, welcomeFragment!!)
            .commitNow()
    }

    /**
     * 显示配置页面
     */
    private fun showConfigPage() {
        if (configView == null) {
            configView = LayoutInflater.from(this).inflate(R.layout.fragment_config, contentFrame, false)
            initConfigViews(configView!!)
            loadSettings()
            setupConfigListeners()
        }
        
        contentFrame.removeAllViews()
        contentFrame.addView(configView)
    }

    /**
     * 显示任务页面
     */
    private fun showTaskPage() {
        if (taskView == null) {
            taskView = LayoutInflater.from(this).inflate(R.layout.fragment_task, contentFrame, false)
            initTaskViews(taskView!!)
            setupTaskListeners()
        }
        
        contentFrame.removeAllViews()
        contentFrame.addView(taskView)
    }

    /**
     * 显示历史页面
     */
    private fun showHistoryPage() {
        if (historyView == null) {
            historyView = LayoutInflater.from(this).inflate(R.layout.fragment_history, contentFrame, false)
            initHistoryViews(historyView!!)
            setupHistoryListeners()
        }
        
        // 刷新数据
        loadHistoryData()
        
        contentFrame.removeAllViews()
        contentFrame.addView(historyView)
    }

    /**
     * 初始化配置页面的视图
     */
    private fun initConfigViews(view: View) {
        baseUrlInput = view.findViewById(R.id.input_base_url)
        modelInput = view.findViewById(R.id.input_model)
        apiKeyInput = view.findViewById(R.id.input_api_key)
        btnSave = view.findViewById(R.id.btn_save)
        btnCheckAll = view.findViewById(R.id.btn_check_all)
        btnToggleApiKey = view.findViewById(R.id.btn_toggle_api_key)
        btnApiHelp = view.findViewById(R.id.btn_api_help)
        statusAccessibility = view.findViewById(R.id.status_accessibility)
        statusShizuku = view.findViewById(R.id.status_shizuku)
        statusScreenshot = view.findViewById(R.id.status_screenshot)
        statusOverlay = view.findViewById(R.id.status_overlay)
        statusNetwork = view.findViewById(R.id.status_network)
        statusApi = view.findViewById(R.id.status_api)
        checkboxSaveScreenshot = view.findViewById(R.id.checkbox_save_screenshot)
        btnOpenScreenshotFolder = view.findViewById(R.id.btn_open_screenshot_folder)
        
        // 每次启动时默认为未勾选状态
        checkboxSaveScreenshot.isChecked = false
        
        // 延迟运行环境检查，等待服务启动
        contentFrame.postDelayed({
            runEnvironmentChecks()
        }, 500)
    }

    /**
     * 初始化任务页面的视图
     */
    private fun initTaskViews(view: View) {
        taskInput = view.findViewById(R.id.input_task)
        logView = view.findViewById(R.id.text_log)
        logScrollView = view.findViewById(R.id.scroll_log)
        btnStart = view.findViewById(R.id.btn_start)
        btnStop = view.findViewById(R.id.btn_stop)
        btnImeSettings = view.findViewById(R.id.btn_ime_settings)
        btnClearLog = view.findViewById(R.id.btn_clear_log)
        emptyLogHint = view.findViewById(R.id.empty_log_hint)
        
        // 初始状态
        btnStop.isEnabled = false
        
        // 恢复日志
        if (logLines.isNotEmpty()) {
            logView.text = logLines.joinToString("\n")
            emptyLogHint.visibility = View.GONE
            logScrollView.post {
                logScrollView.fullScroll(View.FOCUS_DOWN)
            }
        } else {
            emptyLogHint.visibility = View.VISIBLE
        }
    }

    /**
     * 初始化历史页面的视图
     */
    private fun initHistoryViews(view: View) {
        historyDatabase = com.autoglm.phone.data.TaskHistoryDatabase(this)
        
        val recyclerView = view.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recycler_history)
        emptyHistoryHint = view.findViewById(R.id.empty_history_hint)
        btnClearHistory = view.findViewById(R.id.btn_clear_history)
        
        historyAdapter = TaskHistoryAdapter(historyDatabase) { task ->
            showTaskDetailDialog(task)
        }
        
        recyclerView.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(this)
        recyclerView.adapter = historyAdapter
    }

    private fun loadSettings() {
        baseUrlInput.setText(prefs.getString("base_url", "https://api-inference.modelscope.cn/v1"))
        modelInput.setText(prefs.getString("model", "ZhipuAI/AutoGLM-Phone-9B"))
        apiKeyInput.setText(prefs.getString("api_key", ""))
    }

    private fun setupConfigListeners() {
        btnSave.setOnClickListener {
            saveSettings()
            appendLog("✅ 配置已保存")
        }

        btnCheckAll.setOnClickListener {
            runEnvironmentChecks()
        }
        
        // API Key 显示/隐藏切换
        btnToggleApiKey.setOnClickListener {
            isApiKeyVisible = !isApiKeyVisible
            if (isApiKeyVisible) {
                apiKeyInput.inputType = android.text.InputType.TYPE_CLASS_TEXT
                btnToggleApiKey.text = "🙈"
            } else {
                apiKeyInput.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
                btnToggleApiKey.text = "👁️"
            }
            // 保持光标位置
            apiKeyInput.setSelection(apiKeyInput.text.length)
        }
        
        // API 帮助文档按钮
        btnApiHelp.setOnClickListener {
            showApiHelpDialog()
        }
        
        // 保存截图复选框
        checkboxSaveScreenshot.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("save_screenshot", isChecked).apply()
        }
        
        // 打开截图文件夹按钮
        btnOpenScreenshotFolder.setOnClickListener {
            openScreenshotFolder()
        }
        
        // 点击状态标签可以单独检测或修复
        val layoutStatusAccessibility = configView!!.findViewById<android.widget.LinearLayout>(R.id.layout_status_accessibility)
        layoutStatusAccessibility.setOnClickListener {
            val service = AutoGLMService.instance
            if (service != null) {
                // 已启用,重新检查
                checkAccessibilityService()
            } else {
                // 未启用,显示帮助对话框
                showAccessibilityHelpDialog()
            }
        }
        
        // Shizuku 状态点击监听
        val layoutStatusShizuku = configView!!.findViewById<android.widget.LinearLayout>(R.id.layout_status_shizuku)
        layoutStatusShizuku.setOnClickListener {
            val service = AutoGLMService.instance
            if (service == null) {
                showAccessibilityHelpDialog()
                return@setOnClickListener
            }
            
            val shizukuManager = service.shizukuInputManager
            
            if (!shizukuManager.isShizukuAvailable()) {
                showShizukuHelpDialog()
            } else if (!shizukuManager.hasShizukuPermission()) {
                // Request permission
                shizukuManager.requestShizukuPermission()
                appendLog("📋 已请求 Shizuku 权限，请在弹出的对话框中授权")
            } else {
                // Already ready, just recheck
                checkShizukuStatus()
            }
        }
        
        // 使用LinearLayout的点击监听
        val layoutStatusScreenshot = configView!!.findViewById<android.widget.LinearLayout>(R.id.layout_status_screenshot)
        layoutStatusScreenshot.setOnClickListener {
            val service = AutoGLMService.instance
            if (service == null) {
                showScreenshotHelpDialog()
                return@setOnClickListener
            }
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // Android 13+,重新检查
                checkScreenshotPermission()
                // 如果勾选了保存截图，进行测试截图
                if (checkboxSaveScreenshot.isChecked) {
                    testScreenshotAfterPermission()
                }
            } else {
                if (service.screenshotManager.needsMediaProjectionPermission()) {
                    // 需要授权,显示帮助对话框
                    showScreenshotHelpDialog()
                } else {
                    // 已授权,重新检查
                    checkScreenshotPermission()
                    // 如果勾选了保存截图，进行测试截图
                    if (checkboxSaveScreenshot.isChecked) {
                        testScreenshotAfterPermission()
                    }
                }
            }
        }
        
        val layoutStatusOverlay = configView!!.findViewById<android.widget.LinearLayout>(R.id.layout_status_overlay)
        layoutStatusOverlay.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (!Settings.canDrawOverlays(this)) {
                    // 未授权，显示帮助对话框
                    showOverlayHelpDialog()
                } else {
                    // 已授权，重新检查
                    checkOverlayPermissionStatus()
                }
            } else {
                // Android 6.0 以下无需授权
                checkOverlayPermissionStatus()
            }
        }
        
        val layoutStatusNetwork = configView!!.findViewById<android.widget.LinearLayout>(R.id.layout_status_network)
        layoutStatusNetwork.setOnClickListener {
            checkNetworkConnection()
        }
        
        // 使用LinearLayout的点击监听
        val layoutStatusApi = configView!!.findViewById<android.widget.LinearLayout>(R.id.layout_status_api)
        layoutStatusApi.setOnClickListener {
            checkApiConnection()
        }
    }

    private fun setupTaskListeners() {
        btnStart.setOnClickListener {
            startTask()
        }

        btnStop.setOnClickListener {
            stopTask()
        }
        
        btnImeSettings.setOnClickListener {
            openImeSettings()
        }
        
        btnClearLog.setOnClickListener {
            clearLog()
        }
    }
    
    /**
     * 打开输入法设置页面
     */
    private fun openImeSettings() {
        try {
            val intent = Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(intent)
            appendLog("💡 已打开输入法设置，请切换到 ADB Keyboard")
        } catch (e: Exception) {
            appendLog("❌ 无法打开输入法设置: ${e.message}")
        }
    }
    
    private fun setupHistoryListeners() {
        btnClearHistory.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("清空记录")
                .setMessage("确定要清空所有任务历史记录吗？")
                .setPositiveButton("确定") { _, _ ->
                    historyDatabase.clearAllTasks()
                    loadHistoryData()
                }
                .setNegativeButton("取消", null)
                .show()
        }
    }
    
    private fun loadHistoryData() {
        val tasks = historyDatabase.getAllTasks()
        historyAdapter.updateTasks(tasks)
        
        if (tasks.isEmpty()) {
            emptyHistoryHint.visibility = View.VISIBLE
        } else {
            emptyHistoryHint.visibility = View.GONE
        }
    }
    
    private fun showTaskDetailDialog(task: com.autoglm.phone.data.TaskHistory) {
        // 外层使用 ScrollView，避免内容过长时超出屏幕
        val scrollContainer = ScrollView(this).apply {
            setBackgroundColor(0xFFF5F5F5.toInt())
        }

        val container = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(0, 0, 0, 16)
        }
        
        // 状态卡片
        val statusCard = androidx.cardview.widget.CardView(this)
        statusCard.radius = 16f
        statusCard.cardElevation = 4f
        statusCard.setCardBackgroundColor(when(task.status) {
            com.autoglm.phone.data.TaskStatus.SUCCESS -> 0xFFE8F5E9.toInt()
            com.autoglm.phone.data.TaskStatus.FAILED -> 0xFFFFEBEE.toInt()
            com.autoglm.phone.data.TaskStatus.STOPPED -> 0xFFFFF3E0.toInt()
        })
        val statusCardParams = android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
        )
        statusCardParams.setMargins(32, 32, 32, 16)
        statusCard.layoutParams = statusCardParams
        
        val statusLayout = android.widget.LinearLayout(this)
        statusLayout.orientation = android.widget.LinearLayout.VERTICAL
        statusLayout.setPadding(32, 24, 32, 24)
        
        val statusIcon = TextView(this)
        statusIcon.text = when(task.status) {
            com.autoglm.phone.data.TaskStatus.SUCCESS -> "✅"
            com.autoglm.phone.data.TaskStatus.FAILED -> "❌"
            com.autoglm.phone.data.TaskStatus.STOPPED -> "⏹️"
        }
        statusIcon.textSize = 32f
        statusIcon.gravity = android.view.Gravity.CENTER
        statusLayout.addView(statusIcon)
        
        val statusText = TextView(this)
        statusText.text = when(task.status) {
            com.autoglm.phone.data.TaskStatus.SUCCESS -> "任务成功"
            com.autoglm.phone.data.TaskStatus.FAILED -> "任务失败"
            com.autoglm.phone.data.TaskStatus.STOPPED -> "任务已停止"
        }
        statusText.textSize = 18f
        statusText.setTextColor(when(task.status) {
            com.autoglm.phone.data.TaskStatus.SUCCESS -> 0xFF4CAF50.toInt()
            com.autoglm.phone.data.TaskStatus.FAILED -> 0xFFF44336.toInt()
            com.autoglm.phone.data.TaskStatus.STOPPED -> 0xFFFF9800.toInt()
        })
        statusText.gravity = android.view.Gravity.CENTER
        statusText.setTypeface(null, android.graphics.Typeface.BOLD)
        val statusTextParams = android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
        )
        statusTextParams.topMargin = 16
        statusText.layoutParams = statusTextParams
        statusLayout.addView(statusText)
        
        val taskDesc = TextView(this)
        taskDesc.text = task.taskDescription
        taskDesc.textSize = 15f
        taskDesc.setTextColor(0xFF212121.toInt())
        taskDesc.gravity = android.view.Gravity.CENTER
        val taskDescParams = android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
        )
        taskDescParams.topMargin = 12
        taskDesc.layoutParams = taskDescParams
        statusLayout.addView(taskDesc)
        
        val timeText = TextView(this)
        timeText.text = historyDatabase.formatTimestamp(task.timestamp)
        timeText.textSize = 13f
        timeText.setTextColor(0xFF757575.toInt())
        timeText.gravity = android.view.Gravity.CENTER
        val timeTextParams = android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
        )
        timeTextParams.topMargin = 8
        timeText.layoutParams = timeTextParams
        statusLayout.addView(timeText)
        
        statusCard.addView(statusLayout)
        container.addView(statusCard)
        
        // 日志卡片
        val logCard = androidx.cardview.widget.CardView(this)
        logCard.radius = 16f
        logCard.cardElevation = 4f
        logCard.setCardBackgroundColor(0xFFFFFFFF.toInt())
        val logCardParams = android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
            android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
        )
        logCardParams.setMargins(32, 16, 32, 32)
        logCard.layoutParams = logCardParams
        
        val logLayout = android.widget.LinearLayout(this)
        logLayout.orientation = android.widget.LinearLayout.VERTICAL
        logLayout.setPadding(32, 24, 32, 24)
        
        val logTitle = TextView(this)
        logTitle.text = "📝 日志输出"
        logTitle.textSize = 16f
        logTitle.setTextColor(0xFF9C27B0.toInt())
        logTitle.setTypeface(null, android.graphics.Typeface.BOLD)
        logLayout.addView(logTitle)
        
        val scrollView = ScrollView(this)
        val scrollParams = android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
            600
        )
        scrollParams.topMargin = 16
        scrollView.layoutParams = scrollParams
        
        val logText = TextView(this)
        logText.text = task.logOutput
        logText.textSize = 13f
        logText.setTextColor(0xFF212121.toInt())
        logText.setTextIsSelectable(true)
        logText.setLineSpacing(0f, 1.3f)
        logText.typeface = android.graphics.Typeface.MONOSPACE
        scrollView.addView(logText)
        
        logLayout.addView(scrollView)
        logCard.addView(logLayout)
        container.addView(logCard)
        scrollContainer.addView(container)

        AlertDialog.Builder(this)
            .setView(scrollContainer)
            .setPositiveButton("关闭", null)
            .setNeutralButton("复制日志") { _, _ ->
                copyTextToClipboard(task.logOutput, "任务日志已复制到剪贴板")
            }
            .show()
    }

    /**
     * 文本复制到剪贴板的通用工具
     */
    private fun copyTextToClipboard(text: String, toastMessage: String) {
        try {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("autoglm", text)
            clipboard.setPrimaryClip(clip)
            android.widget.Toast.makeText(this, toastMessage, android.widget.Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            android.widget.Toast.makeText(this, "复制失败", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * 清空日志
     */
    private fun clearLog() {
        logLines.clear()
        logView.text = ""
        emptyLogHint.visibility = View.VISIBLE
        appendLog("🗑️ 日志已清空")
    }

    private fun saveSettings() {
        prefs.edit()
            .putString("base_url", baseUrlInput.text.toString())
            .putString("model", modelInput.text.toString())
            .putString("api_key", apiKeyInput.text.toString())
            .apply()
    }

    /**
     * 运行所有环境检查
     */
    private fun runEnvironmentChecks() {
        appendLog("🔍 开始环境检查...")
        
        activityScope.launch {
            checkAccessibilityService()
            checkShizukuStatus()
            checkScreenshotPermission()
            checkOverlayPermissionStatus()
            checkNetworkConnection()
            // Don't auto-check API to save quota
            statusApi.text = "点击检查"
            statusApi.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.darker_gray))
            appendLog("✅ 环境检查完成（模型 API 需手动检查）\n")
        }
    }

    /**
     * 检查 Accessibility Service 状态 (只检查状态,不弹出对话框)
     */
    private fun checkAccessibilityService() {
        val service = AutoGLMService.instance
        if (service != null) {
            statusAccessibility.text = "✅ 已启用"
            statusAccessibility.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_green_dark))
            appendLog("✅ 无障碍服务已启用")
        } else {
            statusAccessibility.text = "❌ 未启用"
            statusAccessibility.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_red_dark))
            appendLog("❌ 无障碍服务未启用")
        }
    }
    
    /**
     * 检查 Shizuku 状态 (只检查状态,不弹出对话框)
     */
    private fun checkShizukuStatus() {
        val service = AutoGLMService.instance
        if (service == null) {
            statusShizuku.text = "⚠️ 需要无障碍"
            statusShizuku.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_orange_dark))
            return
        }
        
        val shizukuManager = service.shizukuInputManager
        
        // Check if Shizuku package is installed first
        val isInstalled = try {
            packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        } catch (e: Exception) {
            false
        }
        
        if (!isInstalled) {
            statusShizuku.text = "❌ 未安装"
            statusShizuku.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_red_dark))
            appendLog("❌ Shizuku 未安装")
            return
        }
        
        // Delay check to allow Shizuku binder to connect
        contentFrame.postDelayed({
            if (!shizukuManager.isShizukuAvailable()) {
                statusShizuku.text = "⚠️ 未运行"
                statusShizuku.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_orange_dark))
                appendLog("⚠️ Shizuku 已安装但未运行，请在 Shizuku 应用中启动服务")
            } else if (!shizukuManager.hasShizukuPermission()) {
                statusShizuku.text = "⚠️ 需要授权"
                statusShizuku.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_orange_dark))
                appendLog("⚠️ Shizuku 需要授权")
            } else {
                statusShizuku.text = "✅ 已就绪"
                statusShizuku.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_green_dark))
                appendLog("✅ Shizuku 已就绪")
            }
        }, 1500) // Wait 1.5 seconds for Shizuku binder to connect
    }
    
    /**
     * 显示无障碍服务帮助对话框
     */
    private fun showAccessibilityHelpDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.help_accessibility_title)
            .setMessage(R.string.help_accessibility_message)
            .setPositiveButton(R.string.btn_go_settings) { _, _ ->
                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                startActivity(intent)
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }
    
    /**
     * 显示 Shizuku 帮助对话框
     */
    private fun showShizukuHelpDialog() {
        // Check if Shizuku is installed
        val isInstalled = try {
            packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        } catch (e: Exception) {
            false
        }
        
        val message = if (isInstalled) {
            "Shizuku 已安装但未运行。\n\n" +
                    "启动步骤：\n" +
                    "1. 打开 Shizuku 应用\n" +
                    "2. 点击\"启动\"按钮（需要无线调试或 root）\n" +
                    "3. 返回本应用，点击 Shizuku 状态重新检查\n\n" +
                    "如果不使用 Shizuku，您需要在任务执行前手动切换到 ADB Keyboard。"
        } else {
            "Shizuku 可以实现自动切换输入法，无需手动操作。\n\n" +
                    "使用步骤：\n" +
                    "1. 从 Google Play 或 GitHub 安装 Shizuku\n" +
                    "2. 在 Shizuku 中启用\"无线调试\"模式\n" +
                    "3. 返回本应用，点击 Shizuku 状态授权\n\n" +
                    "如果不使用 Shizuku，您需要在任务执行前手动切换到 ADB Keyboard。"
        }
        
        AlertDialog.Builder(this)
            .setTitle(if (isInstalled) "需要启动 Shizuku" else "需要 Shizuku")
            .setMessage(message)
            .setPositiveButton(if (isInstalled) "打开 Shizuku" else "了解更多") { _, _ ->
                try {
                    if (isInstalled) {
                        // Try to open Shizuku app
                        val intent = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                        if (intent != null) {
                            startActivity(intent)
                        } else {
                            appendLog("❌ 无法打开 Shizuku 应用")
                        }
                    } else {
                        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://shizuku.rikka.app/"))
                        startActivity(intent)
                    }
                } catch (e: Exception) {
                    appendLog("❌ 无法打开: ${e.message}")
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }
    
    /**
     * 显示截图权限帮助对话框
     */
    private fun showScreenshotHelpDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.help_screenshot_title)
            .setMessage(R.string.help_screenshot_message)
            .setPositiveButton(R.string.btn_grant_permission) { _, _ ->
                requestMediaProjectionPermission()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }
    
    /**
     * 显示悬浮窗权限帮助对话框
     */
    private fun showOverlayHelpDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.help_overlay_title)
            .setMessage(R.string.help_overlay_message)
            .setPositiveButton(R.string.btn_grant_permission) { _, _ ->
                requestOverlayPermission()
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }
    

    
    /**
     * 显示 API 获取帮助对话框
     */
    private fun showApiHelpDialog() {
        // 容器：整体背景 + 内边距
        val container = ScrollView(this).apply {
            setBackgroundColor(0xFFF5F5F5.toInt())
        }

        val root = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(0, 24, 0, 32)
        }

        // 顶部标题
        val titleView = TextView(this).apply {
            text = "📖 API 配置说明"
            textSize = 18f
            setTextColor(0xFF2196F3.toInt())
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(48, 8, 48, 4)
        }

        // 副标题
        val subtitleView = TextView(this).apply {
            text = "如何安全、正确地填写 Base URL / Model / API Key"
            textSize = 13f
            setTextColor(0xFF757575.toInt())
            setPadding(48, 0, 48, 8)
        }

        // 分割线
        val divider = View(this).apply {
            setBackgroundColor(0xFFE0E0E0.toInt())
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                1
            ).apply {
                leftMargin = 48
                rightMargin = 48
                topMargin = 8
            }
        }

        // 正文内容
        val contentView = TextView(this).apply {
            text = getString(R.string.api_help_content)
            textSize = 15f
            setTextColor(0xFF212121.toInt())
            setPadding(48, 16, 48, 32)
            setTextIsSelectable(true)
            setLineSpacing(0f, 1.3f)
        }

        root.addView(titleView)
        root.addView(subtitleView)
        root.addView(divider)
        root.addView(contentView)
        container.addView(root)

        AlertDialog.Builder(this)
            .setView(container)
            .setPositiveButton("我已了解", null)
            .show()
    }

    /**
     * 打开截图文件夹 - 调用系统文件管理器跳转到对应目录
     */
    private fun openScreenshotFolder() {
        try {
            // 方法1: 使用 ACTION_VIEW 打开 Pictures 目录（最通用的方法）
            val intent = Intent(Intent.ACTION_VIEW)
            val uri = android.net.Uri.parse("content://com.android.externalstorage.documents/document/primary:Pictures")
            intent.setDataAndType(uri, android.provider.DocumentsContract.Document.MIME_TYPE_DIR)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            
            startActivity(intent)
        } catch (e: Exception) {
            try {
                // 方法2: 尝试打开文件管理器应用
                val fileManagerIntent = Intent(Intent.ACTION_MAIN)
                fileManagerIntent.addCategory(Intent.CATEGORY_APP_FILES)
                fileManagerIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                
                startActivity(fileManagerIntent)
            } catch (e2: Exception) {
                try {
                    // 方法3: 使用文件选择器
                    val browseIntent = Intent(Intent.ACTION_GET_CONTENT)
                    browseIntent.setType("*/*")
                    browseIntent.addCategory(Intent.CATEGORY_OPENABLE)
                    
                    val documentsUri = android.net.Uri.parse("content://com.android.externalstorage.documents/document/primary:Pictures")
                    browseIntent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, documentsUri)
                    
                    startActivity(Intent.createChooser(browseIntent, "选择文件管理器"))
                } catch (e3: Exception) {
                    // 如果所有方法都失败，显示Toast提示
                    android.widget.Toast.makeText(
                        this,
                        "无法打开文件管理器，请手动打开 Pictures/AutoGLM 文件夹",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    /**
     * 检查截图权限 (只检查状态,不弹出对话框)
     */
    private fun checkScreenshotPermission() {
        val service = AutoGLMService.instance
        if (service == null) {
            statusScreenshot.text = "⚠️ 需要无障碍"
            statusScreenshot.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_orange_dark))
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            statusScreenshot.text = "✅ 已就绪"
            statusScreenshot.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_green_dark))
            appendLog("✅ 截图功能已就绪 (Android 13+)")
        } else {
            if (service.screenshotManager.needsMediaProjectionPermission()) {
                statusScreenshot.text = "❌ 需要授权"
                statusScreenshot.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_red_dark))
                appendLog("❌ 需要授权截图权限 (Android 7-12)")
            } else {
                statusScreenshot.text = "✅ 已授权"
                statusScreenshot.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_green_dark))
                appendLog("✅ 截图权限已授权")
            }
        }
    }
    
    /**
     * 检查悬浮窗权限状态
     */
    private fun checkOverlayPermissionStatus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (Settings.canDrawOverlays(this)) {
                statusOverlay.text = "✅ 已授权"
                statusOverlay.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_green_dark))
                appendLog("✅ 悬浮窗权限已授权")
            } else {
                statusOverlay.text = "❌ 未授权"
                statusOverlay.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_red_dark))
                appendLog("❌ 悬浮窗权限未授权")
            }
        } else {
            statusOverlay.text = "✅ 无需授权"
            statusOverlay.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_green_dark))
            appendLog("✅ 悬浮窗权限无需授权 (Android 6.0 以下)")
        }
    }
    
    /**
     * 请求截图权限 (点击状态标签时调用)
     */
    private fun requestScreenshotPermissionWithDialog() {
        val service = AutoGLMService.instance
        if (service == null) {
            AlertDialog.Builder(this)
                .setTitle("需要无障碍服务")
                .setMessage("请先开启无障碍服务")
                .setPositiveButton("去设置") { _, _ ->
                    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    startActivity(intent)
                }
                .setNegativeButton("取消", null)
                .show()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+ 不需要额外授权
            appendLog("✅ Android 13+ 无需额外授权")
            return
        }

        if (service.screenshotManager.needsMediaProjectionPermission()) {
            AlertDialog.Builder(this)
                .setTitle("需要截图权限")
                .setMessage("在 Android 7-12 设备上，需要授权截图权限。\n\n点击确定后，请在弹出的对话框中选择\"立即开始\"。")
                .setPositiveButton("授权") { _, _ ->
                    requestMediaProjectionPermission()
                }
                .setNegativeButton("取消", null)
                .show()
        } else {
            appendLog("✅ 截图权限已授权")
        }
    }

    private fun requestMediaProjectionPermission() {
        val service = AutoGLMService.instance ?: return
        val intent = service.screenshotManager.createMediaProjectionIntent(this)
        if (intent != null) {
            mediaProjectionLauncher.launch(intent)
        }
    }
    
    /**
     * 自动请求截图权限（启动时调用）
     */
    private fun autoRequestScreenshotPermission() {
        // 延迟 2 秒后检查并请求
        contentFrame.postDelayed({
            val service = AutoGLMService.instance
            if (service != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                if (service.screenshotManager.needsMediaProjectionPermission()) {
                    appendLog("⚠️ 检测到截图权限未授权，正在请求...")
                    AlertDialog.Builder(this)
                        .setTitle("需要截图权限")
                        .setMessage("应用需要截图权限才能正常工作。\n\n点击\"授权\"后，请在弹出的系统对话框中选择\"立即开始\"。")
                        .setPositiveButton("授权") { _, _ ->
                            requestMediaProjectionPermission()
                        }
                        .setNegativeButton("稍后", null)
                        .show()
                }
            }
        }, 2000)
    }



    /**
     * 检查网络连接
     */
    private fun checkNetworkConnection() {
        statusNetwork.text = "🔍 检查中..."
        statusNetwork.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_blue_dark))
        
        activityScope.launch {
            val isConnected = withContext(Dispatchers.IO) {
                try {
                    val url = URL("https://www.baidu.com")
                    val connection = url.openConnection() as HttpURLConnection
                    connection.connectTimeout = 3000
                    connection.connect()
                    connection.responseCode == 200
                } catch (e: Exception) {
                    false
                }
            }
            
            if (isConnected) {
                statusNetwork.text = "✅ 正常"
                statusNetwork.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_green_dark))
                appendLog("✅ 网络连接正常")
            } else {
                statusNetwork.text = "❌ 异常"
                statusNetwork.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_red_dark))
                appendLog("❌ 网络连接异常，请检查网络设置")
            }
        }
    }



    /**
     * 检查 API 连接 (与GUI保持一致)
     */
    private fun checkApiConnection() {
        val baseUrl = baseUrlInput.text.toString().trim()
        val model = modelInput.text.toString().trim()
        val apiKey = apiKeyInput.text.toString().trim()
        
        if (baseUrl.isEmpty() || model.isEmpty()) {
            statusApi.text = "⚠️ 未配置"
            statusApi.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_orange_dark))
            appendLog("⚠️ 请先配置 Base URL 和 Model")
            return
        }
        
        if (baseUrl.contains("127.0.0.1") || baseUrl.contains("localhost")) {
            statusApi.text = "❌ 本地地址"
            statusApi.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_red_dark))
            appendLog("❌ 检测到本地地址，请使用在线 API")
            appendLog("   ModelScope: https://api-inference.modelscope.cn/v1")
            return
        }
        
        statusApi.text = "🔍 检查中..."
        statusApi.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_blue_dark))
        
        activityScope.launch {
            val (success, message, details) = withContext(Dispatchers.IO) {
                try {
                    // 使用与GUI相同的测试消息
                    val testMessages = listOf(
                        com.autoglm.phone.model.MessageBuilder.createSystemMessage("你是一个智能助手。"),
                        com.autoglm.phone.model.MessageBuilder.createUserMessage("请简单介绍一下你自己。")
                    )
                    
                    val modelClient = ModelClient(ModelConfig(baseUrl, model, apiKey))
                    val response = modelClient.request(testMessages)
                    
                    // 截取响应内容用于显示
                    val content = response.rawContent
                    val preview = if (content.length > 100) {
                        content.substring(0, 100) + "..."
                    } else {
                        content
                    }
                    
                    Triple(true, "模型 API 连接成功", "测试响应: $preview")
                } catch (e: Exception) {
                    val errorMsg = e.message ?: e.toString()
                    
                    // 检查认证错误
                    if ("401" in errorMsg || "unauthorized" in errorMsg.lowercase() || 
                        "令牌已过期" in errorMsg || "验证不正确" in errorMsg) {
                        Triple(false, "API Key 已过期或无效", 
                            "请检查:\n1. API Key 是否正确\n2. API Key 是否已过期\n3. 在对应平台重新申请")
                    }
                    // 检查连接错误
                    else if ("Connection refused" in errorMsg || "Connection error" in errorMsg || 
                             "cannot connect" in errorMsg.lowercase()) {
                        if ("127.0.0.1" in errorMsg || "localhost" in errorMsg.lowercase()) {
                            Triple(false, "无法连接到本地服务", 
                                "请使用在线API:\n• ModelScope: https://api-inference.modelscope.cn/v1")
                        } else {
                            Triple(false, "无法连接到 $baseUrl", 
                                "请检查:\n1. 模型服务器是否运行\n2. Base URL 是否正确\n3. 网络连接")
                        }
                    }
                    // 检查超时错误
                    else if ("timed out" in errorMsg.lowercase() || "timeout" in errorMsg.lowercase()) {
                        Triple(false, "连接超时", 
                            "请检查:\n1. 网络连接\n2. 服务器是否响应")
                    }
                    // 其他错误
                    else {
                        Triple(false, "API 连接失败", errorMsg)
                    }
                }
            }
            
            if (success) {
                statusApi.text = "✅ 连接成功"
                statusApi.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_green_dark))
                appendLog("✅ $message")
                appendLog("   $details")
            } else {
                statusApi.text = "❌ 失败"
                statusApi.backgroundTintList = android.content.res.ColorStateList.valueOf(getColor(android.R.color.holo_red_dark))
                appendLog("❌ $message")
                appendLog("   $details")
            }
        }
    }

    /**
     * 开始任务
     */
    private fun startTask() {
        val service = AutoGLMService.instance
        if (service == null) {
            appendLog("❌ 请先在系统设置中开启无障碍服务")
            AlertDialog.Builder(this)
                .setTitle("无障碍服务未启用")
                .setMessage("请先开启无障碍服务")
                .setPositiveButton("去设置") { _, _ ->
                    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    startActivity(intent)
                }
                .setNegativeButton("取消", null)
                .show()
            return
        }
        
        // 不强制要求切换输入法，用户可以使用任何输入法输入任务描述
        // 任务执行时会自动使用内置 IME 进行文本输入

        // 从 SharedPreferences 读取配置，而不是直接访问输入框
        val baseUrl = prefs.getString("base_url", "")?.trim() ?: ""
        val model = prefs.getString("model", "")?.trim() ?: ""
        val apiKey = prefs.getString("api_key", "")?.trim() ?: ""
        val task = taskInput.text.toString().trim()

        if (baseUrl.isEmpty()) {
            appendLog("❌ 请输入 Base URL")
            return
        }
        if (model.isEmpty()) {
            appendLog("❌ 请输入模型名称")
            return
        }
        if (task.isEmpty()) {
            appendLog("❌ 请输入任务描述")
            return
        }

        if (baseUrl.contains("127.0.0.1") || baseUrl.contains("localhost")) {
            AlertDialog.Builder(this)
                .setTitle("配置错误")
                .setMessage("检测到本地地址，但本地服务可能未运行。\n\n请使用在线 API：\n• ModelScope: https://api-inference.modelscope.cn/v1")
                .setPositiveButton("确定", null)
                .show()
            return
        }
        
        // 检查输入法状态
        val shizukuManager = service.shizukuInputManager
        val hasShizuku = shizukuManager.isShizukuAvailable() && shizukuManager.hasShizukuPermission()
        
        if (!hasShizuku && !service.inputManager.isAdbKeyboardEnabled()) {
            appendLog("❌ 请先切换到 ADB Keyboard 或启用 Shizuku")
            AlertDialog.Builder(this)
                .setTitle("输入法未就绪")
                .setMessage("请选择以下任一方式：\n\n" +
                        "方式1（推荐）：启用 Shizuku 实现自动切换\n" +
                        "方式2：手动切换到 ADB Keyboard\n\n" +
                        "点击右上角的 \"⌨️ 切换输入法\" 按钮可手动切换")
                .setPositiveButton("确定", null)
                .show()
            return
        }
        
        if (hasShizuku) {
            appendLog("✅ 使用 Shizuku 自动切换输入法")
        } else {
            appendLog("✅ 使用手动模式（ADB Keyboard 已启用）")
        }

        saveSettings()

        btnStart.isEnabled = false
        btnStop.isEnabled = true
        logView.text = ""

        val modelClient = ModelClient(ModelConfig(baseUrl, model, apiKey))
        
        // Create SmartLauncher for intelligent app launching
        val smartLauncher = com.autoglm.phone.agent.SmartLauncher(
            deviceController = service.deviceController,
            screenshotManager = service.screenshotManager,
            modelClient = modelClient
        )
        
        val actionHandler = ActionHandler(
            deviceController = service.deviceController,
            inputManager = service.inputManager,
            smartLauncher = smartLauncher
        )
        
        // 读取截图保存设置
        val saveScreenshot = prefs.getBoolean("save_screenshot", false)
        
        val agent = PhoneAgent(
            modelClient = modelClient,
            screenshotManager = service.screenshotManager,
            deviceController = service.deviceController,
            actionHandler = actionHandler,
            agentConfig = com.autoglm.phone.agent.AgentConfig(saveScreenshot = saveScreenshot)
        )
        
        // Set up log listener for floating window
        agent.setLogListener(object : com.autoglm.phone.agent.LogListener {
            override fun onLog(message: String) {
                runOnUiThread {
                    floatingWindowManager.updateLog(message)
                }
            }
        })
        
        // Set up screenshot callback to hide/show floating window
        agent.setScreenshotCallback(object : com.autoglm.phone.agent.PhoneAgent.ScreenshotCallback {
            override fun beforeScreenshot() {
                runOnUiThread {
                    floatingWindowManager.temporarilyHide()
                }
            }
            
            override fun afterScreenshot() {
                runOnUiThread {
                    floatingWindowManager.restoreVisibility()
                }
            }
        })
        
        // Show floating window if permission granted
        if (floatingWindowManager.hasOverlayPermission()) {
            floatingWindowManager.show()
            floatingWindowManager.setTaskRunning(true)
        }

        taskJob?.cancel()
        taskJob = activityScope.launch {
            appendLog("🚀 开始任务: $task\n")
            
            try {
                // 如果使用 Shizuku，在任务开始时切换到 ADB Keyboard
                if (hasShizuku) {
                    appendLog("⌨️ 切换到 ADB Keyboard...")
                    val switched = withContext(Dispatchers.IO) {
                        shizukuManager.switchToAdbKeyboard()
                    }
                    if (switched) {
                        appendLog("✅ 输入法切换成功\n")
                    } else {
                        appendLog("❌ 输入法切换失败，任务可能无法正常输入文本\n")
                    }
                }
                
                // 立即返回桌面
                appendLog("📱 返回桌面...")
                withContext(Dispatchers.IO) {
                    service.deviceController.home()
                }
                
                // 等待2秒让桌面完全加载
                appendLog("⏳ 等待桌面加载 (2秒)...\n")
                kotlinx.coroutines.delay(2000)
                
                var stepNum = 1
                var result = withContext(Dispatchers.IO) { agent.step(task) }
                
                appendLog("📍 步骤 $stepNum")
                if (result.thinking.isNotBlank()) {
                    appendLog("💭 思考: ${result.thinking}")
                }
                appendLog("🎯 动作: ${result.action?.type ?: "finish"}")
                if (result.message != null) {
                    appendLog("📝 ${result.message}")
                }
                appendLog("")
                
                while (!result.finished && stepNum < 50) {
                    stepNum++
                    result = withContext(Dispatchers.IO) { agent.step() }
                    
                    appendLog("📍 步骤 $stepNum")
                    if (result.thinking.isNotBlank()) {
                        appendLog("💭 思考: ${result.thinking}")
                    }
                    appendLog("🎯 动作: ${result.action?.type ?: "finish"}")
                    if (result.message != null) {
                        appendLog("📝 ${result.message}")
                    }
                    appendLog("")
                }
                
                if (result.finished) {
                    // 检查是否成功完成
                    if (result.success) {
                        appendLog("✅ 任务完成!")
                        saveTaskHistory(com.autoglm.phone.data.TaskStatus.SUCCESS)
                    } else {
                        appendLog("❌ 任务失败!")
                        saveTaskHistory(com.autoglm.phone.data.TaskStatus.FAILED)
                    }
                } else {
                    appendLog("⚠️ 达到最大步数限制")
                    saveTaskHistory(com.autoglm.phone.data.TaskStatus.FAILED)
                }
            } catch (e: Exception) {
                appendLog("❌ 错误: ${e.message}")
                e.printStackTrace()
                saveTaskHistory(com.autoglm.phone.data.TaskStatus.FAILED)
            } finally {
                // 如果使用 Shizuku，在任务结束时恢复原输入法
                if (hasShizuku) {
                    appendLog("\n⌨️ 恢复原输入法...")
                    val restored = withContext(Dispatchers.IO) {
                        shizukuManager.restoreOriginalIme()
                    }
                    if (restored) {
                        appendLog("✅ 输入法已恢复")
                    } else {
                        appendLog("⚠️ 输入法恢复失败，请手动切换")
                    }
                }
                
                btnStart.isEnabled = true
                btnStop.isEnabled = false
                // Mark task as completed and expand window to show logs
                floatingWindowManager.setTaskRunning(false)
                floatingWindowManager.expandWindow()
            }
        }
    }

    /**
     * 停止任务
     */
    private fun stopTask() {
        taskJob?.cancel()
        
        appendLog("⏹️ 任务已停止")
        
        // 如果使用 Shizuku，恢复原输入法
        val service = AutoGLMService.instance
        if (service != null) {
            val shizukuManager = service.shizukuInputManager
            val hasShizuku = shizukuManager.isShizukuAvailable() && shizukuManager.hasShizukuPermission()
            
            if (hasShizuku) {
                activityScope.launch {
                    appendLog("⌨️ 恢复原输入法...")
                    val restored = withContext(Dispatchers.IO) {
                        shizukuManager.restoreOriginalIme()
                    }
                    if (restored) {
                        appendLog("✅ 输入法已恢复")
                    } else {
                        appendLog("⚠️ 输入法恢复失败，请手动切换")
                    }
                }
            }
        }
        
        btnStart.isEnabled = true
        btnStop.isEnabled = false
        // Mark task as stopped and expand window to show logs
        floatingWindowManager.setTaskRunning(false)
        floatingWindowManager.expandWindow()
        
        // 保存任务记录
        saveTaskHistory(com.autoglm.phone.data.TaskStatus.STOPPED)
    }
    
    /**
     * 保存任务历史记录
     */
    private fun saveTaskHistory(status: com.autoglm.phone.data.TaskStatus) {
        if (!::taskInput.isInitialized || !::historyDatabase.isInitialized) return
        
        val taskDesc = taskInput.text.toString().trim()
        if (taskDesc.isEmpty()) return
        
        val logOutput = logLines.joinToString("\n")
        val task = com.autoglm.phone.data.TaskHistory(
            taskDescription = taskDesc,
            timestamp = System.currentTimeMillis(),
            status = status,
            logOutput = logOutput
        )
        
        historyDatabase.insertTask(task)
    }

    /**
     * 添加日志（带长度限制和 API Key 脱敏）
     */
    private fun appendLog(text: String) {
        // API Key 脱敏
        val maskedText = maskApiKey(text)
        
        // 添加到日志列表
        logLines.add(maskedText)
        
        // 限制日志行数
        if (logLines.size > MAX_LOG_LINES) {
            logLines.removeAt(0)
        }
        
        // 如果任务页面已初始化,立即显示
        if (taskView != null) {
            emptyLogHint.visibility = View.GONE
            logView.append(maskedText + "\n")
            // 自动滚动到底部
            logScrollView.post {
                logScrollView.fullScroll(View.FOCUS_DOWN)
            }
        }
    }
    
    /**
     * 脱敏 API Key（只保留前4位和后4位）
     */
    private fun maskApiKey(text: String): String {
        // 检查 apiKeyInput 是否已初始化
        if (!::apiKeyInput.isInitialized) {
            return text
        }
        
        val apiKey = apiKeyInput.text.toString()
        if (apiKey.length > 8) {
            val masked = apiKey.substring(0, 4) + "****" + apiKey.substring(apiKey.length - 4)
            return text.replace(apiKey, masked)
        }
        return text
    }

    /**
     * 检查悬浮窗权限
     */
    private fun checkOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!Settings.canDrawOverlays(this)) {
                showOverlayPermissionDialog()
            }
        }
    }
    
    /**
     * 显示悬浮窗权限请求对话框
     */
    private fun showOverlayPermissionDialog() {
        AlertDialog.Builder(this)
            .setTitle("需要悬浮窗权限")
            .setMessage("为了在任务执行时显示实时日志，应用需要悬浮窗权限。\n\n点击\"授予权限\"将跳转到系统设置页面。")
            .setPositiveButton("授予权限") { _, _ ->
                requestOverlayPermission()
            }
            .setNegativeButton("稍后") { dialog, _ ->
                dialog.dismiss()
            }
            .setCancelable(false)
            .show()
    }
    
    /**
     * 请求悬浮窗权限
     */
    private fun requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:$packageName")
            )
            startActivityForResult(intent, FloatingWindowManager.REQUEST_OVERLAY_PERMISSION)
        }
    }
    
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        
        if (requestCode == FloatingWindowManager.REQUEST_OVERLAY_PERMISSION) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (Settings.canDrawOverlays(this)) {
                    appendLog("✅ 悬浮窗权限已授予")
                } else {
                    appendLog("❌ 悬浮窗权限未授予，将无法显示浮动日志窗口")
                }
            }
        }
    }

    /**
     * 测试截图功能（授权后立即调用）
     */
    private fun testScreenshotAfterPermission() {
        activityScope.launch {
            withContext(Dispatchers.IO) {
                try {
                    // 等待 500ms 让 MediaProjection 完全初始化
                    kotlinx.coroutines.delay(500)
                    
                    val service = AutoGLMService.instance
                    if (service == null) {
                        appendLog("❌ 测试失败: AutoGLMService 为 null")
                        android.util.Log.e("MainActivity", "测试截图失败: service is null")
                        return@withContext
                    }
                    
                    appendLog("📸 正在捕获测试截图...")
                    android.util.Log.d("MainActivity", "调用 screenshotManager.capture()")
                    
                    val shot = service.screenshotManager.capture()
                    
                    if (shot == null) {
                        appendLog("❌ 测试失败: capture() 返回 null")
                        android.util.Log.e("MainActivity", "截图测试失败: capture returned null")
                        return@withContext
                    }
                    
                    if (shot.bitmap == null) {
                        appendLog("❌ 测试失败: bitmap 为 null (size: ${shot.width}x${shot.height})")
                        android.util.Log.e("MainActivity", "截图测试失败: bitmap is null, size=${shot.width}x${shot.height}")
                        return@withContext
                    }
                    
                    appendLog("✅ 截图测试成功! 尺寸: ${shot.width}x${shot.height}")
                    android.util.Log.d("MainActivity", "截图测试成功: ${shot.width}x${shot.height}")
                    
                    // 只有在用户勾选"保存截图"时才保存测试截图
                    val saveScreenshot = prefs.getBoolean("save_screenshot", false)
                    if (saveScreenshot) {
                        // 保存到手机相册 (Pictures/AutoGLM)
                        val picturesDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES)
                        val screenshotDir = java.io.File(picturesDir, "AutoGLM")
                        if (!screenshotDir.exists()) {
                            screenshotDir.mkdirs()
                            android.util.Log.d("MainActivity", "创建目录: ${screenshotDir.absolutePath}")
                        }
                        
                        val timestamp = System.currentTimeMillis()
                        val screenshotFile = java.io.File(screenshotDir, "test_permission_$timestamp.png")
                        
                        val fos = java.io.FileOutputStream(screenshotFile)
                        shot.bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, fos)
                        fos.close()
                        
                        appendLog("💾 测试截图已保存: ${screenshotFile.name}")
                        android.util.Log.d("MainActivity", "测试截图保存成功: ${screenshotFile.absolutePath}")
                    } else {
                        appendLog("ℹ️ 截图功能正常（未保存文件，如需保存请勾选\"保存截图\"）")
                    }
                    
                } catch (e: Exception) {
                    appendLog("❌ 测试异常: ${e.message}")
                    android.util.Log.e("MainActivity", "测试截图异常", e)
                    e.printStackTrace()
                }
            }
        }
    }
    
    /**
     * 处理返回键：非欢迎页 → 欢迎页，欢迎页 → 退出应用
     */
    override fun onBackPressed() {
        when (bottomNavigation.selectedItemId) {
            R.id.nav_welcome -> {
                // 在欢迎页，退出应用
                super.onBackPressed()
            }
            else -> {
                // 在其他页面，返回欢迎页
                bottomNavigation.selectedItemId = R.id.nav_welcome
            }
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        taskJob?.cancel()
        // Clean up floating window
        floatingWindowManager.hide()
    }
}
