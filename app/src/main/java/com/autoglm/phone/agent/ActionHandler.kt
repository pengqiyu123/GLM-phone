package com.autoglm.phone.agent

import com.autoglm.phone.config.AppConfig
import com.autoglm.phone.device.DeviceController
import com.autoglm.phone.device.InputManager

/**
 * Action handler that executes parsed actions on device layer.
 * Matches Python implementation's action types and behavior.
 */
class ActionHandler(
    private val deviceController: DeviceController,
    private val inputManager: InputManager,
    private val confirmationCallback: ((String) -> Boolean)? = null,
    private val takeoverCallback: ((String) -> Unit)? = null,
    private val smartLauncher: SmartLauncher? = null
) {

    /**
     * Execute an action from the AI model.
     * Coordinates are converted from relative (0-1000) to absolute pixels.
     */
    suspend fun execute(action: Action, screenWidth: Int, screenHeight: Int): ActionResult {
        android.util.Log.d("ActionHandler", "Executing action: ${action.type}")
        return when (action.type.lowercase()) {
            "tap" -> handleTap(action, screenWidth, screenHeight)
            
            "swipe" -> handleSwipe(action, screenWidth, screenHeight)
            
            "text", "type", "type_name" -> handleType(action)
            
            "back" -> {
                android.util.Log.d("ActionHandler", "Executing BACK")
                deviceController.back()
                ActionResult(success = true)
            }
            
            "home" -> {
                android.util.Log.d("ActionHandler", "Executing HOME")
                deviceController.home()
                ActionResult(success = true)
            }
            
            "launch" -> handleLaunch(action, screenWidth, screenHeight)
            
            "long press", "longpress" -> handleLongPress(action, screenWidth, screenHeight)
            
            "double tap", "doubletap" -> handleDoubleTap(action, screenWidth, screenHeight)
            
            "wait" -> handleWait(action)
            
            "take_over", "takeover" -> handleTakeover(action)
            
            "note" -> {
                // Note action is a placeholder for content recording
                ActionResult(success = true)
            }
            
            "call_api", "callapi" -> {
                // Call_API action is a placeholder for summarization
                ActionResult(success = true)
            }
            
            "interact" -> {
                // Interact action signals that user input is needed
                ActionResult(success = true, message = "User interaction required")
            }
            
            "finish" -> ActionResult(
                success = true,
                shouldFinish = true,
                message = action.payload["message"] as? String
            )
            
            else -> fail("unsupported action: ${action.type}")
        }
    }
    
    private fun handleTap(action: Action, screenWidth: Int, screenHeight: Int): ActionResult {
        // Get element coordinates (relative 0-1000 range)
        val element = action.payload["element"] as? List<*> ?: return fail("missing element")
        if (element.size < 2) return fail("invalid element coordinates")
        
        val relX = (element[0] as? Number)?.toInt() ?: return fail("invalid x coordinate")
        val relY = (element[1] as? Number)?.toInt() ?: return fail("invalid y coordinate")
        
        // Convert relative to absolute coordinates
        val (absX, absY) = convertRelativeToAbsolute(relX, relY, screenWidth, screenHeight)
        
        // Check for sensitive operation confirmation
        val message = action.payload["message"] as? String
        if (message != null && confirmationCallback != null) {
            if (!confirmationCallback.invoke(message)) {
                return ActionResult(
                    success = false,
                    shouldFinish = true,
                    message = "User cancelled sensitive operation"
                )
            }
        }
        
        deviceController.tap(absX, absY)
        return ActionResult(success = true)
    }
    
    private fun handleSwipe(action: Action, screenWidth: Int, screenHeight: Int): ActionResult {
        val start = action.payload["start"] as? List<*> ?: return fail("missing start")
        val end = action.payload["end"] as? List<*> ?: return fail("missing end")
        
        if (start.size < 2 || end.size < 2) return fail("invalid swipe coordinates")
        
        val startRelX = (start[0] as? Number)?.toInt() ?: return fail("invalid start x")
        val startRelY = (start[1] as? Number)?.toInt() ?: return fail("invalid start y")
        val endRelX = (end[0] as? Number)?.toInt() ?: return fail("invalid end x")
        val endRelY = (end[1] as? Number)?.toInt() ?: return fail("invalid end y")
        
        val (startX, startY) = convertRelativeToAbsolute(startRelX, startRelY, screenWidth, screenHeight)
        val (endX, endY) = convertRelativeToAbsolute(endRelX, endRelY, screenWidth, screenHeight)
        
        deviceController.swipe(startX, startY, endX, endY)
        return ActionResult(success = true)
    }
    
    private suspend fun handleType(action: Action): ActionResult {
        val text = action.payload["text"] as? String ?: return fail("missing text")
        
        android.util.Log.d("ActionHandler", "Type action: attempting to input text via ADB Keyboard: $text")
        
        // Use ADB Keyboard to input text (matching desktop GUI behavior)
        val success = inputManager.inputText(text)
        
        if (success) {
            android.util.Log.d("ActionHandler", "✅ Text input successful via ADB Keyboard")
            return ActionResult(success = true)
        } else {
            android.util.Log.e("ActionHandler", "❌ Text input failed via ADB Keyboard")
            return ActionResult(
                success = false,
                shouldFinish = true,
                message = "Text input failed. Please check ADB Keyboard installation."
            )
        }
    }
    
    private suspend fun handleLaunch(action: Action, screenWidth: Int, screenHeight: Int): ActionResult {
        val appName = action.payload["app"] as? String ?: return fail("missing app")
        
        // Use smart launcher if available
        // SmartLauncher now only ensures we're on home screen, then AI continues searching
        if (smartLauncher != null) {
            android.util.Log.d("ActionHandler", "Using SmartLauncher for: $appName")
            val result = smartLauncher.launch(appName, screenWidth, screenHeight)
            return ActionResult(
                success = result.success,
                message = result.message
            )
        }
        
        // Fallback to direct package name launch
        android.util.Log.d("ActionHandler", "Using direct package launch for: $appName")
        val packageName = AppConfig.getPackageName(appName)
        deviceController.launchApp(packageName)
        return ActionResult(success = true)
    }
    
    private fun handleLongPress(action: Action, screenWidth: Int, screenHeight: Int): ActionResult {
        val element = action.payload["element"] as? List<*> ?: return fail("missing element")
        if (element.size < 2) return fail("invalid element coordinates")
        
        val relX = (element[0] as? Number)?.toInt() ?: return fail("invalid x coordinate")
        val relY = (element[1] as? Number)?.toInt() ?: return fail("invalid y coordinate")
        
        val (absX, absY) = convertRelativeToAbsolute(relX, relY, screenWidth, screenHeight)
        
        // Long press is implemented as a tap with longer duration
        deviceController.tap(absX, absY, durationMs = 1000L)
        return ActionResult(success = true)
    }
    
    private fun handleDoubleTap(action: Action, screenWidth: Int, screenHeight: Int): ActionResult {
        val element = action.payload["element"] as? List<*> ?: return fail("missing element")
        if (element.size < 2) return fail("invalid element coordinates")
        
        val relX = (element[0] as? Number)?.toInt() ?: return fail("invalid x coordinate")
        val relY = (element[1] as? Number)?.toInt() ?: return fail("invalid y coordinate")
        
        val (absX, absY) = convertRelativeToAbsolute(relX, relY, screenWidth, screenHeight)
        
        // Perform two taps in rapid succession
        deviceController.tap(absX, absY)
        Thread.sleep(100) // 100ms delay between taps
        deviceController.tap(absX, absY)
        return ActionResult(success = true)
    }
    
    private fun handleWait(action: Action): ActionResult {
        val durationStr = action.payload["duration"] as? String ?: "1 seconds"
        val duration = try {
            durationStr.replace("seconds", "").trim().toFloat()
        } catch (e: Exception) {
            1.0f
        }
        Thread.sleep((duration * 1000).toLong())
        return ActionResult(success = true)
    }
    
    private fun handleTakeover(action: Action): ActionResult {
        val message = action.payload["message"] as? String ?: "User intervention required"
        takeoverCallback?.invoke(message)
        return ActionResult(success = true)
    }
    
    /**
     * Convert relative coordinates (0-1000) to absolute pixels.
     * Matches Python implementation formula: absolute = (relative / 1000) * screenDimension
     */
    private fun convertRelativeToAbsolute(relX: Int, relY: Int, screenWidth: Int, screenHeight: Int): Pair<Float, Float> {
        val absX = (relX / 1000.0f) * screenWidth
        val absY = (relY / 1000.0f) * screenHeight
        return Pair(absX, absY)
    }
    
    private fun fail(msg: String) = ActionResult(success = false, shouldFinish = true, message = msg)
}

