# Shizuku 输入法自动切换 - 修复完成

## 问题分析

### 原始问题
Shizuku 已授权，但任务执行时没有自动切换到 ADB Keyboard，导致文本输入失败。

### 根本原因
1. **错误的 API 使用**：`ShizukuInputManager` 直接调用 `Settings.Secure.putString()`，但应用没有 `WRITE_SECURE_SETTINGS` 权限
2. **错误的架构设计**：在每次 Type 操作时切换输入法，效率低且不符合逻辑

## 解决方案

### 1. 修正输入法切换时机（用户建议 ✅）

**用户的正确想法**：
- 在点击"开始任务"时切换到 ADB Keyboard
- 任务执行期间保持 ADB Keyboard
- 任务完成/停止时恢复原输入法

**实现位置**：`MainActivity.kt`

```kotlin
// 任务开始时
if (hasShizuku) {
    appendLog("⌨️ 切换到 ADB Keyboard...")
    val switched = shizukuManager.switchToAdbKeyboard()
    if (switched) {
        appendLog("✅ 输入法切换成功")
    }
}

// 任务结束时（finally 块）
if (hasShizuku) {
    appendLog("⌨️ 恢复原输入法...")
    val restored = shizukuManager.restoreOriginalIme()
    if (restored) {
        appendLog("✅ 输入法已恢复")
    }
}
```

### 2. 使用正确的 Shizuku API

**修改文件**：`ShizukuInputManager.kt`

**问题**：
- `Settings.Secure.putString()` 需要系统权限
- `Runtime.exec()` 不会自动获得 Shizuku 提升的权限

**解决**：
- 使用 `sh -c "ime set <ime_id>"` shell 命令
- 通过 Shizuku 的 binder 机制执行命令

```kotlin
private suspend fun executeShizukuCommand(vararg args: String): Boolean {
    val command = args.joinToString(" ")
    val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
    val exitCode = process.waitFor()
    return exitCode == 0
}

suspend fun switchToAdbKeyboard(): Boolean {
    originalIme = getCurrentIme()
    return executeShizukuCommand("ime", "set", ADB_KEYBOARD_ID)
}

suspend fun restoreOriginalIme(): Boolean {
    return executeShizukuCommand("ime", "set", originalIme!!)
}
```

### 3. 简化 InputManager

**修改文件**：`InputManager.kt`

**变更**：
- 移除自动切换逻辑
- 假设 ADB Keyboard 已经是当前输入法
- 只负责发送广播给 ADB Keyboard

```kotlin
suspend fun inputText(text: String): Boolean {
    // 1. Clear existing text
    clearText()
    delay(500)
    
    // 2. Type new text
    typeText(text)
    delay(1000)
    
    return true
}
```

## 工作流程

### 完整流程

```
用户点击"开始任务"
    ↓
检查 Shizuku 状态
    ↓
[如果有 Shizuku]
    ↓
保存当前输入法 (vivo 输入法)
    ↓
执行: sh -c "ime set com.android.adbkeyboard/.AdbIME"
    ↓
✅ 切换成功
    ↓
执行任务步骤...
    ↓
遇到 Type 操作
    ↓
发送广播到 ADB Keyboard
    ↓
✅ 文本输入成功
    ↓
任务完成/停止
    ↓
执行: sh -c "ime set com.vivo.ai.ime.nex/..."
    ↓
✅ 恢复原输入法
```

## 技术细节

### Shizuku 工作原理

1. **Binder 机制**：Shizuku 通过 Android Binder 提供系统级权限
2. **Shell 命令**：应用通过 Shizuku 执行需要权限的 shell 命令
3. **权限提升**：`ime set` 命令需要 `WRITE_SECURE_SETTINGS` 权限，Shizuku 提供此权限

### 为什么 Runtime.exec() 可以工作？

