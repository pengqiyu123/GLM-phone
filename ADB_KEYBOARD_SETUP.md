# ADB Keyboard 设置指南

## 📱 什么是 ADB Keyboard？

ADB Keyboard 是一个特殊的 Android 输入法，允许应用通过 ADB 广播直接输入文本，无需模拟键盘点击或使用剪贴板粘贴。

## 🎯 为什么使用 ADB Keyboard？

AutoGLM 应用需要自动输入文本到各种应用中。经过测试，我们发现：

- ❌ **Accessibility API**（ACTION_SET_TEXT / ACTION_PASTE）：在大多数应用中不可靠
- ❌ **UI 粘贴流程**（长按→粘贴）：过于复杂，AI 难以正确执行
- ✅ **ADB Keyboard**：简单可靠，兼容性最好

## 📦 安装步骤

### 1. 下载 ADB Keyboard APK

ADB Keyboard APK 已包含在项目根目录：`ADBKeyboard.apk`

### 2. 安装 ADB Keyboard

通过 ADB 安装：
```bash
adb install ADBKeyboard.apk
```

或者直接将 APK 文件传输到手机上安装。

### 3. 启用 ADB Keyboard

1. 打开手机的 **设置** → **系统** → **语言和输入法** → **虚拟键盘**
2. 点击 **管理键盘**
3. 找到 **ADB Keyboard** 并启用
4. 返回到输入法设置
5. 点击 **当前键盘**
6. 选择 **ADB Keyboard**

### 4. 验证设置

1. 打开任意应用（如微信）
2. 点击输入框
3. 确认没有弹出键盘（ADB Keyboard 是隐形的）
4. 如果看到普通键盘，说明 ADB Keyboard 没有正确启用

## 🚀 使用 AutoGLM

启用 ADB Keyboard 后，就可以正常使用 AutoGLM 应用了：

1. 打开 AutoGLM 应用
2. 配置 API 设置（Base URL、API Key、Model）
3. 在任务页面输入任务描述
4. 点击开始按钮
5. AI 会自动执行任务，包括文本输入

## ⚠️ 注意事项

### ADB Keyboard 的限制

- **隐形键盘**：ADB Keyboard 不会显示键盘界面
- **仅限自动化**：不适合日常手动输入
- **需要切换**：日常使用时需要切换回普通输入法

### 切换输入法

如果需要手动输入文本：

1. 点击输入框
2. 下拉通知栏
3. 点击 **选择输入法**
4. 选择普通输入法（如 Gboard、搜狗输入法等）

使用 AutoGLM 时再切换回 ADB Keyboard。

### 常见问题

**Q: 为什么点击输入框没有键盘？**
A: 这是正常的，ADB Keyboard 是隐形的。AutoGLM 会通过广播直接输入文本。

**Q: 如何知道 ADB Keyboard 是否正常工作？**
A: 运行一个包含文本输入的任务，观察 AI 是否能成功输入文本。

**Q: 可以不使用 ADB Keyboard 吗？**
A: 目前不可以。经过测试，ADB Keyboard 是最可靠的输入方案。

**Q: ADB Keyboard 安全吗？**
A: ADB Keyboard 是开源项目，代码透明。它只接收广播消息并输入文本，不会收集任何数据。

## 🔗 相关链接

- ADB Keyboard GitHub: https://github.com/senzhk/ADBKeyBoard
- AutoGLM 项目: https://github.com/THUDM/AutoGLM

## 📝 技术说明

AutoGLM 使用以下方式与 ADB Keyboard 通信：

```kotlin
// 将文本编码为 Base64
val base64Text = Base64.encodeToString(text.toByteArray(), Base64.NO_WRAP)

// 发送广播到 ADB Keyboard
val command = "am broadcast -a ADB_INPUT_B64 --es msg $base64Text"
Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
```

这种方式：
- ✅ 不需要 root 权限
- ✅ 不需要系统签名
- ✅ 兼容所有 Android 应用
- ✅ 输入速度快
- ✅ 支持所有 Unicode 字符（包括中文、emoji 等）
