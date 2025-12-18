package com.autoglm.phone.device

import android.accessibilityservice.AccessibilityService
import android.provider.Settings
import android.util.Base64
import android.util.Log

/**
 * Text input manager using ADB Keyboard.
 * Matches desktop GUI behavior from phone_agent/adb/input.py
 * 
 * Supports two modes:
 * 1. Manual mode: User manually switches to ADB Keyboard before running tasks
 * 2. Shizuku mode: Automatically switches IME using Shizuku (if available)
 */
class InputManager(private val service: AccessibilityService) {

    companion object {
        private const val TAG = "InputManager"
        private const val ADB_KEYBOARD_ID = "com.android.adbkeyboard/.AdbIME"
    }
    
    /**
     * Optional Shizuku manager for automatic IME switching.
     * Set by AutoGLMService after initialization.
     */
    var shizukuInputManager: ShizukuInputManager? = null
    
    /**
     * Check if ADB Keyboard is currently enabled.
     */
    fun isAdbKeyboardEnabled(): Boolean {
        return try {
            val currentIME = Settings.Secure.getString(
                service.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD
            )
            
            val enabled = currentIME == ADB_KEYBOARD_ID
            Log.d(TAG, "ADB Keyboard check: $enabled (current IME: $currentIME)")
            enabled
        } catch (e: Exception) {
            Log.e(TAG, "Error checking ADB Keyboard status", e)
            false
        }
    }

    /**
     * Input text using ADB Keyboard.
     * 
     * Assumes ADB Keyboard is already the active IME (switched at task start).
     * Simply sends broadcast to ADB Keyboard to input text.
     */
    suspend fun inputText(text: String): Boolean {
        Log.d(TAG, "=== Starting text input ===")
        Log.d(TAG, "Text to input: '$text' (${text.length} characters)")
        
        return try {
            // 1. Clear existing text (matching desktop GUI)
            Log.d(TAG, "Step 1: Clearing existing text...")
            clearText()
            kotlinx.coroutines.delay(500)
            
            // 2. Type new text (matching desktop GUI)
            Log.d(TAG, "Step 2: Typing text...")
            typeText(text)
            kotlinx.coroutines.delay(1000)
            
            Log.d(TAG, "✅ Text input commands completed")
            Log.d(TAG, "=== Text input finished ===")
            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error inputting text via ADB Keyboard", e)
            Log.e(TAG, "Exception details: ${e.stackTraceToString()}")
            false
        }
    }
    
    /**
     * Clear text in the currently focused input field.
     * Uses Intent broadcast instead of shell command (works from within app)
     */
    private fun clearText() {
        try {
            val intent = android.content.Intent("ADB_CLEAR_TEXT")
            service.sendBroadcast(intent)
            Log.d(TAG, "✅ Sent clear text broadcast via Intent")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to send clear text broadcast", e)
        }
    }
    
    /**
     * Type text into the currently focused input field.
     * Uses Intent broadcast instead of shell command (works from within app)
     */
    private fun typeText(text: String) {
        try {
            val base64Text = Base64.encodeToString(
                text.toByteArray(Charsets.UTF_8),
                Base64.NO_WRAP
            )
            
            val intent = android.content.Intent("ADB_INPUT_B64")
            intent.putExtra("msg", base64Text)
            service.sendBroadcast(intent)
            
            Log.d(TAG, "✅ Sent input broadcast via Intent")
            Log.d(TAG, "Original text: '$text'")
            Log.d(TAG, "Base64 encoded: $base64Text")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to send input broadcast", e)
        }
    }
}
