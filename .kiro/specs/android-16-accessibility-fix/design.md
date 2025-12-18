# Android 16 无障碍服务适配设计

## 概述

Android 16 (API 35) 引入了新的安全和隐私要求，特别是对无障碍服务的限制更加严格。本设计文档描述如何适配这些变化，同时保持向后兼容性。

## Android 16 关键变化

### 1. 无障碍服务声明要求

Android 16 要求：
- 必须在 `AndroidManifest.xml` 中明确声明 `android:exported="true"` 或 `"false"`
- 必须使用 `android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"`
- 服务必须有明确的 `intent-filter`

### 2. 前台服务类型要求

Android 16 对前台服务类型有更严格的限制：
- `mediaProjection` 类型需要额外的权限声明
- 可能需要在运行时请求权限

### 3. 截图 API 变化

Android 16 可能对 `takeScreenshot()` API 有新的限制：
- 需要检查是否需要新的权限
- 可能需要用户明确授权

## 架构

### 组件层次

```
MainActivity
    ↓
AutoGLMService (Accessibility Service)
    ↓
├── ScreenshotManager (截图管理)
├── DeviceController (设备控制)
└── InputManager (输入管理)
```

### 版本适配策略

使用 `Build.VERSION.SDK_INT` 进行版本检测：

```kotlin
when {
    Build.VERSION.SDK_INT >= 35 -> // Android 16+
    Build.VERSION.SDK_INT >= 33 -> // Android 13-15
    Build.VERSION.SDK_INT >= 29 -> // Android 10-12
    else -> // Android 7-9
}
```

## 组件和接口

### 1. AndroidManifest.xml 更新

**当前问题**:
- `android:exported="false"` 可能在 Android 16 上导致服务无法绑定
- 缺少某些必需的权限声明

**解决方案**:
```xml
<service
    android:name=".service.AutoGLMService"
    android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"
    android:exported="true"
    android:foregroundServiceType="mediaProjection">
    <intent-filter>
        <action android:name="android.accessibilityservice.AccessibilityService" />
    </intent-filter>
    <meta-data
        android:name="android.accessibilityservice"
        android:resource="@xml/accessibility_service_config" />
</service>
```

### 2. accessibility_service_config.xml 更新

**当前配置**:
```xml
android:canTakeScreenshot="true"
```

**可能需要的更新**:
- 添加 `android:isAccessibilityTool="true"` (Android 16 新增)
- 明确声明所需的能力

### 3. AutoGLMService 增强

**新增功能**:
- 版本检测和日志
- 权限状态检查
- 服务连接状态监控

```kotlin
override fun onServiceConnected() {
    super.onServiceConnected()
    
    // 记录 Android 版本
    android.util.Log.i("AutoGLMService", "Android API Level: ${Build.VERSION.SDK_INT}")
    
    // 检查权限
    checkPermissions()
    
    // 初始化组件
    instance = this
    screenshotManager = ScreenshotManager(this)
    deviceController = DeviceController(this)
    inputManager = InputManager(this)
    
    // 启动前台服务
    startForegroundService()
}

private fun checkPermissions() {
    // 检查无障碍服务能力
    val info = serviceInfo
    android.util.Log.i("AutoGLMService", "Can perform gestures: ${info.canPerformGestures()}")
    android.util.Log.i("AutoGLMService", "Can retrieve window content: ${info.canRetrieveWindowContent()}")
    
    if (Build.VERSION.SDK_INT >= 33) {
        android.util.Log.i("AutoGLMService", "Can take screenshot: ${info.canTakeScreenshot()}")
    }
}
```

### 4. ScreenshotManager 适配

**Android 16 特定处理**:
```kotlin
suspend fun captureScreen(): Bitmap? {
    return when {
        Build.VERSION.SDK_INT >= 35 -> captureScreenAndroid16()
        Build.VERSION.SDK_INT >= 33 -> captureScreenAndroid13()
        else -> captureScreenLegacy()
    }
}

@RequiresApi(35)
private suspend fun captureScreenAndroid16(): Bitmap? {
    // Android 16 特定实现
    // 可能需要额外的权限检查
}
```

## 数据模型

无新增数据模型，主要是配置和权限管理。

## 正确性属性

*属性是应该在所有有效执行中保持为真的特征或行为。*

### 属性 1: 服务连接一致性
*对于任何* Android 版本（7-16），当用户启用无障碍服务时，服务应成功连接并初始化所有组件
**验证: 需求 2.2**

### 属性 2: 功能可用性
*对于任何* 已连接的无障碍服务，所有核心功能（手势、截图、全局操作）应可用且正常工作
**验证: 需求 2.3, 2.4, 2.5**

### 属性 3: 向后兼容性
*对于任何* Android 7-15 设备，更新后的应用应保持所有功能正常，不应出现回归
**验证: 需求 3.1, 3.2, 3.3**

### 属性 4: 错误可见性
*对于任何* 服务连接失败或权限缺失的情况，应有明确的日志记录，包含足够的诊断信息
**验证: 需求 4.1, 4.2, 4.3**

## 错误处理

### 1. 服务连接失败
- 记录详细的错误信息
- 在 UI 中显示友好的错误提示
- 提供跳转到设置的选项

### 2. 权限缺失
- 检测缺少的权限
- 引导用户授予权限
- 提供详细的帮助文档

### 3. API 调用失败
- 捕获异常并记录
- 尝试降级到备用方案
- 通知用户操作失败

## 测试策略

### 单元测试
- 版本检测逻辑测试
- 权限检查逻辑测试

### 集成测试
- 在 Android 16 模拟器上测试
- 在 Android 7-15 设备上回归测试
- 测试所有核心功能（手势、截图、全局操作）

### 手动测试
- 在真实 Android 16 设备上测试
- 验证无障碍服务能否启用
- 验证所有功能是否正常

## 实施优先级

1. **P0 - 关键**: 修复 AndroidManifest.xml 配置
2. **P0 - 关键**: 添加版本检测和日志
3. **P1 - 重要**: 更新 accessibility_service_config.xml
4. **P1 - 重要**: 增强错误处理和诊断
5. **P2 - 可选**: 优化用户体验和帮助文档
