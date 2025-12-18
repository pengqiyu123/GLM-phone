# 开发者文档

本文档面向希望扩展或修改AutoGLM Phone的开发者。

## 项目架构

### 核心组件

```
┌─────────────────────────────────────────┐
│           MainActivity (UI)              │
│  - 配置管理                               │
│  - 任务控制                               │
│  - 日志显示                               │
└─────────────────┬───────────────────────┘
                  │
┌─────────────────▼───────────────────────┐
│           PhoneAgent (核心)              │
│  - 步骤执行循环                           │
│  - 上下文管理                             │
│  - 组件协调                               │
└──┬────────┬────────┬────────────────────┘
   │        │        │
   ▼        ▼        ▼
┌──────┐ ┌──────┐ ┌──────────┐
│Model │ │Action│ │Screenshot│
│Client│ │Handler│ │Manager  │
└──────┘ └──┬───┘ └──────────┘
            │
            ▼
      ┌──────────┐
      │Device    │
      │Controller│
      └──────────┘
            │
            ▼
      ┌──────────┐
      │Accessibility│
      │Service   │
      └──────────┘
```

## 添加新的动作类型

### 1. 在ActionHandler中添加处理方法

```kotlin
// ActionHandler.kt
fun execute(action: Action, screenWidth: Int, screenHeight: Int): ActionResult {
    return when (action.type.lowercase()) {
        // ... 现有动作 ...
        "your_new_action" -> handleYourNewAction(action, screenWidth, screenHeight)
        else -> fail("unsupported action: ${action.type}")
    }
}

private fun handleYourNewAction(action: Action, screenWidth: Int, screenHeight: Int): ActionResult {
    // 实现你的动作逻辑
    val param = action.payload["param"] as? String ?: return fail("missing param")
    
    // 执行操作
    deviceController.yourOperation(param)
    
    return ActionResult(success = true)
}
```

### 2. 在PhoneAgent中添加解析逻辑

```kotlin
// PhoneAgent.kt
private fun parseAction(actionStr: String): Action {
    val trimmed = actionStr.trim()
    
    // ... 现有解析逻辑 ...
    
    if (trimmed.startsWith("do(")) {
        when (actionType.lowercase()) {
            // ... 现有类型 ...
            "your_new_action" -> {
                val paramMatch = Regex("""param="([^"]+)"""").find(trimmed)
                if (paramMatch != null) {
                    payload["param"] = paramMatch.groupValues[1]
                }
            }
        }
    }
}
```

### 3. 在SystemPrompts中添加说明

```kotlin
// SystemPrompts.kt
private fun getChinesePrompt(): String {
    return """
    // ... 现有提示词 ...
    
    - do(action="YourNewAction", param="xxx")  
        YourNewAction的说明和使用方法
    """
}
```

## 添加新的应用映射

### 在AppConfig中添加

```kotlin
// AppConfig.kt
private val APP_PACKAGES = mapOf(
    // ... 现有映射 ...
    "新应用名称" to "com.example.package",
    "Another App" to "com.another.package"
)
```

## 修改模型配置

### 添加新的模型参数

```kotlin
// ModelClient.kt
data class ModelConfig(
    val baseUrl: String,
    val model: String,
    val apiKey: String,
    val temperature: Double = 0.0,
    val maxTokens: Int = 1024,
    // 添加新参数
    val topP: Double = 0.85,
    val frequencyPenalty: Double = 0.2
)

// 在request方法中使用
val request = ChatCompletionRequest(
    model = config.model,
    messages = messages,
    temperature = config.temperature,
    max_tokens = config.maxTokens,
    // 添加新参数
    top_p = config.topP,
    frequency_penalty = config.frequencyPenalty
)
```

## 实现流式响应

### 1. 修改ModelClient