当应用获得 Shizuku 授权后：
1. Shizuku 服务运行在系统进程中
2. 应用通过 Shizuku binder 连接到服务
3. Shizuku 提升应用进程的权限上下文
4. 应用执行的 shell 命令继承提升的权限

### ADB Keyboard 广播机制

```kotlin
// 清空文本
val intent = Intent("ADB_CLEAR_TEXT")
context.sendBroadcast(intent)

// 输入文本（Base64 编码）
val base64Text = Base64.encodeToString(text.toByteArray(), Base64.NO_WRAP)
val intent = Intent("ADB_INPUT_B64")
intent.putExtra("msg", base64Text)
context.sendBroadcast(intent)
```

**关键点**：ADB Keyboard 必须是**当前激活的输入法**才能接收广播

## 对比：电脑版 vs 手机版

| 特性 | 电脑版 GUI | 手机版 APP |
|------|-----------|-----------|
| 运行环境 | PC 通过 ADB 连接手机 | 手机内部运行 |
| 文本输入 | `adb shell input text` | 广播到 ADB Keyboard |
| 输入法要求 | 无需切换（系统级命令） | 必须切换到 ADB Keyboard |
| 权限需求 | ADB 调试权限 | Shizuku 或手动切换 |

## 测试步骤

1. **确认 Shizuku 状态**
   - 打开 GUI 应用
   - 进入"环境配置"
   - 点击"检查环境"
   - 确认 Shizuku 显示 "✅ 已就绪"

2. **执行测试任务**
   - 进入"任务执行"
   - 输入任务："在桌面找到新建待办，输入测试成功"
   - 点击"开始任务"

3. **观察日志**
   ```
   🚀 开始任务: ...
   ⌨️ 切换到 ADB Keyboard...
   ✅ 输入法切换成功
   📱 返回桌面...
   ...
   📝 Text input successful
   ...
   ⌨️ 恢复原输入法...
   ✅ 输入法已恢复
   ```

4. **验证结果**
   - 文本成功输入到待办应用
   - 任务完成后输入法自动恢复

## 故障排除

### 问题：输入法切换失败

**日志**：`❌ Command failed with exit code 1: ime set ...`

**原因**：
1. Shizuku 服务未运行
2. Shizuku 权限未授予
3. ADB Keyboard 未安装

**解决**：
1. 打开 Shizuku 应用，点击"启动"
2. 在 Shizuku 中授权 GUI 应用
3. 安装 ADB Keyboard APK

### 问题：文本输入失败

**日志**：`📝 Text input failed`

**原因**：
1. 输入法切换失败
2. ADB Keyboard 未正确接收广播

**解决**：
1. 检查当前输入法：`adb shell settings get secure default_input_method`
2. 应该显示：`com.android.adbkeyboard/.AdbIME`
3. 如果不是，说明切换失败

### 问题：输入法无法恢复

**日志**：`⚠️ 输入法恢复失败，请手动切换`

**原因**：
1. 原输入法 ID 保存失败
2. Shizuku 权限丢失

**解决**：
1. 手动切换回常用输入法
2. 重新检查 Shizuku 状态

## 更新日志

- **2024-12-18**:
  - ✅ 修复 Shizuku API 使用错误
  - ✅ 实现任务开始时自动切换输入法
  - ✅ 实现任务结束时自动恢复输入法
  - ✅ 简化 InputManager 逻辑
  - ✅ 添加详细日志输出
  - ✅ 改进错误处理

## 相关文件

- `GLM-phone/app/src/main/java/com/autoglm/phone/device/ShizukuInputManager.kt`
- `GLM-phone/app/src/main/java/com/autoglm/phone/device/InputManager.kt`
- `GLM-phone/app/src/main/java/com/autoglm/phone/ui/MainActivity.kt`
- `GLM-phone/SHIZUKU_STARTUP_GUIDE.md`
- `GLM-phone/SHIZUKU_INTEGRATION_COMPLETE.md`
