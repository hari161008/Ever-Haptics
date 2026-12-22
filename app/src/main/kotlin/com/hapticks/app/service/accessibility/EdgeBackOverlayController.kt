package com.hapticks.app.service.accessibility

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Choreographer
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityWindowInfo
import androidx.core.graphics.ColorUtils
import com.hapticks.app.data.EdgeBackSide
import com.hapticks.app.data.HapticsSettings
import com.hapticks.app.data.ThemeMode
import com.hapticks.app.haptics.CustomHapticSequence
import com.hapticks.app.haptics.HapticEngine
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Manages thin edge-of-screen `TYPE_ACCESSIBILITY_OVERLAY` touch strips that exclude Android's
 * system edge-back gesture in that zone, render a lively spring-animated circular back indicator,
 * fire the user's configured haptic when armed, and perform `GLOBAL_ACTION_BACK` on release.
 */
class EdgeBackOverlayController(
    private val service: AccessibilityService,
    private val engine: HapticEngine,
    private val playCustomSequence: (CustomHapticSequence) -> Unit,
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
    private var currentImeTopPx: Int? = null
    private var batterySaverActive: Boolean = false
    private var destroyed = false

    private var leftStrip: EdgeStripView? = null
    private var rightStrip: EdgeStripView? = null
    private var indicatorView: EdgeBackIndicatorView? = null

    fun update(settings: HapticsSettings, imeTopPx: Int?, isBatterySaverActive: Boolean) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            applyUpdate(settings, imeTopPx, isBatterySaverActive)
        } else {
            mainHandler.post { applyUpdate(settings, imeTopPx, isBatterySaverActive) }
        }
    }

    fun onConfigurationChanged() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            applyUpdate(currentSettings, currentImeTopPx, batterySaverActive)
        } else {
            mainHandler.post { applyUpdate(currentSettings, currentImeTopPx, batterySaverActive) }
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
        removeIndicator()
    }

    private fun applyUpdate(settings: HapticsSettings, imeTopPx: Int?, isBatterySaverActive: Boolean) {
        if (destroyed) return
        currentSettings = settings
        currentImeTopPx = imeTopPx
        batterySaverActive = isBatterySaverActive

        val pausedByBattery = settings.batterySaverDetectionEnabled && isBatterySaverActive
        val active = settings.globalEnabled && settings.edgeBackEnabled && !pausedByBattery
        if (!active) {
            removeStrip(isLeft = true)
            removeStrip(isLeft = false)
            indicatorView?.cancelAndHide()
            return
        }

        val bounds = windowManager.maximumWindowMetrics.bounds
        val screenHeight = bounds.height().coerceAtLeast(1)
        val widthPx = dpToPx(settings.edgeBackWidthDp).roundToInt().coerceAtLeast(12)
        val desiredHeightPx = (screenHeight * settings.edgeBackHeightFraction)
            .roundToInt()
            .coerceIn(dpToPx(48f).roundToInt(), (screenHeight * 0.95f).roundToInt())

        // Keep the edge strip clear of the soft keyboard so edge keys (Q, P, A, L) remain clickable.
        val availableBottom = if (imeTopPx != null && imeTopPx > 0) {
            (imeTopPx - dpToPx(6f).roundToInt()).coerceAtLeast(0)
        } else {
            screenHeight
        }
        val minUsableHeight = dpToPx(60f).roundToInt()
        if (availableBottom < minUsableHeight) {
            removeStrip(isLeft = true)
            removeStrip(isLeft = false)
            indicatorView?.cancelAndHide()
            return
        }
        val heightPx = desiredHeightPx.coerceAtMost(availableBottom)

        val maxTop = (availableBottom - heightPx).coerceAtLeast(0)
        val topPx = (maxTop * settings.edgeBackVerticalPosition).roundToInt().coerceIn(0, maxTop)

        val wantLeft = settings.edgeBackSide == EdgeBackSide.BOTH || settings.edgeBackSide == EdgeBackSide.LEFT
        val wantRight = settings.edgeBackSide == EdgeBackSide.BOTH || settings.edgeBackSide == EdgeBackSide.RIGHT

        if (wantLeft) ensureStrip(isLeft = true, widthPx = widthPx, heightPx = heightPx, topPx = topPx)
        else removeStrip(isLeft = true)

        if (wantRight) ensureStrip(isLeft = false, widthPx = widthPx, heightPx = heightPx, topPx = topPx)
        else removeStrip(isLeft = false)

        indicatorView?.updatePalette(resolvePalette(settings))
    }

    private fun ensureStrip(isLeft: Boolean, widthPx: Int, heightPx: Int, topPx: Int) {
        val existing = if (isLeft) leftStrip else rightStrip
        val lp = createStripLayoutParams(isLeft, widthPx, heightPx, topPx)
        if (existing == null) {
            val strip = EdgeStripView(overlayContext, isLeft)
            runCatching {
                windowManager.addView(strip, lp)
                if (isLeft) leftStrip = strip else rightStrip = strip
            }.onFailure { err ->
                Log.w("EdgeBackOverlay", "Failed to add edge strip (isLeft=$isLeft)", err)
            }
        } else {
            runCatching { windowManager.updateViewLayout(existing, lp) }
                .onFailure { err -> Log.w("EdgeBackOverlay", "Failed to update edge strip (isLeft=$isLeft)", err) }
            existing.refreshExclusion()
        }
    }

    private fun removeStrip(isLeft: Boolean) {
        val view = if (isLeft) leftStrip else rightStrip
        if (view != null) {
            runCatching { windowManager.removeViewImmediate(view) }
            if (isLeft) leftStrip = null else rightStrip = null
        }
    }

    @SuppressLint("RtlHardcoded")
    private fun createStripLayoutParams(isLeft: Boolean, widthPx: Int, heightPx: Int, topPx: Int): WindowManager.LayoutParams {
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
            y = topPx
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
    }

    private fun showOrUpdateIndicator(isLeft: Boolean, touchY: Float, progress: Float, armed: Boolean) {
        if (destroyed) return
        val bounds = windowManager.maximumWindowMetrics.bounds
        val screenHeight = bounds.height().coerceAtLeast(1)
        val indWidth = dpToPx(156f).roundToInt()
        val indHeight = dpToPx(148f).roundToInt()
        val yPos = (touchY - indHeight / 2f).roundToInt().coerceIn(0, (screenHeight - indHeight).coerceAtLeast(0))

        var view = indicatorView
        if (view == null) {
            view = EdgeBackIndicatorView(overlayContext, resolvePalette(currentSettings)) {
                removeIndicator()
            }
            indicatorView = view
        }
        val lp = createIndicatorLayoutParams(isLeft, indWidth, indHeight, yPos)
        if (!view.isAttachedToWindow) {
            runCatching { windowManager.addView(view, lp) }
                .onFailure { err -> Log.w("EdgeBackOverlay", "Failed to add indicator view", err) }
        } else {
            runCatching { windowManager.updateViewLayout(view, lp) }
                .onFailure { err -> Log.w("EdgeBackOverlay", "Failed to update indicator view", err) }
        }
        view.updateDrag(isLeft = isLeft, progress = progress, armed = armed)
    }

    @SuppressLint("RtlHardcoded")
    private fun createIndicatorLayoutParams(isLeft: Boolean, widthPx: Int, heightPx: Int, yPos: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            widthPx,
            heightPx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or (if (isLeft) Gravity.LEFT else Gravity.RIGHT)
            x = 0
            y = yPos
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
    }

    private fun removeIndicator() {
        val view = indicatorView ?: return
        indicatorView = null
        if (view.isAttachedToWindow) {
            runCatching { windowManager.removeViewImmediate(view) }
        }
    }

    private fun playEdgeBackHaptic() {
        val s = currentSettings
        if (!s.globalEnabled || !s.edgeBackEnabled) return
        if (s.batterySaverDetectionEnabled && batterySaverActive) return
        if (!s.edgeBackCustomSequence.isEmpty) {
            playCustomSequence(s.edgeBackCustomSequence)
        } else {
            engine.play(s.edgeBackPattern, s.edgeBackIntensity, 0L)
        }
    }

    private fun dpToPx(dp: Float): Float = dp * service.resources.displayMetrics.density

    private fun resolvePalette(settings: HapticsSettings): IndicatorPalette {
        val nightFlags = service.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val isDark = when (settings.themeMode) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.SYSTEM -> nightFlags == Configuration.UI_MODE_NIGHT_YES
        }
        val primary: Int
        val onPrimary: Int
        if (settings.useDynamicColors) {
            primary = service.getColor(
                if (isDark) android.R.color.system_accent1_200 else android.R.color.system_accent1_600
            )
            onPrimary = service.getColor(
                if (isDark) android.R.color.system_accent1_800 else android.R.color.system_accent1_0
            )
        } else {
            val hsl = FloatArray(3)
            ColorUtils.colorToHSL(settings.seedColor, hsl)
            val hue = hsl[0]
            val sat = hsl[1].coerceAtLeast(0.45f)
            primary = ColorUtils.HSLToColor(floatArrayOf(hue, sat.coerceIn(0.55f, 0.88f), if (isDark) 0.78f else 0.40f))
            onPrimary = if (isDark) {
                ColorUtils.HSLToColor(floatArrayOf(hue, sat.coerceIn(0.50f, 0.85f), 0.16f))
            } else {
                Color.WHITE
            }
        }
        val surface = if (isDark) Color.parseColor("#2B2B31") else Color.parseColor("#F7F7FC")
        val onSurface = if (isDark) Color.parseColor("#EFEFF4") else Color.parseColor("#1B1B1F")
        val rim = if (isDark) ColorUtils.setAlphaComponent(Color.WHITE, 46) else ColorUtils.setAlphaComponent(Color.BLACK, 22)
        return IndicatorPalette(
            primary = primary,
            onPrimary = onPrimary,
            surface = surface,
            onSurface = onSurface,
            rim = rim,
        )
    }

    companion object {
        fun computeImeTopPx(windows: List<AccessibilityWindowInfo>?, density: Float): Int? {
            if (windows.isNullOrEmpty()) return null
            val minRealImeHeightPx = (120f * density).roundToInt()
            var minTop: Int? = null
            val rect = Rect()
            for (window in windows) {
                if (window.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD) {
                    window.getBoundsInScreen(rect)
                    if (rect.height() >= minRealImeHeightPx) {
                        minTop = if (minTop == null) rect.top else minOf(minTop, rect.top)
                    }
                }
            }
            return minTop
        }
    }

    private data class IndicatorPalette(
        val primary: Int,
        val onPrimary: Int,
        val surface: Int,
        val onSurface: Int,
        val rim: Int,
    )

    @SuppressLint("ViewConstructor")
    private inner class EdgeStripView(
        context: Context,
        private val isLeft: Boolean,
    ) : View(context) {
        init {
            // A near-zero alpha fill ensures SurfaceFlinger allocates a real surface so
            // DisplayContent registers systemGestureExclusionRects and touch hit-testing.
            setBackgroundColor(Color.argb(1, 0, 0, 0))
            isClickable = true
        }

        private var tracking = false
        private var armed = false
        private var cancelledForScroll = false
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
                    armed = false
                    cancelledForScroll = false
                    showOrUpdateIndicator(isLeft = isLeft, touchY = event.rawY, progress = 0.05f, armed = false)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!tracking || cancelledForScroll) return true
                    val inwardPx = if (isLeft) event.rawX - downRawX else downRawX - event.rawX
                    val verticalPx = abs(event.rawY - downRawY)
                    val verticalSlop = dpToPx(28f)
                    if (!armed && verticalPx > verticalSlop && verticalPx > inwardPx * 2.0f) {
                        cancelledForScroll = true
                        indicatorView?.cancelAndHide()
                        return true
                    }
                    val triggerPx = dpToPx(currentSettings.edgeBackSwipeDistanceDp).coerceAtLeast(1f)
                    val progress = (inwardPx / triggerPx).coerceIn(0f, 1.45f)
                    if (!armed && inwardPx >= triggerPx) {
                        armed = true
                        playEdgeBackHaptic()
                    } else if (armed && inwardPx < triggerPx * 0.72f) {
                        armed = false
                    }
                    showOrUpdateIndicator(isLeft = isLeft, touchY = event.rawY, progress = progress, armed = armed)
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val shouldTrigger = tracking && !cancelledForScroll && armed
                    tracking = false
                    armed = false
                    cancelledForScroll = false
                    if (shouldTrigger) {
                        indicatorView?.finishTriggered()
                        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                    } else {
                        indicatorView?.cancelAndHide()
                    }
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    tracking = false
                    armed = false
                    cancelledForScroll = false
                    indicatorView?.cancelAndHide()
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }

    /**
     * Lively, spring-animated circular back button indicator drawn on a non-touchable overlay.
     * Features a soft circular backdrop with an inner rounded back arrow, bouncy scale pop
     * and expanding ring when armed, and smooth exit/collapse transitions.
     */
    @SuppressLint("ViewConstructor")
    private class EdgeBackIndicatorView(
        context: Context,
        private var palette: IndicatorPalette,
        private val onHidden: () -> Unit,
    ) : View(context) {

        private enum class Phase { HIDDEN, DRAGGING, TRIGGERED, CANCELLING }

        private val density = context.resources.displayMetrics.density
        private val circlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.25f * density }
        private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f * density }
        private val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f * density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        private val arrowPath = Path()

        private var phase = Phase.HIDDEN
        private var isLeft = true
        private var targetDragProgress = 0f
        private var targetArmed = false

        // Spring-driven visual state
        private var slidePx = 0f
        private var slideVel = 0f
        private var scale = 0.2f
        private var scaleVel = 0f
        private var armBlend = 0f
        private var arrowKickPx = 0f
        private var arrowKickVel = 0f
        private var alpha = 0f
        private var rippleProgress = 1f
        private var rippleActive = false

        private var lastFrameNs = 0L
        private var loopRunning = false

        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!loopRunning) return
                val dt = if (lastFrameNs == 0L) 1f / 60f else ((frameTimeNanos - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.033f)
                lastFrameNs = frameTimeNanos
                val keepGoing = stepPhysics(dt)
                invalidate()
                if (keepGoing) {
                    Choreographer.getInstance().postFrameCallback(this)
                } else {
                    loopRunning = false
                    lastFrameNs = 0L
                    if (phase == Phase.HIDDEN || phase == Phase.TRIGGERED || phase == Phase.CANCELLING) {
                        if (alpha <= 0.01f) {
                            phase = Phase.HIDDEN
                            onHidden()
                        }
                    }
                }
            }
        }

        fun updatePalette(newPalette: IndicatorPalette) {
            palette = newPalette
            invalidate()
        }

        fun updateDrag(isLeft: Boolean, progress: Float, armed: Boolean) {
            this.isLeft = isLeft
            this.targetDragProgress = progress
            val justArmed = !this.targetArmed && armed
            val justDisarmed = this.targetArmed && !armed
            this.targetArmed = armed
            if (phase == Phase.HIDDEN || phase == Phase.CANCELLING || phase == Phase.TRIGGERED) {
                slidePx = -16f * density
                slideVel = 0f
                scale = 0.35f
                scaleVel = 0f
                alpha = 0f
                armBlend = if (armed) 1f else 0f
            }
            phase = Phase.DRAGGING
            if (justArmed) {
                scaleVel += 4.2f
                arrowKickVel += (if (isLeft) 1f else -1f) * 130f * density
                rippleProgress = 0f
                rippleActive = true
            } else if (justDisarmed) {
                scaleVel -= 2.2f
            }
            ensureLoop()
        }

        fun finishTriggered() {
            if (phase == Phase.HIDDEN) return
            phase = Phase.TRIGGERED
            scaleVel += 5.0f
            rippleProgress = 0f
            rippleActive = true
            ensureLoop()
        }

        fun cancelAndHide() {
            if (phase == Phase.HIDDEN) return
            phase = Phase.CANCELLING
            targetArmed = false
            ensureLoop()
        }

        private fun ensureLoop() {
            if (!loopRunning) {
                loopRunning = true
                lastFrameNs = 0L
                Choreographer.getInstance().postFrameCallback(frameCallback)
            }
        }

        override fun onDetachedFromWindow() {
            loopRunning = false
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            super.onDetachedFromWindow()
        }

        private fun stepPhysics(dt: Float): Boolean {
            val baseRadius = 23f * density
            val targetSlide: Float
            val targetScale: Float
            val targetAlpha: Float

            when (phase) {
                Phase.DRAGGING -> {
                    val eased = 1f - (1f - targetDragProgress.coerceIn(0f, 1f)).let { it * it }
                    val extraPull = ((targetDragProgress - 1f).coerceAtLeast(0f)) * 18f * density
                    targetSlide = 14f * density + eased * 44f * density + extraPull + (if (targetArmed) 6f * density else 0f)
                    targetScale = if (targetArmed) 1.04f else (0.45f + eased * 0.44f)
                    targetAlpha = (0.4f + eased * 0.6f).coerceIn(0f, 1f)
                }
                Phase.TRIGGERED -> {
                    targetSlide = slidePx + 18f * density * dt
                    targetScale = 1.24f
                    targetAlpha = 0f
                }
                Phase.CANCELLING, Phase.HIDDEN -> {
                    targetSlide = -baseRadius * 1.1f
                    targetScale = 0.2f
                    targetAlpha = 0f
                }
            }

            // Damped spring integration
            val slideStiff = 320f
            val slideDamp = 26f
            slideVel += ((targetSlide - slidePx) * slideStiff - slideVel * slideDamp) * dt
            slidePx += slideVel * dt

            val scaleStiff = if (phase == Phase.TRIGGERED) 260f else 360f
            val scaleDamp = 21f
            scaleVel += ((targetScale - scale) * scaleStiff - scaleVel * scaleDamp) * dt
            scale += scaleVel * dt

            val kickStiff = 420f
            val kickDamp = 24f
            arrowKickVel += ((0f - arrowKickPx) * kickStiff - arrowKickVel * kickDamp) * dt
            arrowKickPx += arrowKickVel * dt

            val blendTarget = if (targetArmed || phase == Phase.TRIGGERED) 1f else 0f
            armBlend += (blendTarget - armBlend) * (1f - kotlin.math.exp(-16f * dt))

            val alphaRate = if (phase == Phase.DRAGGING) 18f else 11f
            alpha += (targetAlpha - alpha) * (1f - kotlin.math.exp(-alphaRate * dt))

            if (rippleActive) {
                rippleProgress += dt * 2.6f
                if (rippleProgress >= 1f) {
                    rippleProgress = 1f
                    rippleActive = false
                }
            }

            val settled = when (phase) {
                Phase.DRAGGING -> abs(targetSlide - slidePx) < 0.25f &&
                    abs(slideVel) < 1f &&
                    abs(targetScale - scale) < 0.005f &&
                    abs(scaleVel) < 0.02f &&
                    abs(blendTarget - armBlend) < 0.01f &&
                    !rippleActive
                Phase.TRIGGERED, Phase.CANCELLING, Phase.HIDDEN -> alpha <= 0.01f && !rippleActive
            }
            return !settled
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (alpha <= 0.01f) return

            val baseRadius = 22f * density
            val r = (baseRadius * scale).coerceAtLeast(1f)
            val cy = height / 2f
            val cx = if (isLeft) slidePx else width - slidePx

            // Compact hardware-accelerated radial elevation shadow
            val shadowRadius = r + 5.5f * density
            val shadowCenterY = cy + 1.8f * density
            val shadowPeak = (0.24f * alpha * 255f).roundToInt().coerceIn(0, 255)
            val shadowMid = (0.10f * alpha * 255f).roundToInt().coerceIn(0, 255)
            val shadowSoft = (0.02f * alpha * 255f).roundToInt().coerceIn(0, 255)
            shadowPaint.shader = RadialGradient(
                cx,
                shadowCenterY,
                shadowRadius,
                intArrayOf(
                    Color.argb(shadowPeak, 0, 0, 0),
                    Color.argb(shadowPeak, 0, 0, 0),
                    Color.argb(shadowMid, 0, 0, 0),
                    Color.argb(shadowSoft, 0, 0, 0),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, (r * 0.80f / shadowRadius).coerceIn(0.1f, 0.90f), (r * 0.98f / shadowRadius).coerceIn(0.2f, 0.95f), 0.95f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(cx, shadowCenterY, shadowRadius, shadowPaint)
            shadowPaint.shader = null

            // Threshold snap ripple ring
            if (rippleActive && rippleProgress < 1f) {
                val ringRadius = r * (1.02f + rippleProgress * 0.58f)
                val ringAlpha = ((1f - rippleProgress) * 0.42f * alpha * 255f).roundToInt().coerceIn(0, 255)
                ripplePaint.color = ColorUtils.setAlphaComponent(palette.primary, ringAlpha)
                canvas.drawCircle(cx, cy, ringRadius, ripplePaint)
            }

            // Circular container behind the back icon
            val fill = ColorUtils.blendARGB(palette.surface, palette.primary, armBlend)
            circlePaint.color = ColorUtils.setAlphaComponent(fill, (alpha * 255f).roundToInt().coerceIn(0, 255))
            canvas.drawCircle(cx, cy, r, circlePaint)

            val rimCol = ColorUtils.blendARGB(
                palette.rim,
                ColorUtils.setAlphaComponent(palette.onPrimary, 76),
                armBlend,
            )
            rimPaint.color = ColorUtils.setAlphaComponent(rimCol, ((Color.alpha(rimCol) / 255f) * alpha * 255f).roundToInt().coerceIn(0, 255))
            canvas.drawCircle(cx, cy, r - rimPaint.strokeWidth * 0.5f, rimPaint)

            // Crisp Material rounded Back Arrow pointing inward (→ on left edge, ← on right edge)
            val iconColor = ColorUtils.blendARGB(palette.onSurface, palette.onPrimary, armBlend)
            arrowPaint.color = ColorUtils.setAlphaComponent(iconColor, (alpha * 255f).roundToInt().coerceIn(0, 255))
            val arrowScale = scale.coerceIn(0.55f, 1.25f)
            arrowPaint.strokeWidth = 2.35f * density * arrowScale

            val dir = if (isLeft) 1f else -1f
            val ax = cx + arrowKickPx
            val halfSpan = 6.2f * density * arrowScale
            val headSize = 4.8f * density * arrowScale
            val tipX = ax + dir * halfSpan
            val tailX = ax - dir * halfSpan

            arrowPath.reset()
            // Horizontal shaft
            arrowPath.moveTo(tailX, cy)
            arrowPath.lineTo(tipX, cy)
            // Arrow head
            arrowPath.moveTo(tipX - dir * headSize, cy - headSize)
            arrowPath.lineTo(tipX, cy)
            arrowPath.lineTo(tipX - dir * headSize, cy + headSize)
            canvas.drawPath(arrowPath, arrowPaint)
        }
    }
}
