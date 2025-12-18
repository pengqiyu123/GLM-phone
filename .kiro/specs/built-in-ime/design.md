# Design Document - Built-in Input Method Editor (IME)

## Overview

This design implements a custom InputMethodService within the AutoGLM application to replace the external ADB Keyboard dependency. The built-in IME provides programmatic text input capabilities while maintaining a seamless user experience through automatic input method switching.

### Key Design Goals

1. **Zero External Dependencies**: Eliminate the need for ADB Keyboard APK installation
2. **Automatic Switching**: Seamlessly switch between user's preferred IME and AutoGLM IME
3. **Invisible Operation**: Provide input functionality without displaying keyboard UI
4. **Backward Compatibility**: Support ADB Keyboard as a fallback option
5. **Security & Privacy**: Ensure the IME only operates during AutoGLM tasks

## Architecture

### Component Overview

```
┌─────────────────────────────────────────────────────────────┐
│                     AutoGLM Application                      │
├─────────────────────────────────────────────────────────────┤
│                                                               │
│  ┌──────────────┐         ┌──────────────────────────────┐  │
│  │  MainActivity │────────▶│  InputManager (Enhanced)     │  │
│  │              │         │  - inputText()               │  │
│  │  - startTask()│         │  - switchToBuiltInIME()      │  │
│  │  - stopTask() │         │  - restoreOriginalIME()      │  │
│  └──────────────┘         │  - isBuiltInIMEEnabled()     │  │
│                            └──────────────┬───────────────┘  │
│                                           │                   │
│                                           │ Communicates     │
│                                           │ via Broadcast    │
│                                           │ or Direct Call   │
│                                           ▼                   │
│  ┌────────────────────────────────────────────────────────┐  │
│  │  AutoGLMInputMethodService (NEW)                       │  │
│  │  extends InputMethodService                            │  │
│  │                                                          │  │
│  │  - onCreateInputView() → returns null (invisible)      │  │
│  │  - onStartInput()                                       │  │
│  │  - commitTextToApp(text: String)                       │  │
│  │  - getCurrentInputConnection()                          │  │
│  │  - validateInputConnection()                            │  │
│  └────────────────────────────────────────────────────────┘  │
│                                                               │
└───────────────────────────────────────────┬───────────────────┘
                                            │
                                            │ InputConnection API
                                            ▼
                                ┌───────────────────────┐
                                │   Target Application  │
                                │   (WeChat, Taobao,    │
                                │    etc.)              │
                                └───────────────────────┘
```

### IME Switching Flow

```
User Opens App (Normal IME Active)
         │
         ▼
User Inputs Task Description (Using Normal IME)
         │
         ▼
User Clicks "Start" Button
         │
         ▼
┌────────────────────────────────────────┐
│ 1. Save Current IME Identifier         │
│    currentIME = getCurrentIME()        │
└────────────────┬───────────────────────┘
                 │
                 ▼
┌────────────────────────────────────────┐
│ 2. Switch to Built-in IME              │
│    switchIME("com.autoglm.phone/.ime") │
└────────────────┬───────────────────────┘
                 │
                 ▼
┌────────────────────────────────────────┐
│ 3. Execute Task (Using Built-in IME)   │
│    - Type actions use Built-in IME     │
│    - Text committed via InputConnection│
└────────────────┬───────────────────────┘
                 │
                 ▼
Task Completes or Stops
         │
         ▼
┌────────────────────────────────────────┐
│ 4. Restore Original IME                │
│    switchIME(currentIME)               │
└────────────────────────────────────────┘
         │
         ▼
User Can Use Normal IME Again
```

## Components and Interfaces

### 1. AutoGLMInputMethodService

**Purpose**: Custom IME service that provides invisible keyboard functionality for programmatic text input.

**Key Methods**:

