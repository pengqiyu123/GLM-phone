# Design Document

## Overview

The Android Phone Agent is a native Android application that migrates the Open-AutoGLM Python project to a fully standalone mobile solution. The system uses Accessibility Services to control the device without requiring root access or PC connection, enabling AI-powered phone automation directly on the device.

### Key Design Principles

1. **Logical Equivalence**: Maintain the same agent logic and behavior as the Python implementation
2. **Standalone Operation**: No dependency on external PC or ADB connection
3. **Asynchronous Architecture**: Use Kotlin Coroutines for non-blocking operations
4. **Error Resilience**: Graceful error handling at every layer
5. **User Control**: Clear feedback and control mechanisms for task execution

### Technology Stack

- **Language**: Kotlin
- **UI**: Traditional Android Views (activity_main.xml)
- **Device Control**: Accessibility Service API
- **Networking**: Retrofit + OkHttp
- **JSON**: Gson
- **Async**: Kotlin Coroutines + Flow
- **Storage**: SharedPreferences
- **Minimum SDK**: API 24 (Android 7.0)

## Architecture

The system follows a layered architecture with clear separation of concerns:

```
┌─────────────────────────────────────────────────┐
│              UI Layer (MainActivity)             │
│  - Configuration input                           │
│  - Task control (start/stop)                     │
│  - Log display                                   │
└─────────────────────────────────────────────────┘
                      ↓
┌─────────────────────────────────────────────────┐
│           Agent Layer (PhoneAgent)               │
│  - Step execution loop                           │
│  - Context management                            │
│  - Coordination between components               │
│  - Log broadcasting                              │
└─────────────────────────────────────────────────┘
         ↓                                    ↓
         ↓                          ┌─────────────────┐
         ↓                          │ Floating Window │
         ↓                          │  - Overlay UI   │
         ↓                          │  - Log display  │
         ↓                          │  - Draggable    │
         ↓                          │  - Expandable   │
         ↓                          └─────────────────┘
         ↓
         ┌──────────────────┬──────────────────┐
         ↓                  ↓                  ↓
┌─────────────────┐ ┌─────────────────┐ ┌─────────────────┐
│  Model Client   │ │ Action Handler  │ │Screenshot Mgr   │
│  - API calls    │ │ - Parse actions │ │ - Capture screen│
│  - Streaming    │ │ - Execute       │ │ - Base64 encode │
│  - Retry logic  │ │ - Coordinate    │ └─────────────────┘
└─────────────────┘ │   conversion    │
                    └─────────────────┘
                             ↓
                    ┌─────────────────┐
                    │Device Controller│
                    │ - Tap/Swipe     │
                    │ - Back/Home     │
                    │ - Launch app    │
                    └─────────────────┘
                             ↓
                    ┌─────────────────┐
                    │ Input Manager   │
                    │ - Text input    │
                    │ - Paste         │
                    └─────────────────┘
                             ↓
                    ┌─────────────────┐
                    │Accessibility    │
                    │   Service       │
                    │ (AutoGLMService)│
                    └─────────────────┘
```

### Component Responsibilities

**UI Layer (MainActivity)**
- Manages user interface and input
- Displays configuration fields
- Controls task execution lifecycle
- Shows real-time logs

**Agent Layer (PhoneAgent)**
- Orchestrates the agent execution loop
- Manages conversation context
- Coordinates between model, actions, and device
- Implements step-by-step execution logic

**Model Client**
- Communicates with AI model APIs
- Handles authentication and headers
- Parses responses into thinking/action
- Implements retry logic with exponential backoff

**Action Handler**
- Parses action dictionaries from model responses
- Validates action parameters
- Delegates to appropriate device controllers
- Converts relative coordinates to absolute pixels

**Floating Window**
- Displays system overlay window using WindowManager
- Shows real-time agent logs with semi-transparent background
- Supports drag-and-drop repositioning
- Handles expand/collapse interactions
- Manages overlay permission requests
- Auto-hides when task completes

