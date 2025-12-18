package com.autoglm.phone.agent

import com.autoglm.phone.config.SystemPrompts
import com.autoglm.phone.device.DeviceController
import com.autoglm.phone.device.ScreenshotManager
import com.autoglm.phone.model.MessageBuilder
import com.autoglm.phone.model.ModelClient
import com.autoglm.phone.model.ModelConfig
import com.autoglm.phone.model.ModelResponse
import com.autoglm.phone.model.ChatMessage

data class AgentConfig(
    val maxSteps: Int = 50,
    val lang: String = "cn",
    val saveScreenshot: Boolean = false  // 默认不保存截图
)

/**
 * Interface for listening to agent log events.
 */
interface LogListener {
    fun onLog(message: String)
}

/**
 * Minimal agent skeleton: captures screen, calls model, executes action.
 * Logic to be expanded with real parsing/thinking.
 */
class PhoneAgent(
    private val modelClient: ModelClient,
    private val screenshotManager: ScreenshotManager,
    private val deviceController: DeviceController,
    private val actionHandler: ActionHandler,
    private val agentConfig: AgentConfig = AgentConfig()
) {

    private val contextMessages = mutableListOf<ChatMessage>()
    private var stepCount = 0
    private var logListener: LogListener? = null
    private var screenshotCallback: ScreenshotCallback? = null
    
    /**
     * Interface for screenshot lifecycle callbacks.
     */
    interface ScreenshotCallback {
        fun beforeScreenshot()
        fun afterScreenshot()
    }
    
    /**
     * Sets a listener to receive log messages.
     */
    fun setLogListener(listener: LogListener?) {
        this.logListener = listener
    }
    
    /**
     * Sets a callback for screenshot lifecycle events.
     */
    fun setScreenshotCallback(callback: ScreenshotCallback?) {
        this.screenshotCallback = callback
    }
    
    /**
     * Broadcasts a log message to the listener.
     */
    private fun broadcastLog(message: String) {
        logListener?.onLog(message)
    }

    suspend fun step(userPrompt: String? = null): StepResult {
        stepCount += 1
        broadcastLog("📸 Step $stepCount: Capturing screen...")

        // Notify before screenshot (to hide floating window)
        screenshotCallback?.beforeScreenshot()
        
        // Small delay to ensure window is hidden
        kotlinx.coroutines.delay(100)
        
        // Capture screen
        val shot = screenshotManager.capture()
        
        // Notify after screenshot (to restore floating window)
        screenshotCallback?.afterScreenshot()
        
        // Debug: Log screenshot status
        if (shot == null) {
            broadcastLog("⚠️ 截图失败: 返回 null")
            android.util.Log.e("PhoneAgent", "Screenshot capture returned null")
        } else if (shot.bitmap == null) {
            broadcastLog("⚠️ 截图失败: Bitmap 为 null")
            android.util.Log.e("PhoneAgent", "Screenshot bitmap is null")
        } else {
            broadcastLog("📸 截图成功: ${shot.width}x${shot.height}")
            android.util.Log.d("PhoneAgent", "Screenshot captured: ${shot.width}x${shot.height}")
            
            // 只有在配置启用时才保存截图文件
            if (agentConfig.saveScreenshot) {
                try {
                    // Save to Pictures/AutoGLM folder (accessible in phone gallery)
                    val picturesDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES)
                    val screenshotDir = java.io.File(picturesDir, "AutoGLM")
                    
                    if (!screenshotDir.exists()) {
                        screenshotDir.mkdirs()
                    }
                    
                    val screenshotFile = java.io.File(screenshotDir, "autoglm_step_${stepCount}_${System.currentTimeMillis()}.png")
                    val fos = java.io.FileOutputStream(screenshotFile)
                    shot.bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, fos)
                    fos.close()
                    
                    broadcastLog("💾 截图已保存: ${screenshotFile.name}")
                    android.util.Log.d("PhoneAgent", "Screenshot saved to: ${screenshotFile.absolutePath}")
                } catch (e: Exception) {
                    broadcastLog("⚠️ 保存截图失败: ${e.message}")
                    android.util.Log.e("PhoneAgent", "Failed to save screenshot: ${e.message}", e)
                }
            }
        }
        
        val currentApp = deviceController.getCurrentAppPackage().orEmpty()
        android.util.Log.d("PhoneAgent", "Current app: $currentApp")
        
        // Don't send current_app info when on launcher/desktop to avoid confusing AI
        val isLauncher = currentApp.contains("launcher", ignoreCase = true) || 
                        currentApp.contains("lawnchair", ignoreCase = true)
        
        val screenInfo = if (isLauncher) {
            broadcastLog("📱 On desktop")
            "{}"  // Empty JSON when on desktop
        } else {
            broadcastLog("📱 Current app: $currentApp")
            MessageBuilder.buildScreenInfo(currentApp)
        }

        // Convert screenshot to base64 if available
        val imageBase64 = shot?.bitmap?.let { bitmap ->
            val outputStream = java.io.ByteArrayOutputStream()
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, outputStream)
            val bytes = outputStream.toByteArray()
            val base64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
            android.util.Log.d("PhoneAgent", "Screenshot base64 length: ${base64.length}")
            base64
        }

        // Build messages
        if (contextMessages.isEmpty()) {
            // First step: add system prompt and user task
            val systemPrompt = getSystemPrompt(agentConfig.lang)
            contextMessages += MessageBuilder.createSystemMessage(systemPrompt)
            contextMessages += MessageBuilder.createUserMessage(
                text = "${userPrompt.orEmpty()}\n\n$screenInfo",
                imageBase64 = imageBase64
            )
        } else {
            // Subsequent steps: add screen info
            contextMessages += MessageBuilder.createUserMessage(
                text = "** Screen Info **\n$screenInfo",
                imageBase64 = imageBase64
            )
        }

        // Call model
        broadcastLog("🤖 Calling AI model...")
        val response: ModelResponse = try {
            modelClient.request(contextMessages)
        } catch (e: Exception) {
            val errorMsg = e.message ?: "Model request failed"
            broadcastLog("❌ Error: $errorMsg")
            return StepResult(
                success = false,
                finished = true,
                action = null,
                thinking = "",
                message = errorMsg
            )
        }
        
        broadcastLog("💭 Thinking: ${response.thinking.take(100)}${if (response.thinking.length > 100) "..." else ""}")

        // Parse action from response
        val action = try {
            parseAction(response.action)
        } catch (e: Exception) {
            // If parsing fails, treat as finish action with raw content
            Action(type = "finish", payload = mapOf("message" to response.action))
        }

        // Remove image from context to save memory (matching Python behavior)
        if (contextMessages.isNotEmpty()) {
            val lastMsg = contextMessages.last()
            contextMessages[contextMessages.lastIndex] = MessageBuilder.removeImagesFromMessage(lastMsg)
        }

        // Execute action
        android.util.Log.d("PhoneAgent", "Executing action: ${action.type}, payload: ${action.payload}")
        broadcastLog("⚡ Action: ${action.type} ${action.payload}")
        val actionResult = actionHandler.execute(
            action = action,
            screenWidth = shot?.width ?: 1080,
            screenHeight = shot?.height ?: 1920
        )
        android.util.Log.d("PhoneAgent", "Action result: success=${actionResult.success}, shouldFinish=${actionResult.shouldFinish}")
        
        if (actionResult.success) {
            broadcastLog("✅ Action completed")
        } else {
            broadcastLog("❌ Action failed: ${actionResult.message}")
        }

        // Add assistant response to context
        contextMessages += MessageBuilder.createAssistantMessage(
            "<think>${response.thinking}</think><answer>${response.action}</answer>"
        )

        // Check if finished
        val finished = actionResult.shouldFinish || stepCount >= agentConfig.maxSteps
        val message = actionResult.message ?: action.payload["message"] as? String

        return StepResult(
            success = actionResult.success,
            finished = finished,
            action = action,
            thinking = response.thinking,
            message = message
        )
    }
    
    /**
     * Parse action string from model response.
     * Supports both do() and finish() formats.
     */
    private fun parseAction(actionStr: String): Action {
        val trimmed = actionStr.trim()
        
        // Parse finish(message="...")
        if (trimmed.startsWith("finish(")) {
            val messageMatch = Regex("""finish\(message="(.*)"\)""").find(trimmed)
            val message = messageMatch?.groupValues?.get(1) ?: ""
            return Action(type = "finish", payload = mapOf("message" to message))
        }
        
        // Parse do(action="...", ...)
        if (trimmed.startsWith("do(")) {
            val actionMatch = Regex("""action="([^"]+)"""").find(trimmed)
            val actionType = actionMatch?.groupValues?.get(1) ?: throw IllegalArgumentException("No action type found")
            
            val payload = mutableMapOf<String, Any?>()
            
            // Parse different parameter types
            when (actionType.lowercase()) {
                "tap", "long press", "double tap" -> {
                    val elementMatch = Regex("""element=\[(\d+),\s*(\d+)\]""").find(trimmed)
                    if (elementMatch != null) {
                        val x = elementMatch.groupValues[1].toInt()
                        val y = elementMatch.groupValues[2].toInt()
                        payload["element"] = listOf(x, y)
                    }
                    // Check for confirmation message
                    val messageMatch = Regex("""message="([^"]+)"""").find(trimmed)
                    if (messageMatch != null) {
                        payload["message"] = messageMatch.groupValues[1]
                    }
                }
                
                "swipe" -> {
                    val startMatch = Regex("""start=\[(\d+),\s*(\d+)\]""").find(trimmed)
                    val endMatch = Regex("""end=\[(\d+),\s*(\d+)\]""").find(trimmed)
                    if (startMatch != null && endMatch != null) {
                        payload["start"] = listOf(startMatch.groupValues[1].toInt(), startMatch.groupValues[2].toInt())
                        payload["end"] = listOf(endMatch.groupValues[1].toInt(), endMatch.groupValues[2].toInt())
                    }
                }
                
                "type", "type_name" -> {
                    val textMatch = Regex("""text="([^"]+)"""").find(trimmed)
                    if (textMatch != null) {
                        payload["text"] = textMatch.groupValues[1]
                    }
                }
                
                "launch" -> {
                    val appMatch = Regex("""app="([^"]+)"""").find(trimmed)
                    if (appMatch != null) {
                        payload["app"] = appMatch.groupValues[1]
                    }
                }
                
                "wait" -> {
                    val durationMatch = Regex("""duration="([^"]+)"""").find(trimmed)
                    if (durationMatch != null) {
                        payload["duration"] = durationMatch.groupValues[1]
                    }
                }
                
                "take_over" -> {
                    val messageMatch = Regex("""message="([^"]+)"""").find(trimmed)
                    if (messageMatch != null) {
                        payload["message"] = messageMatch.groupValues[1]
                    }
                }
            }
            
            return Action(type = actionType, payload = payload)
        }
        
        throw IllegalArgumentException("Unable to parse action: $actionStr")
    }
    
    /**
     * Get system prompt based on language.
     */
    private fun getSystemPrompt(lang: String): String {
        return SystemPrompts.getSystemPrompt(lang)
    }

    fun reset() {
        contextMessages.clear()
        stepCount = 0
    }
}

