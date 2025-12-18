# Shizuku 启动指南

## 问题诊断

如果 GUI 应用显示 "⚠️ 未运行" 或 "❌ 未安装"，说明 Shizuku 服务未启动。

## 解决方案

### 方法 1：通过 Shizuku 应用启动（推荐）

1. **打开 Shizuku 应用**
   - 在设备上找到并打开 Shizuku 应用
   - 或在 GUI 应用中点击 Shizuku 状态，选择"打开 Shizuku"

2. **启动 Shizuku 服务**
   - 在 Shizuku 应用主界面，点击"启动"按钮
   - Shizuku 会通过无线调试（Wireless ADB）启动服务
   - 等待状态变为"正在运行"

3. **返回 GUI 应用**
   - 切换回 GUI 应用
   - 点击"环境配置"页面的"检查环境"按钮
   - Shizuku 状态应显示为 "✅ 已就绪" 或 "⚠️ 需要授权"

4. **授权 GUI 应用（如果需要）**
   - 如果显示 "⚠️ 需要授权"，点击 Shizuku 状态
   - 在弹出的对话框中点击"允许"
   - 状态应变为 "✅ 已就绪"

### 方法 2：通过 ADB 启动（开发者）

如果 Shizuku 应用无法启动，可以通过 ADB 手动启动：

```bash
# 确保设备已连接
adb devices

# 启动 Shizuku 服务
adb shell sh /data/user/0/moe.shizuku.privileged.api/start.sh
```

## 状态说明

| 状态 | 含义 | 解决方法 |
|------|------|----------|
| ❌ 未安装 | Shizuku 应用未安装 | 从 Google Play 或 GitHub 安装 Shizuku |
| ⚠️ 未运行 | Shizuku 已安装但服务未启动 | 打开 Shizuku 应用并点击"启动" |
| ⚠️ 需要授权 | Shizuku 运行中但未授权 GUI 应用 | 点击状态按钮并在弹窗中授权 |
| ✅ 已就绪 | Shizuku 正常运行且已授权 | 可以正常使用自动输入法切换 |

## 常见问题

### Q: 为什么需要 Shizuku？
A: Shizuku 允许应用在无 root 的情况下执行需要系统权限的操作，如自动切换输入法。这样可以实现全自动的任务执行，无需手动切换输入法。

### Q: 不使用 Shizuku 可以吗？
A: 可以。如果不使用 Shizuku，您需要在每次执行任务前手动切换到 ADB Keyboard，任务完成后再手动切换回原来的输入法。

### Q: Shizuku 启动后会一直运行吗？
A: 是的。Shizuku 启动后会在后台持续运行，直到设备重启或手动停止。重启后需要重新启动 Shizuku 服务。

### Q: Shizuku 安全吗？
A: Shizuku 是开源项目，代码公开透明。它只是提供了一个 API 接口，让应用可以执行需要权限的操作。您可以在 Shizuku 应用中查看和管理授权的应用列表。

## 技术细节

### Shizuku 工作原理

1. **Binder 连接**：应用通过 Shizuku SDK 连接到 Shizuku 服务
2. **权限检查**：Shizuku 检查应用是否已授权
3. **命令执行**：授权后，应用可以通过 Shizuku 执行需要系统权限的操作

### 代码实现

```kotlin
// 检查 Shizuku 是否可用
fun isShizukuAvailable(): Boolean {
    // 1. 检查包是否安装
    // 2. 检查 binder 是否连接
    // 3. 返回可用状态
}

// 检查权限
fun hasShizukuPermission(): Boolean {
    return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
}

// 请求权限
fun requestShizukuPermission() {
    Shizuku.requestPermission(REQUEST_CODE)
}
```

## 更新日志

- **2024-12-18**: 
  - 添加 Shizuku binder 接收监听器
  - 改进状态检测逻辑，区分"未安装"和"未运行"
  - 增加启动延迟，等待 binder 连接
  - 优化帮助对话框，根据安装状态显示不同提示
