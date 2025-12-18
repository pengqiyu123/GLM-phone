# 快速入门指南

## 第一步：构建应用

### 使用Android Studio

1. 打开Android Studio
2. 选择 `File` → `Open`
3. 选择 `GLM-phone` 目录
4. 等待Gradle同步完成
5. 点击 `Run` 按钮或按 `Shift + F10`

### 使用命令行

```bash
cd GLM-phone
./gradlew assembleDebug
```

APK文件位置：`app/build/outputs/apk/debug/app-debug.apk`

## 第二步：安装到手机

### 方法1：通过Android Studio
- 连接手机到电脑
- 启用USB调试
- 点击Run按钮自动安装

### 方法2：手动安装
- 将APK文件传输到手机
- 在手机上打开文件管理器
- 点击APK文件安装

## 第三步：启用Accessibility Service

这是**最重要**的一步！

1. 打开手机 **设置**
2. 进入 **辅助功能** (Accessibility)
   - 不同手机可能叫法不同：
   - 小米：设置 → 更多设置 → 无障碍
   - 华为：设置 → 辅助功能 → 无障碍
   - OPPO：设置 → 其他设置 → 无障碍
   - vivo：设置 → 更多设置 → 辅助功能
3. 找到 **已安装的服务** 或 **下载的服务**
4. 找到 **AutoGLM Phone**
5. 点击进入并**开启**服务
6. 在弹出的对话框中点击**允许**

⚠️ **注意**：如果没有启用此服务，应用将无法控制手机！

## 第三步半：配置输入法（可选但推荐）

### 选项 A：使用 Shizuku 自动切换（推荐）

**优势**：
- ✅ 完全自动化，无需手动切换输入法
- ✅ 保持日常输入法使用习惯
- ✅ 任务开始时自动切换，结束时自动恢复

**设置步骤**：
1. 安装 Shizuku 应用（从 Google Play 或 GitHub）
2. 启动 Shizuku 服务（参考 [SHIZUKU_SETUP.md](SHIZUKU_SETUP.md)）
3. 在 AutoGLM Phone 中授权 Shizuku
4. 安装并启用 ADB Keyboard

**详细指南**：查看 [SHIZUKU_SETUP.md](SHIZUKU_SETUP.md)

### 选项 B：手动切换 ADB Keyboard

**适用场景**：
- 不想安装 Shizuku
- 设备不支持无线调试（Android 10 及以下）

**使用流程**：
1. 安装并启用 ADB Keyboard
2. 执行任务前：手动切换到 ADB Keyboard
3. 执行任务...
4. 任务完成后：手动切换回常用输入法

**注意**：如果不配置输入法，应用会在任务开始时提示您选择输入法方案。

## 第四步：获取API Key

### 选项1：ModelScope（推荐，免费）

1. 访问 https://modelscope.cn/
2. 注册/登录账号
3. 进入个人中心
4. 找到API Token或访问令牌
5. 复制API Key

### 选项2：智谱AI BigModel

1. 访问 https://open.bigmodel.cn/
2. 注册/登录账号
3. 进入控制台
4. 创建API Key
5. 复制API Key

## 第五步：配置应用

打开AutoGLM Phone应用：

### ModelScope配置
```
Base URL: https://api-inference.modelscope.cn/v1
Model: ZhipuAI/AutoGLM-Phone-9B
API Key: [粘贴你的API Key]
```

### 智谱BigModel配置
```
Base URL: https://open.bigmodel.cn/api/paas/v4
Model: glm-4v
API Key: [粘贴你的API Key]
```

点击 **保存配置** 按钮。

## 第六步：测试运行

### 简单任务测试

在"任务描述"框中输入：
```
打开设置
```

点击 **开始** 按钮。

观察日志输出：
- 应该看到"🚀 开始任务"
- 看到"💭 思考"过程
- 看到"🎯 动作"执行
- 最后看到"✅ 任务完成"

### 更复杂的任务

```
打开微信并返回桌面
```

```
打开设置，进入关于手机，然后返回
```

## 常见问题

### Q: 点击"开始"后没有反应？
A: 检查以下几点：
1. Accessibility Service是否已启用？
2. 是否填写了所有配置（Base URL, Model, API Key）？
3. 手机是否联网？
4. 查看日志是否有错误信息

### Q: 提示"请先在系统设置中开启无障碍服务"？
A: 按照第三步重新启用Accessibility Service

### Q: 提示"连接错误"？
A: 
1. 检查网络连接
2. 确认Base URL格式正确（必须以http://或https://开头）
3. 确认API服务可访问

### Q: 提示"认证错误"？
A:
1. 检查API Key是否正确
2. 确认API Key没有过期
3. 确认使用的是对应服务的API Key

### Q: 应用执行了错误的操作？
A:
1. 这是AI模型的决策，可能需要更清晰的任务描述
2. 可以尝试重新表述任务
3. 查看日志中的"思考"过程了解AI的决策逻辑

### Q: 任务执行很慢？
A:
1. 截图和API调用需要时间
2. 建议在WiFi环境下使用
3. 每个步骤大约需要3-10秒

## 下一步

- 尝试更复杂的任务
- 查看 [README.md](README.md) 了解更多功能
- 查看 [PROJECT_STATUS.md](PROJECT_STATUS.md) 了解开发进度

## 需要帮助？

如果遇到问题：
1. 查看应用日志
2. 检查上述常见问题
3. 提交Issue到GitHub仓库

祝使用愉快！🎉