```kotlin
// ModelClient.kt
suspend fun requestStream(messages: List<ChatMessage>): Flow<ModelChunk> = flow {
    val request = ChatCompletionRequest(
        model = config.model,
        messages = messages,
        temperature = config.temperature,
        max_tokens = config.maxTokens,
        stream = true  // 启用流式
    )
    
    // 使用OkHttp的流式API
    val response = api.chatCompletionsStream("Bearer ${config.apiKey}", request)
    
    // 解析流式响应
    response.body()?.source()?.use { source ->
        while (!source.exhausted()) {
            val line = source.readUtf8Line() ?: break
            if (line.startsWith("data: ")) {
                val data = line.substring(6)
                if (data == "[DONE]") break
                
                val chunk = gson.fromJson(data, StreamChunk::class.java)
                val content = chunk.choices.firstOrNull()?.delta?.content
                
                if (content != null) {
                    emit(ModelChunk(thinking = content))
                }
            }
        }
    }
}
```

### 2. 在UI中使用

```kotlin
// MainActivity.kt
taskJob = activityScope.launch {
    modelClient.requestStream(messages).collect { chunk ->
        if (chunk.thinking != null) {
            appendLog(logView, chunk.thinking)
        }
    }
}
```

## 实现确认对话框

### 1. 创建确认回调

```kotlin
// MainActivity.kt
private fun createConfirmationCallback(): (String) -> Boolean {
    return { message ->
        var result = false
        val latch = CountDownLatch(1)
        
        runOnUiThread {
            AlertDialog.Builder(this)
                .setTitle("确认操作")
                .setMessage(message)
                .setPositiveButton("确认") { _, _ ->
                    result = true
                    latch.countDown()
                }
                .setNegativeButton("取消") { _, _ ->
                    result = false
                    latch.countDown()
                }
                .setCancelable(false)
                .show()
        }
        
        latch.await()
        result
    }
}

// 使用
val actionHandler = ActionHandler(
    deviceController = service.deviceController,
    inputManager = service.inputManager,
    confirmationCallback = createConfirmationCallback()
)
```

## 实现MediaProjection截图（API < 33）

### 1. 添加权限

```xml
<!-- AndroidManifest.xml -->
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION" />
```

### 2. 实现MediaProjection

```kotlin
// ScreenshotManager.kt
class ScreenshotManager(private val service: AccessibilityService) {
    
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    
    fun capture(): CaptureResult? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            captureWithAccessibility()
        } else {
            captureWithMediaProjection()
        }
    }
    
    private fun captureWithAccessibility(): CaptureResult? {
        // 现有实现
    }
    
    @RequiresApi(Build.VERSION_CODES.LOLLIPOP)
    private fun captureWithMediaProjection(): CaptureResult? {
        // 实现MediaProjection截图
        val metrics = service.resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi
        
        val imageReader = ImageReader.newInstance(
            width, height,
            PixelFormat.RGBA_8888, 2
        )
        
        virtualDisplay = mediaProjection?.createVirtualDisplay(
            "ScreenCapture",
            width, height, density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader.surface, null, null
        )
        
        // 等待图像
        Thread.sleep(100)
        
        val image = imageReader.acquireLatestImage()
        val bitmap = imageToBitmap(image)
        image?.close()
        
        return CaptureResult(bitmap, width, height)
    }
}
```

## 添加日志持久化

### 1. 创建日志管理器

```kotlin
// LogManager.kt
class LogManager(private val context: Context) {
    
    private val logFile = File(context.filesDir, "autoglm_logs.txt")
    
    fun log(message: String) {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            .format(Date())
        val logEntry = "[$timestamp] $message\n"
        
        logFile.appendText(logEntry)
    }
    
    fun getLogs(): String {
        return if (logFile.exists()) {
            logFile.readText()
        } else {
            ""
        }
    }
    
    fun clearLogs() {
        logFile.delete()
    }
    
    fun exportLogs(): File {
        return logFile
    }
}
```

### 2. 在MainActivity中使用