```kotlin
class AutoGLMInputMethodService : InputMethodService() {
    
    companion object {
        private const val ACTION_INPUT_TEXT = "com.autoglm.phone.ACTION_INPUT_TEXT"
        private const val EXTRA_TEXT = "text"
        
        // Static reference for direct communication
        @Volatile
        private var instance: AutoGLMInputMethodService? = null
        
        fun getInstance(): AutoGLMInputMethodService? = instance
    }
    
    private val broadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == ACTION_INPUT_TEXT) {
                val text = intent.getStringExtra(EXTRA_TEXT)
                if (text != null) {
                    commitTextToApp(text)
                }
            }
        }
    }
    
    override fun onCreate() {
        super.onCreate()
        instance = this
        registerReceiver(broadcastReceiver, IntentFilter(ACTION_INPUT_TEXT))
    }
    
    override fun onDestroy() {
        super.onDestroy()
        unregisterReceiver(broadcastReceiver)
        instance = null
    }
    
    override fun onCreateInputView(): View? {
        // Return null to create an invisible keyboard
        return null
    }
    
    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        Log.d(TAG, "Input started for: ${attribute?.packageName}")
    }
    
    /**
     * Commit text to the currently focused input field
     */
    fun commitTextToApp(text: String): Boolean {
        val ic = currentInputConnection
        if (ic == null) {
            Log.e(TAG, "No active input connection")
            return false
        }
        
        return try {
            ic.beginBatchEdit()
            ic.commitText(text, 1)
            ic.endBatchEdit()
            Log.d(TAG, "Text committed successfully: ${text.length} characters")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to commit text", e)
            false
        }
    }
    
    /**
     * Validate that input connection is active
     */
    fun validateInputConnection(): Boolean {
        return currentInputConnection != null
    }
}
```

### 2. Enhanced InputManager

**Purpose**: Manages text input operations and IME switching logic.

**Key Methods**:

```kotlin
class InputManager(private val service: AccessibilityService) {
    
    companion object {
        private const val BUILT_IN_IME_ID = "com.autoglm.phone/.ime.AutoGLMInputMethodService"
        private const val ADB_KEYBOARD_ID_PATTERN = "adbkeyboard"
    }
    
    private var savedIME: String? = null
    
    /**
     * Input text using the built-in IME or ADB Keyboard fallback
     */
    fun inputText(text: String): Boolean {
        Log.d(TAG, "Attempting to input text: $text")
        
        // Try built-in IME first
        if (isBuiltInIMEEnabled()) {
            return inputViaBuiltInIME(text)
        }
        
        // Fallback to ADB Keyboard if available
        if (isAdbKeyboardEnabled()) {
            return inputViaADBKeyboard(text)
        }
        
        Log.e(TAG, "No input method available")
        return false
    }
    
    /**
     * Input text via built-in IME
     */
    private fun inputViaBuiltInIME(text: String): Boolean {
        val imeService = AutoGLMInputMethodService.getInstance()
        
        if (imeService == null) {
            Log.e(TAG, "Built-in IME service not available")
            return false
        }
        
        if (!imeService.validateInputConnection()) {
            Log.e(TAG, "No active input connection")
            return false
        }
        
        return imeService.commitTextToApp(text)
    }
    
    /**
     * Input text via ADB Keyboard (fallback)
     */
    private fun inputViaADBKeyboard(text: String): Boolean {
        return try {
            val base64Text = Base64.encodeToString(
                text.toByteArray(Charsets.UTF_8),
                Base64.NO_WRAP
            )
            
            val command = "am broadcast -a ADB_INPUT_B64 --es msg $base64Text"
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val exitCode = process.waitFor()
            
            exitCode == 0
        } catch (e: Exception) {
            Log.e(TAG, "ADB Keyboard input failed", e)
            false
        }
    }
    
    /**
     * Switch to built-in IME and save current IME
     */
    fun switchToBuiltInIME(): Boolean {
        try {
            // Save current IME
            savedIME = Settings.Secure.getString(
                service.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD
            )
            
            Log.d(TAG, "Saved current IME: $savedIME")
            
            // Switch to built-in IME
            Settings.Secure.putString(
                service.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD,
                BUILT_IN_IME_ID
            )
            
            Log.d(TAG, "Switched to built-in IME")
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to switch to built-in IME", e)
            return false
        }
    }
    
    /**
     * Restore the original IME
     */
    fun restoreOriginalIME(): Boolean {
        if (savedIME == null) {
            Log.w(TAG, "No saved IME to restore")
            return false
        }
        
        return try {
            Settings.Secure.putString(
                service.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD,
                savedIME
            )
            
            Log.d(TAG, "Restored original IME: $savedIME")
            savedIME = null
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to restore original IME", e)
            false
        }
    }
    
    /**
     * Check if built-in IME is enabled
     */
    fun isBuiltInIMEEnabled(): Boolean {
        return try {
            val enabledIMEs = Settings.Secure.getString(
                service.contentResolver,
                Settings.Secure.ENABLED_INPUT_METHODS
            )
            
            enabledIMEs?.contains(BUILT_IN_IME_ID) == true
        } catch (e: Exception) {
            Log.e(TAG, "Error checking built-in IME status", e)
            false
        }
    }
    
    /**
     * Check if ADB Keyboard is enabled (fallback)
     */
    fun isAdbKeyboardEnabled(): Boolean {
        return try {
            val currentIME = Settings.Secure.getString(
                service.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD
            )
            
            currentIME?.lowercase()?.contains(ADB_KEYBOARD_ID_PATTERN) == true
        } catch (e: Exception) {
            Log.e(TAG, "Error checking ADB Keyboard status", e)
            false
        }
    }
}
```

