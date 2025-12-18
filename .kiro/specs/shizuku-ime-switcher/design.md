# Design Document - Shizuku IME Auto-Switcher

## Overview

This design implements automatic input method switching using Shizuku API. The system will integrate Shizuku to execute shell commands for querying and switching input methods, eliminating the need for manual IME switching by users.

## Architecture

### High-Level Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                        MainActivity                          │
│  ┌──────────────────────────────────────────────────────┐  │
│  │          Environment Check Module (Updated)           │  │
│  │  - Accessibility ✓                                    │  │
│  │  - Screenshot ✓                                       │  │
│  │  - Network ✓                                          │  │
│  │  - API ✓                                              │  │
│  │  - Shizuku (NEW) ✓                                    │  │
│  └──────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────┘
                              │
                              ↓
┌─────────────────────────────────────────────────────────────┐
│                      PhoneAgent                              │
│                   (Task Execution)                           │
└─────────────────────────────────────────────────────────────┘
                              │
                              ↓
┌─────────────────────────────────────────────────────────────┐
│                     ActionHandler                            │
│              (Handles Type actions)                          │
└─────────────────────────────────────────────────────────────┘
                              │
                              ↓
┌─────────────────────────────────────────────────────────────┐
│                    InputManager                              │
│  ┌──────────────────────────────────────────────────────┐  │
│  │  ShizukuInputManager (NEW)                           │  │
│  │  - switchToAdbKeyboard()                             │  │
│  │  - restoreOriginalIme()                              │  │
│  │  - inputText()                                       │  │
│  └──────────────────────────────────────────────────────┘  │
│  ┌──────────────────────────────────────────────────────┐  │
│  │  Existing InputManager (Fallback)                    │  │
│  │  - inputText() via clipboard                         │  │
│  └──────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────┘
                              │
                              ↓
┌─────────────────────────────────────────────────────────────┐
│                      Shizuku API                             │
│  - Shizuku.pingBinder()                                     │
│  - Shizuku.checkSelfPermission()                            │
│  - Shizuku.requestPermission()                              │
│  - Shizuku.newProcess()                                     │
└─────────────────────────────────────────────────────────────┘
```

## Components and Interfaces

### 1. ShizukuInputManager

**Purpose**: Manages IME switching using Shizuku API

**Location**: `app/src/main/java/com/autoglm/phone/device/ShizukuInputManager.kt`

**Key Methods**:

```kotlin
class ShizukuInputManager(private val context: Context) {
    
    // Shizuku status checks
    fun isShizukuAvailable(): Boolean
    fun hasShizukuPermission(): Boolean
    fun requestShizukuPermission()
    
    // IME operations
    suspend fun getCurrentIme(): String?
    suspend fun switchToAdbKeyboard(): Boolean
    suspend fun restoreOriginalIme(): Boolean
    suspend fun inputText(text: String): Boolean
    
    // Lifecycle
    fun registerListeners()
    fun unregisterListeners()
}
```

### 2. MainActivity Updates

**Purpose**: Add Shizuku status check to environment check module

**Location**: `app/src/main/java/com/autoglm/phone/ui/MainActivity.kt`

**New Methods**:

```kotlin
// Add to existing environment check section
private fun checkShizuku() {
    val shizukuManager = ShizukuInputManager(this)
    
    when {
        !shizukuManager.isShizukuAvailable() -> {
            updateShizukuStatus("❌ 未安装", R.color.holo_red_dark)
        }
        !shizukuManager.hasShizukuPermission() -> {
            updateShizukuStatus("⚠️ 未授权", R.color.holo_orange_dark)
        }
        else -> {
            updateShizukuStatus("✅ 已就绪", R.color.holo_green_dark)
        }
    }
}

private fun showShizukuHelpDialog() {
    // Show help based on current status
}
```

### 3. InputManager Integration

**Purpose**: Integrate ShizukuInputManager with existing InputManager

**Location**: `app/src/main/java/com/autoglm/phone/device/InputManager.kt`

**Updated Logic**:

```kotlin
class InputManager(private val service: AccessibilityService) {
    
    private var shizukuInputManager: ShizukuInputManager? = null
    
    fun setShizukuInputManager(manager: ShizukuInputManager) {
        this.shizukuInputManager = manager
    }
    
