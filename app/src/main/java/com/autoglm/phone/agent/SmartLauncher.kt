package com.autoglm.phone.agent

import android.graphics.Bitmap
import com.autoglm.phone.config.AppConfig
import com.autoglm.phone.device.DeviceController
import com.autoglm.phone.device.ScreenshotManager
import com.autoglm.phone.model.MessageBuilder
import com.autoglm.phone.model.ModelClient
import kotlinx.coroutines.delay

/**
 * Smart launcher that searches for app icons across all desktop pages
 * before falling back to package name launch.
 */
class SmartLauncher(
    private val deviceController: DeviceController,
    private val screenshotManager: ScreenshotManager,
    private val modelClient: ModelClient
) {
    
    /**
     * Simplified launch that only ensures we're on home screen.
     * The AI will then search for the icon by itself through normal step-by-step process.
     * If AI can't find it after searching, we fall back to package name.
     */
    suspend fun launch(appName: String, screenWidth: Int, screenHeight: Int): LaunchResult {
        android.util.Log.d("SmartLauncher", "=== Smart Launch: $appName ===")
        
        // Only ensure we're on home screen, let AI do the rest
        ensureHomeScreen()
        
        android.util.Log.d("SmartLauncher", "On home screen, AI will now search for $appName icon")
        
        // Return a special result that tells the system to let AI continue
        return LaunchResult(
            success = true,
            method = "ai_search",
            message = "Returned to home screen, AI will search for $appName icon"
        )
    }
    
    /**
     * Ensure we're on the home screen by pressing HOME 2-3 times.
     * This handles cases where we might be on a non-first desktop page.
     */
    private suspend fun ensureHomeScreen() {
        android.util.Log.d("SmartLauncher", "Ensuring home screen...")
        
        // Press HOME up to 3 times to ensure we're on launcher
        repeat(3) { attempt ->
            deviceController.home()
            delay(500)
            
            // Check if we're on launcher
            val currentApp = deviceController.getCurrentAppPackage().orEmpty()
            val isLauncher = currentApp.contains("launcher", ignoreCase = true) ||
                           currentApp.contains("home", ignoreCase = true) ||
                           currentApp.contains("lawnchair", ignoreCase = true)
            
            if (isLauncher) {
                android.util.Log.d("SmartLauncher", "On launcher after ${attempt + 1} HOME presses")
                return
            }
        }
        
        android.util.Log.d("SmartLauncher", "Completed HOME sequence")
    }
    
}

/**
 * Result of a smart launch operation.
 */
data class LaunchResult(
    val success: Boolean,
    val method: String, // "icon_tap", "package_name", or "failed"
    val message: String
)
