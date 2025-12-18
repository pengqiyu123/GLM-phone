package com.autoglm.phone.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.TextView
import com.autoglm.phone.R

/**
 * Manages a floating overlay window that displays agent logs.
 * The window is semi-transparent (50% alpha) and can be dragged around the screen.
 */
class FloatingWindowManager(private val context: Context) {

    private val windowManager: WindowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var floatingView: View? = null
    private var isShowing = false
    private var isExpanded = false  // Start collapsed
    private var isTemporarilyHidden = false
    private var isTaskRunning = false
    
    // Store log text so it persists when collapsing/expanding
    private val logText = StringBuilder()
    
    // Window position tracking for drag
    private var initialX = 0
    private var initialY = 0
    private var initialTouchX = 0f
    private var initialTouchY = 0f
    private var isDragging = false
    private var windowParams: WindowManager.LayoutParams? = null

    /**
     * Shows the floating window overlay in collapsed state.
     * Requires SYSTEM_ALERT_WINDOW permission.
     */
    fun show() {
        if (isShowing || !hasOverlayPermission()) {
            android.util.Log.w("FloatingWindow", "Cannot show: isShowing=$isShowing, hasPermission=${hasOverlayPermission()}")
            return
        }

        try {
            showCollapsed()
            android.util.Log.d("FloatingWindow", "Floating window shown in collapsed state")
        } catch (e: Exception) {
            android.util.Log.e("FloatingWindow", "Failed to show floating window", e)
        }
    }
    
    /**
     * Shows the collapsed view (app icon with optional loading animation).
     */
    private fun showCollapsed() {
        // Inflate collapsed layout
        floatingView = LayoutInflater.from(context).inflate(R.layout.floating_window_collapsed, null)
        
        // Configure window layout parameters
        windowParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            getWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        
        windowParams?.gravity = Gravity.TOP or Gravity.END
        windowParams?.x = 0  // Stick to right edge
        windowParams?.y = 200
        
        // Set 80% transparency for collapsed state
        floatingView?.alpha = 0.8f
        
        // Update loading animation visibility based on task state
        updateLoadingAnimation()
        
        // Set up click to expand
        floatingView?.setOnClickListener {
            expandWindow()
        }
        
        // Set up drag functionality
        setupDragListener(windowParams!!)
        
        // Add view to window manager
        windowManager.addView(floatingView, windowParams)
        isShowing = true
        isExpanded = false
    }
    
    /**
     * Updates the loading animation visibility based on task running state.
     */
    private fun updateLoadingAnimation() {
        floatingView?.findViewById<android.widget.ProgressBar>(R.id.progress_loading)?.let { progressBar ->
            progressBar.visibility = if (isTaskRunning) View.VISIBLE else View.GONE
        }
    }
    
    /**
     * Expands the window to show full logs.
     * Cannot expand while task is running to avoid blocking touch events.
     */
    fun expandWindow() {
        if (!isShowing || isExpanded) {
            return
        }
        
        // Prevent expansion during task execution to avoid blocking touch events
        if (isTaskRunning) {
            android.util.Log.d("FloatingWindow", "Cannot expand window while task is running")
            return
        }
        
        try {
            // Remove collapsed view
            windowManager.removeView(floatingView)
            
            // Inflate expanded layout
            floatingView = LayoutInflater.from(context).inflate(R.layout.floating_window, null)
            
            // Update window params for expanded view
            windowParams?.width = WindowManager.LayoutParams.WRAP_CONTENT
            windowParams?.height = WindowManager.LayoutParams.WRAP_CONTENT
            windowParams?.gravity = Gravity.TOP or Gravity.START
            windowParams?.x = 50
            windowParams?.y = 200
            
            // Set 50% transparency
            floatingView?.alpha = 0.5f
            
            // Restore saved log text
            floatingView?.findViewById<TextView>(R.id.tv_log)?.text = logText.toString()
            
            // Auto-scroll to bottom
            floatingView?.post {
                val scrollView = floatingView?.findViewById<android.widget.ScrollView>(R.id.scroll_log)
                scrollView?.fullScroll(View.FOCUS_DOWN)
            }
            
            // Set up close button
            floatingView?.findViewById<ImageButton>(R.id.btn_close)?.setOnClickListener {
                hide()
            }
            
            // Set up collapse button
            floatingView?.findViewById<ImageButton>(R.id.btn_expand_collapse)?.setOnClickListener {
                collapseWindow()
            }
            
            // Set up drag functionality
            setupDragListener(windowParams!!)
            
            // Add expanded view
            windowManager.addView(floatingView, windowParams)
            isExpanded = true
            
            android.util.Log.d("FloatingWindow", "Window expanded with ${logText.length} chars of log")
        } catch (e: Exception) {
            android.util.Log.e("FloatingWindow", "Failed to expand window", e)
        }
    }
    
