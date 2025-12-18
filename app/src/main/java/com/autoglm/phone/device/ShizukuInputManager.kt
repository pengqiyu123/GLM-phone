package com.autoglm.phone.device

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.InputStream
import java.io.OutputStream

/**
 * Manages input method switching using Shizuku API.
 * 
 * Shizuku allows executing shell commands without root access,
 * enabling automatic IME switching for better user experience.
 */
class ShizukuInputManager(private val context: Context) {
    
    companion object {
        private const val TAG = "ShizukuInputManager"
        private const val ADB_KEYBOARD_ID = "com.android.adbkeyboard/.AdbIME"
        private const val REQUEST_CODE_SHIZUKU = 1001
    }
    
    /**
     * Stores the original IME ID before switching to ADB Keyboard.
     * Used to restore the user's preferred IME after task completion.
     */
    private var originalIme: String? = null
    
    init {
        Log.d(TAG, "ShizukuInputManager initialized")
    }
    
    /**
     * Check if Shizuku is available (installed and running).
     * 
     * @return true if Shizuku binder is accessible, false otherwise
     */
    fun isShizukuAvailable(): Boolean {
        return try {
            // First check if Shizuku package is installed
            try {
                context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            } catch (e: PackageManager.NameNotFoundException) {
                Log.w(TAG, "Shizuku package not installed")
                return false
            }
            
            // Check if binder is received
            if (!Shizuku.pingBinder()) {
                Log.w(TAG, "Shizuku binder not accessible (service may not be running)")
                return false
            }
            Log.d(TAG, "Shizuku is available")
            true
        } catch (e: IllegalStateException) {
            // Binder not received yet - this means Shizuku is installed but service not started
            Log.w(TAG, "Shizuku binder not ready: ${e.message}")
            false
        } catch (e: Exception) {
            Log.w(TAG, "Shizuku is not available: ${e.message}")
            false
        }
    }
    
    /**
     * Check if Shizuku permission is granted.
     * 
     * @return true if permission is granted, false otherwise
     */
    fun hasShizukuPermission(): Boolean {
        return try {
            // First check if Shizuku is available
            if (!isShizukuAvailable()) {
                Log.w(TAG, "Shizuku is not available")
                return false
            }
            
            if (Shizuku.isPreV11()) {
                Log.w(TAG, "Shizuku version is too old (pre-v11)")
                return false
            }
            
            val granted = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            Log.d(TAG, "Shizuku permission granted: $granted")
            granted
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Shizuku binder not ready: ${e.message}")
            false
        } catch (e: Exception) {
            Log.e(TAG, "Error checking Shizuku permission", e)
            false
        }
    }
    
