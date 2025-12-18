package com.autoglm.phone.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.autoglm.phone.device.DeviceController
import com.autoglm.phone.device.InputManager
import com.autoglm.phone.device.ScreenshotManager
import com.autoglm.phone.device.ShizukuInputManager

/**
 * Accessibility Service entry. Provides hooks for device control.
 * This is a skeleton; concrete gesture/screenshot logic is delegated to managers.
 */
class AutoGLMService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: AutoGLMService? = null
            private set
    }

    lateinit var screenshotManager: ScreenshotManager
        private set
    lateinit var deviceController: DeviceController
        private set
    lateinit var inputManager: InputManager
        private set
    lateinit var shizukuInputManager: ShizukuInputManager
        private set

    override fun onServiceConnected() {
        super.onServiceConnected()
        
        // 记录 Android 版本和服务连接信息
        android.util.Log.i("AutoGLMService", "=== Service Connected ===")
        android.util.Log.i("AutoGLMService", "Android API Level: ${android.os.Build.VERSION.SDK_INT}")
        android.util.Log.i("AutoGLMService", "Android Version: ${android.os.Build.VERSION.RELEASE}")
        android.util.Log.i("AutoGLMService", "Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
        
        // 检查服务能力
        checkServiceCapabilities()
        
        instance = this
        screenshotManager = ScreenshotManager(this)
        deviceController = DeviceController(this)
        inputManager = InputManager(this)
        shizukuInputManager = ShizukuInputManager(this)
        
        // Link ShizukuInputManager to InputManager
        inputManager.shizukuInputManager = shizukuInputManager
        
        // Register Shizuku listeners
        shizukuInputManager.registerListeners()
        
        // 启动前台服务（Android 要求 MediaProjection 必须在前台服务中使用）
        startForegroundService()
        
        android.util.Log.i("AutoGLMService", "Service initialization completed")
    }
    
    private fun checkServiceCapabilities() {
        try {
            android.util.Log.i("AutoGLMService", "--- Service Capabilities ---")
            
            // 检查基本能力 - 这些能力在配置文件中声明
            android.util.Log.i("AutoGLMService", "Gestures enabled: true (from config)")
            android.util.Log.i("AutoGLMService", "Window content retrieval: true (from config)")
            android.util.Log.i("AutoGLMService", "Screenshot capability: ${android.os.Build.VERSION.SDK_INT >= 33}")
            
            // 检查服务信息
            val info = serviceInfo
            if (info != null) {
                android.util.Log.i("AutoGLMService", "Service ID: ${info.id}")
                android.util.Log.i("AutoGLMService", "Accessibility flags: ${info.flags}")
            } else {
                android.util.Log.w("AutoGLMService", "ServiceInfo is null")
            }
            
        } catch (e: Exception) {
            android.util.Log.e("AutoGLMService", "Error checking service capabilities", e)
        }
    }
    
    private fun startForegroundService() {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                android.util.Log.i("AutoGLMService", "Starting foreground service...")
                
                val channelId = "autoglm_service"
                val channelName = "AutoGLM Service"
                val notificationManager = getSystemService(android.content.Context.NOTIFICATION_SERVICE) 
                    as android.app.NotificationManager
                
                // 创建通知渠道
                val channel = android.app.NotificationChannel(
                    channelId,
                    channelName,
                    android.app.NotificationManager.IMPORTANCE_LOW
                )
                notificationManager.createNotificationChannel(channel)
                
                // 创建通知
                val notification = android.app.Notification.Builder(this, channelId)
                    .setContentTitle("GUI 服务运行中")
                    .setContentText("自动化服务已启动")
                    .setSmallIcon(android.R.drawable.ic_menu_info_details)
                    .build()
                
                // 启动前台服务
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    android.util.Log.i("AutoGLMService", "Starting with MEDIA_PROJECTION type (API ${android.os.Build.VERSION.SDK_INT})")
                    startForeground(
                        1,
                        notification,
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                    )
                } else {
                    android.util.Log.i("AutoGLMService", "Starting without service type (API ${android.os.Build.VERSION.SDK_INT})")
                    startForeground(1, notification)
                }
                
                android.util.Log.i("AutoGLMService", "Foreground service started successfully")
            }
        } catch (e: Exception) {
            android.util.Log.e("AutoGLMService", "Failed to start foreground service", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        
        // Unregister Shizuku listeners
        if (::shizukuInputManager.isInitialized) {
            shizukuInputManager.unregisterListeners()
        }
        
        if (instance === this) {
            instance = null
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // No-op: agent驱动时按需监听事件
    }

    override fun onInterrupt() {
        // No-op
    }

    /**
     * Helper to perform a simple tap gesture.
     */
    fun performTap(x: Float, y: Float, durationMs: Long = 100L) {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
            .build()
        dispatchGesture(gesture, null, null)
    }

    /**
     * Helper to set text on a node (if provided).
     */
    fun setNodeText(node: AccessibilityNodeInfo?, text: String) {
        node ?: return
        val args = android.os.Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                text
            )
        }
        node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }
}

