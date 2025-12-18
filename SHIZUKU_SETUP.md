# Shizuku 自动输入法切换 - 完整设置指南

## 概述

Shizuku 是一个开源工具，允许应用在无 root 的情况下执行需要系统权限的操作。AutoGLM Phone 使用 Shizuku 实现**自动输入法切换**，让任务执行更加流畅。

### 为什么需要 Shizuku？

**没有 Shizuku（手动模式）**：
1. 用户输入任务描述（使用常用输入法）
2. 手动切换到 ADB Keyboard
3. 点击"开始任务"
4. 任务执行...
5. 任务完成后，手动切换回常用输入法

**使用 Shizuku（自动模式）**：
1. 用户输入任务描述（使用常用输入法）
2. 点击"开始任务"
3. ✅ **自动切换到 ADB Keyboard**
4. 任务执行...
5. ✅ **自动恢复原输入法**

### 核心优势

- ✅ **完全自动化**：无需手动切换输入法
- ✅ **无需 root**：使用 Shizuku 实现系统级操作
- ✅ **无需电脑**：完全在手机上运行
- ✅ **用户友好**：保持日常输入法使用习惯
- ✅ **安全可靠**：开源项目，代码透明

## 安装 Shizuku

### 方法 1：Google Play（推荐）

1. 打开 Google Play 商店
2. 搜索 "Shizuku"
3. 点击"安装"

### 方法 2：GitHub Release

1. 访问 https://github.com/RikkaApps/Shizuku/releases
2. 下载最新的 APK 文件
3. 在手机上安装 APK

### 方法 3：F-Droid

1. 添加 F-Droid 仓库
2. 搜索并安装 Shizuku

## 启动 Shizuku 服务

### 前置条件

Shizuku 需要以下任一方式启动：
- **无线调试**（推荐，Android 11+）
- **USB 调试 + ADB**（所有版本）
- **Root**（可选）

### 方法 1：无线调试（Android 11+，推荐）

#### 步骤 1：启用开发者选项

1. 打开手机"设置"
2. 进入"关于手机"
3. 连续点击"版本号" 7 次
4. 输入锁屏密码（如果需要）
5. 看到"您已处于开发者模式"提示

#### 步骤 2：启用无线调试

1. 返回"设置"主页
2. 进入"系统" → "开发者选项"
3. 找到"无线调试"并开启
4. 点击"无线调试"进入详情页面
5. 记住显示的 IP 地址和端口（如：192.168.1.100:12345）

#### 步骤 3：启动 Shizuku

1. 打开 Shizuku 应用
2. 点击主界面的"启动"按钮
3. Shizuku 会自动通过无线调试启动服务
4. 等待状态变为"正在运行"（绿色）

✅ **完成！** Shizuku 服务已启动。

### 方法 2：USB 调试 + ADB（所有版本）

#### 步骤 1：启用 USB 调试

1. 启用开发者选项（参考方法 1 步骤 1）
2. 进入"开发者选项"
3. 开启"USB 调试"

#### 步骤 2：连接电脑

1. 使用 USB 线连接手机到电脑
2. 手机上会弹出"允许 USB 调试"对话框
3. 勾选"始终允许"并点击"允许"

#### 步骤 3：使用 ADB 启动 Shizuku

在电脑上打开命令行（Windows: CMD/PowerShell，Mac/Linux: Terminal）：

```bash
# 检查设备连接
adb devices

# 启动 Shizuku
adb shell sh /data/user/0/moe.shizuku.privileged.api/start.sh
```

✅ **完成！** Shizuku 服务已启动。

**注意**：使用此方法启动后，可以断开 USB 连接，Shizuku 会继续运行。

### 方法 3：Root（可选）

如果设备已 root：

1. 打开 Shizuku 应用
2. 选择"通过 root 启动"
3. 授予 root 权限
4. Shizuku 会自动启动

## 授权 AutoGLM Phone

### 步骤 1：检查 Shizuku 状态

1. 打开 AutoGLM Phone 应用
2. 进入"环境配置"页面
3. 点击"🔍 检查全部"按钮
4. 查看 Shizuku 状态

### 步骤 2：授权应用

如果状态显示 "⚠️ 需要授权"：

1. 点击 Shizuku 状态按钮
2. 在弹出的对话框中点击"允许"
3. 状态应变为 "✅ 已就绪"

✅ **完成！** AutoGLM Phone 已获得 Shizuku 权限。

## 使用自动输入法切换

### 工作流程

1. **打开应用**：使用您喜欢的输入法（如 Gboard、搜狗等）
2. **输入任务**：在任务描述框中输入任务
3. **开始任务**：点击"开始"按钮
4. ✅ **自动切换**：应用自动切换到 ADB Keyboard
5. **任务执行**：AI 执行任务，使用 ADB Keyboard 输入文本
6. ✅ **自动恢复**：任务完成后，自动恢复原输入法

### 日志示例

```
🚀 开始任务: 在桌面找到新建待办，输入部署成功
⌨️ 切换到 ADB Keyboard...
✅ 输入法切换成功

📱 返回桌面...
⏳ 等待桌面加载 (2秒)...
📍 步骤 1
💭 思考: 用户要求在桌面找到"新建待办"...
🎯 动作: Tap
...
✅ 任务完成!

⌨️ 恢复原输入法...
✅ 输入法已恢复
```

## 状态说明

| 状态 | 含义 | 解决方法 |
|------|------|----------|
| ❌ 未安装 | Shizuku 应用未安装 | 从 Google Play 或 GitHub 安装 Shizuku |
| ⚠️ 未运行 | Shizuku 已安装但服务未启动 | 打开 Shizuku 应用并点击"启动" |
| ⚠️ 需要授权 | Shizuku 运行中但未授权 AutoGLM | 点击状态按钮并在弹窗中授权 |
| ✅ 已就绪 | Shizuku 正常运行且已授权 | 可以正常使用自动输入法切换 |

