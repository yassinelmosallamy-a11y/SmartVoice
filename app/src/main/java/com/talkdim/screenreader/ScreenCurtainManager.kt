package com.talkdim.screenreader

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.view.View
import android.view.WindowManager

/**
 * يدير طبقة تعتيم الشاشة (Screen Curtain / Dimmer) ويعمل على جميع إصدارات أندرويد.
 * يمرر اللمس بالكامل للنظام عبر FLAG_NOT_TOUCHABLE و FLAG_NOT_FOCUSABLE
 * بحيث يظل الهاتف قابلاً للتحكم الكامل باللمس والاستكشاف الصوتي.
 */
class ScreenCurtainManager(private val context: Context) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var overlayView: View? = null

    val isShowing: Boolean
        get() = overlayView != null

    fun show(dimPercent: Int = PrefsManager.getDimPercent(context)) {
        val alpha = ((dimPercent.coerceIn(10, 100) / 100f) * 255).toInt()
        val color = Color.argb(alpha, 0, 0, 0)

        val currentView = overlayView
        if (currentView != null) {
            currentView.setBackgroundColor(color)
            return
        }

        val view = View(context).apply {
            setBackgroundColor(color)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }

        val windowType = when {
            context is AccessibilityService && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1 ->
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ->
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else ->
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )

        runCatching {
            windowManager.addView(view, params)
            overlayView = view
        }
    }

    fun hide() {
        overlayView?.let { view ->
            runCatching { windowManager.removeView(view) }
            overlayView = null
        }
    }

    fun updateOpacity(dimPercent: Int) {
        if (isShowing) {
            show(dimPercent)
        }
    }
}