    /**
     * Collapses the window back to app icon.
     */
    private fun collapseWindow() {
        if (!isShowing || !isExpanded) {
            return
        }
        
        try {
            // Remove expanded view
            windowManager.removeView(floatingView)
            
            // Show collapsed view again (with correct animation state)
            showCollapsed()
            
            android.util.Log.d("FloatingWindow", "Window collapsed")
        } catch (e: Exception) {
            android.util.Log.e("FloatingWindow", "Failed to collapse window", e)
        }
    }
    
    /**
     * Marks task as running (shows/hides loading animation).
     * Also collapses window if it's expanded to avoid blocking touch events.
     */
    fun setTaskRunning(running: Boolean) {
        isTaskRunning = running
        
        // If task is starting and window is expanded, collapse it
        if (running && isExpanded) {
            android.util.Log.d("FloatingWindow", "Task starting - collapsing window to avoid blocking touches")
            collapseWindow()
        }
        
        // Update loading animation if window is collapsed
        if (!isExpanded) {
            updateLoadingAnimation()
        }
    }

    /**
     * Hides the floating window overlay.
     */
    fun hide() {
        if (!isShowing || floatingView == null) {
            return
        }

        try {
            windowManager.removeView(floatingView)
            floatingView = null
            isShowing = false
            isTemporarilyHidden = false
            android.util.Log.d("FloatingWindow", "Floating window hidden")
        } catch (e: Exception) {
            android.util.Log.e("FloatingWindow", "Failed to hide floating window", e)
        }
    }
    
    /**
     * Temporarily hides the floating window (for screenshot).
     * The window can be restored with restoreVisibility().
     */
    fun temporarilyHide() {
        if (!isShowing || floatingView == null) {
            return
        }
        
        try {
            floatingView?.visibility = View.GONE
            isTemporarilyHidden = true
            android.util.Log.d("FloatingWindow", "Floating window temporarily hidden")
        } catch (e: Exception) {
            android.util.Log.e("FloatingWindow", "Failed to temporarily hide", e)
        }
    }
    
    /**
     * Restores the floating window visibility after temporarilyHide().
     */
    fun restoreVisibility() {
        if (!isShowing || floatingView == null || !isTemporarilyHidden) {
            return
        }
        
        try {
            floatingView?.visibility = View.VISIBLE
            isTemporarilyHidden = false
            android.util.Log.d("FloatingWindow", "Floating window visibility restored")
        } catch (e: Exception) {
            android.util.Log.e("FloatingWindow", "Failed to restore visibility", e)
        }
    }

    /**
     * Updates the log content displayed in the floating window.
     * Does NOT auto-expand during task execution to avoid blocking touch events.
     */
    fun updateLog(message: String) {
        // Save log text to StringBuilder
        if (logText.isNotEmpty()) {
            logText.append("\n")
        }
        logText.append(message)
        
        // If window is expanded, update the TextView
        floatingView?.findViewById<TextView>(R.id.tv_log)?.let { textView ->
            // Run on main thread
            textView.post {
                textView.text = logText.toString()
                
                // Auto-scroll to bottom
                textView.post {
                    val scrollView = floatingView?.findViewById<android.widget.ScrollView>(R.id.scroll_log)
                    scrollView?.fullScroll(View.FOCUS_DOWN)
                }
            }
        }
    }

    /**
     * Checks if the floating window is currently showing.
     */
    fun isShowing(): Boolean = isShowing

    /**
     * Checks if the app has overlay permission.
     */
    fun hasOverlayPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true // Permission not required for API < 23
        }
    }

    /**
     * Requests overlay permission from the user.
     * Opens the system settings page for managing overlay permissions.
     */
    fun requestOverlayPermission(activity: Activity) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${activity.packageName}")
            )
            activity.startActivityForResult(intent, REQUEST_OVERLAY_PERMISSION)
        }
    }

    /**
     * Sets up touch listener for drag functionality.
     */
    private fun setupDragListener(params: WindowManager.LayoutParams) {
        floatingView?.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val deltaX = event.rawX - initialTouchX
                    val deltaY = event.rawY - initialTouchY
                    
                    // Consider it a drag if moved more than 10 pixels
                    if (Math.abs(deltaX) > 10 || Math.abs(deltaY) > 10) {
                        isDragging = true
                        params.x = initialX + deltaX.toInt()
                        params.y = initialY + deltaY.toInt()
                        windowManager.updateViewLayout(floatingView, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    // If not dragging, allow expand (works both during and after task)
                    if (!isDragging && !isExpanded) {
                        expandWindow()
                    }
                    false
                }
                else -> false
            }
        }
    }
    
    /**
     * Extension function to convert dp to pixels.
     */
    private fun Int.dpToPx(): Int {
        val density = context.resources.displayMetrics.density
        return (this * density).toInt()
    }

    /**
     * Gets the appropriate window type based on API level.
     */
    private fun getWindowType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    companion object {
        const val REQUEST_OVERLAY_PERMISSION = 1001
    }
}