**Device Controller**
- Executes gestures via Accessibility Service
- Manages system actions (back, home, recents)
- Launches applications
- Queries current app information

**Screenshot Manager**
- Captures screen content
- Handles API version differences (API 33+ vs 24-32)
- Converts bitmaps to base64

**Input Manager**
- Handles text input via clipboard
- Manages keyboard interactions

**Accessibility Service (AutoGLMService)**
- Provides system-level access
- Singleton instance for global access
- Initializes device control components

## Components and Interfaces

### PhoneAgent

```kotlin
class PhoneAgent(
    private val modelClient: ModelClient,
    private val screenshotManager: ScreenshotManager,
    private val deviceController: DeviceController,
    private val actionHandler: ActionHandler,
    private val agentConfig: AgentConfig = AgentConfig()
)

suspend fun step(userPrompt: String? = null): StepResult
fun reset()
```

**Responsibilities:**
- Execute single agent step
- Manage conversation context
- Coordinate screenshot, model call, and action execution
- Track step count and enforce max steps limit

### ModelClient

```kotlin
class ModelClient(
    private val config: ModelConfig,
    private val api: ModelApi
)

suspend fun request(messages: List<ChatMessage>): ModelResponse
suspend fun requestStream(messages: List<ChatMessage>): Flow<ModelChunk>
```

**Responsibilities:**
- Send HTTP requests to AI model API
- Parse JSON responses
- Handle authentication
- Implement retry logic
- Support streaming responses

### ActionHandler

```kotlin
class ActionHandler(
    private val deviceController: DeviceController,
    private val inputManager: InputManager
)

fun execute(action: Action, screenWidth: Int, screenHeight: Int): ActionResult
```

**Responsibilities:**
- Parse action type and parameters
- Validate action data
- Convert coordinates
- Execute actions via device controller
- Return execution results

### DeviceController

```kotlin
class DeviceController(private val service: AccessibilityService)

fun tap(x: Float, y: Float, durationMs: Long = 120L)
fun swipe(startX: Float, startY: Float, endX: Float, endY: Float, durationMs: Long = 300L)
fun back()
fun home()
fun recents()
fun launchApp(packageName: String)
fun getCurrentAppPackage(): String?
```

**Responsibilities:**
- Execute gestures using GestureDescription
- Perform global actions
- Launch applications
- Query system state

### ScreenshotManager

```kotlin
class ScreenshotManager(private val service: AccessibilityService)

fun capture(): CaptureResult?
```

**Responsibilities:**
- Capture screenshots using appropriate API
- Handle API version differences
- Return bitmap with dimensions

### InputManager

```kotlin
class InputManager(private val service: AccessibilityService)

fun inputText(node: AccessibilityNodeInfo?, text: String)
fun pasteText(text: String)
```

**Responsibilities:**
- Input text via ACTION_SET_TEXT
- Fallback to clipboard paste
- Manage clipboard operations

### FloatingWindowManager

```kotlin
class FloatingWindowManager(private val context: Context)

fun show()
fun hide()
fun updateLog(message: String)
fun isShowing(): Boolean
fun requestOverlayPermission(activity: Activity)
fun hasOverlayPermission(): Boolean
```

**Responsibilities:**
- Create and manage system overlay window using WindowManager
- Display semi-transparent floating window (50% alpha)
- Handle window positioning and dragging
- Update log content in real-time
- Manage expand/collapse states
- Request and check SYSTEM_ALERT_WINDOW permission
- Auto-dismiss when task completes

## Data Models

### Core Data Classes