```kotlin
// MainActivity.kt
private val logManager by lazy { LogManager(this) }

private fun appendLog(logView: TextView, text: String) {
    logView.append(text + "\n")
    logManager.log(text)
}
```

## 性能优化

### 1. 截图压缩

```kotlin
// ScreenshotManager.kt
fun captureCompressed(quality: Int = 80): CaptureResult? {
    val result = capture() ?: return null
    
    val compressed = result.bitmap?.let { bitmap ->
        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
        
        val bytes = outputStream.toByteArray()
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }
    
    return result.copy(bitmap = compressed)
}
```

### 2. 上下文裁剪

```kotlin
// PhoneAgent.kt
private fun trimContext() {
    // 保留最近N条消息
    val maxMessages = 10
    if (contextMessages.size > maxMessages) {
        // 保留系统消息和最近的消息
        val systemMsg = contextMessages.first()
        val recentMsgs = contextMessages.takeLast(maxMessages - 1)
        contextMessages.clear()
        contextMessages.add(systemMsg)
        contextMessages.addAll(recentMsgs)
    }
}
```

## 测试

### 单元测试示例

```kotlin
// PhoneAgentTest.kt
class PhoneAgentTest {
    
    @Test
    fun testCoordinateConversion() {
        val handler = ActionHandler(mockDeviceController, mockInputManager)
        
        // 测试坐标转换
        val (absX, absY) = handler.convertRelativeToAbsolute(
            500, 500,  // 相对坐标（中心）
            1080, 1920 // 屏幕尺寸
        )
        
        assertEquals(540f, absX, 0.1f)
        assertEquals(960f, absY, 0.1f)
    }
    
    @Test
    fun testActionParsing() {
        val agent = PhoneAgent(/* ... */)
        
        val action = agent.parseAction("""do(action="Tap", element=[100,200])""")
        
        assertEquals("Tap", action.type)
        assertEquals(listOf(100, 200), action.payload["element"])
    }
}
```

## 调试技巧

### 1. 启用详细日志

```kotlin
// ModelClient.kt
val logging = HttpLoggingInterceptor().apply {
    level = HttpLoggingInterceptor.Level.BODY  // 显示完整请求/响应
}
```

### 2. 添加断点

在关键位置添加日志：

```kotlin
// PhoneAgent.kt
suspend fun step(userPrompt: String? = null): StepResult {
    Log.d("PhoneAgent", "Step started: $userPrompt")
    
    // ... 执行逻辑 ...
    
    Log.d("PhoneAgent", "Step completed: $result")
    return result
}
```

### 3. 模拟测试

```kotlin
// 创建模拟的ModelClient用于测试
class MockModelClient : ModelClient {
    override suspend fun request(messages: List<ChatMessage>): ModelResponse {
        return ModelResponse(
            thinking = "Test thinking",
            action = """do(action="Tap", element=[500,500])""",
            rawContent = "..."
        )
    }
}
```

## 常见问题

### Q: 如何添加新的模型提供商？

A: 修改ModelClient的baseUrl和认证方式即可。大多数OpenAI兼容的API都可以直接使用。

### Q: 如何支持更多语言？

A: 在SystemPrompts中添加新的语言分支，并在AppConfig中添加对应的应用名称映射。

### Q: 如何优化响应速度？

A: 
1. 降低截图质量
2. 减少max_tokens
3. 使用更快的模型
4. 实现本地缓存

## 贡献指南

1. Fork项目
2. 创建特性分支
3. 提交更改
4. 推送到分支
5. 创建Pull Request

## 代码规范

- 使用Kotlin官方代码风格
- 添加必要的注释
- 保持函数简短（< 50行）
- 使用有意义的变量名
- 编写单元测试

## 更多资源

- [Kotlin官方文档](https://kotlinlang.org/docs/home.html)
- [Android开发者文档](https://developer.android.com/)
- [Retrofit文档](https://square.github.io/retrofit/)
- [Accessibility Service指南](https://developer.android.com/guide/topics/ui/accessibility/service)
