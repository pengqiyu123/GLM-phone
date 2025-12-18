package com.autoglm.phone.device

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Path
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Device control helper built on AccessibilityService.
 */
class DeviceController(private val service: AccessibilityService) {

    fun tap(x: Float, y: Float, durationMs: Long = 120L) {
        android.util.Log.d("DeviceController", "=== TAP START: ($x, $y) ===")
        
        try {
            val path = Path().apply { moveTo(x, y) }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
                .build()
            
            var completed = false
            var success = false
            
            val dispatched = service.dispatchGesture(gesture, object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    android.util.Log.d("DeviceController", "✅ Tap COMPLETED")
                    completed = true
                    success = true
                }
                
                override fun onCancelled(gestureDescription: GestureDescription?) {
                    android.util.Log.e("DeviceController", "❌ Tap CANCELLED")
                    completed = true
                    success = false
                }
            }, null)
            
            android.util.Log.d("DeviceController", "dispatchGesture returned: $dispatched")
            
            if (!dispatched) {
                android.util.Log.e("DeviceController", "❌ dispatchGesture FAILED immediately")
                return
            }
            
            // Wait for gesture to complete (max 2 seconds)
            val startTime = System.currentTimeMillis()
            while (!completed && System.currentTimeMillis() - startTime < 2000) {
                Thread.sleep(50)
            }
            
            if (!completed) {
                android.util.Log.e("DeviceController", "❌ Tap TIMEOUT after 2 seconds")
            } else if (success) {
                android.util.Log.d("DeviceController", "✅ Tap executed successfully")
            }
        } catch (e: Exception) {
            android.util.Log.e("DeviceController", "❌ Tap EXCEPTION: ${e.message}", e)
        }
        
        android.util.Log.d("DeviceController", "=== TAP END ===")
    }

    fun swipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long = 300L
    ) {
        android.util.Log.d("DeviceController", "Swipe from ($startX, $startY) to ($endX, $endY)")
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
            .build()
        
        var completed = false
        service.dispatchGesture(gesture, object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                android.util.Log.d("DeviceController", "Swipe completed")
                completed = true
            }
            
            override fun onCancelled(gestureDescription: GestureDescription?) {
                android.util.Log.e("DeviceController", "Swipe cancelled")
                completed = true
            }
        }, null)
        
        // Wait for gesture to complete (max 2 seconds)
        val startTime = System.currentTimeMillis()
        while (!completed && System.currentTimeMillis() - startTime < 2000) {
            Thread.sleep(50)
        }
    }

    fun back() {
        android.util.Log.d("DeviceController", "Back button")
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        Thread.sleep(500) // Wait for action to complete
    }

    fun home() {
        android.util.Log.d("DeviceController", "=== HOME START ===")
        try {
            val result = service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            android.util.Log.d("DeviceController", "performGlobalAction(HOME) returned: $result")
            if (result) {
                android.util.Log.d("DeviceController", "✅ HOME executed successfully")
            } else {
                android.util.Log.e("DeviceController", "❌ HOME FAILED")
            }
            Thread.sleep(500) // Wait for action to complete
        } catch (e: Exception) {
            android.util.Log.e("DeviceController", "❌ HOME EXCEPTION: ${e.message}", e)
        }
        android.util.Log.d("DeviceController", "=== HOME END ===")
    }

    fun recents() {
        android.util.Log.d("DeviceController", "Recents button")
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
        Thread.sleep(500) // Wait for action to complete
    }

    fun launchApp(packageName: String) {
        val pm: PackageManager = service.packageManager
        val intent = pm.getLaunchIntentForPackage(packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        service.startActivity(intent)
    }

    fun getCurrentAppPackage(): String? {
        // Best-effort: uses root of active window
        val root: AccessibilityNodeInfo = service.rootInActiveWindow ?: return null
        return root.packageName?.toString()
    }
    
    fun getRootInActiveWindow(): AccessibilityNodeInfo? {
        return service.rootInActiveWindow
    }
}

