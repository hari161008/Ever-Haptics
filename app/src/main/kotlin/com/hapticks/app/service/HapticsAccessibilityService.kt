package com.hapticks.app.service

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import com.hapticks.app.HapticksApp
import com.hapticks.app.data.HapticsSettings
import com.hapticks.app.haptics.CustomHapticSequence
import com.hapticks.app.haptics.HapticEngine
import com.hapticks.app.service.accessibility.EdgeBackOverlayController
import com.hapticks.app.service.accessibility.StatusBarOverlayController
import com.hapticks.app.service.accessibility.isAccessibilityEventFromOwnApplication
import com.hapticks.app.service.accessibility.interacted.InteractableViewHaptics
import com.hapticks.app.service.accessibility.scrolled.ScrollContentVibration
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

class HapticsAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, t -> android.util.Log.w("Hapticks", "Coroutine failed", t) })
    private var settingsJob: Job? = null

    @Volatile private var current: HapticsSettings = HapticsSettings.Default

    private lateinit var engine: HapticEngine
    private lateinit var audioManager: AudioManager
    private val vibrator: Vibrator by lazy {
        (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
    }

    private var chargingReceiver: BroadcastReceiver? = null
    private var brightnessObserver: ContentObserver? = null
    private var unlockReceiver: BroadcastReceiver? = null
    private var screenReceiver: BroadcastReceiver? = null
    private var powerSaveReceiver: BroadcastReceiver? = null
    private var edgeBackController: EdgeBackOverlayController? = null
    private var statusBarOverlayController: StatusBarOverlayController? = null
    @Volatile private var lastImeTopPx: Int? = null

    // Debounce for navbar haptics — prevents multiple fires per gesture
    @Volatile private var lastNavBarHapticMs: Long = 0L
    private val navBarDebounceMs = 220L
    @Volatile private var lastActiveAppPackage: String? = null
    @Volatile private var cachedLauncherPackages: Set<String>? = null

    // Debounce for keyboard haptics
    @Volatile private var lastKeyboardHapticMs: Long = 0L
    private val keyboardDebounceMs = 30L

    // Debounce for brightness haptics
    @Volatile private var lastBrightnessHapticMs: Long = 0L
    private val brightnessDebounceMs = 45L

    // Status bar expand/collapse tracking
    @Volatile private var statusBarExpanded = false
    @Volatile private var lastStatusBarHapticMs = 0L
    private val STATUS_BAR_DEBOUNCE_MS = 350L

    override fun onServiceConnected() {
        super.onServiceConnected()
        val app = application as HapticksApp
        engine = app.hapticEngine
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        edgeBackController = EdgeBackOverlayController(
            service = this,
            engine = engine,
            playCustomSequence = { seq -> scope.launch { playCustomSequence(seq) } },
        )
        statusBarOverlayController = StatusBarOverlayController(
            service = this,
            onExpandTriggered = { triggerStatusBarExpandHaptic() },
        )
        applyEventMask(HapticsSettings.Default)
        settingsJob = app.preferences.settings
            .distinctUntilChanged()
            .onEach { snapshot ->
                current = snapshot
                applyEventMask(snapshot)
                updateChargingReceiver(snapshot)
                updateBrightnessObserver(snapshot)
                updateUnlockReceiver(snapshot)
                updateScreenReceiver(snapshot)
                updatePowerSaveReceiver(snapshot)
                lastImeTopPx = if (snapshot.edgeBackEnabled) {
                    EdgeBackOverlayController.computeImeTopPx(windows, resources.displayMetrics.density)
                } else null
                val batterySaver = isBatterySaverActive()
                edgeBackController?.update(snapshot, lastImeTopPx, batterySaver)
                statusBarOverlayController?.update(snapshot, batterySaver)
            }
            .launchIn(scope)
    }

    private fun playCustomOrPattern(seq: CustomHapticSequence, playPattern: () -> Unit) {
        if (!seq.isEmpty) scope.launch { playCustomSequence(seq) }
        else playPattern()
    }

    private suspend fun playCustomSequence(seq: CustomHapticSequence) {
        val sorted = seq.beats.sortedBy { it.offsetMs }
        val startMs = System.currentTimeMillis()
        for (beat in sorted) {
            val now = System.currentTimeMillis() - startMs
            val waitMs = beat.offsetMs - now
            if (waitMs > 0) delay(waitMs)
            engine.playOneShot(60L, beat.amplitude)
        }
    }

    private fun updateChargingReceiver(settings: HapticsSettings) {
        if (settings.globalEnabled && settings.chargingVibEnabled) {
            if (chargingReceiver == null) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        val s = current
                        if (!s.globalEnabled || !s.chargingVibEnabled) return
                        if (s.batterySaverDetectionEnabled && isBatterySaverActive()) return
                        val shouldPlay = when (intent?.action) {
                            Intent.ACTION_POWER_CONNECTED -> s.chargingVibOnConnect
                            Intent.ACTION_POWER_DISCONNECTED -> s.chargingVibOnDisconnect
                            else -> false
                        }
                        if (shouldPlay) playCustomOrPattern(s.chargingVibCustomSequence) { engine.play(s.chargingVibPattern, s.chargingVibIntensity) }
                    }
                }
                val filter = IntentFilter().apply { addAction(Intent.ACTION_POWER_CONNECTED); addAction(Intent.ACTION_POWER_DISCONNECTED) }
                registerReceiver(receiver, filter)
                chargingReceiver = receiver
            }
        } else {
            chargingReceiver?.let { try { unregisterReceiver(it) } catch (_: Exception) {}; chargingReceiver = null }
        }
    }

    private fun playBrightnessHaptic(s: HapticsSettings) {
        val now = System.currentTimeMillis()
        if (now - lastBrightnessHapticMs < brightnessDebounceMs) return
        lastBrightnessHapticMs = now
        playCustomOrPattern(s.brightnessHapticCustomSequence) {
            engine.play(s.brightnessHapticPattern, s.brightnessHapticIntensity, 0L)
        }
    }

    private fun updateBrightnessObserver(settings: HapticsSettings) {
        if (settings.globalEnabled && settings.brightnessHapticEnabled) {
            if (brightnessObserver == null) {
                val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                    override fun onChange(selfChange: Boolean, uri: Uri?) {
                        val s = current
                        if (!s.globalEnabled || !s.brightnessHapticEnabled) return
                        if (s.batterySaverDetectionEnabled && isBatterySaverActive()) return
                        playBrightnessHaptic(s)
                    }
                }
                val uris = listOfNotNull(
                    Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS),
                    Settings.System.getUriFor("screen_brightness_float"),
                    Settings.System.getUriFor("screen_auto_brightness_adj"),
                )
                uris.forEach { uri ->
                    runCatching { contentResolver.registerContentObserver(uri, false, observer) }
                }
                brightnessObserver = observer
            }
        } else {
            brightnessObserver?.let { try { contentResolver.unregisterContentObserver(it) } catch (_: Exception) {}; brightnessObserver = null }
        }
    }

    private fun updateUnlockReceiver(settings: HapticsSettings) {
        if (settings.globalEnabled && settings.unlockHapticEnabled) {
            if (unlockReceiver == null) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        val s = current
                        if (!s.globalEnabled || !s.unlockHapticEnabled || intent?.action != Intent.ACTION_USER_PRESENT) return
                        if (s.batterySaverDetectionEnabled && isBatterySaverActive()) return
                        playCustomOrPattern(s.unlockHapticCustomSequence) { engine.play(s.unlockHapticPattern, s.unlockHapticIntensity) }
                    }
                }
                registerReceiver(receiver, IntentFilter(Intent.ACTION_USER_PRESENT))
                unlockReceiver = receiver
            }
        } else {
            unlockReceiver?.let { try { unregisterReceiver(it) } catch (_: Exception) {}; unlockReceiver = null }
        }
    }

    private fun updateScreenReceiver(settings: HapticsSettings) {
        if (settings.globalEnabled && settings.powerHapticEnabled) {
            if (screenReceiver == null) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        val s = current
                        if (!s.globalEnabled || !s.powerHapticEnabled) return
                        if (s.batterySaverDetectionEnabled && isBatterySaverActive()) return
                        when (intent?.action) {
                            Intent.ACTION_SCREEN_OFF -> playCustomOrPattern(s.powerHapticCustomSequence) { engine.play(s.powerHapticPattern, s.powerHapticIntensity) }
                            Intent.ACTION_SCREEN_ON -> playCustomOrPattern(s.powerHapticCustomSequence) { engine.play(s.powerHapticPattern, s.powerHapticIntensity, 200L) }
                        }
                    }
                }
                val filter = IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON) }
                registerReceiver(receiver, filter)
                screenReceiver = receiver
            }
        } else {
            screenReceiver?.let { try { unregisterReceiver(it) } catch (_: Exception) {}; screenReceiver = null }
        }
    }

    private fun updatePowerSaveReceiver(settings: HapticsSettings) {
        val needsBatteryMonitor = settings.globalEnabled &&
            settings.batterySaverDetectionEnabled &&
            (settings.edgeBackEnabled || (settings.statusBarHapticEnabled && settings.statusBarExpandEnabled))
        if (needsBatteryMonitor) {
            if (powerSaveReceiver == null) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(context: Context?, intent: Intent?) {
                        if (intent?.action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) {
                            val batterySaver = isBatterySaverActive()
                            edgeBackController?.update(current, lastImeTopPx, batterySaver)
                            statusBarOverlayController?.update(current, batterySaver)
                        }
                    }
                }
                registerReceiver(receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
                powerSaveReceiver = receiver
            }
        } else {
            powerSaveReceiver?.let { try { unregisterReceiver(it) } catch (_: Exception) {}; powerSaveReceiver = null }
        }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val s = current
        if (!s.globalEnabled) return false
        if (s.batterySaverDetectionEnabled && isBatterySaverActive()) return false
        when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (s.volumeHapticEnabled && event.action == KeyEvent.ACTION_DOWN) {
                    val atLimit = isVolumeAtLimit(event.keyCode)
                    val intensity = if (atLimit) 1.0f else s.volumeHapticIntensity
                    playCustomOrPattern(s.volumeHapticCustomSequence) { engine.play(s.volumeHapticPattern, intensity, 0L) }
                }
            }
            KeyEvent.KEYCODE_POWER -> {
                if (s.powerHapticEnabled && event.action == KeyEvent.ACTION_DOWN)
                    playCustomOrPattern(s.powerHapticCustomSequence) { engine.play(s.powerHapticPattern, s.powerHapticIntensity, 0L) }
            }
            KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_APP_SWITCH -> {
                if (s.navBarHapticEnabled && event.action == KeyEvent.ACTION_DOWN) {
                    triggerNavBarHaptic(s)
                }
            }
        }
        return false
    }

    private fun isVolumeAtLimit(keyCode: Int): Boolean = try {
        val stream = AudioManager.STREAM_MUSIC
        val cur = audioManager.getStreamVolume(stream)
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> cur >= audioManager.getStreamMaxVolume(stream)
            KeyEvent.KEYCODE_VOLUME_DOWN -> cur <= audioManager.getStreamMinVolume(stream)
            else -> false
        }
    } catch (_: Exception) { false }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val ev = event ?: return
        val s = current
        if (!s.globalEnabled) return
        if (s.batterySaverDetectionEnabled && isBatterySaverActive()) return
        val type = ev.eventType
        val pkg = ev.packageName?.toString()
        val fromOwnApp = isAccessibilityEventFromOwnApplication(ev)
        if (fromOwnApp && type != AccessibilityEvent.TYPE_VIEW_SCROLLED) return

        when (type) {
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                if (pkg == "com.android.systemui") {
                    if (s.statusBarHapticEnabled && (s.statusBarExpandEnabled || s.statusBarCollapseEnabled)) {
                        checkStatusBarShadeState(s, ev)
                    }
                    if (s.brightnessHapticEnabled && isBrightnessSliderEvent(ev)) {
                        playBrightnessHaptic(s)
                    }
                }
                if (s.tapEnabled && !s.tapExcludedPackages.contains(pkg) && InteractableViewHaptics.hasToggleLikeContentChange(ev)) {
                    if (!s.tapHapticCustomSequence.isEmpty) scope.launch { playCustomSequence(s.tapHapticCustomSequence) }
                    else InteractableViewHaptics.handle(engine, s, ev)
                }
            }

            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                // Navigation bar 3-button taps (SystemUI KeyButtonView / TYPE_NAVIGATION_BAR)
                if (s.navBarHapticEnabled && isNavBarButtonClick(ev, pkg)) {
                    triggerNavBarHaptic(s)
                    return
                }
                // Keyboard haptics: detect clicks on IME / keyboard views
                if (s.keyboardHapticEnabled) {
                    val now = System.currentTimeMillis()
                    val sourceClass = ev.className?.toString() ?: ""
                    val isKeyboardEvent = isKeyboardPackage(pkg) ||
                            sourceClass.contains("Keyboard", ignoreCase = true) ||
                            sourceClass.endsWith("Key", ignoreCase = true)
                    if (isKeyboardEvent && now - lastKeyboardHapticMs >= keyboardDebounceMs) {
                        lastKeyboardHapticMs = now
                        playCustomOrPattern(s.keyboardHapticCustomSequence) { engine.play(s.keyboardHapticPattern, s.keyboardHapticIntensity, 0L) }
                        return
                    }
                }
                if (s.tapEnabled && !s.tapExcludedPackages.contains(pkg)) {
                    if (!s.tapHapticCustomSequence.isEmpty) scope.launch { playCustomSequence(s.tapHapticCustomSequence) }
                    else InteractableViewHaptics.handle(engine, s, ev)
                }
            }

            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> {
                // Keyboard haptics via text change (catches software keyboard typing)
                if (s.keyboardHapticEnabled) {
                    val now = System.currentTimeMillis()
                    if (now - lastKeyboardHapticMs >= keyboardDebounceMs) {
                        lastKeyboardHapticMs = now
                        playCustomOrPattern(s.keyboardHapticCustomSequence) { engine.play(s.keyboardHapticPattern, s.keyboardHapticIntensity, 0L) }
                    }
                }
            }

            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (s.navBarHapticEnabled) {
                    handleNavBarWindowTransition(s, ev, pkg)
                }
                if (s.statusBarHapticEnabled && (s.statusBarExpandEnabled || s.statusBarCollapseEnabled)) {
                    checkStatusBarShadeState(s, ev)
                }
                if (s.edgeBackEnabled) {
                    val imeTop = EdgeBackOverlayController.computeImeTopPx(windows, resources.displayMetrics.density)
                    if (imeTop != lastImeTopPx) {
                        lastImeTopPx = imeTop
                        edgeBackController?.update(s, imeTop, false)
                    }
                }
            }

            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> {
                if (s.navBarHapticEnabled) {
                    handleNavBarWindowsChanged(s)
                }
                if (s.statusBarHapticEnabled && (s.statusBarExpandEnabled || s.statusBarCollapseEnabled)) {
                    checkStatusBarShadeState(s, ev)
                }
                if (s.edgeBackEnabled) {
                    val imeTop = EdgeBackOverlayController.computeImeTopPx(windows, resources.displayMetrics.density)
                    if (imeTop != lastImeTopPx) {
                        lastImeTopPx = imeTop
                        edgeBackController?.update(s, imeTop, false)
                    }
                }
            }

            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                if (s.scrollEnabled && !s.scrollExcludedPackages.contains(pkg)) {
                    when (val scroll = ScrollContentVibration.onViewScrolled(ev, s)) {
                        is ScrollContentVibration.Decision.Play -> {
                            if (scroll.count <= 1) engine.play(s.scrollPattern, scroll.intensity, 0L)
                            else scope.launch { repeat(scroll.count) { i -> if (i > 0) delay(42L); engine.play(s.scrollPattern, scroll.intensity, 0L) } }
                        }
                        ScrollContentVibration.Decision.None -> Unit
                    }
                }
            }
        }
    }

    private fun isKeyboardPackage(pkg: String?): Boolean {
        if (pkg == null) return false
        return pkg.contains("keyboard", ignoreCase = true) ||
                pkg.contains("inputmethod", ignoreCase = true) ||
                pkg.contains("gboard", ignoreCase = true) ||
                pkg.contains("honeyboard", ignoreCase = true) ||
                pkg.contains("swiftkey", ignoreCase = true) ||
                pkg.contains("grammarly", ignoreCase = true) ||
                pkg.contains("fleksy", ignoreCase = true) ||
                pkg.contains("chrooma", ignoreCase = true) ||
                pkg.contains("touchpal", ignoreCase = true) ||
                pkg.contains("kika", ignoreCase = true) ||
                pkg == "com.google.android.inputmethod.latin"
    }

    override fun onInterrupt() = Unit

    private fun isBatterySaverActive(): Boolean =
        (getSystemService(POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true

    override fun onDestroy() {
        settingsJob?.cancel(); scope.cancel()
        chargingReceiver?.let { try { unregisterReceiver(it) } catch (_: Exception) {} }
        brightnessObserver?.let { try { contentResolver.unregisterContentObserver(it) } catch (_: Exception) {} }
        unlockReceiver?.let { try { unregisterReceiver(it) } catch (_: Exception) {} }
        screenReceiver?.let { try { unregisterReceiver(it) } catch (_: Exception) {} }
        powerSaveReceiver?.let { try { unregisterReceiver(it) } catch (_: Exception) {} }
        edgeBackController?.destroy()
        edgeBackController = null
        statusBarOverlayController?.destroy()
        statusBarOverlayController = null
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        statusBarExpanded = false
        edgeBackController?.onConfigurationChanged()
        statusBarOverlayController?.onConfigurationChanged()
    }

    private fun triggerNavBarHaptic(s: HapticsSettings) {
        val now = System.currentTimeMillis()
        if (now - lastNavBarHapticMs < navBarDebounceMs) return
        lastNavBarHapticMs = now
        playCustomOrPattern(s.navBarHapticCustomSequence) {
            engine.play(s.navBarHapticPattern, s.navBarHapticIntensity, 0L)
        }
    }

    private fun isNavBarButtonClick(ev: AccessibilityEvent, pkg: String?): Boolean {
        val source = runCatching { ev.source }.getOrNull()
        if (pkg != "com.android.systemui") {
            runCatching { source?.recycle() }
            return false
        }
        val window = runCatching { source?.window }.getOrNull()
        val isBottomSystemBar = if (window != null && window.type == AccessibilityWindowInfo.TYPE_SYSTEM) {
            val b = android.graphics.Rect()
            window.getBoundsInScreen(b)
            val screenHeight = resources.displayMetrics.heightPixels
            b.top >= (screenHeight * 0.85f) && b.height() <= (screenHeight * 0.20f)
        } else false
        if (isBottomSystemBar) {
            runCatching { source?.recycle() }
            return true
        }
        val className = ev.className?.toString().orEmpty()
        val viewId = runCatching { source?.viewIdResourceName }.getOrNull().orEmpty()
        val contentDesc = ev.contentDescription?.toString().orEmpty()
        val sourceDesc = runCatching { source?.contentDescription?.toString() }.getOrNull().orEmpty()
        runCatching { source?.recycle() }

        return className.contains("KeyButtonView", ignoreCase = true) ||
            className.contains("NavigationBar", ignoreCase = true) ||
            viewId.contains("back", ignoreCase = true) ||
            viewId.contains("home", ignoreCase = true) ||
            viewId.contains("recent", ignoreCase = true) ||
            viewId.contains("overview", ignoreCase = true) ||
            viewId.contains("ime_switcher", ignoreCase = true) ||
            viewId.contains("accessibility_button", ignoreCase = true) ||
            contentDesc.equals("Back", ignoreCase = true) ||
            contentDesc.equals("Home", ignoreCase = true) ||
            contentDesc.equals("Overview", ignoreCase = true) ||
            contentDesc.equals("Recents", ignoreCase = true) ||
            sourceDesc.equals("Back", ignoreCase = true) ||
            sourceDesc.equals("Home", ignoreCase = true) ||
            sourceDesc.equals("Overview", ignoreCase = true) ||
            sourceDesc.equals("Recents", ignoreCase = true)
    }

    private fun getLauncherPackages(): Set<String> {
        cachedLauncherPackages?.let { return it }
        val resolved = runCatching {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
                .mapNotNull { it.activityInfo?.packageName }
                .toSet()
        }.getOrDefault(emptySet())
        cachedLauncherPackages = resolved
        return resolved
    }

    private fun handleNavBarWindowTransition(s: HapticsSettings, ev: AccessibilityEvent, pkg: String?) {
        val className = ev.className?.toString().orEmpty()
        if (className.isBlank() ||
            className.contains("PopupWindow", ignoreCase = true) ||
            className.contains("Toast", ignoreCase = true) ||
            className.contains("DropDown", ignoreCase = true) ||
            className.contains("AutoComplete", ignoreCase = true) ||
            pkg == "android"
        ) return

        // Recents / Overview screen in SystemUI or Launcher
        if ((pkg == "com.android.systemui" || pkg in getLauncherPackages()) &&
            (className.contains("Recents", ignoreCase = true) ||
                className.contains("Overview", ignoreCase = true) ||
                className.contains("TaskView", ignoreCase = true))
        ) {
            triggerNavBarHaptic(s)
            return
        }

        if (pkg == null || pkg == "com.android.systemui" || isKeyboardPackage(pkg)) return

        val launchers = getLauncherPackages()
        val prev = lastActiveAppPackage
        lastActiveAppPackage = pkg

        // Transitioning back to Home/Launcher from an app (gesture home or 3-button home)
        if (pkg in launchers && prev != null && prev !in launchers) {
            triggerNavBarHaptic(s)
            return
        }

        // Real window change (e.g. back navigation between activities or apps)
        if (prev != null && prev != pkg) {
            triggerNavBarHaptic(s)
        }
    }

    private fun handleNavBarWindowsChanged(s: HapticsSettings) {
        val activePkg = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull() ?: return
        if (activePkg == "android" || activePkg == "com.android.systemui" || isKeyboardPackage(activePkg)) return
        val launchers = getLauncherPackages()
        val prev = lastActiveAppPackage
        if (activePkg != prev) {
            lastActiveAppPackage = activePkg
            if (activePkg in launchers && prev != null && prev !in launchers) {
                triggerNavBarHaptic(s)
            }
        }
    }

    private fun triggerStatusBarExpandHaptic() {
        val s = current
        if (!s.globalEnabled || !s.statusBarHapticEnabled || !s.statusBarExpandEnabled) return
        if (s.batterySaverDetectionEnabled && isBatterySaverActive()) return
        val now = System.currentTimeMillis()
        if (now - lastStatusBarHapticMs < STATUS_BAR_DEBOUNCE_MS) return
        statusBarExpanded = true
        lastStatusBarHapticMs = now
        playCustomOrPattern(s.statusBarExpandCustomSequence) {
            engine.play(s.statusBarExpandPattern, s.statusBarExpandIntensity)
        }
    }

    private fun checkStatusBarShadeState(s: HapticsSettings, ev: AccessibilityEvent? = null) {
        val keyguardManager = getSystemService(KeyguardManager::class.java)
        if (keyguardManager?.isKeyguardLocked == true) {
            statusBarExpanded = false
            return
        }

        val metrics = resources.displayMetrics
        val screenWidth = metrics.widthPixels
        val screenHeight = metrics.heightPixels
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        val statusBarHeight = if (resourceId > 0) resources.getDimensionPixelSize(resourceId) else 100

        val allWindows = windows
        val isShadeWindowPresent = allWindows?.any { w ->
            val pkg = runCatching { w.root?.packageName?.toString() }.getOrNull()
            val isSystemUiOrSys = w.type == AccessibilityWindowInfo.TYPE_SYSTEM || pkg == "com.android.systemui"
            if (!isSystemUiOrSys) return@any false
            val b = android.graphics.Rect()
            w.getBoundsInScreen(b)
            val title = w.title?.toString().orEmpty()
            val hasShadeTitle = title.contains("notification", ignoreCase = true) ||
                title.contains("shade", ignoreCase = true) ||
                title.contains("quick settings", ignoreCase = true) ||
                title.contains("control center", ignoreCase = true) ||
                title.contains("status bar", ignoreCase = true)

            val wideEnough = b.width() >= screenWidth * 0.65f
            val notJustStatusBar = b.bottom > (statusBarHeight + 40)
            val notJustNavBar = b.top < (screenHeight * 0.80f)
            val tallShadeBounds = b.top <= (statusBarHeight + 80) && b.bottom >= (screenHeight * 0.18f)
            val titledShadeBounds = hasShadeTitle && b.height() >= (screenHeight * 0.15f)
            wideEnough && notJustStatusBar && notJustNavBar && (tallShadeBounds || titledShadeBounds)
        } ?: false

        val className = ev?.className?.toString().orEmpty()
        val isSystemUi = ev?.packageName == "com.android.systemui"
        val isSystemUiShadeEvent = isSystemUi && (
            className.contains("NotificationShade", ignoreCase = true) ||
                className.contains("StatusBarWindow", ignoreCase = true) ||
                className.contains("NotificationPanel", ignoreCase = true) ||
                className.contains("ShadeWindow", ignoreCase = true) ||
                className.contains("QuickSettings", ignoreCase = true) ||
                className.contains("ControlCenter", ignoreCase = true) ||
                className.contains("TrackingView", ignoreCase = true)
            )

        val now = System.currentTimeMillis()
        if (now - lastStatusBarHapticMs < STATUS_BAR_DEBOUNCE_MS) return

        if (!statusBarExpanded && (isShadeWindowPresent || isSystemUiShadeEvent)) {
            statusBarExpanded = true
            lastStatusBarHapticMs = now
            if (s.statusBarExpandEnabled) {
                playCustomOrPattern(s.statusBarExpandCustomSequence) {
                    engine.play(s.statusBarExpandPattern, s.statusBarExpandIntensity)
                }
            }
        } else if (statusBarExpanded && !isShadeWindowPresent) {
            statusBarExpanded = false
            lastStatusBarHapticMs = now
            if (s.statusBarCollapseEnabled) {
                playCustomOrPattern(s.statusBarCollapseCustomSequence) {
                    engine.play(s.statusBarCollapsePattern, s.statusBarCollapseIntensity)
                }
            }
        }
    }

    private fun applyEventMask(settings: HapticsSettings) {
        val info = serviceInfo ?: return
        var mask = InteractableViewHaptics.eventTypeMask(settings)
        if (settings.scrollEnabled) mask = mask or AccessibilityEvent.TYPE_VIEW_SCROLLED
        if (settings.navBarHapticEnabled) {
            mask = mask or AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOWS_CHANGED or
                AccessibilityEvent.TYPE_VIEW_CLICKED
        }
        if (settings.edgeBackEnabled) mask = mask or AccessibilityEvent.TYPE_WINDOWS_CHANGED or AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        if (settings.keyboardHapticEnabled) mask = mask or AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED or AccessibilityEvent.TYPE_VIEW_CLICKED
        if (settings.statusBarHapticEnabled && (settings.statusBarExpandEnabled || settings.statusBarCollapseEnabled)) {
            mask = mask or AccessibilityEvent.TYPE_WINDOWS_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        }
        if (settings.brightnessHapticEnabled) {
            mask = mask or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or AccessibilityEvent.TYPE_VIEW_SCROLLED
        }
        if (mask == 0) mask = AccessibilityEvent.TYPE_VIEW_CLICKED
        if (info.eventTypes == mask) return
        info.eventTypes = mask; serviceInfo = info
    }

    private fun isBrightnessSliderEvent(ev: AccessibilityEvent): Boolean {
        val cls = ev.className?.toString().orEmpty()
        if (cls.contains("SeekBar", ignoreCase = true) || cls.contains("Slider", ignoreCase = true)) {
            return true
        }
        val source = runCatching { ev.source }.getOrNull() ?: return false
        val srcCls = source.className?.toString().orEmpty()
        val viewId = source.viewIdResourceName.orEmpty()
        val desc = source.contentDescription?.toString().orEmpty()
        @Suppress("DEPRECATION")
        runCatching { source.recycle() }
        return srcCls.contains("SeekBar", ignoreCase = true) ||
            srcCls.contains("Slider", ignoreCase = true) ||
            viewId.contains("brightness", ignoreCase = true) ||
            desc.contains("brightness", ignoreCase = true)
    }
}
