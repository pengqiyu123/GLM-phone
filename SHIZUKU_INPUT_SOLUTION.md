# Shizuku 输入法自动切换方案

## 📋 问题背景

当前GLM-phone项目使用**ADB Keyboard**进行文本输入，但存在以下问题：

1. **需要手动切换输入法**：用户必须在执行任务前手动切换到ADB Keyboard
2. **用户体验差**：任务完成后需要手动切换回原输入法
3. **无法自动化**：App自身没有权限执行`ime set`命令

## 🎯 解决方案：集成Shizuku

Shizuku是Android玩机工具的标准方案，可以让App在**无Root**环境下获得Shell命令执行权限。

### 核心原理

```
用户开启无线调试 
    ↓
Shizuku连接到本机ADB Server (127.0.0.1)
    ↓
你的App通过Shizuku API执行Shell命令
    ↓
实现自动切换输入法
```

---

## 🚀 实施方案

### 阶段1：集成Shizuku API

#### 1.1 添加依赖

```kotlin
// app/build.gradle.kts
dependencies {
    // Shizuku API
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    
    // 现有依赖...
}
```

#### 1.2 声明权限

```xml
<!-- app/src/main/AndroidManifest.xml -->
<manifest>
    <!-- Shizuku权限 -->
    <uses-permission android:name="moe.shizuku.manager.permission.API_V23" />
    
    <!-- 现有权限... -->
</manifest>
```

#### 1.3 创建ShizukuInputManager

```kotlin
// app/src/main/java/com/autoglm/phone/device/ShizukuInputManager.kt
package com.autoglm.phone.device

import android.content.Context
import android.util.Base64
import android.util.Log
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.io.BufferedReader
import java.io.InputStreamReader

class ShizukuInputManager(private val context: Context) {
    
    companion object {
        private const val TAG = "ShizukuInputManager"
        private const val ADB_KEYBOARD_ID = "com.android.adbkeyboard/.AdbIME"
    }
    
    private var originalIme: String? = null
    
    /**
     * 检查Shizuku是否可用
     */
    fun isShizukuAvailable(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (e: Exception) {
            Log.e(TAG, "Shizuku not available", e)
            false
        }
    }
    
    /**
     * 检查是否有Shizuku权限
     */
    fun hasShizukuPermission(): Boolean {
        return if (Shizuku.isPreV11()) {
            false
        } else {
            Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
        }
    }
    
    /**
     * 请求Shizuku权限
     */
    fun requestShizukuPermission() {
        if (Shizuku.isPreV11()) {
            return
        }
        
        if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Shizuku.requestPermission(0)
        }
    }
    
    /**
     * 获取当前输入法
     */
    private fun getCurrentIme(): String? {
        return try {
            val process = Shizuku.newProcess(
                arrayOf("settings", "get", "secure", "default_input_method"),
                null,
                null
            )
            
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val ime = reader.readLine()
            process.waitFor()
            
            Log.d(TAG, "Current IME: $ime")
            ime
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get current IME", e)
            null
        }
    }
    
    /**
     * 切换到ADB Keyboard
     */
    fun switchToAdbKeyboard(): Boolean {
        return try {
            // 1. 保存当前输入法
            originalIme = getCurrentIme()
            Log.d(TAG, "Saved original IME: $originalIme")
            
            // 2. 切换到ADB Keyboard
            val process = Shizuku.newProcess(
                arrayOf("ime", "set", ADB_KEYBOARD_ID),
                null,
                null
            )
            
            val exitCode = process.waitFor()
            val success = exitCode == 0
            
            if (success) {
                Log.d(TAG, "✅ Switched to ADB Keyboard")
            } else {
                Log.e(TAG, "❌ Failed to switch to ADB Keyboard (exit code: $exitCode)")
            }
            
            success
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error switching to ADB Keyboard", e)
            false
        }
    }
    
    /**
     * 恢复原输入法
     */
    fun restoreOriginalIme(): Boolean {
        if (originalIme == null) {
            Log.w(TAG, "No original IME saved, skipping restore")
            return false
        }
        
        return try {
            val process = Shizuku.newProcess(
                arrayOf("ime", "set", originalIme!!),
                null,
                null
            )
            
            val exitCode = process.waitFor()
            val success = exitCode == 0
            
            if (success) {
                Log.d(TAG, "✅ Restored original IME: $originalIme")
            } else {
                Log.e(TAG, "❌ Failed to restore original IME (exit code: $exitCode)")
            }
            
            success
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error restoring original IME", e)
            false
        }
    }
    
    /**
     * 输入文本（自动切换输入法）
     */
    suspend fun inputText(text: String): Boolean {
        Log.d(TAG, "=== Starting text input with auto IME switching ===")
        
        return try {
            // 1. 切换到ADB Keyboard
            if (!switchToAdbKeyboard()) {
                Log.e(TAG, "Failed to switch to ADB Keyboard")
                return false
            }
            
            kotlinx.coroutines.delay(500)
            
            // 2. 清空文本
            sendClearBroadcast()
            kotlinx.coroutines.delay(500)
            
            // 3. 输入文本
            sendInputBroadcast(text)
            kotlinx.coroutines.delay(1000)
            
            // 4. 恢复原输入法
            restoreOriginalIme()
            
            Log.d(TAG, "✅ Text input completed successfully")
            true
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error during text input", e)
            
            // 尝试恢复输入法
            try {
                restoreOriginalIme()
            } catch (restoreError: Exception) {
                Log.e(TAG, "Failed to restore IME after error", restoreError)
            }
            
            false
        }
    }
    
    /**
     * 发送清空文本广播
     */
    private fun sendClearBroadcast() {
        val intent = android.content.Intent("ADB_CLEAR_TEXT")
        context.sendBroadcast(intent)
        Log.d(TAG, "Sent clear text broadcast")
    }
    
    /**
     * 发送输入文本广播
     */
    private fun sendInputBroadcast(text: String) {
        val base64Text = Base64.encodeToString(
            text.toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP
        )
        
        val intent = android.content.Intent("ADB_INPUT_B64")
        intent.putExtra("msg", base64Text)
        context.sendBroadcast(intent)
        
        Log.d(TAG, "Sent input broadcast: '$text'")
    }
}
```