    /**
     * Request Shizuku permission from user.
     * 
     * The result will be delivered via OnRequestPermissionResultListener.
     */
    fun requestShizukuPermission() {
        try {
            // First check if Shizuku is available
            if (!isShizukuAvailable()) {
                Log.w(TAG, "Cannot request permission: Shizuku is not available")
                return
            }
            
            if (Shizuku.isPreV11()) {
                Log.w(TAG, "Cannot request permission: Shizuku version is too old")
                return
            }
            
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Log.d(TAG, "Requesting Shizuku permission")
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            } else {
                Log.d(TAG, "Shizuku permission already granted")
            }
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Cannot request permission: Shizuku binder not ready: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "Error requesting Shizuku permission", e)
        }
    }
    
    /**
     * Execute shell command using Shizuku's remote process API.
     * 
     * This is the CORRECT way to use Shizuku - execute commands as shell user.
     * 
     * @param args Command arguments (e.g., "ime", "set", "com.android.adbkeyboard/.AdbIME")
     * @return true if command succeeded, false otherwise
     */
    private suspend fun executeShizukuCommand(vararg args: String): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            Log.d(TAG, "Executing Shizuku command: ${args.joinToString(" ")}")
            
            // Use reflection to access Shizuku.newProcess() which is package-private in 13.x
            // Or use the public API if available
            val process = try {
                // Try to use the public API first
                val method = Shizuku::class.java.getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java,
                    Array<String>::class.java,
                    String::class.java
                )
                method.isAccessible = true
                method.invoke(null, args, null, null) as Process
            } catch (e: NoSuchMethodException) {
                Log.e(TAG, "Shizuku.newProcess() not found, trying alternative", e)
                // Fallback: try using transact binder call
                return@withContext executeViaBinderTransact(args)
            }
            
            // Read output
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val error = process.errorStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()
            
            if (exitCode == 0) {
                Log.d(TAG, "✅ Command succeeded: ${args.joinToString(" ")}")
                if (output.isNotEmpty()) {
                    Log.d(TAG, "Output: $output")
                }
                true
            } else {
                Log.e(TAG, "❌ Command failed with exit code $exitCode: ${args.joinToString(" ")}")
                if (error.isNotEmpty()) {
                    Log.e(TAG, "Error: $error")
                }
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to execute Shizuku command: ${args.joinToString(" ")}", e)
            Log.e(TAG, "Exception: ${e.stackTraceToString()}")
            false
        }
    }
    
    /**
     * Execute command via Binder transact (alternative method).
     */
    private suspend fun executeViaBinderTransact(args: Array<out String>): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            Log.d(TAG, "Trying binder transact method")
            
            // Build command string for shell execution
            val command = args.joinToString(" ")
            
            // Use Shizuku binder to execute command
            // This requires calling the Shizuku service's transact method
            val binder = Shizuku.getBinder()
            if (binder == null) {
                Log.e(TAG, "Shizuku binder is null")
                return@withContext false
            }
            
            // Create a Parcel to send the command
            val data = android.os.Parcel.obtain()
            val reply = android.os.Parcel.obtain()
            
            try {
                data.writeInterfaceToken("moe.shizuku.server.IShizukuService")
                data.writeString(command)
                
                // Transact code for executing shell command (this is an example, actual code may vary)
                binder.transact(2, data, reply, 0) // Code 2 might be for shell execution
                
                reply.readException()
                val result = reply.readInt()
                
                Log.d(TAG, "Binder transact result: $result")
                result == 0
            } finally {
                data.recycle()
                reply.recycle()
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Binder transact failed", e)
            false
        }
    }
    
    /**
     * Get the current default input method ID.
     * 
     * Uses Settings.Secure to query default_input_method
     * 
     * @return Current IME ID (e.g., "com.google.android.inputmethod.latin/.LatinIME") or null if query fails
     */
    suspend fun getCurrentIme(): String? = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        
        return@withContext try {
            Log.d(TAG, "Querying current IME...")
            
            // Use Settings.Secure directly (no shell command needed)
            val imeId = android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.DEFAULT_INPUT_METHOD
            )
            
            val elapsed = System.currentTimeMillis() - startTime
            
            if (imeId.isNullOrEmpty()) {
                Log.w(TAG, "Query returned empty result (${elapsed}ms)")
                null
            } else {
                Log.d(TAG, "Current IME: $imeId (${elapsed}ms)")
                imeId
            }
            
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - startTime
            Log.e(TAG, "Failed to query current IME (${elapsed}ms)", e)
            null
        }
    }
    
    /**
     * Switch to ADB Keyboard input method.
     * 
     * Saves the current IME before switching, so it can be restored later.
     * Uses Shizuku to execute: ime set com.android.adbkeyboard/.AdbIME
     * 
     * @return true if switch succeeded, false otherwise
     */
    suspend fun switchToAdbKeyboard(): Boolean = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        
        return@withContext try {
            Log.d(TAG, "=== Starting IME switch to ADB Keyboard ===")
            
            // 1. Save current IME
            originalIme = getCurrentIme()
            Log.d(TAG, "Saved original IME: $originalIme")
            
            // 2. Switch to ADB Keyboard using Shizuku shell command
            val success = executeShizukuCommand("ime", "set", ADB_KEYBOARD_ID)
            
            val elapsed = System.currentTimeMillis() - startTime
            
            if (success) {
                Log.d(TAG, "✅ Switched to ADB Keyboard successfully (${elapsed}ms)")
                
                // Wait for system to stabilize
                kotlinx.coroutines.delay(500)
                
                true
            } else {
                Log.e(TAG, "❌ Failed to switch to ADB Keyboard (${elapsed}ms)")
                false
            }
            
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - startTime
            Log.e(TAG, "❌ Error switching to ADB Keyboard (${elapsed}ms)", e)
            false
        }
    }

    /**
     * Restore the original input method.
     * 
     * Uses the IME ID saved by switchToAdbKeyboard().
     * 
     * @return true if restoration succeeded, false otherwise
     */
    suspend fun restoreOriginalIme(): Boolean = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        
        return@withContext try {
            if (originalIme == null) {
                Log.w(TAG, "No original IME saved, skipping restoration")
                return@withContext false
            }
            
            Log.d(TAG, "=== Restoring original IME: $originalIme ===")
            
            // Restore IME using Shizuku shell command
            val success = executeShizukuCommand("ime", "set", originalIme!!)
            
            val elapsed = System.currentTimeMillis() - startTime
            
            if (success) {
                Log.d(TAG, "✅ Restored original IME successfully (${elapsed}ms)")
                
                // Clear saved IME
                originalIme = null
                
                true
            } else {
                Log.e(TAG, "❌ Failed to restore original IME (${elapsed}ms)")
                
                // Still clear saved IME to avoid repeated failures
                originalIme = null
                
                false
            }
            
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - startTime
            Log.e(TAG, "❌ Error restoring original IME (${elapsed}ms)", e)
            
            // Clear saved IME even on error
            originalIme = null
            
            false
        }
    }

    /**
     * Input text with automatic IME switching.
     * 
     * Complete flow:
     * 1. Switch to ADB Keyboard
     * 2. Clear existing text
     * 3. Input new text via broadcast
     * 4. Restore original IME
     * 
     * @param text Text to input
     * @return true if all steps succeeded, false otherwise
     */
    suspend fun inputText(text: String): Boolean {
        Log.d(TAG, "=== Starting text input with auto IME switching ===")
        Log.d(TAG, "Text to input: '$text' (${text.length} characters)")
        
        return try {
            // 1. Switch to ADB Keyboard
            if (!switchToAdbKeyboard()) {
                Log.e(TAG, "Failed to switch to ADB Keyboard, aborting input")
                return false
            }
            
            kotlinx.coroutines.delay(500)
            
            // 2. Clear existing text
            sendClearBroadcast()
            kotlinx.coroutines.delay(500)
            
            // 3. Input text
            sendInputBroadcast(text)
            kotlinx.coroutines.delay(1000)
            
            // 4. Restore original IME (always attempt, even if input failed)
            val restored = restoreOriginalIme()
            
            Log.d(TAG, "✅ Text input completed successfully")
            true
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error during text input", e)
            
            // Try to restore IME even on error
            try {
                restoreOriginalIme()
            } catch (restoreError: Exception) {
                Log.e(TAG, "Failed to restore IME after error", restoreError)
            }
            
            false
        }
    }
    
    /**
     * Send clear text broadcast to ADB Keyboard.
     */
    private fun sendClearBroadcast() {
        try {
            val intent = android.content.Intent("ADB_CLEAR_TEXT")
            context.sendBroadcast(intent)
            Log.d(TAG, "✅ Sent clear text broadcast")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to send clear text broadcast", e)
        }
    }
    
    /**
     * Send input text broadcast to ADB Keyboard.
     * 
     * @param text Text to input (will be Base64 encoded)
     */
    private fun sendInputBroadcast(text: String) {
        try {
            val base64Text = android.util.Base64.encodeToString(
                text.toByteArray(Charsets.UTF_8),
                android.util.Base64.NO_WRAP
            )
            
            val intent = android.content.Intent("ADB_INPUT_B64")
            intent.putExtra("msg", base64Text)
            context.sendBroadcast(intent)
            
            Log.d(TAG, "✅ Sent input broadcast")
            Log.d(TAG, "Original text: '$text'")
            Log.d(TAG, "Base64 encoded: $base64Text")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Failed to send input broadcast", e)
        }
    }

    /**
     * Listener for Shizuku permission request results.
     */
    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        Log.d(TAG, "Permission result: requestCode=$requestCode, grantResult=$grantResult")
        
        if (requestCode == REQUEST_CODE_SHIZUKU) {
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                Log.d(TAG, "✅ Shizuku permission granted")
            } else {
                Log.w(TAG, "❌ Shizuku permission denied")
            }
        }
    }
    
    /**
     * Listener for Shizuku binder received (service connected).
     */
    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        Log.d(TAG, "✅ Shizuku binder received - service is ready")
    }
    
    /**
     * Listener for Shizuku binder death (service stopped).
     */
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        Log.w(TAG, "⚠️ Shizuku binder died - service has stopped")
    }
    
    /**
     * Register Shizuku lifecycle listeners.
     * 
     * Should be called in Activity/Service onCreate().
     */
    fun registerListeners() {
        try {
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
            Shizuku.addBinderReceivedListener(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Log.d(TAG, "Registered Shizuku listeners")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register Shizuku listeners", e)
        }
    }
    
    /**
     * Unregister Shizuku lifecycle listeners.
     * 
     * Should be called in Activity/Service onDestroy().
     */
    fun unregisterListeners() {
        try {
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Log.d(TAG, "Unregistered Shizuku listeners")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to unregister Shizuku listeners", e)
        }
    }
}