```kotlin
// Agent Configuration
data class AgentConfig(
    val maxSteps: Int = 50,
    val lang: String = "cn"
)

// Model Configuration
data class ModelConfig(
    val baseUrl: String,
    val model: String,
    val apiKey: String,
    val temperature: Double = 0.0,
    val maxTokens: Int = 1024
)

// Step Result
data class StepResult(
    val success: Boolean,
    val finished: Boolean,
    val action: Action? = null,
    val thinking: String = "",
    val message: String? = null
)

// Action
data class Action(
    val type: String,
    val payload: Map<String, Any?> = emptyMap()
)

// Action Result
data class ActionResult(
    val success: Boolean,
    val shouldFinish: Boolean = false,
    val message: String? = null
)

// Model Response
data class ModelResponse(
    val thinking: String,
    val action: String,
    val rawContent: String
)

// Chat Message
data class ChatMessage(
    val role: String,
    val content: List<MessageContent>
)

data class MessageContent(
    val type: String = "text",
    val text: String? = null,
    val image_url: ImageUrl? = null
)

// Screenshot Result
data class CaptureResult(
    val bitmap: Bitmap?,
    val width: Int,
    val height: Int
)
```

### Message Format

Messages follow the OpenAI chat completion format:

```json
{
  "role": "system|user|assistant",
  "content": [
    {
      "type": "text",
      "text": "message content"
    },
    {
      "type": "image_url",
      "image_url": {
        "url": "data:image/png;base64,..."
      }
    }
  ]
}
```

### Action Format

Actions parsed from model responses follow this structure:

```kotlin
// Tap action
Action(
    type = "tap",
    payload = mapOf(
        "x" to 500.0,
        "y" to 800.0
    )
)

// Swipe action
Action(
    type = "swipe",
    payload = mapOf(
        "sx" to 500.0,
        "sy" to 1000.0,
        "ex" to 500.0,
        "ey" to 500.0
    )
)

// Text input action
Action(
    type = "text",
    payload = mapOf(
        "text" to "Hello World"
    )
)

// Launch app action
Action(
    type = "launch",
    payload = mapOf(
        "app" to "com.tencent.mm"
    )
)

// Finish action
Action(
    type = "finish",
    payload = mapOf(
        "message" to "Task completed"
    )
)
```


## Correctness Properties

*A property is a characteristic or behavior that should hold true across all valid executions of a system-essentially, a formal statement about what the system should do. Properties serve as the bridge between human-readable specifications and machine-verifiable correctness guarantees.*

### Property 1: Screenshot capture completeness
*For any* agent step execution, capturing a screenshot should return a non-null CaptureResult with valid width and height dimensions.
**Validates: Requirements 1.1**

### Property 2: Package name retrieval
*For any* screenshot capture operation, the system should successfully obtain the current foreground application package name (non-null and non-empty string).
**Validates: Requirements 1.2**

### Property 3: Base64 encoding validity
*For any* valid bitmap, encoding it to base64 should produce a valid base64 string that can be decoded back to a bitmap.
**Validates: Requirements 1.3**

### Property 4: Model request includes context
*For any* model API call, the request should contain the conversation context messages and the current screenshot in base64 format.
**Validates: Requirements 2.1**

### Property 5: Authentication header presence
*For any* HTTP request to the model API, the request headers should include an Authorization header with the Bearer token format.
**Validates: Requirements 2.2**

### Property 6: Response parsing structure
*For any* valid model response, parsing should extract both thinking and action components successfully.
**Validates: Requirements 2.3**

### Property 7: Retry with exponential backoff
*For any* failed API call, the system should retry up to 3 times with exponentially increasing delays between attempts.
**Validates: Requirements 2.4**

### Property 8: Action execution dispatch
*For any* valid action type (tap, swipe, text, back, home, launch, long press, double tap), the Action Handler should successfully dispatch the action to the appropriate controller.
**Validates: Requirements 3.1, 3.2, 3.3, 3.4, 3.5, 3.6, 3.7, 3.8**

### Property 9: Context growth on step execution
*For any* agent step execution, the conversation context size should increase by at least one message.
**Validates: Requirements 4.2**