---

### 阶段2：修改现有代码

#### 2.1 更新MainActivity

```kotlin
// MainActivity.kt
class MainActivity : AppCompatActivity() {
    
    private lateinit var shizukuInputManager: ShizukuInputManager
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // 初始化Shizuku
        shizukuInputManager = ShizukuInputManager(this)
        
        // 检查Shizuku状态
        checkShizukuStatus()
    }
    
    private fun checkShizukuStatus() {
        if (!shizukuInputManager.isShizukuAvailable()) {
            showShizukuNotInstalledDialog()
            return
        }
        
        if (!shizukuInputManager.hasShizukuPermission()) {
            shizukuInputManager.requestShizukuPermission()
        }
    }
    
    private fun showShizukuNotInstalledDialog() {
        AlertDialog.Builder(this)
            .setTitle("需要安装Shizuku")
            .setMessage("""
                为了实现自动切换输入法，需要安装Shizuku应用。
                
                Shizuku可以让本应用在无Root环境下执行系统命令。
                
                安装步骤：
                1. 从Google Play或GitHub下载Shizuku
                2. 在Shizuku中开启"无线调试"
                3. 返回本应用，授予Shizuku权限
            """.trimIndent())
            .setPositiveButton("了解更多") { _, _ ->
                // 打开Shizuku GitHub页面
                val intent = Intent(Intent.ACTION_VIEW, 
                    Uri.parse("https://github.com/RikkaApps/Shizuku"))
                startActivity(intent)
            }
            .setNegativeButton("稍后") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }
}
```

#### 2.2 更新ActionHandler

```kotlin
// ActionHandler.kt
class ActionHandler(
    private val deviceController: DeviceController,
    private val inputManager: InputManager,
    private val shizukuInputManager: ShizukuInputManager? = null  // 新增
) {
    
    private suspend fun handleType(action: Action): ActionResult {
        val text = action.payload["text"] as? String 
            ?: return ActionResult(false, "Missing text parameter")
        
        // 优先使用Shizuku方案
        val success = if (shizukuInputManager != null && 
                          shizukuInputManager.hasShizukuPermission()) {
            shizukuInputManager.inputText(text)
        } else {
            // 回退到原方案（需要手动切换输入法）
            inputManager.inputText(text)
        }
        
        return ActionResult(success, if (success) "Text input completed" else "Text input failed")
    }
}
```

