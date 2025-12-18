# 构建说明

## 快速开始

### 1. 构建 APK

在项目根目录执行：

```bash
cd GLM-phone
./gradlew assembleDebug
```

或在 Windows 上：

```cmd
cd GLM-phone
gradlew.bat assembleDebug
```

### 2. 查找 APK

构建完成后，APK 文件位于：

```
GLM-phone/app/build/outputs/apk/debug/app-debug.apk
```

### 3. 安装到设备

**方法 A：使用 Gradle**
```bash
./gradlew installDebug
```

**方法 B：使用 ADB**
```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

**方法 C：手动安装**
1. 将 APK 文件复制到手机
2. 在手机上打开文件管理器
3. 点击 APK 文件安装

## 构建发布版本

### 1. 生成签名密钥（首次）

```bash
keytool -genkey -v -keystore autoglm.keystore -alias autoglm -keyalg RSA -keysize 2048 -validity 10000
```

### 2. 配置签名

在 `app/build.gradle.kts` 中添加：

```kotlin
android {
    signingConfigs {
        create("release") {
            storeFile = file("../autoglm.keystore")
            storePassword = "your_password"
            keyAlias = "autoglm"
            keyPassword = "your_password"
        }
    }
    
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
}
```

### 3. 构建发布版本

```bash
./gradlew assembleRelease
```

发布 APK 位于：
```
GLM-phone/app/build/outputs/apk/release/app-release.apk
```

## 清理构建

如果遇到构建问题，可以清理后重新构建：

```bash
./gradlew clean
./gradlew assembleDebug
```

## 常见问题

### Q: 构建失败，提示 SDK 版本问题

**解决方案**：
1. 打开 Android Studio
2. 打开 SDK Manager
3. 安装 Android SDK 36（或更新 `compileSdk` 到已安装的版本）

### Q: 构建失败，提示 Gradle 版本问题

**解决方案**：
```bash
./gradlew wrapper --gradle-version=8.5
```

### Q: 构建成功但安装失败

**解决方案**：
1. 检查设备是否允许安装未知来源应用
2. 卸载旧版本后重新安装
3. 使用 `adb install -r` 强制覆盖安装

### Q: 构建很慢

**解决方案**：
1. 在 `gradle.properties` 中添加：
```properties
org.gradle.daemon=true
org.gradle.parallel=true
org.gradle.caching=true
```

2. 增加 Gradle 内存：
```properties
org.gradle.jvmargs=-Xmx4096m
```

## 验证构建

### 1. 检查 APK 信息

```bash
aapt dump badging app/build/outputs/apk/debug/app-debug.apk
```

### 2. 查看版本信息

```bash
aapt dump badging app-debug.apk | grep version
```

应该显示：
```
versionCode='10' versionName='1.8.0'
```

### 3. 查看权限

```bash
aapt dump permissions app-debug.apk
```

## 下一步

构建完成后，请参考：
- [快速开始指南](QUICK_START.md) - 首次使用说明
- [内置输入法设置](BUILT_IN_IME_SETUP.md) - 输入法配置
- [测试指南](TESTING_GUIDE.md) - 功能测试

---

**版本**: v1.8.0  
**更新时间**: 2025-12-17