    suspend fun inputText(text: String): Boolean {
        // Try Shizuku first
        if (shizukuInputManager?.hasShizukuPermission() == true) {
            return shizukuInputManager!!.inputText(text)
        }
        
        // Fallback to existing method
        return inputTextViaClipboard(text)
    }
}
```

### 4. ActionHandler Updates

**Purpose**: Ensure Type actions use the updated InputManager

**Location**: `app/src/main/java/com/autoglm/phone/agent/ActionHandler.kt`

**No changes needed** - ActionHandler already uses InputManager, which will automatically use Shizuku when available.

## Data Models

### ShizukuStatus

```kotlin
enum class ShizukuStatus {
    NOT_INSTALLED,      // Shizuku app not installed
    NOT_RUNNING,        // Shizuku installed but not running
    PERMISSION_DENIED,  // Shizuku running but permission not granted
    READY               // Shizuku ready to use
}
```

### ImeState

```kotlin
data class ImeState(
    val originalImeId: String?,
    val currentImeId: String?,
    val isSwitched: Boolean
)
```

## Correctness Properties

*A property is a characteristic or behavior that should hold true across all valid executions of a system-essentially, a formal statement about what the system should do. Properties serve as the bridge between human-readable specifications and machine-verifiable correctness guarantees.*

### Property 1: Shizuku Status Detection

*For any* app state, when checking Shizuku status, the system should correctly identify whether Shizuku is installed, running, and has permission granted.

**Validates: Requirements 1.1, 1.3, 1.4**

### Property 2: IME Query Success

*For any* device with Shizuku permission, querying the current IME should return a valid IME ID or null if the query fails.

**Validates: Requirements 2.2, 2.3**

### Property 3: IME Switch Round Trip

*For any* original IME, after switching to ADB Keyboard and then restoring, the system should return to the original IME.

**Validates: Requirements 3.1, 3.3, 4.1, 4.3**

### Property 4: Fallback Behavior

*For any* task execution when Shizuku is not available, the system should use the existing clipboard-based input method without errors.

**Validates: Requirements 7.1, 7.4**

### Property 5: Permission Request Handling

*For any* state where Shizuku permission is not granted, requesting permission should trigger the system permission dialog.

**Validates: Requirements 1.3**

### Property 6: Error Logging

*For any* Shizuku operation failure, the system should log the error with sufficient detail for debugging.

**Validates: Requirements 8.1, 8.2, 8.5**

### Property 7: IME Switch Performance

*For any* IME switch operation, the execution time should not exceed 1 second.

**Validates: Requirements 9.1, 9.3**

### Property 8: State Cleanup

*For any* task completion (success or failure), the system should clear stored IME state from memory.

**Validates: Requirements 10.4**

## Error Handling

### Error Scenarios and Handling

| Error Scenario | Detection | Handling | User Feedback |
|---------------|-----------|----------|---------------|
| Shizuku not installed | `isShizukuAvailable()` returns false | Show help dialog with download link | "需要安装Shizuku" |
| Shizuku not running | `pingBinder()` throws exception | Show help dialog with activation steps | "请启动Shizuku服务" |
| Permission denied | `checkSelfPermission()` returns DENIED | Request permission | "请授予Shizuku权限" |
| Binder died | `OnBinderDeadListener` triggered | Update UI status, show restart prompt | "Shizuku服务已停止" |
| Command timeout | Process wait exceeds timeout | Log error, return failure | "操作超时" |
| IME switch failed | Exit code != 0 | Log error, try fallback | "切换输入法失败" |
| Query IME failed | Exception or null result | Log error, skip restoration | "查询输入法失败" |

### Retry Logic

```kotlin
suspend fun switchToAdbKeyboard(): Boolean {
    repeat(2) { attempt ->
        try {
            val result = executeImeSwitch()
            if (result) return true
            delay(500) // Wait before retry
        } catch (e: Exception) {
            Log.e(TAG, "Attempt ${attempt + 1} failed", e)
        }
    }
    return false
}
```

## Testing Strategy

### Unit Tests

1. **ShizukuInputManager Tests**
   - Test Shizuku status detection
   - Test permission checking
   - Test command execution (mocked)

2. **MainActivity Tests**
   - Test Shizuku status UI updates
   - Test help dialog display

### Integration Tests

1. **IME Switching Flow**
   - Test complete switch → input → restore flow
   - Test fallback when Shizuku unavailable

2. **Error Handling**
   - Test behavior when Shizuku dies
   - Test timeout handling

### Manual Testing

1. **Shizuku Setup**
   - Install Shizuku
   - Activate wireless debugging
   - Grant permission

2. **Task Execution**
   - Execute task with Type action
   - Verify automatic IME switching
   - Verify IME restoration

3. **Fallback Testing**
   - Disable Shizuku
   - Verify fallback to manual method

## Implementation Notes

### Dependencies

```kotlin
// build.gradle.kts
dependencies {
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
```

### Permissions

```xml
<!-- AndroidManifest.xml -->
<uses-permission android:name="moe.shizuku.manager.permission.API_V23" />
```

### Shell Commands

```kotlin
// Query current IME
arrayOf("settings", "get", "secure", "default_input_method")

// Switch to ADB Keyboard
arrayOf("ime", "set", "com.android.adbkeyboard/.AdbIME")

// Restore original IME
arrayOf("ime", "set", originalImeId)
```

### Lifecycle Management

```kotlin
// In MainActivity
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    shizukuInputManager.registerListeners()
}

override fun onDestroy() {
    super.onDestroy()
    shizukuInputManager.unregisterListeners()
}
```

## Security Considerations

1. **Command Validation**: Only execute predefined IME-related commands
2. **Permission Scope**: Shizuku permission is limited to shell user capabilities
3. **Data Storage**: IME IDs stored only in memory during task execution
4. **User Control**: Users can revoke Shizuku permission at any time

## Performance Considerations

1. **Async Execution**: All Shizuku operations run in coroutines
2. **Timeouts**: 500ms for queries, 1s for switches
3. **Caching**: Cache Shizuku status to avoid repeated checks
4. **Delays**: 500ms delay after IME switch for system to stabilize

## Backward Compatibility

- Existing clipboard-based input method remains as fallback
- No breaking changes to existing APIs
- Users without Shizuku can still use the app with manual IME switching