### Property 10: Action execution and continuation
*For any* non-finish action received from the model, the agent should execute the action and prepare for the next step.
**Validates: Requirements 4.3**

### Property 11: Context update after step
*For any* completed step, the model response should be added to the conversation context.
**Validates: Requirements 4.6**

### Property 12: Configuration persistence
*For any* configuration save operation, the settings should be retrievable from SharedPreferences after saving.
**Validates: Requirements 5.2**

### Property 13: Configuration loading
*For any* task start operation, the system should load configuration from SharedPreferences before initializing the model client.
**Validates: Requirements 5.3**

### Property 14: Unparseable action handling
*For any* model response that cannot be parsed into a valid action, the system should treat it as a finish action with the raw content as the message.
**Validates: Requirements 7.2**

### Property 15: Message format equivalence
*For any* message construction, the format should match the Python implementation's message structure (role, content array with type and text/image_url).
**Validates: Requirements 9.1**

### Property 16: Action type support completeness
*For any* action type supported in the Python implementation, the Android Action Handler should have a corresponding handler method.
**Validates: Requirements 9.2**

### Property 17: Context structure equivalence
*For any* conversation context, the structure should match the Python implementation (list of message dictionaries with role and content).
**Validates: Requirements 9.3**

### Property 18: Coordinate conversion formula
*For any* relative coordinates (0-1000 range) and screen dimensions, the conversion to absolute pixels should use the formula: absolute = (relative / 1000) * screenDimension.
**Validates: Requirements 9.4**

### Property 19: Confirmation prompt for sensitive actions
*For any* action containing a confirmation message field, the Action Handler should invoke the confirmation callback before executing.
**Validates: Requirements 11.1**

### Property 20: Takeover pause and notification
*For any* takeover action, the Action Handler should pause execution and invoke the takeover callback with the message.
**Validates: Requirements 12.1**

### Property 21: Floating window visibility on task start
*For any* task start operation with overlay permission granted, the floating window should become visible and display on top of all applications.
**Validates: Requirements 13.3, 13.5**

### Property 22: Floating window transparency
*For any* displayed floating window, the background alpha value should be set to 0.5 (50% transparency).
**Validates: Requirements 13.4**

### Property 23: Floating window log updates
*For any* agent log message, the floating window should update its display to show the new log entry in real-time.
**Validates: Requirements 13.4**

### Property 24: Floating window auto-dismiss
*For any* task completion or stop event, the floating window should automatically hide itself.
**Validates: Requirements 13.8**

### Property 25: Overlay permission check on startup
*For any* application startup, the system should check if SYSTEM_ALERT_WINDOW permission is granted and prompt the user if not.
**Validates: Requirements 13.1, 13.2**

### Property 26: Floating window requires permission
*For any* task start operation, the floating window should only be displayed if SYSTEM_ALERT_WINDOW permission is granted.
**Validates: Requirements 13.3**

## Error Handling

### Network Errors
- **Retry Logic**: Implement exponential backoff for transient failures
- **Timeout Handling**: Set appropriate timeouts for API calls (60 seconds)
- **Error Messages**: Provide clear, actionable error messages to users
- **Offline Detection**: Check network connectivity before making requests

### Action Parsing Errors
- **Fallback Strategy**: Treat unparseable responses as finish actions
- **Logging**: Log parsing errors for debugging
- **User Feedback**: Display the raw response to help users understand what happened

### Action Execution Errors
- **Graceful Degradation**: Continue to next step even if action fails
- **Error Reporting**: Return ActionResult with success=false and descriptive message
- **Accessibility Service Check**: Verify service is enabled before attempting actions

### Screenshot Capture Errors
- **API Version Handling**: Use appropriate API based on Android version
- **Permission Check**: Verify screenshot permissions are granted
- **Null Handling**: Handle null results gracefully