### 3. MainActivity Integration

**Purpose**: Integrate IME switching into task lifecycle.

**Key Changes**:

```kotlin
class MainActivity : AppCompatActivity() {
    
    private fun startTask() {
        val service = AutoGLMService.instance
        if (service == null) {
            showAccessibilityError()
            return
        }
        
        // Check if built-in IME is enabled
        if (!service.inputManager.isBuiltInIMEEnabled()) {
            showBuiltInIMENotEnabledDialog()
            return
        }
        
        // Switch to built-in IME
        if (!service.inputManager.switchToBuiltInIME()) {
            appendLog("❌ Failed to switch to built-in IME")
            return
        }
        
        appendLog("✅ Switched to built-in IME")
        
        // Start task execution
        taskJob = activityScope.launch {
            try {
                // ... existing task execution code ...
            } finally {
                // Restore original IME
                service.inputManager.restoreOriginalIME()
                appendLog("✅ Restored original IME")
            }
        }
    }
    
    private fun stopTask() {
        taskJob?.cancel()
        
        // Restore original IME
        val service = AutoGLMService.instance
        service?.inputManager?.restoreOriginalIME()
        
        appendLog("⏹️ Task stopped, IME restored")
    }
    
    private fun showBuiltInIMENotEnabledDialog() {
        AlertDialog.Builder(this)
            .setTitle("需要启用 AutoGLM 输入法")
            .setMessage("请在系统设置中启用 AutoGLM 输入法。\n\n操作步骤：\n\n1. 打开系统设置\n2. 进入 系统 → 语言和输入法 → 虚拟键盘\n3. 点击 管理键盘\n4. 启用 AutoGLM IME\n\n注意：AutoGLM IME 是隐形键盘，任务执行时会自动切换。")
            .setPositiveButton("去设置") { _, _ ->
                try {
                    val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
                    startActivity(intent)
                } catch (e: Exception) {
                    Toast.makeText(this, "无法打开输入法设置", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
```

## Data Models

### IME Configuration

```xml
<!-- res/xml/input_method.xml -->
<input-method xmlns:android="http://schemas.android.com/apk/res/android"
    android:settingsActivity="com.autoglm.phone.ui.MainActivity"
    android:supportsSwitchingToNextInputMethod="true" />
```

### AndroidManifest.xml Configuration

```xml
<service
    android:name=".ime.AutoGLMInputMethodService"
    android:label="AutoGLM IME"
    android:permission="android.permission.BIND_INPUT_METHOD"
    android:exported="true">
    <intent-filter>
        <action android:name="android.view.InputMethod" />
    </intent-filter>
    <meta-data
        android:name="android.view.im"
        android:resource="@xml/input_method" />
</service>
```

### Permissions Required

```xml
<!-- For IME switching (requires ADB grant or system signature) -->
<uses-permission android:name="android.permission.WRITE_SECURE_SETTINGS" 
    tools:ignore="ProtectedPermissions" />
```

**Note**: `WRITE_SECURE_SETTINGS` permission must be granted via ADB:
```bash
adb shell pm grant com.autoglm.phone android.permission.WRITE_SECURE_SETTINGS
```

## Correctness Properties

*A property is a characteristic or behavior that should hold true across all valid executions of a system-essentially, a formal statement about what the system should do. Properties serve as the bridge between human-readable specifications and machine-verifiable correctness guarantees.*

