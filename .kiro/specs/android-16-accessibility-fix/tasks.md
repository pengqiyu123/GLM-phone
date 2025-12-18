# Android 16 无障碍服务适配任务列表

- [ ] 1. 修复 AndroidManifest.xml 配置
  - 将无障碍服务的 `android:exported` 改为 `true`
  - 确保 `android:permission` 正确设置
  - 验证 `intent-filter` 配置
  - _需求: 2.1, 2.2_

- [ ] 2. 更新 accessibility_service_config.xml
  - 添加 `android:isAccessibilityTool="true"` 属性（Android 16 新增）
  - 验证所有能力声明是否完整
  - _需求: 2.1_

- [ ] 3. 增强 AutoGLMService 日志和诊断
  - 在 `onServiceConnected()` 中记录 Android 版本
  - 添加权限检查方法 `checkPermissions()`
  - 记录服务能力状态（手势、截图、窗口内容）
  - 添加服务连接失败的错误处理
  - _需求: 4.1, 4.2, 4.3_

- [ ] 4. 测试 Android 16 兼容性
  - 在 Android 16 设备/模拟器上测试无障碍服务启用
  - 测试手势操作功能
  - 测试截图功能
  - 测试全局操作（返回、主页）
  - _需求: 2.2, 2.3, 2.4, 2.5_

- [ ] 5. 回归测试旧版本
  - 在 Android 7-9 设备上测试
  - 在 Android 10-12 设备上测试
  - 在 Android 13-15 设备上测试
  - 确认所有功能正常
  - _需求: 3.1, 3.2, 3.3_

- [ ] 6. 更新文档
  - 在 TROUBLESHOOTING.md 中添加 Android 16 相关问题
  - 更新 README.md 支持的 Android 版本说明
  - 在实现过程.md 中记录此次适配
  - _需求: 4.1_