---

### 阶段3：用户引导流程

#### 3.1 首次启动检查

```kotlin
// 在使用必读页面添加Shizuku检查
class WelcomeFragment : Fragment() {
    
    private fun checkShizukuSetup(): Boolean {
        val shizukuManager = ShizukuInputManager(requireContext())
        
        return when {
            !shizukuManager.isShizukuAvailable() -> {
                showStatus("❌ 未安装Shizuku", "需要安装Shizuku以实现自动切换输入法")
                false
            }
            !shizukuManager.hasShizukuPermission() -> {
                showStatus("⚠️ 未授权Shizuku", "请授予Shizuku权限")
                false
            }
            else -> {
                showStatus("✅ Shizuku已就绪", "可以自动切换输入法")
                true
            }
        }
    }
}
```

#### 3.2 帮助文档

在`QUICK_START.md`中添加：

```markdown
## 可选：安装Shizuku实现自动切换输入法

### 为什么需要Shizuku？

默认情况下，您需要手动切换到ADB Keyboard才能输入文字。
安装Shizuku后，应用可以自动完成输入法切换，提升使用体验。

### 安装步骤

1. **下载Shizuku**
   - Google Play: https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api
   - GitHub: https://github.com/RikkaApps/Shizuku/releases

2. **启动Shizuku服务**
   - 打开Shizuku应用
   - 点击"通过无线调试启动"
   - 按照提示开启开发者选项和无线调试
   - 在Shizuku中输入配对码

3. **授权本应用**
   - 返回AutoGLM Phone
   - 应用会自动请求Shizuku权限
   - 点击"允许"

4. **完成！**
   - 现在执行任务时会自动切换输入法
   - 无需手动操作
```

---

## 📊 方案对比

| 特性 | 当前方案 | Shizuku方案 |
|------|---------|------------|
| 需要手动切换输入法 | ✅ 是 | ❌ 否 |
| 需要Root | ❌ 否 | ❌ 否 |
| 需要额外安装 | ADB Keyboard | ADB Keyboard + Shizuku |
| 用户体验 | ⭐⭐ | ⭐⭐⭐⭐⭐ |
| 开发复杂度 | 低 | 中 |
| 维护成本 | 低 | 中 |

---

## ⚠️ 注意事项

### 1. 兼容性

- **Android版本**: Shizuku需要Android 6.0+，无线调试需要Android 11+
- **设备限制**: 部分厂商可能限制无线调试功能

### 2. 用户教育

需要在应用中提供清晰的引导：
- Shizuku的作用
- 安装步骤
- 安全性说明

### 3. 降级方案

始终保留原有的手动切换方案作为备选：

```kotlin
// 检测Shizuku可用性，自动选择方案
val useShizuku = shizukuInputManager?.hasShizukuPermission() == true

if (useShizuku) {
    // 自动切换方案
    shizukuInputManager.inputText(text)
} else {
    // 手动切换方案（提示用户）
    showToast("请先切换到ADB Keyboard")
    inputManager.inputText(text)
}
```

---

## 🎯 实施优先级

### P0 - 核心功能（当前已完成）
- ✅ 基于剪贴板的输入方案
- ✅ ADB Keyboard集成

### P1 - 用户体验提升（建议实施）
- [ ] 集成Shizuku API
- [ ] 自动切换输入法
- [ ] 用户引导流程

### P2 - 高级功能（可选）
- [ ] 自动检测并安装ADB Keyboard
- [ ] 一键配置Shizuku
- [ ] 输入法切换动画

---

## 📚 参考资料

1. **Shizuku官方文档**: https://shizuku.rikka.app/
2. **Shizuku GitHub**: https://github.com/RikkaApps/Shizuku
3. **Shizuku API文档**: https://github.com/RikkaApps/Shizuku-API
4. **Android IME开发**: https://developer.android.com/guide/topics/text/creating-input-method

---

## 🤝 需要帮助？

如果需要以下内容的完整实现：
- [ ] ShizukuInputManager完整代码
- [ ] 权限请求流程
- [ ] 用户引导UI
- [ ] 错误处理机制

请告诉我，我可以提供详细的代码示例！

---

**文档版本**: v1.0  
**创建日期**: 2025-12-18  
**适用项目**: GLM-phone (Android原生版本)  
**技术方案**: Shizuku API集成