### Property 1: IME Switching Enables Programmatic Control

*For any* enabled built-in IME, the system should allow programmatic switching to that IME.

**Validates: Requirements 1.4**

### Property 2: Text Commitment Success

*For any* text string, when the InputManager calls inputText() with an active input connection, the Built-in IME should successfully commit the text.

**Validates: Requirements 2.1, 2.2**

### Property 3: Text Input Return Status Matches Result

*For any* text input operation, if commitText() succeeds, the Built-in IME should return success status to the InputManager.

**Validates: Requirements 2.5**

### Property 4: Task Start Triggers IME Switch

*For any* task start event, the AutoGLM App should programmatically switch to the Built-in IME.

**Validates: Requirements 3.2**

### Property 5: Type Actions Use Built-in IME

*For any* Type action during task execution, the system should use the Built-in IME for text input.

**Validates: Requirements 3.3**

### Property 6: Task Completion Restores Original IME (Round Trip)

*For any* task, starting and then completing should restore the original system input method.

**Validates: Requirements 3.4**

### Property 7: Input Connection Validation Before Commit

*For any* text input request received by the Built-in IME, the IME should validate the input connection is active before attempting to commit text.

**Validates: Requirements 4.2**

### Property 8: Active Connection Triggers commitText

*For any* active input connection and text input request, the Built-in IME should call commitText() with the provided text.

**Validates: Requirements 4.3**

### Property 9: Success Return on Successful Commit

*For any* successful commitText() operation, the Built-in IME should return success to the caller.

**Validates: Requirements 4.4**

### Property 10: IME Restoration Within Time Limit

*For any* task completion, the system should restore the preferred input method within 1 second.

**Validates: Requirements 5.4**

### Property 11: Error Logging on IME Operation Failure

*For any* IME operation failure, the system should log detailed error information including error codes and stack traces.

**Validates: Requirements 8.1**

### Property 12: Log Content on Text Input Failure

*For any* text input failure, the system should include the text length and first/last characters in logs.

**Validates: Requirements 8.4**

### Property 13: Source Validation for Input Requests

*For any* input request received by the Built-in IME, the IME should only process requests from the AutoGLM application.

**Validates: Requirements 9.1**

### Property 14: No Interception When Idle

*For any* time period when the Built-in IME is not actively executing a task, the IME should not intercept or log any user input.

**Validates: Requirements 9.3**

### Property 15: No External Communication

*For any* text processed by the Built-in IME, the IME should not store or transmit the text to any external service.

**Validates: Requirements 9.4**

### Property 16: Text Input Performance

*For any* text input through the Built-in IME, the operation should complete within 500 milliseconds.

**Validates: Requirements 10.1**

### Property 17: Sequential Input Independence

*For any* sequence of multiple text inputs, each input should be processed independently without interference.

**Validates: Requirements 10.2**

### Property 18: IME Switch Performance

*For any* IME switching operation, the switch should complete within 1 second.

**Validates: Requirements 10.4**

## Error Handling

### IME Not Enabled

**Scenario**: User attempts to start a task but built-in IME is not enabled.

**Handling**:
1. Detect IME status before task start
2. Display dialog with setup instructions
3. Provide button to open system input method settings
4. Block task execution until IME is enabled

### Input Connection Unavailable

**Scenario**: IME attempts to commit text but no input field is focused.

**Handling**:
1. Validate input connection before commit
2. Return error status to InputManager
3. Log error with current app context
4. Allow task to retry or fail gracefully

### IME Switching Failure

**Scenario**: System fails to switch to built-in IME.

**Handling**:
1. Catch SecurityException or other exceptions
2. Log detailed error information
3. Check if WRITE_SECURE_SETTINGS permission is granted
4. Display error message to user with permission instructions
5. Fallback to ADB Keyboard if available

### Permission Not Granted

**Scenario**: WRITE_SECURE_SETTINGS permission not granted.

**Handling**:
1. Detect permission status on app start
2. Display instructions for granting permission via ADB
3. Provide command for user to copy: `adb shell pm grant com.autoglm.phone android.permission.WRITE_SECURE_SETTINGS`
4. Disable IME switching features until permission is granted

## Testing Strategy

### Unit Tests

