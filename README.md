# AutoGLM Phone - Android原生应用

基于 [Open-AutoGLM](https://github.com/zai-org/Open-AutoGLM) 的Android原生实现，通过AI模型实现手机自动化操作。

## 功能特点

- ✅ **完全独立运行**：无需PC连接，直接在手机上运行
- ✅ **AI驱动**：使用视觉语言模型理解屏幕并决策
- ✅ **无需Root**：基于Accessibility Service实现设备控制
- ✅ **自动输入法切换**：使用 Shizuku 实现全自动输入法切换（可选）
- ✅ **在线模型**：支持ModelScope、智谱BigModel等API
- ✅ **多种操作**：点击、滑动、输入、启动应用等

## 系统要求

- Android 7.0 (API 24) 或更高版本
- 网络连接（用于调用AI模型API）
- Accessibility Service权限

## 快速开始

### 1. 安装应用

使用Android Studio打开项目并构建APK，或直接安装预编译的APK。

### 2. 启用Accessibility Service

1. 打开手机 **设置** → **辅助功能** → **已安装的服务**
2. 找到 **AutoGLM Phone** 并启用
3. 授予所需权限

### 3. 配置模型API

在应用中配置：

**ModelScope（推荐）：**
- Base URL: `https://api-inference.modelscope.cn/v1`
- Model: `ZhipuAI/AutoGLM-Phone-9B`
- API Key: 从 [ModelScope](https://modelscope.cn/) 获取

**智谱BigModel：**
- Base URL: `https://open.bigmodel.cn/api/paas/v4`
- Model: `glm-4v`
- API Key: 从 [智谱AI](https://open.bigmodel.cn/) 获取

### 4. 配置输入法（可选但推荐）

#### 选项 A：使用 Shizuku 自动切换（推荐）

**优势**：
- ✅ 完全自动化，无需手动切换输入法
- ✅ 保持日常输入法使用习惯
- ✅ 任务开始时自动切换，结束时自动恢复

**设置步骤**：
1. 安装 Shizuku 应用（从 Google Play 或 GitHub）
2. 启动 Shizuku 服务
3. 在 AutoGLM Phone 中授权 Shizuku
4. 安装并启用 ADB Keyboard

**详细指南**：查看 [SHIZUKU_SETUP.md](SHIZUKU_SETUP.md)

#### 选项 B：手动切换 ADB Keyboard

如果不使用 Shizuku，需要在执行任务前手动切换到 ADB Keyboard。

### 5. 执行任务

1. 在"任务描述"框中输入任务，例如：
   - "打开微信"
   - "打开设置并返回桌面"
   - "搜索天气"

2. 点击"开始"按钮
3. 观察日志查看执行过程

## 支持的操作

| 操作 | 说明 | 示例 |
|------|------|------|
| Launch | 启动应用 | `do(action="Launch", app="微信")` |
| Tap | 点击 | `do(action="Tap", element=[500,800])` |
| Swipe | 滑动 | `do(action="Swipe", start=[500,1000], end=[500,500])` |
| Type | 输入文本 | `do(action="Type", text="Hello")` |
| Long Press | 长按 | `do(action="Long Press", element=[500,800])` |
| Double Tap | 双击 | `do(action="Double Tap", element=[500,800])` |
| Back | 返回 | `do(action="Back")` |
| Home | 主页 | `do(action="Home")` |
| Wait | 等待 | `do(action="Wait", duration="2 seconds")` |
| Finish | 完成 | `finish(message="任务完成")` |

## 坐标系统

- 使用相对坐标系统：左上角 (0,0)，右下角 (999,999)
- 自动转换为设备的绝对像素坐标
- 适配不同屏幕尺寸和分辨率

## 项目结构

```
GLM-phone/
├── app/src/main/java/com/autoglm/phone/
│   ├── agent/              # Agent核心逻辑
│   │   ├── PhoneAgent.kt   # 主Agent类
│   │   ├── ActionHandler.kt # 动作处理
│   │   └── StepResult.kt   # 结果数据类
│   ├── model/              # 模型API客户端
│   │   ├── ModelClient.kt  # API调用
│   │   └── MessageBuilder.kt # 消息构建
│   ├── device/             # 设备控制
│   │   ├── DeviceController.kt # 手势控制
│   │   ├── ScreenshotManager.kt # 截图
│   │   └── InputManager.kt # 输入管理
│   ├── service/            # Android服务
│   │   └── AutoGLMService.kt # Accessibility Service
│   ├── config/             # 配置
│   │   ├── AppConfig.kt    # 应用映射
│   │   └── SystemPrompts.kt # 系统提示词
│   └── ui/                 # 用户界面
│       └── MainActivity.kt # 主界面
```

## 核心技术

- **语言**: Kotlin
- **网络**: Retrofit + OkHttp
- **异步**: Kotlin Coroutines
- **JSON**: Gson
- **设备控制**: Accessibility Service API

## 与Python版本的差异

| 特性 | Python版本 | Android版本 |
|------|-----------|------------|
| 运行环境 | PC + ADB | 手机独立运行 |
| 设备控制 | ADB命令 | Accessibility Service |
| 截图 | adb shell screencap | AccessibilityService.takeScreenshot() |
| 输入 | ADB Keyboard | 剪贴板 + Accessibility |
| UI | PyQt5 | Android Views |

## 输入法方案对比

| 特性 | Shizuku 自动切换 | 手动切换 ADB Keyboard |
|------|-----------------|---------------------|
| 自动化程度 | ✅ 完全自动 | ❌ 需要手动切换 |
| 用户体验 | ✅ 无感知 | ⚠️ 需要操作 |
| 设置复杂度 | ⚠️ 需要安装 Shizuku | ✅ 简单 |
| 日常使用 | ✅ 不影响 | ⚠️ 需要切换回来 |
| 适用场景 | 频繁使用 | 偶尔使用 |

## 已知限制

1. **截图功能**
   - Android 13+ 使用Accessibility Service截图
   - Android 7-12 需要MediaProjection权限

2. **Accessibility Service**
   - 需要用户手动启用
   - 不同厂商系统可能有差异

3. **输入法切换**
   - 推荐使用 Shizuku 实现自动切换
   - 不使用 Shizuku 需要手动切换输入法

4. **性能**
   - 截图和网络请求可能较慢
   - 建议在WiFi环境下使用

## 故障排除

### 应用无法执行操作
- 确认Accessibility Service已启用
- 检查应用是否有必要的权限

### 模型API调用失败
- 检查网络连接
- 验证API Key是否正确
- 确认Base URL格式正确

### 截图失败
- Android 13+: 确认Accessibility Service已启用
- Android 7-12: 需要实现MediaProjection支持

## 开发计划

查看 [PROJECT_STATUS.md](PROJECT_STATUS.md) 了解详细的开发进度和计划。

## 贡献

欢迎提交Issue和Pull Request！

## 许可证

本项目基于 Open-AutoGLM 项目开发。

## 致谢

- [Open-AutoGLM](https://github.com/zai-org/Open-AutoGLM) - 原始Python实现
- [ModelScope](https://modelscope.cn/) - 模型推理服务
- [智谱AI](https://open.bigmodel.cn/) - GLM模型服务