## 常见问题

### Q: Shizuku 启动后会一直运行吗？

A: 是的。Shizuku 启动后会在后台持续运行，直到：
- 设备重启
- 手动停止 Shizuku 服务
- 关闭无线调试（如果使用无线调试启动）

**重启后需要重新启动 Shizuku 服务。**

### Q: 不使用 Shizuku 可以吗？

A: 可以。如果不使用 Shizuku，您需要：
1. 在执行任务前手动切换到 ADB Keyboard
2. 任务完成后手动切换回常用输入法

应用会检测 Shizuku 状态，如果不可用会提示您手动切换输入法。

### Q: Shizuku 安全吗？

A: 是的。Shizuku 是开源项目，代码公开透明：
- GitHub: https://github.com/RikkaApps/Shizuku
- 您可以在 Shizuku 应用中查看和管理授权的应用列表
- 可以随时撤销应用的权限

### Q: Shizuku 会消耗电量吗？

A: Shizuku 本身非常轻量，后台运行时几乎不消耗电量。只有在应用调用 Shizuku API 时才会有短暂的活动。

### Q: 为什么 Shizuku 状态显示"未运行"？

A: 可能的原因：
1. Shizuku 服务未启动 → 打开 Shizuku 应用并点击"启动"
2. 无线调试被关闭 → 重新开启无线调试
3. 设备重启后 Shizuku 未自动启动 → 手动启动 Shizuku

### Q: 可以让 Shizuku 开机自启吗？

A: 部分设备支持。在 Shizuku 应用设置中：
1. 开启"开机自启"选项
2. 确保无线调试在开机后自动开启
3. 某些厂商系统可能需要额外设置

### Q: 使用 Shizuku 需要保持 USB 连接吗？

A: 不需要。使用无线调试或 ADB 启动 Shizuku 后，可以断开 USB 连接，Shizuku 会继续运行。

## 技术细节

### 实现原理

1. **Shizuku Binder 连接**：
   - AutoGLM Phone 通过 Shizuku SDK 连接到 Shizuku 服务
   - 检查 Shizuku 是否可用和已授权

2. **执行 Shell 命令**：
   - 使用 `Shizuku.newProcess()` 以 shell 用户身份执行命令
   - 执行 `ime set <ime_id>` 切换输入法
   - 无需 root 权限，无需 WRITE_SECURE_SETTINGS 权限

3. **保存和恢复**：
   - 任务开始前：查询当前输入法 ID 并保存
   - 任务开始时：切换到 ADB Keyboard
   - 任务结束时：恢复原输入法 ID

### 代码示例

```kotlin
// 检查 Shizuku 是否可用
fun isShizukuAvailable(): Boolean {
    // 1. 检查包是否安装
    // 2. 检查 binder 是否连接
    return Shizuku.pingBinder()
}

// 检查权限
fun hasShizukuPermission(): Boolean {
    return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
}

// 切换输入法
suspend fun switchToAdbKeyboard(): Boolean {
    // 1. 保存当前输入法
    originalIme = getCurrentIme()
    
    // 2. 使用 Shizuku 执行命令
    val success = executeShizukuCommand("ime", "set", "com.android.adbkeyboard/.AdbIME")
    
    return success
}

// 恢复输入法
suspend fun restoreOriginalIme(): Boolean {
    if (originalIme == null) return false
    
    // 使用 Shizuku 执行命令
    val success = executeShizukuCommand("ime", "set", originalIme!!)
    
    // 清除保存的 IME
    originalIme = null
    
    return success
}
```

### 依赖库

```gradle
dependencies {
    // Shizuku API
    implementation("dev.rikka.shizuku:api:13.1.5")
    
    // Shizuku Provider
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
```

### 权限声明

```xml
<manifest>
    <!-- Shizuku 权限 -->
    <uses-permission android:name="moe.shizuku.manager.permission.API_V23" />
</manifest>
```

## 故障排除

### 问题 1：Shizuku 状态显示"未安装"

**解决方案**：
1. 从 Google Play 或 GitHub 安装 Shizuku
2. 安装后重新检查状态

### 问题 2：Shizuku 状态显示"未运行"

**解决方案**：
1. 打开 Shizuku 应用
2. 点击"启动"按钮
3. 如果启动失败，检查：
   - 无线调试是否开启（Android 11+）
   - 或使用 ADB 命令启动

### 问题 3：输入法切换失败

**可能原因**：
- Shizuku 服务停止运行
- 权限被撤销
- ADB Keyboard 未安装

**解决方案**：
1. 检查 Shizuku 状态是否为"✅ 已就绪"
2. 重新授权 AutoGLM Phone
3. 确认 ADB Keyboard 已安装并启用

### 问题 4：设备重启后 Shizuku 不工作

**解决方案**：
1. 重新打开 Shizuku 应用
2. 点击"启动"按钮
3. 或设置 Shizuku 开机自启（如果设备支持）

## 相关链接

- **Shizuku 官网**: https://shizuku.rikka.app/
- **Shizuku GitHub**: https://github.com/RikkaApps/Shizuku
- **Shizuku 文档**: https://shizuku.rikka.app/guide/
- **ADB Keyboard**: https://github.com/senzhk/ADBKeyBoard

## 更新日志

- **2024-12-18**: 
  - 初始版本
  - 完整的 Shizuku 设置指南
  - 自动输入法切换功能说明
  - 故障排除和常见问题

---

**最后更新**: 2024-12-18  
**版本**: v1.8.0