**InputManager Tests**:
- Test `isBuiltInIMEEnabled()` with various IME configurations
- Test `switchToBuiltInIME()` and `restoreOriginalIME()` round trip
- Test fallback to ADB Keyboard when built-in IME unavailable
- Test error handling for permission denied scenarios

**AutoGLMInputMethodService Tests**:
- Test `commitTextToApp()` with various text inputs
- Test `validateInputConnection()` with null and active connections
- Test broadcast receiver for text input commands
- Test error handling for commit failures

### Property-Based Tests

**Property 1: IME Switching Round Trip**
- Generate random IME identifiers
- Switch to built-in IME and back
- Verify original IME is restored

**Property 2: Text Commitment Success**
- Generate random text strings (including Unicode, emoji, Chinese)
- Commit text via IME
- Verify text appears in target input field

**Property 3: Sequential Input Independence**
- Generate sequence of random text inputs
- Process each input
- Verify no interference between inputs

**Property 4: Performance Constraints**
- Generate random text inputs
- Measure input time
- Verify completion within 500ms

**Property 5: IME Switch Performance**
- Perform random IME switches
- Measure switch time
- Verify completion within 1 second

### Integration Tests

**End-to-End Task Execution**:
1. Start with user's preferred IME
2. Start a task
3. Verify switch to built-in IME
4. Execute Type actions
5. Verify text input in target app
6. Complete task
7. Verify restoration of original IME

**Environment Check Integration**:
1. Run environment check
2. Verify built-in IME status detection
3. Test help dialog display
4. Test navigation to system settings

### Manual Testing Scenarios

1. **First-time Setup**: Install app, enable IME, run first task
2. **IME Switching**: Verify seamless switching during task execution
3. **User Input**: Verify user can input task description with normal IME
4. **Task Interruption**: Stop task mid-execution, verify IME restoration
5. **Multiple Tasks**: Run multiple tasks in sequence, verify IME handling
6. **Fallback**: Disable built-in IME, verify ADB Keyboard fallback

## Migration Strategy

### Phase 1: Implementation (Week 1-2)

1. Implement `AutoGLMInputMethodService`
2. Enhance `InputManager` with IME switching
3. Update `MainActivity` task lifecycle
4. Add environment check for built-in IME
5. Update documentation

### Phase 2: Testing (Week 3)

1. Unit tests for all components
2. Property-based tests for core functionality
3. Integration tests for end-to-end flows
4. Manual testing on various devices

### Phase 3: Rollout (Week 4)

1. Release as beta version
2. Provide migration guide for existing users
3. Keep ADB Keyboard support as fallback
4. Gather user feedback
5. Fix issues and iterate

### Phase 4: Deprecation (Week 5+)

1. Monitor adoption of built-in IME
2. Gradually deprecate ADB Keyboard documentation
3. Eventually remove ADB Keyboard fallback (optional)

## Security Considerations

### Input Validation

- Validate all text input requests come from AutoGLM app
- Reject input requests when not actively executing a task
- Log security warnings for unauthorized access attempts

### Privacy Protection

- Do not log sensitive text content (only length and metadata)
- Do not store text in persistent storage
- Do not transmit text to external services
- Clear any temporary buffers after use

### Permission Management

- Request only necessary permissions
- Provide clear explanation for WRITE_SECURE_SETTINGS permission
- Handle permission denial gracefully
- Offer alternative solutions if permission cannot be granted

## Performance Optimization

### IME Switching

- Cache current IME identifier to avoid repeated queries
- Use asynchronous switching to avoid blocking UI
- Implement timeout for switch operations (1 second)

### Text Input

- Use batch editing for multiple character inputs
- Minimize InputConnection queries
- Implement retry logic with exponential backoff
- Set reasonable timeout for commit operations (500ms)

### Memory Management

- Use weak references for IME service instance
- Unregister broadcast receivers properly
- Clear saved IME identifier after restoration
- Avoid memory leaks in long-running service

## Future Enhancements

1. **Voice Input Support**: Extend IME to support voice-to-text input
2. **Multi-language Support**: Optimize for various language inputs
3. **Gesture Support**: Add support for gesture-based input
4. **Accessibility**: Improve accessibility features for IME
5. **Performance Monitoring**: Add telemetry for IME performance metrics