### Configuration Errors
- **Validation**: Validate required fields before starting tasks
- **Default Values**: Provide sensible defaults for optional fields
- **User Guidance**: Show clear error messages for missing configuration

### Floating Window Errors
- **Permission Denial**: Handle cases where user denies overlay permission
- **Window Manager Errors**: Catch and log WindowManager exceptions
- **Memory Management**: Properly clean up window resources on hide
- **Touch Event Conflicts**: Ensure floating window doesn't interfere with agent gestures

## Testing Strategy

### Unit Testing Framework
- **Framework**: JUnit 4 for Android
- **Mocking**: Mockito for mocking dependencies
- **Coroutines Testing**: kotlinx-coroutines-test for testing suspend functions

### Unit Tests

Unit tests will cover specific examples and edge cases:

**PhoneAgent Tests**
- Test step execution with mocked dependencies
- Test context initialization
- Test max steps termination
- Test finish action termination

**ModelClient Tests**
- Test request formatting
- Test response parsing
- Test authentication header inclusion
- Test error handling

**ActionHandler Tests**
- Test each action type execution
- Test coordinate conversion
- Test error result generation
- Test confirmation callback invocation

**DeviceController Tests**
- Test gesture creation
- Test global action invocation
- Test app launching

**MessageBuilder Tests**
- Test message format construction
- Test image inclusion
- Test screen info building

### Property-Based Testing

Property-based testing will verify universal properties across all inputs:

