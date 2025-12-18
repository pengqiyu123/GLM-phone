package com.autoglm.phone.device

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import java.nio.ByteBuffer

/**
 * 截图管理器
 * - API 33+: 使用 AccessibilityService.takeScreenshot()
 * - API 21-32: 使用 MediaProjection API
 */
class ScreenshotManager(private val service: AccessibilityService) {

    data class CaptureResult(
        val bitmap: Bitmap?,
        val width: Int,
        val height: Int
    )

    private var mediaProjection: MediaProjection? = null
    private var imageReader: ImageReader? = null
    private var virtualDisplay: VirtualDisplay? = null
    private val handler = Handler(Looper.getMainLooper())

    /**
     * 捕获屏幕截图
     * 优先使用 ADB 方法（无需权限），失败时回退到其他方法
     */
    fun capture(): CaptureResult? {
        // 优先尝试 ADB 截图（无需权限）
        val adbResult = captureWithAdb()
        if (adbResult != null) {
            return adbResult
        }
        
        // 回退到系统 API
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            captureWithAccessibility()
        } else {
            captureWithMediaProjection()
        }
    }
    
    /**
     * 使用 ADB 命令截图（无需权限，适用于开发/测试环境）
     */
    private fun captureWithAdb(): CaptureResult? {
        try {
            // 执行 screencap 命令保存到共享文件夹
            val screenshotPath = "/mnt/shared/Pictures/temp_screenshot.png"
            val process = Runtime.getRuntime().exec(arrayOf("screencap", "-p", screenshotPath))
            process.waitFor()
            
            if (process.exitValue() == 0) {
                // 读取截图文件
                val file = java.io.File(screenshotPath)
                if (file.exists()) {
                    val bitmap = android.graphics.BitmapFactory.decodeFile(screenshotPath)
                    if (bitmap != null) {
                        android.util.Log.d("ScreenshotManager", "ADB screenshot success: ${bitmap.width}x${bitmap.height}")
                        return CaptureResult(
                            bitmap = bitmap,
                            width = bitmap.width,
                            height = bitmap.height
                        )
                    }
                }
            }
        } catch (e: Exception) {
            android.util.Log.d("ScreenshotManager", "ADB screenshot failed: ${e.message}")
        }
        return null
    }

    /**
     * API 33+ 使用 AccessibilityService 截图
     */
    private fun captureWithAccessibility(): CaptureResult? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null

        var result: CaptureResult? = null
        val latch = java.util.concurrent.CountDownLatch(1)

        service.takeScreenshot(
            Display.DEFAULT_DISPLAY,
            { it.run() },
            object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                    val bmp = screenshot.hardwareBuffer?.let { buffer ->
                        Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace)
                    }
                    result = CaptureResult(
                        bitmap = bmp,
                        width = bmp?.width ?: 0,
                        height = bmp?.height ?: 0
                    )
                    latch.countDown()
                }

                override fun onFailure(errorCode: Int) {
                    android.util.Log.e("ScreenshotManager", "takeScreenshot failed with error code: $errorCode")
                    result = null
                    latch.countDown()
                }
            }
        )

        // 等待截图完成（最多 5 秒）
        latch.await(5, java.util.concurrent.TimeUnit.SECONDS)
        return result
    }

    /**
     * API 21-32 使用 MediaProjection 截图
     * 需要先调用 setupMediaProjection() 初始化
     */
    private fun captureWithMediaProjection(): CaptureResult? {
        if (mediaProjection == null) {
            // MediaProjection 未初始化，返回 null
            // 用户需要先授权 MediaProjection
            return null
        }

        try {
            val windowManager = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val metrics = DisplayMetrics()
            windowManager.defaultDisplay.getMetrics(metrics)
            val width = metrics.widthPixels
            val height = metrics.heightPixels
            val density = metrics.densityDpi

            // 创建 ImageReader
            if (imageReader == null) {
                imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            }

            // 创建 VirtualDisplay
            if (virtualDisplay == null) {
                virtualDisplay = mediaProjection?.createVirtualDisplay(
                    "ScreenCapture",
                    width, height, density,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                    imageReader?.surface,
                    null, null
                )
            }

            // 等待图像可用
            Thread.sleep(100)

            // 获取最新的图像
            val image = imageReader?.acquireLatestImage()
            val bitmap = image?.let { imageToBitmap(it, width, height) }
            image?.close()

            return CaptureResult(
                bitmap = bitmap,
                width = width,
                height = height
            )
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    /**
     * 将 Image 转换为 Bitmap
     */
    private fun imageToBitmap(image: Image, width: Int, height: Int): Bitmap? {
        val planes = image.planes
        val buffer: ByteBuffer = planes[0].buffer
        val pixelStride = planes[0].pixelStride
        val rowStride = planes[0].rowStride
        val rowPadding = rowStride - pixelStride * width

        val bitmap = Bitmap.createBitmap(
            width + rowPadding / pixelStride,
            height,
            Bitmap.Config.ARGB_8888
        )
        bitmap.copyPixelsFromBuffer(buffer)

        // 如果有 padding，裁剪到实际尺寸
        return if (rowPadding > 0) {
            Bitmap.createBitmap(bitmap, 0, 0, width, height)
        } else {
            bitmap
        }
    }

    /**
     * 直接设置 MediaProjection 对象（从 Activity 传递）
     */
    fun setMediaProjection(projection: MediaProjection?) {
        android.util.Log.d("ScreenshotManager", "接收 MediaProjection: $projection")
        this.mediaProjection = projection
    }
    
    /**
     * 设置 MediaProjection（用于 API < 33）
     * 需要从 Activity 的 onActivityResult 中调用
     * @deprecated 使用 setMediaProjection() 代替
     */
    @Deprecated("Use setMediaProjection() instead")
    fun setupMediaProjection(resultCode: Int, data: Intent?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // API 33+ 不需要 MediaProjection
            android.util.Log.d("ScreenshotManager", "API 33+, 不需要 MediaProjection")
            return
        }

        try {
            android.util.Log.d("ScreenshotManager", "开始设置 MediaProjection: resultCode=$resultCode, data=$data")
            val projectionManager = service.getSystemService(Context.MEDIA_PROJECTION_SERVICE) 
                as MediaProjectionManager
            android.util.Log.d("ScreenshotManager", "获取到 MediaProjectionManager: $projectionManager")
            
            mediaProjection = projectionManager.getMediaProjection(resultCode, data!!)
            android.util.Log.d("ScreenshotManager", "MediaProjection 设置成功: $mediaProjection")
        } catch (e: Exception) {
            android.util.Log.e("ScreenshotManager", "设置 MediaProjection 失败: ${e.message}", e)
            e.printStackTrace()
        }
    }

    /**
     * 检查是否需要 MediaProjection 权限
     */
    fun needsMediaProjectionPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU && mediaProjection == null
    }

    /**
     * 创建 MediaProjection 权限请求 Intent
     */
    fun createMediaProjectionIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return null
        }
        val projectionManager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) 
            as MediaProjectionManager
        return projectionManager.createScreenCaptureIntent()
    }

    /**
     * 释放资源
     */
    fun release() {
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.close()
        imageReader = null
        mediaProjection?.stop()
        mediaProjection = null
    }
}

