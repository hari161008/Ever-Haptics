package com.hapticks.app.service.accessibility

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.hapticks.app.data.HapticsSettings
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Workaround overlay for devices where SystemUI does not expose notification-shade accessibility
 * window/state events reliably. Places thin `TYPE_ACCESSIBILITY_OVERLAY` touch strips at the
 * top-left and top-right corners (in both portrait and landscape) that detect a downward swipe,
 * fire the configured status bar expand haptic, and open the notification shade via
 * `GLOBAL_ACTION_NOTIFICATIONS`.
 */
class StatusBarOverlayController(
    private val service: AccessibilityService,
    private val onExpandTriggered: () -> Unit,
) {
    private val overlayContext: Context by lazy {
        val dm = service.getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        if (display != null) {
            service.createDisplayContext(display)
                .createWindowContext(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, null)
        } else {
            service
        }
    }
    private val windowManager: WindowManager by lazy {
        overlayContext.getSystemService(WindowManager::class.java)
    }
    private val mainHandler = Handler(Looper.getMainLooper())

    private var currentSettings: HapticsSettings = HapticsSettings.Default
    private var batterySaverActive: Boolean = false
    private var destroyed = false

    private var topLeftStrip: TopCornerStripView? = null
    private var topRightStrip: TopCornerStripView? = null

    fun update(settings: HapticsSettings, isBatterySaverActive: Boolean) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            applyUpdate(settings, isBatterySaverActive)
        } else {
            mainHandler.post { applyUpdate(settings, isBatterySaverActive) }
        }
    }

    fun onConfigurationChanged() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            applyUpdate(currentSettings, batterySaverActive)
        } else {
            mainHandler.post { applyUpdate(currentSettings, batterySaverActive) }
        }
    }

    fun destroy() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            destroyInternal()
        } else {
            mainHandler.post { destroyInternal() }
        }
    }

    private fun destroyInternal() {
        destroyed = true
        removeStrip(isLeft = true)
        removeStrip(isLeft = false)
    }

    private fun applyUpdate(settings: HapticsSettings, isBatterySaverActive: Boolean) {
        if (destroyed) return
        currentSettings = settings
        batterySaverActive = isBatterySaverActive

        val pausedByBattery = settings.batterySaverDetectionEnabled && isBatterySaverActive
        val active = settings.globalEnabled &&
            settings.statusBarHapticEnabled &&
            settings.statusBarExpandEnabled &&
            !pausedByBattery

        if (!active) {
            removeStrip(isLeft = true)
            removeStrip(isLeft = false)
            return
        }

        val bounds = windowManager.maximumWindowMetrics.bounds
        val screenWidth = bounds.width().coerceAtLeast(1)
        val isLandscape = service.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE ||
            bounds.width() > bounds.height()

        val cornerWidthPx = if (isLandscape) {
            (screenWidth * 0.18f).roundToInt()
                .coerceIn(dpToPx(64f).roundToInt(), dpToPx(110f).roundToInt())
        } else {
            (screenWidth * 0.22f).roundToInt()
                .coerceIn(dpToPx(64f).roundToInt(), dpToPx(96f).roundToInt())
        }

        val statusBarResId = service.resources.getIdentifier("status_bar_height", "dimen", "android")
        val rawStatusBarHeight = if (statusBarResId > 0) {
            service.resources.getDimensionPixelSize(statusBarResId)
        } else {
            dpToPx(24f).roundToInt()
        }
        val cornerHeightPx = if (isLandscape) {
            rawStatusBarHeight.coerceIn(dpToPx(20f).roundToInt(), dpToPx(30f).roundToInt())
        } else {
            rawStatusBarHeight.coerceIn(dpToPx(22f).roundToInt(), dpToPx(34f).roundToInt())
        }

        ensureStrip(isLeft = true, widthPx = cornerWidthPx, heightPx = cornerHeightPx)
        ensureStrip(isLeft = false, widthPx = cornerWidthPx, heightPx = cornerHeightPx)
    }

    private fun ensureStrip(isLeft: Boolean, widthPx: Int, heightPx: Int) {
        val existing = if (isLeft) topLeftStrip else topRightStrip
        val lp = createStripLayoutParams(isLeft, widthPx, heightPx)
        if (existing == null) {
            val strip = TopCornerStripView(overlayContext)
            runCatching {
                windowManager.addView(strip, lp)
                if (isLeft) topLeftStrip = strip else topRightStrip = strip
            }.onFailure { err ->
                Log.w(TAG, "Failed to add top-corner strip (isLeft=$isLeft)", err)
            }
        } else {
            runCatching { windowManager.updateViewLayout(existing, lp) }
                .onFailure { err -> Log.w(TAG, "Failed to update top-corner strip (isLeft=$isLeft)", err) }
            existing.refreshExclusion()
        }
    }

    private fun removeStrip(isLeft: Boolean) {
        val view = if (isLeft) topLeftStrip else topRightStrip
        if (view != null) {
            runCatching { windowManager.removeViewImmediate(view) }
            if (isLeft) topLeftStrip = null else topRightStrip = null
        }
    }

    @SuppressLint("RtlHardcoded")
    private fun createStripLayoutParams(isLeft: Boolean, widthPx: Int, heightPx: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            widthPx,
            heightPx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or (if (isLeft) Gravity.LEFT else Gravity.RIGHT)
            x = 0
            y = 0
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
    }

    private fun dpToPx(dp: Float): Float = dp * service.resources.displayMetrics.density

    @SuppressLint("ViewConstructor")
    private inner class TopCornerStripView(context: Context) : View(context) {
        init {
            // Near-zero alpha ensures SurfaceFlinger allocates a real surface for touch hit-testing
            // and system gesture exclusion in both portrait and landscape.
            setBackgroundColor(Color.argb(1, 0, 0, 0))
            isClickable = true
        }

        private var tracking = false
        private var triggered = false
        private var cancelled = false
        private var downRawX = 0f
        private var downRawY = 0f

        override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
            super.onLayout(changed, left, top, right, bottom)
            refreshExclusion()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            refreshExclusion()
        }

        fun refreshExclusion() {
            if (width > 0 && height > 0) {
                systemGestureExclusionRects = listOf(Rect(0, 0, width, height))
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    tracking = true
                    triggered = false
                    cancelled = false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!tracking || triggered || cancelled) return true
                    val dy = event.rawY - downRawY
                    val dx = abs(event.rawX - downRawX)
                    val horizontalSlop = dpToPx(24f)
                    if (dx > horizontalSlop && dx > dy * 1.4f) {
                        cancelled = true
                        return true
                    }
                    val triggerDownPx = dpToPx(18f)
                    if (dy >= triggerDownPx && dy > dx) {
                        triggered = true
                        onExpandTriggered()
                        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
                    }
                    return true
                }
                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    tracking = false
                    triggered = false
                    cancelled = false
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }

    private companion object {
        const val TAG = "StatusBarOverlay"
    }
}