**Testing Library**: Kotest Property Testing (https://kotest.io/docs/proptest/property-based-testing.html)

**Configuration**: Each property test should run a minimum of 100 iterations to ensure thorough coverage.

**Property Test Tagging**: Each property-based test must include a comment explicitly referencing the correctness property from this design document using the format:
```kotlin
// Feature: android-phone-agent, Property 1: Screenshot capture completeness
```

**Property Tests to Implement**:

1. **Base64 Encoding Round Trip** (Property 3)
   - Generate random bitmaps
   - Encode to base64
   - Decode back to bitmap
   - Verify equivalence

2. **Coordinate Conversion** (Property 18)
   - Generate random relative coordinates (0-1000)
   - Generate random screen dimensions
   - Convert to absolute
   - Verify formula: absolute = (relative / 1000) * dimension

3. **Message Format Structure** (Property 15)
   - Generate random message content
   - Build messages using MessageBuilder
   - Verify structure matches expected format

4. **Action Type Coverage** (Property 16)
   - For all action types in Python implementation
   - Verify Android handler has corresponding method

5. **Context Growth** (Property 9)
   - Execute steps with random inputs
   - Verify context size increases

6. **Configuration Persistence Round Trip** (Property 12)
   - Generate random configuration values
   - Save to SharedPreferences
   - Load from SharedPreferences
   - Verify values match

### Integration Testing

Integration tests will verify end-to-end flows:

- Complete agent execution loop
- Model API integration
- Accessibility Service integration
- UI interaction flows

### Test Execution Strategy

1. **Implementation First**: Implement features before writing tests
2. **Unit Tests**: Write unit tests for core logic
3. **Property Tests**: Write property tests for universal behaviors
4. **Integration Tests**: Write integration tests for complete flows
5. **Manual Testing**: Test on real devices with various Android versions

## Implementation Notes

### Coordinate System
- Python uses relative coordinates (0-1000 range)
- Android uses absolute pixel coordinates
- Conversion formula: `absolute = (relative / 1000.0) * screenDimension`
- Always use Float for coordinates to maintain precision

### Accessibility Service Lifecycle
- Service is a singleton accessed via `AutoGLMService.instance`
- Service must be enabled in system settings before use
- Check for null instance before attempting operations
- Provide clear instructions to users for enabling service

### Coroutines and Threading
- All network operations must use `suspend` functions
- UI updates must be on main thread using `withContext(Dispatchers.Main)`
- Long-running operations should use `Dispatchers.IO`
- Use `CoroutineScope` tied to Activity lifecycle

### Message Context Management
- Remove images from context after each step to save memory
- Keep conversation history for model continuity
- Consider implementing context window limits for very long tasks

### API Version Compatibility
- Screenshot capture differs between API 33+ and earlier versions
- Use `Build.VERSION.SDK_INT` to check version
- Implement fallback mechanisms for older APIs
- Test on multiple Android versions

### Error Message Localization
- Support both Chinese and English error messages
- Use string resources for user-facing messages
- Provide technical details for debugging

### Streaming Response Handling
- Implement streaming for real-time thinking display
- Use Kotlin Flow for streaming data
- Handle partial responses gracefully
- Update UI incrementally as chunks arrive

### Floating Window Implementation
- Use `WindowManager.addView()` to create system overlay
- Set window type to `TYPE_APPLICATION_OVERLAY` (API 26+) or `TYPE_PHONE` (API < 26)
- Configure `LayoutParams` with `FLAG_NOT_FOCUSABLE` to allow touch-through to underlying apps
- Set background alpha to 0.5 for 50% transparency using `setAlpha(0.5f)`
- Implement touch listener for drag functionality using `MotionEvent.ACTION_MOVE`
- Use `Settings.canDrawOverlays()` to check permission
- Request permission via `Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)`
- Update log content using `Handler` on main thread
- Remove view with `WindowManager.removeView()` when hiding
- Handle configuration changes (rotation) by updating window params

## Dependencies

### Required Libraries

```kotlin
// Networking
implementation("com.squareup.retrofit2:retrofit:2.9.0")
implementation("com.squareup.retrofit2:converter-gson:2.9.0")
implementation("com.squareup.okhttp3:okhttp:4.11.0")
implementation("com.squareup.okhttp3:logging-interceptor:4.11.0")

// JSON
implementation("com.google.code.gson:gson:2.10.1")

// Coroutines
implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")

// Testing
testImplementation("junit:junit:4.13.2")
testImplementation("org.mockito:mockito-core:5.3.1")
testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
testImplementation("io.kotest:kotest-property:5.6.2")
androidTestImplementation("androidx.test.ext:junit:1.1.5")
androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
```

### Permissions

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESSIBILITY_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />
```

## Migration Checklist

### Core Components
- [x] PhoneAgent skeleton
- [x] ModelClient skeleton
- [x] ActionHandler skeleton
- [x] DeviceController skeleton
- [x] ScreenshotManager skeleton
- [x] InputManager skeleton
- [x] AutoGLMService skeleton
- [x] MainActivity skeleton
- [ ] FloatingWindowManager skeleton

### Features to Complete
- [ ] Implement retry logic with exponential backoff in ModelClient
- [ ] Implement streaming response handling
- [ ] Implement MediaProjection fallback for API < 33
- [ ] Implement confirmation callback mechanism
- [ ] Implement takeover callback mechanism
- [ ] Add all action types from Python (Wait, Note, Call_API, Interact)
- [ ] Implement proper action parsing from model responses
- [ ] Add system prompts (Chinese and English)
- [ ] Add app package mappings
- [ ] Implement proper error messages
- [ ] Add logging mechanism
- [ ] Implement context window management
- [ ] Add UI improvements (better log display, status indicators)
- [ ] Implement wireless debugging connection helper
- [ ] Implement floating window overlay
- [ ] Add overlay permission request flow
- [ ] Implement floating window drag functionality
- [ ] Add floating window expand/collapse feature
- [ ] Integrate floating window with agent log broadcasting

### Testing
- [ ] Write unit tests for core components
- [ ] Write property-based tests for universal properties
- [ ] Write integration tests
- [ ] Test on multiple Android versions (7.0, 8.0, 9.0, 10, 11, 12, 13, 14)
- [ ] Test on multiple device manufacturers (Samsung, Xiaomi, Huawei, etc.)
