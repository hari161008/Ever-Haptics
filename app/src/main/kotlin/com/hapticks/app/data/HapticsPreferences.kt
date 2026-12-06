package com.hapticks.app.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hapticks.app.haptics.CustomHapticSequence
import com.hapticks.app.haptics.HapticBeat
import com.hapticks.app.haptics.HapticPattern
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.IOException

private val Context.hapticsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hapticks",
    produceMigrations = { ctx -> listOf(LegacyEverHapticsMigration(ctx)) },
)

/**
 * v5.x stored every setting in a DataStore file named "ever_haptics"; v6.0.0 switched to "hapticks"
 * without carrying anything over, so upgrading silently reset all toggles to their (mostly off)
 * defaults. This copies the old file into the current store once. Values the user already set in
 * the new store always win; only keys that are still absent are filled in from the old file.
 */
private class LegacyEverHapticsMigration(private val context: Context) : DataMigration<Preferences> {

    private fun legacyFile(): File = context.preferencesDataStoreFile(LEGACY_NAME)

    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        !currentData.contains(MIGRATED_FLAG) && legacyFile().let { it.exists() && it.length() > 0L }

    override suspend fun migrate(currentData: Preferences): Preferences {
        val merged = currentData.toMutablePreferences()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val legacy = PreferenceDataStoreFactory.create(scope = scope, produceFile = { legacyFile() })
            val old = withTimeoutOrNull(5_000L) { legacy.data.first() }
            old?.asMap()?.forEach { (key, value) -> merged.copyIfAbsent(key.name, value) }
        } catch (t: Throwable) {
            Log.w("HapticsPrefs", "Legacy settings migration skipped", t)
        } finally {
            scope.cancel()
        }
        merged[MIGRATED_FLAG] = true
        return merged
    }

    override suspend fun cleanUp() = Unit

    private fun MutablePreferences.copyIfAbsent(name: String, value: Any) {
        when (value) {
            is Boolean -> booleanPreferencesKey(name).let { if (!contains(it)) this[it] = value }
            is Int -> intPreferencesKey(name).let { if (!contains(it)) this[it] = value }
            is Long -> longPreferencesKey(name).let { if (!contains(it)) this[it] = value }
            is Float -> floatPreferencesKey(name).let { if (!contains(it)) this[it] = value }
            is Double -> doublePreferencesKey(name).let { if (!contains(it)) this[it] = value }
            is String -> stringPreferencesKey(name).let { if (!contains(it)) this[it] = value }
            is Set<*> -> stringSetPreferencesKey(name).let {
                if (!contains(it)) this[it] = value.filterIsInstance<String>().toSet()
            }
        }
    }

    private companion object {
        const val LEGACY_NAME = "ever_haptics"
        val MIGRATED_FLAG = booleanPreferencesKey("legacy_v5_migrated")
    }
}

class HapticsPreferences(context: Context) {
    private val dataStore = context.applicationContext.hapticsDataStore

    val settings: Flow<HapticsSettings> = dataStore.data
        .catch { throwable ->
            if (throwable is IOException) { Log.w(TAG, "DataStore read failed", throwable); emit(emptyPreferences()) }
            else throw throwable
        }
        .map { prefs ->
            HapticsSettings(
                globalEnabled = prefs[Keys.GLOBAL_ENABLED] ?: HapticsSettings.Default.globalEnabled,
                tapEnabled = prefs[Keys.TAP_ENABLED] ?: HapticsSettings.Default.tapEnabled,
                intensity = (prefs[Keys.INTENSITY] ?: HapticsSettings.Default.intensity).coerceIn(0f, 1f),
                pattern = HapticPattern.fromStorageKey(prefs[Keys.PATTERN]),
                tapHapticCustomSequence = parseCustomSequence(prefs[Keys.TAP_HAPTIC_CUSTOM_SEQUENCE]),
                scrollEnabled = prefs[Keys.SCROLL_ENABLED] ?: HapticsSettings.Default.scrollEnabled,
                scrollHapticEventsPerCm = (prefs[Keys.SCROLL_HAPTIC_EVENTS_PER_CM] ?: HapticsSettings.Default.scrollHapticEventsPerCm).coerceIn(HapticsSettings.MIN_SCROLL_EVENTS_PER_CM, HapticsSettings.MAX_SCROLL_EVENTS_PER_CM),
                scrollIntensity = (prefs[Keys.SCROLL_INTENSITY] ?: HapticsSettings.Default.scrollIntensity).coerceIn(0f, 1f),
                scrollIntensityEnabled = prefs[Keys.SCROLL_INTENSITY_ENABLED] ?: HapticsSettings.Default.scrollIntensityEnabled,
                scrollPattern = HapticPattern.fromStorageKey(prefs[Keys.SCROLL_PATTERN]).takeIf { prefs.contains(Keys.SCROLL_PATTERN) } ?: HapticsSettings.Default.scrollPattern,
                scrollVibrationsPerEvent = (prefs[Keys.SCROLL_VIBS_PER_EVENT] ?: HapticsSettings.Default.scrollVibrationsPerEvent).coerceIn(HapticsSettings.MIN_SCROLL_VIBS_PER_EVENT, HapticsSettings.MAX_SCROLL_VIBS_PER_EVENT),
                scrollVibrationsPerEventEnabled = prefs[Keys.SCROLL_VIBS_PER_EVENT_ENABLED] ?: HapticsSettings.Default.scrollVibrationsPerEventEnabled,
                scrollSpeedVibrationScale = (prefs[Keys.SCROLL_SPEED_VIB_SCALE] ?: HapticsSettings.Default.scrollSpeedVibrationScale).coerceIn(HapticsSettings.MIN_SCROLL_SPEED_VIB_SCALE, HapticsSettings.MAX_SCROLL_SPEED_VIB_SCALE),
                scrollSpeedVibrationEnabled = prefs[Keys.SCROLL_SPEED_VIB_ENABLED] ?: HapticsSettings.Default.scrollSpeedVibrationEnabled,
                scrollTailCutoffMs = (prefs[Keys.SCROLL_TAIL_CUTOFF_MS] ?: HapticsSettings.Default.scrollTailCutoffMs).coerceIn(HapticsSettings.MIN_SCROLL_TAIL_CUTOFF_MS, HapticsSettings.MAX_SCROLL_TAIL_CUTOFF_MS),
                scrollTailCutoffEnabled = prefs[Keys.SCROLL_TAIL_CUTOFF_ENABLED] ?: HapticsSettings.Default.scrollTailCutoffEnabled,
                scrollHorizontalEnabled = prefs[Keys.SCROLL_HORIZONTAL_ENABLED] ?: HapticsSettings.Default.scrollHorizontalEnabled,
                tapExcludedPackages = prefs[Keys.TAP_EXCLUDED_PACKAGES] ?: emptySet(),
                scrollExcludedPackages = prefs[Keys.SCROLL_EXCLUDED_PACKAGES] ?: emptySet(),
                chargingVibEnabled = prefs[Keys.CHARGING_VIB_ENABLED] ?: HapticsSettings.Default.chargingVibEnabled,
                chargingVibOnConnect = prefs[Keys.CHARGING_VIB_ON_CONNECT] ?: HapticsSettings.Default.chargingVibOnConnect,
                chargingVibOnDisconnect = prefs[Keys.CHARGING_VIB_ON_DISCONNECT] ?: HapticsSettings.Default.chargingVibOnDisconnect,
                chargingVibPattern = HapticPattern.fromStorageKey(prefs[Keys.CHARGING_VIB_PATTERN]).takeIf { prefs.contains(Keys.CHARGING_VIB_PATTERN) } ?: HapticsSettings.Default.chargingVibPattern,
                chargingVibIntensity = (prefs[Keys.CHARGING_VIB_INTENSITY] ?: HapticsSettings.Default.chargingVibIntensity).coerceIn(0f, 1f),
                chargingVibCustomSequence = parseCustomSequence(prefs[Keys.CHARGING_VIB_CUSTOM_SEQUENCE]),
                volumeHapticEnabled = prefs[Keys.VOLUME_HAPTIC_ENABLED] ?: HapticsSettings.Default.volumeHapticEnabled,
                volumeHapticPattern = HapticPattern.fromStorageKey(prefs[Keys.VOLUME_HAPTIC_PATTERN]).takeIf { prefs.contains(Keys.VOLUME_HAPTIC_PATTERN) } ?: HapticsSettings.Default.volumeHapticPattern,
                volumeHapticIntensity = (prefs[Keys.VOLUME_HAPTIC_INTENSITY] ?: HapticsSettings.Default.volumeHapticIntensity).coerceIn(0f, 1f),
                volumeHapticCustomSequence = parseCustomSequence(prefs[Keys.VOLUME_HAPTIC_CUSTOM_SEQUENCE]),
                powerHapticEnabled = prefs[Keys.POWER_HAPTIC_ENABLED] ?: HapticsSettings.Default.powerHapticEnabled,
                powerHapticPattern = HapticPattern.fromStorageKey(prefs[Keys.POWER_HAPTIC_PATTERN]).takeIf { prefs.contains(Keys.POWER_HAPTIC_PATTERN) } ?: HapticsSettings.Default.powerHapticPattern,
                powerHapticIntensity = (prefs[Keys.POWER_HAPTIC_INTENSITY] ?: HapticsSettings.Default.powerHapticIntensity).coerceIn(0f, 1f),
                powerHapticCustomSequence = parseCustomSequence(prefs[Keys.POWER_HAPTIC_CUSTOM_SEQUENCE]),
                brightnessHapticEnabled = prefs[Keys.BRIGHTNESS_HAPTIC_ENABLED] ?: HapticsSettings.Default.brightnessHapticEnabled,
                brightnessHapticPattern = HapticPattern.fromStorageKey(prefs[Keys.BRIGHTNESS_HAPTIC_PATTERN]).takeIf { prefs.contains(Keys.BRIGHTNESS_HAPTIC_PATTERN) } ?: HapticsSettings.Default.brightnessHapticPattern,
                brightnessHapticIntensity = (prefs[Keys.BRIGHTNESS_HAPTIC_INTENSITY] ?: HapticsSettings.Default.brightnessHapticIntensity).coerceIn(0f, 1f),
                brightnessHapticCustomSequence = parseCustomSequence(prefs[Keys.BRIGHTNESS_HAPTIC_CUSTOM_SEQUENCE]),
                navBarHapticEnabled = prefs[Keys.NAVBAR_HAPTIC_ENABLED] ?: HapticsSettings.Default.navBarHapticEnabled,
                navBarHapticPattern = HapticPattern.fromStorageKey(prefs[Keys.NAVBAR_HAPTIC_PATTERN]).takeIf { prefs.contains(Keys.NAVBAR_HAPTIC_PATTERN) } ?: HapticsSettings.Default.navBarHapticPattern,
                navBarHapticIntensity = (prefs[Keys.NAVBAR_HAPTIC_INTENSITY] ?: HapticsSettings.Default.navBarHapticIntensity).coerceIn(0f, 1f),
                navBarHapticCustomSequence = parseCustomSequence(prefs[Keys.NAVBAR_HAPTIC_CUSTOM_SEQUENCE]),
                edgeBackEnabled = prefs[Keys.EDGE_BACK_ENABLED] ?: HapticsSettings.Default.edgeBackEnabled,
                edgeBackSide = try { EdgeBackSide.valueOf(prefs[Keys.EDGE_BACK_SIDE] ?: HapticsSettings.Default.edgeBackSide.name) } catch (_: Exception) { EdgeBackSide.BOTH },
                edgeBackWidthDp = (prefs[Keys.EDGE_BACK_WIDTH_DP] ?: HapticsSettings.Default.edgeBackWidthDp).coerceIn(HapticsSettings.MIN_EDGE_BACK_WIDTH_DP, HapticsSettings.MAX_EDGE_BACK_WIDTH_DP),
                edgeBackSwipeDistanceDp = (prefs[Keys.EDGE_BACK_SWIPE_DISTANCE_DP] ?: HapticsSettings.Default.edgeBackSwipeDistanceDp).coerceIn(HapticsSettings.MIN_EDGE_BACK_SWIPE_DP, HapticsSettings.MAX_EDGE_BACK_SWIPE_DP),
                edgeBackHeightFraction = (prefs[Keys.EDGE_BACK_HEIGHT_FRACTION] ?: HapticsSettings.Default.edgeBackHeightFraction).coerceIn(HapticsSettings.MIN_EDGE_BACK_HEIGHT_FRACTION, HapticsSettings.MAX_EDGE_BACK_HEIGHT_FRACTION),
                edgeBackVerticalPosition = (prefs[Keys.EDGE_BACK_VERTICAL_POSITION] ?: HapticsSettings.Default.edgeBackVerticalPosition).coerceIn(0f, 1f),
                edgeBackPattern = HapticPattern.fromStorageKey(prefs[Keys.EDGE_BACK_PATTERN]).takeIf { prefs.contains(Keys.EDGE_BACK_PATTERN) } ?: HapticsSettings.Default.edgeBackPattern,
                edgeBackIntensity = (prefs[Keys.EDGE_BACK_INTENSITY] ?: HapticsSettings.Default.edgeBackIntensity).coerceIn(0f, 1f),
                edgeBackCustomSequence = parseCustomSequence(prefs[Keys.EDGE_BACK_CUSTOM_SEQUENCE]),
                statusBarHapticEnabled = prefs[Keys.STATUSBAR_HAPTIC_ENABLED] ?: HapticsSettings.Default.statusBarHapticEnabled,
                statusBarExpandEnabled = prefs[Keys.STATUSBAR_EXPAND_ENABLED] ?: HapticsSettings.Default.statusBarExpandEnabled,
                statusBarExpandPattern = HapticPattern.fromStorageKey(prefs[Keys.STATUSBAR_EXPAND_PATTERN]).takeIf { prefs.contains(Keys.STATUSBAR_EXPAND_PATTERN) } ?: HapticsSettings.Default.statusBarExpandPattern,
                statusBarExpandIntensity = (prefs[Keys.STATUSBAR_EXPAND_INTENSITY] ?: HapticsSettings.Default.statusBarExpandIntensity).coerceIn(0f, 1f),
                statusBarExpandCustomSequence = parseCustomSequence(prefs[Keys.STATUSBAR_EXPAND_CUSTOM_SEQUENCE]),
                statusBarCollapseEnabled = prefs[Keys.STATUSBAR_COLLAPSE_ENABLED] ?: HapticsSettings.Default.statusBarCollapseEnabled,
                statusBarCollapsePattern = HapticPattern.fromStorageKey(prefs[Keys.STATUSBAR_COLLAPSE_PATTERN]).takeIf { prefs.contains(Keys.STATUSBAR_COLLAPSE_PATTERN) } ?: HapticsSettings.Default.statusBarCollapsePattern,
                statusBarCollapseIntensity = (prefs[Keys.STATUSBAR_COLLAPSE_INTENSITY] ?: HapticsSettings.Default.statusBarCollapseIntensity).coerceIn(0f, 1f),
                statusBarCollapseCustomSequence = parseCustomSequence(prefs[Keys.STATUSBAR_COLLAPSE_CUSTOM_SEQUENCE]),
                unlockHapticEnabled = prefs[Keys.UNLOCK_HAPTIC_ENABLED] ?: HapticsSettings.Default.unlockHapticEnabled,
                unlockHapticPattern = HapticPattern.fromStorageKey(prefs[Keys.UNLOCK_HAPTIC_PATTERN]).takeIf { prefs.contains(Keys.UNLOCK_HAPTIC_PATTERN) } ?: HapticsSettings.Default.unlockHapticPattern,
                unlockHapticIntensity = (prefs[Keys.UNLOCK_HAPTIC_INTENSITY] ?: HapticsSettings.Default.unlockHapticIntensity).coerceIn(0f, 1f),
                unlockHapticCustomSequence = parseCustomSequence(prefs[Keys.UNLOCK_HAPTIC_CUSTOM_SEQUENCE]),
                useDynamicColors = prefs[Keys.USE_DYNAMIC_COLORS] ?: HapticsSettings.Default.useDynamicColors,
                themeMode = try { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: HapticsSettings.Default.themeMode.name) } catch (_: Exception) { ThemeMode.SYSTEM },
                amoledBlack = prefs[Keys.AMOLED_BLACK] ?: HapticsSettings.Default.amoledBlack,
                seedColor = prefs[Keys.SEED_COLOR] ?: HapticsSettings.Default.seedColor,
                customFontPath = prefs[Keys.CUSTOM_FONT_PATH],
                displayScale = (prefs[Keys.DISPLAY_SCALE] ?: HapticsSettings.Default.displayScale).coerceIn(0.70f, 1.40f),
                fontSizeScale = (prefs[Keys.FONT_SIZE_SCALE] ?: HapticsSettings.Default.fontSizeScale).coerceIn(0.70f, 1.40f),
                fontHeightScale = (prefs[Keys.FONT_HEIGHT_SCALE] ?: HapticsSettings.Default.fontHeightScale).coerceIn(0.70f, 1.50f),
                fontWidthScale = (prefs[Keys.FONT_WIDTH_SCALE] ?: HapticsSettings.Default.fontWidthScale).coerceIn(0.70f, 1.50f),
                fontWeightOverride = (prefs[Keys.FONT_WEIGHT_OVERRIDE] ?: HapticsSettings.Default.fontWeightOverride).coerceIn(100f, 900f),
                fontOrientation = (prefs[Keys.FONT_ORIENTATION] ?: HapticsSettings.Default.fontOrientation).coerceIn(-30f, 30f),
                fontRoundness = (prefs[Keys.FONT_ROUNDNESS] ?: HapticsSettings.Default.fontRoundness).coerceIn(0f, 1f),
                callHapticEnabled = prefs[Keys.CALL_HAPTIC_ENABLED] ?: HapticsSettings.Default.callHapticEnabled,
                callHapticPattern = HapticPattern.fromStorageKey(prefs[Keys.CALL_HAPTIC_PATTERN]).takeIf { prefs.contains(Keys.CALL_HAPTIC_PATTERN) } ?: HapticsSettings.Default.callHapticPattern,
                callHapticIntensity = (prefs[Keys.CALL_HAPTIC_INTENSITY] ?: HapticsSettings.Default.callHapticIntensity).coerceIn(0f, 1f),
                callHapticCustomSequence = parseCustomSequence(prefs[Keys.CALL_HAPTIC_CUSTOM_SEQUENCE]),
                callHapticAuto = prefs[Keys.CALL_HAPTIC_AUTO] ?: HapticsSettings.Default.callHapticAuto,
                callAutoSensitivity = (prefs[Keys.CALL_AUTO_SENSITIVITY] ?: HapticsSettings.Default.callAutoSensitivity).coerceIn(0f, 1f),
                callAutoStrength = (prefs[Keys.CALL_AUTO_STRENGTH] ?: HapticsSettings.Default.callAutoStrength).coerceIn(0f, 1f),
                notifHapticEnabled = prefs[Keys.NOTIF_HAPTIC_ENABLED] ?: HapticsSettings.Default.notifHapticEnabled,
                notifHapticPattern = HapticPattern.fromStorageKey(prefs[Keys.NOTIF_HAPTIC_PATTERN]).takeIf { prefs.contains(Keys.NOTIF_HAPTIC_PATTERN) } ?: HapticsSettings.Default.notifHapticPattern,
                notifHapticIntensity = (prefs[Keys.NOTIF_HAPTIC_INTENSITY] ?: HapticsSettings.Default.notifHapticIntensity).coerceIn(0f, 1f),
                notifHapticCustomSequence = parseCustomSequence(prefs[Keys.NOTIF_HAPTIC_CUSTOM_SEQUENCE]),
                alarmHapticEnabled = prefs[Keys.ALARM_HAPTIC_ENABLED] ?: HapticsSettings.Default.alarmHapticEnabled,
                alarmHapticPattern = HapticPattern.fromStorageKey(prefs[Keys.ALARM_HAPTIC_PATTERN]).takeIf { prefs.contains(Keys.ALARM_HAPTIC_PATTERN) } ?: HapticsSettings.Default.alarmHapticPattern,
                alarmHapticIntensity = (prefs[Keys.ALARM_HAPTIC_INTENSITY] ?: HapticsSettings.Default.alarmHapticIntensity).coerceIn(0f, 1f),
                alarmHapticCustomSequence = parseCustomSequence(prefs[Keys.ALARM_HAPTIC_CUSTOM_SEQUENCE]),
                alarmHapticAuto = prefs[Keys.ALARM_HAPTIC_AUTO] ?: HapticsSettings.Default.alarmHapticAuto,
                alarmAutoSensitivity = (prefs[Keys.ALARM_AUTO_SENSITIVITY] ?: HapticsSettings.Default.alarmAutoSensitivity).coerceIn(0f, 1f),
                alarmAutoStrength = (prefs[Keys.ALARM_AUTO_STRENGTH] ?: HapticsSettings.Default.alarmAutoStrength).coerceIn(0f, 1f),
                keyboardHapticEnabled = prefs[Keys.KEYBOARD_HAPTIC_ENABLED] ?: HapticsSettings.Default.keyboardHapticEnabled,
                keyboardHapticPattern = HapticPattern.fromStorageKey(prefs[Keys.KEYBOARD_HAPTIC_PATTERN]).takeIf { prefs.contains(Keys.KEYBOARD_HAPTIC_PATTERN) } ?: HapticsSettings.Default.keyboardHapticPattern,
                keyboardHapticIntensity = (prefs[Keys.KEYBOARD_HAPTIC_INTENSITY] ?: HapticsSettings.Default.keyboardHapticIntensity).coerceIn(0f, 1f),
                keyboardHapticCustomSequence = parseCustomSequence(prefs[Keys.KEYBOARD_HAPTIC_CUSTOM_SEQUENCE]),
                batterySaverDetectionEnabled = prefs[Keys.BATTERY_SAVER_DETECTION_ENABLED] ?: HapticsSettings.Default.batterySaverDetectionEnabled,
                autoCheckUpdatesEnabled = prefs[Keys.AUTO_CHECK_UPDATES_ENABLED] ?: HapticsSettings.Default.autoCheckUpdatesEnabled,
                predictiveBackEnabled = prefs[Keys.PREDICTIVE_BACK_ENABLED] ?: HapticsSettings.Default.predictiveBackEnabled,
                depthBlurEnabled = prefs[Keys.DEPTH_BLUR_ENABLED] ?: HapticsSettings.Default.depthBlurEnabled,
                musicHapticsEnabled = prefs[Keys.MUSIC_HAPTICS_ENABLED] ?: HapticsSettings.Default.musicHapticsEnabled,
                musicHapticsSource = prefs[Keys.MUSIC_HAPTICS_SOURCE]?.let { runCatching { MusicHapticsSource.valueOf(it) }.getOrNull() } ?: HapticsSettings.Default.musicHapticsSource,
                musicHapticsSensitivity = (prefs[Keys.MUSIC_HAPTICS_SENSITIVITY] ?: HapticsSettings.Default.musicHapticsSensitivity).coerceIn(0f, 1f),
                musicHapticsStrength = (prefs[Keys.MUSIC_HAPTICS_STRENGTH] ?: HapticsSettings.Default.musicHapticsStrength).coerceIn(0f, 1f),
                hasSeenWelcome = prefs[Keys.HAS_SEEN_WELCOME] ?: HapticsSettings.Default.hasSeenWelcome,
                hasSeenTelegramChannel = prefs[Keys.HAS_SEEN_TELEGRAM_CHANNEL] ?: HapticsSettings.Default.hasSeenTelegramChannel,
            )
        }

    suspend fun setGlobalEnabled(enabled: Boolean) = edit { it[Keys.GLOBAL_ENABLED] = enabled }
    suspend fun setTapEnabled(enabled: Boolean) = edit { it[Keys.TAP_ENABLED] = enabled }
    suspend fun setIntensity(intensity: Float) = edit { it[Keys.INTENSITY] = intensity.coerceIn(0f, 1f) }
    suspend fun setPattern(pattern: HapticPattern) = edit { it[Keys.PATTERN] = pattern.name }
    suspend fun setTapHapticCustomSequence(seq: CustomHapticSequence) = edit { it[Keys.TAP_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(seq) }
    suspend fun setScrollEnabled(enabled: Boolean) = edit { it[Keys.SCROLL_ENABLED] = enabled }
    suspend fun setScrollPattern(pattern: HapticPattern) = edit { it[Keys.SCROLL_PATTERN] = pattern.name }
    suspend fun setScrollHapticEventsPerCm(value: Float) = edit { it[Keys.SCROLL_HAPTIC_EVENTS_PER_CM] = value.coerceIn(HapticsSettings.MIN_SCROLL_EVENTS_PER_CM, HapticsSettings.MAX_SCROLL_EVENTS_PER_CM) }
    suspend fun setScrollIntensity(intensity: Float) = edit { it[Keys.SCROLL_INTENSITY] = intensity.coerceIn(0f, 1f) }
    suspend fun setScrollIntensityEnabled(enabled: Boolean) = edit { it[Keys.SCROLL_INTENSITY_ENABLED] = enabled }
    suspend fun setScrollVibrationsPerEvent(value: Float) = edit { it[Keys.SCROLL_VIBS_PER_EVENT] = value.coerceIn(HapticsSettings.MIN_SCROLL_VIBS_PER_EVENT, HapticsSettings.MAX_SCROLL_VIBS_PER_EVENT) }
    suspend fun setScrollVibrationsPerEventEnabled(enabled: Boolean) = edit { it[Keys.SCROLL_VIBS_PER_EVENT_ENABLED] = enabled }
    suspend fun setScrollSpeedVibrationScale(value: Float) = edit { it[Keys.SCROLL_SPEED_VIB_SCALE] = value.coerceIn(HapticsSettings.MIN_SCROLL_SPEED_VIB_SCALE, HapticsSettings.MAX_SCROLL_SPEED_VIB_SCALE) }
    suspend fun setScrollSpeedVibrationEnabled(enabled: Boolean) = edit { it[Keys.SCROLL_SPEED_VIB_ENABLED] = enabled }
    suspend fun setScrollTailCutoffMs(value: Int) = edit { it[Keys.SCROLL_TAIL_CUTOFF_MS] = value.coerceIn(HapticsSettings.MIN_SCROLL_TAIL_CUTOFF_MS, HapticsSettings.MAX_SCROLL_TAIL_CUTOFF_MS) }
    suspend fun setScrollTailCutoffEnabled(enabled: Boolean) = edit { it[Keys.SCROLL_TAIL_CUTOFF_ENABLED] = enabled }
    suspend fun setScrollHorizontalEnabled(enabled: Boolean) = edit { it[Keys.SCROLL_HORIZONTAL_ENABLED] = enabled }
    suspend fun setTapExcludedPackages(packages: Set<String>) = edit { it[Keys.TAP_EXCLUDED_PACKAGES] = packages }
    suspend fun setScrollExcludedPackages(packages: Set<String>) = edit { it[Keys.SCROLL_EXCLUDED_PACKAGES] = packages }
    suspend fun setUseDynamicColors(enabled: Boolean) = edit { it[Keys.USE_DYNAMIC_COLORS] = enabled }
    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.THEME_MODE] = mode.name }
    suspend fun setAmoledBlack(enabled: Boolean) = edit { it[Keys.AMOLED_BLACK] = enabled }
    suspend fun setSeedColor(color: Int) = edit { it[Keys.SEED_COLOR] = color }
    suspend fun setCustomFontPath(path: String?) = edit {
        if (path.isNullOrEmpty()) it.remove(Keys.CUSTOM_FONT_PATH)
        else it[Keys.CUSTOM_FONT_PATH] = path
    }
    suspend fun setDisplayScale(scale: Float) = edit { it[Keys.DISPLAY_SCALE] = scale.coerceIn(0.70f, 1.40f) }
    suspend fun setFontSizeScale(scale: Float) = edit { it[Keys.FONT_SIZE_SCALE] = scale.coerceIn(0.70f, 1.40f) }
    suspend fun setFontHeightScale(scale: Float) = edit { it[Keys.FONT_HEIGHT_SCALE] = scale.coerceIn(0.70f, 1.50f) }
    suspend fun setFontWidthScale(scale: Float) = edit { it[Keys.FONT_WIDTH_SCALE] = scale.coerceIn(0.70f, 1.50f) }
    suspend fun setFontWeightOverride(weight: Float) = edit { it[Keys.FONT_WEIGHT_OVERRIDE] = weight.coerceIn(100f, 900f) }
    suspend fun setFontOrientation(deg: Float) = edit { it[Keys.FONT_ORIENTATION] = deg.coerceIn(-30f, 30f) }
    suspend fun setFontRoundness(roundness: Float) = edit { it[Keys.FONT_ROUNDNESS] = roundness.coerceIn(0f, 1f) }
    suspend fun setChargingVibEnabled(enabled: Boolean) = edit { it[Keys.CHARGING_VIB_ENABLED] = enabled }
    suspend fun setChargingVibOnConnect(enabled: Boolean) = edit { it[Keys.CHARGING_VIB_ON_CONNECT] = enabled }
    suspend fun setChargingVibOnDisconnect(enabled: Boolean) = edit { it[Keys.CHARGING_VIB_ON_DISCONNECT] = enabled }
    suspend fun setChargingVibPattern(pattern: HapticPattern) = edit { it[Keys.CHARGING_VIB_PATTERN] = pattern.name }
    suspend fun setChargingVibIntensity(intensity: Float) = edit { it[Keys.CHARGING_VIB_INTENSITY] = intensity.coerceIn(0f, 1f) }
    suspend fun setChargingVibCustomSequence(seq: CustomHapticSequence) = edit { it[Keys.CHARGING_VIB_CUSTOM_SEQUENCE] = serializeCustomSequence(seq) }
    suspend fun setVolumeHapticEnabled(enabled: Boolean) = edit { it[Keys.VOLUME_HAPTIC_ENABLED] = enabled }
    suspend fun setVolumeHapticPattern(pattern: HapticPattern) = edit { it[Keys.VOLUME_HAPTIC_PATTERN] = pattern.name }
    suspend fun setVolumeHapticIntensity(intensity: Float) = edit { it[Keys.VOLUME_HAPTIC_INTENSITY] = intensity.coerceIn(0f, 1f) }
    suspend fun setVolumeHapticCustomSequence(seq: CustomHapticSequence) = edit { it[Keys.VOLUME_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(seq) }
    suspend fun setPowerHapticEnabled(enabled: Boolean) = edit { it[Keys.POWER_HAPTIC_ENABLED] = enabled }
    suspend fun setPowerHapticPattern(pattern: HapticPattern) = edit { it[Keys.POWER_HAPTIC_PATTERN] = pattern.name }
    suspend fun setPowerHapticIntensity(intensity: Float) = edit { it[Keys.POWER_HAPTIC_INTENSITY] = intensity.coerceIn(0f, 1f) }
    suspend fun setPowerHapticCustomSequence(seq: CustomHapticSequence) = edit { it[Keys.POWER_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(seq) }
    suspend fun setBrightnessHapticEnabled(enabled: Boolean) = edit { it[Keys.BRIGHTNESS_HAPTIC_ENABLED] = enabled }
    suspend fun setBrightnessHapticPattern(pattern: HapticPattern) = edit { it[Keys.BRIGHTNESS_HAPTIC_PATTERN] = pattern.name }
    suspend fun setBrightnessHapticIntensity(intensity: Float) = edit { it[Keys.BRIGHTNESS_HAPTIC_INTENSITY] = intensity.coerceIn(0f, 1f) }
    suspend fun setBrightnessHapticCustomSequence(seq: CustomHapticSequence) = edit { it[Keys.BRIGHTNESS_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(seq) }
    suspend fun setNavBarHapticEnabled(enabled: Boolean) = edit { it[Keys.NAVBAR_HAPTIC_ENABLED] = enabled }
    suspend fun setNavBarHapticPattern(pattern: HapticPattern) = edit { it[Keys.NAVBAR_HAPTIC_PATTERN] = pattern.name }
    suspend fun setNavBarHapticIntensity(intensity: Float) = edit { it[Keys.NAVBAR_HAPTIC_INTENSITY] = intensity.coerceIn(0f, 1f) }
    suspend fun setNavBarHapticCustomSequence(seq: CustomHapticSequence) = edit { it[Keys.NAVBAR_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(seq) }
    suspend fun setEdgeBackEnabled(enabled: Boolean) = edit { it[Keys.EDGE_BACK_ENABLED] = enabled }
    suspend fun setEdgeBackSide(side: EdgeBackSide) = edit { it[Keys.EDGE_BACK_SIDE] = side.name }
    suspend fun setEdgeBackWidthDp(widthDp: Float) = edit { it[Keys.EDGE_BACK_WIDTH_DP] = widthDp.coerceIn(HapticsSettings.MIN_EDGE_BACK_WIDTH_DP, HapticsSettings.MAX_EDGE_BACK_WIDTH_DP) }
    suspend fun setEdgeBackSwipeDistanceDp(distDp: Float) = edit { it[Keys.EDGE_BACK_SWIPE_DISTANCE_DP] = distDp.coerceIn(HapticsSettings.MIN_EDGE_BACK_SWIPE_DP, HapticsSettings.MAX_EDGE_BACK_SWIPE_DP) }
    suspend fun setEdgeBackHeightFraction(fraction: Float) = edit { it[Keys.EDGE_BACK_HEIGHT_FRACTION] = fraction.coerceIn(HapticsSettings.MIN_EDGE_BACK_HEIGHT_FRACTION, HapticsSettings.MAX_EDGE_BACK_HEIGHT_FRACTION) }
    suspend fun setEdgeBackVerticalPosition(pos: Float) = edit { it[Keys.EDGE_BACK_VERTICAL_POSITION] = pos.coerceIn(0f, 1f) }
    suspend fun setEdgeBackPattern(pattern: HapticPattern) = edit { it[Keys.EDGE_BACK_PATTERN] = pattern.name }
    suspend fun setEdgeBackIntensity(intensity: Float) = edit { it[Keys.EDGE_BACK_INTENSITY] = intensity.coerceIn(0f, 1f) }
    suspend fun setEdgeBackCustomSequence(seq: CustomHapticSequence) = edit { it[Keys.EDGE_BACK_CUSTOM_SEQUENCE] = serializeCustomSequence(seq) }
    suspend fun setStatusBarHapticEnabled(enabled: Boolean) = edit { it[Keys.STATUSBAR_HAPTIC_ENABLED] = enabled }
    suspend fun setStatusBarExpandEnabled(enabled: Boolean) = edit { it[Keys.STATUSBAR_EXPAND_ENABLED] = enabled }
    suspend fun setStatusBarExpandPattern(pattern: HapticPattern) = edit { it[Keys.STATUSBAR_EXPAND_PATTERN] = pattern.name }
    suspend fun setStatusBarExpandIntensity(v: Float) = edit { it[Keys.STATUSBAR_EXPAND_INTENSITY] = v.coerceIn(0f, 1f) }
    suspend fun setStatusBarExpandCustomSequence(seq: CustomHapticSequence) = edit { it[Keys.STATUSBAR_EXPAND_CUSTOM_SEQUENCE] = serializeCustomSequence(seq) }
    suspend fun setStatusBarCollapseEnabled(enabled: Boolean) = edit { it[Keys.STATUSBAR_COLLAPSE_ENABLED] = enabled }
    suspend fun setStatusBarCollapsePattern(pattern: HapticPattern) = edit { it[Keys.STATUSBAR_COLLAPSE_PATTERN] = pattern.name }
    suspend fun setStatusBarCollapseIntensity(v: Float) = edit { it[Keys.STATUSBAR_COLLAPSE_INTENSITY] = v.coerceIn(0f, 1f) }
    suspend fun setStatusBarCollapseCustomSequence(seq: CustomHapticSequence) = edit { it[Keys.STATUSBAR_COLLAPSE_CUSTOM_SEQUENCE] = serializeCustomSequence(seq) }
    suspend fun setUnlockHapticEnabled(enabled: Boolean) = edit { it[Keys.UNLOCK_HAPTIC_ENABLED] = enabled }
    suspend fun setUnlockHapticPattern(pattern: HapticPattern) = edit { it[Keys.UNLOCK_HAPTIC_PATTERN] = pattern.name }
    suspend fun setUnlockHapticIntensity(intensity: Float) = edit { it[Keys.UNLOCK_HAPTIC_INTENSITY] = intensity.coerceIn(0f, 1f) }
    suspend fun setUnlockHapticCustomSequence(seq: CustomHapticSequence) = edit { it[Keys.UNLOCK_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(seq) }
    suspend fun setCallHapticEnabled(enabled: Boolean) = edit { it[Keys.CALL_HAPTIC_ENABLED] = enabled }
    suspend fun setCallHapticPattern(pattern: HapticPattern) = edit { it[Keys.CALL_HAPTIC_PATTERN] = pattern.name }
    suspend fun setCallHapticIntensity(intensity: Float) = edit { it[Keys.CALL_HAPTIC_INTENSITY] = intensity.coerceIn(0f, 1f) }
    suspend fun setCallHapticCustomSequence(seq: CustomHapticSequence) = edit { it[Keys.CALL_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(seq) }
    suspend fun setCallHapticAuto(enabled: Boolean) = edit { it[Keys.CALL_HAPTIC_AUTO] = enabled }
    suspend fun setCallAutoSensitivity(v: Float) = edit { it[Keys.CALL_AUTO_SENSITIVITY] = v.coerceIn(0f, 1f) }
    suspend fun setCallAutoStrength(v: Float) = edit { it[Keys.CALL_AUTO_STRENGTH] = v.coerceIn(0f, 1f) }
    suspend fun setNotifHapticEnabled(enabled: Boolean) = edit { it[Keys.NOTIF_HAPTIC_ENABLED] = enabled }
    suspend fun setNotifHapticPattern(pattern: HapticPattern) = edit { it[Keys.NOTIF_HAPTIC_PATTERN] = pattern.name }
    suspend fun setNotifHapticIntensity(intensity: Float) = edit { it[Keys.NOTIF_HAPTIC_INTENSITY] = intensity.coerceIn(0f, 1f) }
    suspend fun setNotifHapticCustomSequence(seq: CustomHapticSequence) = edit { it[Keys.NOTIF_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(seq) }
    suspend fun setAlarmHapticEnabled(enabled: Boolean) = edit { it[Keys.ALARM_HAPTIC_ENABLED] = enabled }
    suspend fun setAlarmHapticPattern(pattern: HapticPattern) = edit { it[Keys.ALARM_HAPTIC_PATTERN] = pattern.name }
    suspend fun setAlarmHapticIntensity(intensity: Float) = edit { it[Keys.ALARM_HAPTIC_INTENSITY] = intensity.coerceIn(0f, 1f) }
    suspend fun setAlarmHapticCustomSequence(seq: CustomHapticSequence) = edit { it[Keys.ALARM_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(seq) }
    suspend fun setAlarmHapticAuto(enabled: Boolean) = edit { it[Keys.ALARM_HAPTIC_AUTO] = enabled }
    suspend fun setAlarmAutoSensitivity(v: Float) = edit { it[Keys.ALARM_AUTO_SENSITIVITY] = v.coerceIn(0f, 1f) }
    suspend fun setAlarmAutoStrength(v: Float) = edit { it[Keys.ALARM_AUTO_STRENGTH] = v.coerceIn(0f, 1f) }

    suspend fun setKeyboardHapticEnabled(enabled: Boolean) = edit { it[Keys.KEYBOARD_HAPTIC_ENABLED] = enabled }
    suspend fun setKeyboardHapticPattern(pattern: HapticPattern) = edit { it[Keys.KEYBOARD_HAPTIC_PATTERN] = pattern.name }
    suspend fun setKeyboardHapticIntensity(intensity: Float) = edit { it[Keys.KEYBOARD_HAPTIC_INTENSITY] = intensity.coerceIn(0f, 1f) }
    suspend fun setKeyboardHapticCustomSequence(seq: CustomHapticSequence) = edit { it[Keys.KEYBOARD_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(seq) }

    suspend fun setBatterySaverDetectionEnabled(enabled: Boolean) = edit { it[Keys.BATTERY_SAVER_DETECTION_ENABLED] = enabled }
    suspend fun setAutoCheckUpdatesEnabled(enabled: Boolean) = edit { it[Keys.AUTO_CHECK_UPDATES_ENABLED] = enabled }
    suspend fun setPredictiveBackEnabled(enabled: Boolean) = edit { it[Keys.PREDICTIVE_BACK_ENABLED] = enabled }
    suspend fun setDepthBlurEnabled(enabled: Boolean) = edit { it[Keys.DEPTH_BLUR_ENABLED] = enabled }
    suspend fun setMusicHapticsEnabled(enabled: Boolean) = edit { it[Keys.MUSIC_HAPTICS_ENABLED] = enabled }
    suspend fun setMusicHapticsSource(source: MusicHapticsSource) = edit { it[Keys.MUSIC_HAPTICS_SOURCE] = source.name }
    suspend fun setMusicHapticsSensitivity(value: Float) = edit { it[Keys.MUSIC_HAPTICS_SENSITIVITY] = value.coerceIn(0f, 1f) }
    suspend fun setMusicHapticsStrength(value: Float) = edit { it[Keys.MUSIC_HAPTICS_STRENGTH] = value.coerceIn(0f, 1f) }
    suspend fun setHasSeenWelcome(seen: Boolean) = edit { it[Keys.HAS_SEEN_WELCOME] = seen }
    suspend fun setHasSeenTelegramChannel(seen: Boolean) = edit { it[Keys.HAS_SEEN_TELEGRAM_CHANNEL] = seen }

    suspend fun recordAppLaunchAndShouldShowDonate(currentVersion: String): Boolean {
        var shouldShowDonate = false
        try {
            dataStore.edit { p ->
                val lastVersion = p[Keys.LAST_APP_VERSION]
                val openCount = (p[Keys.APP_OPEN_COUNT] ?: 0) + 1
                val alreadyShownInstall = p[Keys.DONATE_POPUP_SHOWN_INSTALL] ?: false
                p[Keys.APP_OPEN_COUNT] = openCount

                when {
                    lastVersion == null -> {
                        p[Keys.LAST_APP_VERSION] = currentVersion
                        if (openCount == 2 && !alreadyShownInstall) {
                            shouldShowDonate = true
                        }
                    }
                    lastVersion != currentVersion -> {
                        p[Keys.LAST_APP_VERSION] = currentVersion
                        shouldShowDonate = true
                    }
                    openCount == 2 && !alreadyShownInstall -> {
                        shouldShowDonate = true
                    }
                }
            }
        } catch (e: IOException) {
            Log.w(TAG, "DataStore write failed", e)
        }
        return shouldShowDonate
    }

    suspend fun markDonatePopupShown() = edit { p ->
        p[Keys.DONATE_POPUP_SHOWN_INSTALL] = true
    }

    suspend fun restoreAll(settings: HapticsSettings) = edit { p ->
        p[Keys.GLOBAL_ENABLED] = settings.globalEnabled
        p[Keys.TAP_ENABLED] = settings.tapEnabled
        p[Keys.INTENSITY] = settings.intensity
        p[Keys.PATTERN] = settings.pattern.name
        p[Keys.TAP_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(settings.tapHapticCustomSequence)
        p[Keys.SCROLL_ENABLED] = settings.scrollEnabled
        p[Keys.SCROLL_HAPTIC_EVENTS_PER_CM] = settings.scrollHapticEventsPerCm
        p[Keys.SCROLL_INTENSITY] = settings.scrollIntensity
        p[Keys.SCROLL_INTENSITY_ENABLED] = settings.scrollIntensityEnabled
        p[Keys.SCROLL_PATTERN] = settings.scrollPattern.name
        p[Keys.SCROLL_VIBS_PER_EVENT] = settings.scrollVibrationsPerEvent
        p[Keys.SCROLL_VIBS_PER_EVENT_ENABLED] = settings.scrollVibrationsPerEventEnabled
        p[Keys.SCROLL_SPEED_VIB_SCALE] = settings.scrollSpeedVibrationScale
        p[Keys.SCROLL_SPEED_VIB_ENABLED] = settings.scrollSpeedVibrationEnabled
        p[Keys.SCROLL_TAIL_CUTOFF_MS] = settings.scrollTailCutoffMs
        p[Keys.SCROLL_TAIL_CUTOFF_ENABLED] = settings.scrollTailCutoffEnabled
        p[Keys.SCROLL_HORIZONTAL_ENABLED] = settings.scrollHorizontalEnabled
        p[Keys.TAP_EXCLUDED_PACKAGES] = settings.tapExcludedPackages
        p[Keys.SCROLL_EXCLUDED_PACKAGES] = settings.scrollExcludedPackages
        p[Keys.CHARGING_VIB_ENABLED] = settings.chargingVibEnabled
        p[Keys.CHARGING_VIB_ON_CONNECT] = settings.chargingVibOnConnect
        p[Keys.CHARGING_VIB_ON_DISCONNECT] = settings.chargingVibOnDisconnect
        p[Keys.CHARGING_VIB_PATTERN] = settings.chargingVibPattern.name
        p[Keys.CHARGING_VIB_INTENSITY] = settings.chargingVibIntensity
        p[Keys.CHARGING_VIB_CUSTOM_SEQUENCE] = serializeCustomSequence(settings.chargingVibCustomSequence)
        p[Keys.VOLUME_HAPTIC_ENABLED] = settings.volumeHapticEnabled
        p[Keys.VOLUME_HAPTIC_PATTERN] = settings.volumeHapticPattern.name
        p[Keys.VOLUME_HAPTIC_INTENSITY] = settings.volumeHapticIntensity
        p[Keys.VOLUME_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(settings.volumeHapticCustomSequence)
        p[Keys.POWER_HAPTIC_ENABLED] = settings.powerHapticEnabled
        p[Keys.POWER_HAPTIC_PATTERN] = settings.powerHapticPattern.name
        p[Keys.POWER_HAPTIC_INTENSITY] = settings.powerHapticIntensity
        p[Keys.POWER_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(settings.powerHapticCustomSequence)
        p[Keys.BRIGHTNESS_HAPTIC_ENABLED] = settings.brightnessHapticEnabled
        p[Keys.BRIGHTNESS_HAPTIC_PATTERN] = settings.brightnessHapticPattern.name
        p[Keys.BRIGHTNESS_HAPTIC_INTENSITY] = settings.brightnessHapticIntensity
        p[Keys.BRIGHTNESS_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(settings.brightnessHapticCustomSequence)
        p[Keys.NAVBAR_HAPTIC_ENABLED] = settings.navBarHapticEnabled
        p[Keys.NAVBAR_HAPTIC_PATTERN] = settings.navBarHapticPattern.name
        p[Keys.NAVBAR_HAPTIC_INTENSITY] = settings.navBarHapticIntensity
        p[Keys.NAVBAR_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(settings.navBarHapticCustomSequence)
        p[Keys.EDGE_BACK_ENABLED] = settings.edgeBackEnabled
        p[Keys.EDGE_BACK_SIDE] = settings.edgeBackSide.name
        p[Keys.EDGE_BACK_WIDTH_DP] = settings.edgeBackWidthDp
        p[Keys.EDGE_BACK_SWIPE_DISTANCE_DP] = settings.edgeBackSwipeDistanceDp
        p[Keys.EDGE_BACK_HEIGHT_FRACTION] = settings.edgeBackHeightFraction
        p[Keys.EDGE_BACK_VERTICAL_POSITION] = settings.edgeBackVerticalPosition
        p[Keys.EDGE_BACK_PATTERN] = settings.edgeBackPattern.name
        p[Keys.EDGE_BACK_INTENSITY] = settings.edgeBackIntensity
        p[Keys.EDGE_BACK_CUSTOM_SEQUENCE] = serializeCustomSequence(settings.edgeBackCustomSequence)
        p[Keys.STATUSBAR_HAPTIC_ENABLED] = settings.statusBarHapticEnabled
        p[Keys.STATUSBAR_EXPAND_ENABLED] = settings.statusBarExpandEnabled
        p[Keys.STATUSBAR_EXPAND_PATTERN] = settings.statusBarExpandPattern.name
        p[Keys.STATUSBAR_EXPAND_INTENSITY] = settings.statusBarExpandIntensity
        p[Keys.STATUSBAR_EXPAND_CUSTOM_SEQUENCE] = serializeCustomSequence(settings.statusBarExpandCustomSequence)
        p[Keys.STATUSBAR_COLLAPSE_ENABLED] = settings.statusBarCollapseEnabled
        p[Keys.STATUSBAR_COLLAPSE_PATTERN] = settings.statusBarCollapsePattern.name
        p[Keys.STATUSBAR_COLLAPSE_INTENSITY] = settings.statusBarCollapseIntensity
        p[Keys.STATUSBAR_COLLAPSE_CUSTOM_SEQUENCE] = serializeCustomSequence(settings.statusBarCollapseCustomSequence)
        p[Keys.UNLOCK_HAPTIC_ENABLED] = settings.unlockHapticEnabled
        p[Keys.UNLOCK_HAPTIC_PATTERN] = settings.unlockHapticPattern.name
        p[Keys.UNLOCK_HAPTIC_INTENSITY] = settings.unlockHapticIntensity
        p[Keys.UNLOCK_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(settings.unlockHapticCustomSequence)
        p[Keys.USE_DYNAMIC_COLORS] = settings.useDynamicColors
        p[Keys.THEME_MODE] = settings.themeMode.name
        p[Keys.AMOLED_BLACK] = settings.amoledBlack
        p[Keys.SEED_COLOR] = settings.seedColor
        if (settings.customFontPath.isNullOrEmpty()) p.remove(Keys.CUSTOM_FONT_PATH)
        else p[Keys.CUSTOM_FONT_PATH] = settings.customFontPath
        p[Keys.DISPLAY_SCALE] = settings.displayScale
        p[Keys.FONT_SIZE_SCALE] = settings.fontSizeScale
        p[Keys.FONT_HEIGHT_SCALE] = settings.fontHeightScale
        p[Keys.FONT_WIDTH_SCALE] = settings.fontWidthScale
        p[Keys.FONT_WEIGHT_OVERRIDE] = settings.fontWeightOverride
        p[Keys.FONT_ORIENTATION] = settings.fontOrientation
        p[Keys.FONT_ROUNDNESS] = settings.fontRoundness
        p[Keys.CALL_HAPTIC_ENABLED] = settings.callHapticEnabled
        p[Keys.CALL_HAPTIC_PATTERN] = settings.callHapticPattern.name
        p[Keys.CALL_HAPTIC_INTENSITY] = settings.callHapticIntensity
        p[Keys.CALL_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(settings.callHapticCustomSequence)
        p[Keys.CALL_HAPTIC_AUTO] = settings.callHapticAuto
        p[Keys.CALL_AUTO_SENSITIVITY] = settings.callAutoSensitivity
        p[Keys.CALL_AUTO_STRENGTH] = settings.callAutoStrength
        p[Keys.NOTIF_HAPTIC_ENABLED] = settings.notifHapticEnabled
        p[Keys.NOTIF_HAPTIC_PATTERN] = settings.notifHapticPattern.name
        p[Keys.NOTIF_HAPTIC_INTENSITY] = settings.notifHapticIntensity
        p[Keys.NOTIF_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(settings.notifHapticCustomSequence)
        p[Keys.ALARM_HAPTIC_ENABLED] = settings.alarmHapticEnabled
        p[Keys.ALARM_HAPTIC_PATTERN] = settings.alarmHapticPattern.name
        p[Keys.ALARM_HAPTIC_INTENSITY] = settings.alarmHapticIntensity
        p[Keys.ALARM_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(settings.alarmHapticCustomSequence)
        p[Keys.ALARM_HAPTIC_AUTO] = settings.alarmHapticAuto
        p[Keys.ALARM_AUTO_SENSITIVITY] = settings.alarmAutoSensitivity
        p[Keys.ALARM_AUTO_STRENGTH] = settings.alarmAutoStrength
        p[Keys.KEYBOARD_HAPTIC_ENABLED] = settings.keyboardHapticEnabled
        p[Keys.KEYBOARD_HAPTIC_PATTERN] = settings.keyboardHapticPattern.name
        p[Keys.KEYBOARD_HAPTIC_INTENSITY] = settings.keyboardHapticIntensity
        p[Keys.KEYBOARD_HAPTIC_CUSTOM_SEQUENCE] = serializeCustomSequence(settings.keyboardHapticCustomSequence)
        p[Keys.BATTERY_SAVER_DETECTION_ENABLED] = settings.batterySaverDetectionEnabled
        p[Keys.AUTO_CHECK_UPDATES_ENABLED] = settings.autoCheckUpdatesEnabled
        p[Keys.PREDICTIVE_BACK_ENABLED] = settings.predictiveBackEnabled
        p[Keys.DEPTH_BLUR_ENABLED] = settings.depthBlurEnabled
        p[Keys.MUSIC_HAPTICS_ENABLED] = settings.musicHapticsEnabled
        p[Keys.MUSIC_HAPTICS_SOURCE] = settings.musicHapticsSource.name
        p[Keys.MUSIC_HAPTICS_SENSITIVITY] = settings.musicHapticsSensitivity
        p[Keys.MUSIC_HAPTICS_STRENGTH] = settings.musicHapticsStrength
    }

    private suspend inline fun edit(crossinline block: (MutablePreferences) -> Unit) {
        try { dataStore.edit { block(it) } } catch (e: IOException) { Log.w(TAG, "DataStore write failed", e) }
    }

    private object Keys {
        val GLOBAL_ENABLED = booleanPreferencesKey("global_enabled")
        val TAP_ENABLED = booleanPreferencesKey("tap_enabled")
        val INTENSITY = floatPreferencesKey("intensity")
        val PATTERN = stringPreferencesKey("pattern")
        val TAP_HAPTIC_CUSTOM_SEQUENCE = stringPreferencesKey("tap_haptic_custom_sequence")
        val SCROLL_ENABLED = booleanPreferencesKey("scroll_enabled")
        val SCROLL_PATTERN = stringPreferencesKey("scroll_pattern")
        val SCROLL_HAPTIC_EVENTS_PER_CM = floatPreferencesKey("scroll_haptic_events_per_cm")
        val SCROLL_INTENSITY = floatPreferencesKey("scroll_intensity")
        val SCROLL_INTENSITY_ENABLED = booleanPreferencesKey("scroll_intensity_enabled")
        val SCROLL_VIBS_PER_EVENT = floatPreferencesKey("scroll_vibs_per_event")
        val SCROLL_VIBS_PER_EVENT_ENABLED = booleanPreferencesKey("scroll_vibs_per_event_enabled")
        val SCROLL_SPEED_VIB_SCALE = floatPreferencesKey("scroll_speed_vib_scale")
        val SCROLL_SPEED_VIB_ENABLED = booleanPreferencesKey("scroll_speed_vib_enabled")
        val SCROLL_TAIL_CUTOFF_MS = intPreferencesKey("scroll_tail_cutoff_ms")
        val SCROLL_TAIL_CUTOFF_ENABLED = booleanPreferencesKey("scroll_tail_cutoff_enabled")
        val SCROLL_HORIZONTAL_ENABLED = booleanPreferencesKey("scroll_horizontal_enabled")
        val TAP_EXCLUDED_PACKAGES = stringSetPreferencesKey("tap_excluded_packages")
        val SCROLL_EXCLUDED_PACKAGES = stringSetPreferencesKey("scroll_excluded_packages")
        val USE_DYNAMIC_COLORS = booleanPreferencesKey("use_dynamic_colors")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AMOLED_BLACK = booleanPreferencesKey("amoled_black")
        val SEED_COLOR = intPreferencesKey("seed_color")
        val CUSTOM_FONT_PATH = stringPreferencesKey("custom_font_path")
        val DISPLAY_SCALE = floatPreferencesKey("display_scale")
        val FONT_SIZE_SCALE = floatPreferencesKey("font_size_scale")
        val FONT_HEIGHT_SCALE = floatPreferencesKey("font_height_scale")
        val FONT_WIDTH_SCALE = floatPreferencesKey("font_width_scale")
        val FONT_WEIGHT_OVERRIDE = floatPreferencesKey("font_weight_override")
        val FONT_ORIENTATION = floatPreferencesKey("font_orientation")
        val FONT_ROUNDNESS = floatPreferencesKey("font_roundness")
        val CHARGING_VIB_ENABLED = booleanPreferencesKey("charging_vib_enabled")
        val CHARGING_VIB_ON_CONNECT = booleanPreferencesKey("charging_vib_on_connect")
        val CHARGING_VIB_ON_DISCONNECT = booleanPreferencesKey("charging_vib_on_disconnect")
        val CHARGING_VIB_PATTERN = stringPreferencesKey("charging_vib_pattern")
        val CHARGING_VIB_INTENSITY = floatPreferencesKey("charging_vib_intensity")
        val CHARGING_VIB_CUSTOM_SEQUENCE = stringPreferencesKey("charging_vib_custom_sequence")
        val VOLUME_HAPTIC_ENABLED = booleanPreferencesKey("volume_haptic_enabled")
        val VOLUME_HAPTIC_PATTERN = stringPreferencesKey("volume_haptic_pattern")
        val VOLUME_HAPTIC_INTENSITY = floatPreferencesKey("volume_haptic_intensity")
        val VOLUME_HAPTIC_CUSTOM_SEQUENCE = stringPreferencesKey("volume_haptic_custom_sequence")
        val POWER_HAPTIC_ENABLED = booleanPreferencesKey("power_haptic_enabled")
        val POWER_HAPTIC_PATTERN = stringPreferencesKey("power_haptic_pattern")
        val POWER_HAPTIC_INTENSITY = floatPreferencesKey("power_haptic_intensity")
        val POWER_HAPTIC_CUSTOM_SEQUENCE = stringPreferencesKey("power_haptic_custom_sequence")
        val BRIGHTNESS_HAPTIC_ENABLED = booleanPreferencesKey("brightness_haptic_enabled")
        val BRIGHTNESS_HAPTIC_PATTERN = stringPreferencesKey("brightness_haptic_pattern")
        val BRIGHTNESS_HAPTIC_INTENSITY = floatPreferencesKey("brightness_haptic_intensity")
        val BRIGHTNESS_HAPTIC_CUSTOM_SEQUENCE = stringPreferencesKey("brightness_haptic_custom_sequence")
        val NAVBAR_HAPTIC_ENABLED = booleanPreferencesKey("navbar_haptic_enabled")
        val NAVBAR_HAPTIC_PATTERN = stringPreferencesKey("navbar_haptic_pattern")
        val NAVBAR_HAPTIC_INTENSITY = floatPreferencesKey("navbar_haptic_intensity")
        val NAVBAR_HAPTIC_CUSTOM_SEQUENCE = stringPreferencesKey("navbar_haptic_custom_sequence")
        val EDGE_BACK_ENABLED = booleanPreferencesKey("edge_back_enabled")
        val EDGE_BACK_SIDE = stringPreferencesKey("edge_back_side")
        val EDGE_BACK_WIDTH_DP = floatPreferencesKey("edge_back_width_dp")
        val EDGE_BACK_SWIPE_DISTANCE_DP = floatPreferencesKey("edge_back_swipe_distance_dp")
        val EDGE_BACK_HEIGHT_FRACTION = floatPreferencesKey("edge_back_height_fraction")
        val EDGE_BACK_VERTICAL_POSITION = floatPreferencesKey("edge_back_vertical_position")
        val EDGE_BACK_PATTERN = stringPreferencesKey("edge_back_pattern")
        val EDGE_BACK_INTENSITY = floatPreferencesKey("edge_back_intensity")
        val EDGE_BACK_CUSTOM_SEQUENCE = stringPreferencesKey("edge_back_custom_sequence")
        val STATUSBAR_HAPTIC_ENABLED = booleanPreferencesKey("statusbar_haptic_enabled")
        val STATUSBAR_EXPAND_ENABLED = booleanPreferencesKey("statusbar_expand_enabled")
        val STATUSBAR_EXPAND_PATTERN = stringPreferencesKey("statusbar_expand_pattern")
        val STATUSBAR_EXPAND_INTENSITY = floatPreferencesKey("statusbar_expand_intensity")
        val STATUSBAR_EXPAND_CUSTOM_SEQUENCE = stringPreferencesKey("statusbar_expand_custom_sequence")
        val STATUSBAR_COLLAPSE_ENABLED = booleanPreferencesKey("statusbar_collapse_enabled")
        val STATUSBAR_COLLAPSE_PATTERN = stringPreferencesKey("statusbar_collapse_pattern")
        val STATUSBAR_COLLAPSE_INTENSITY = floatPreferencesKey("statusbar_collapse_intensity")
        val STATUSBAR_COLLAPSE_CUSTOM_SEQUENCE = stringPreferencesKey("statusbar_collapse_custom_sequence")
        val UNLOCK_HAPTIC_ENABLED = booleanPreferencesKey("unlock_haptic_enabled")
        val UNLOCK_HAPTIC_PATTERN = stringPreferencesKey("unlock_haptic_pattern")
        val UNLOCK_HAPTIC_INTENSITY = floatPreferencesKey("unlock_haptic_intensity")
        val UNLOCK_HAPTIC_CUSTOM_SEQUENCE = stringPreferencesKey("unlock_haptic_custom_sequence")
        val CALL_HAPTIC_ENABLED = booleanPreferencesKey("call_haptic_enabled")
        val CALL_HAPTIC_PATTERN = stringPreferencesKey("call_haptic_pattern")
        val CALL_HAPTIC_INTENSITY = floatPreferencesKey("call_haptic_intensity")
        val CALL_HAPTIC_CUSTOM_SEQUENCE = stringPreferencesKey("call_haptic_custom_sequence")
        val CALL_HAPTIC_AUTO = booleanPreferencesKey("call_haptic_auto")
        val CALL_AUTO_SENSITIVITY = floatPreferencesKey("call_auto_sensitivity")
        val CALL_AUTO_STRENGTH = floatPreferencesKey("call_auto_strength")
        val NOTIF_HAPTIC_ENABLED = booleanPreferencesKey("notif_haptic_enabled")
        val NOTIF_HAPTIC_PATTERN = stringPreferencesKey("notif_haptic_pattern")
        val NOTIF_HAPTIC_INTENSITY = floatPreferencesKey("notif_haptic_intensity")
        val NOTIF_HAPTIC_CUSTOM_SEQUENCE = stringPreferencesKey("notif_haptic_custom_sequence")
        val ALARM_HAPTIC_ENABLED = booleanPreferencesKey("alarm_haptic_enabled")
        val ALARM_HAPTIC_PATTERN = stringPreferencesKey("alarm_haptic_pattern")
        val ALARM_HAPTIC_INTENSITY = floatPreferencesKey("alarm_haptic_intensity")
        val ALARM_HAPTIC_CUSTOM_SEQUENCE = stringPreferencesKey("alarm_haptic_custom_sequence")
        val ALARM_HAPTIC_AUTO = booleanPreferencesKey("alarm_haptic_auto")
        val ALARM_AUTO_SENSITIVITY = floatPreferencesKey("alarm_auto_sensitivity")
        val ALARM_AUTO_STRENGTH = floatPreferencesKey("alarm_auto_strength")
        val KEYBOARD_HAPTIC_ENABLED = booleanPreferencesKey("keyboard_haptic_enabled")
        val KEYBOARD_HAPTIC_PATTERN = stringPreferencesKey("keyboard_haptic_pattern")
        val KEYBOARD_HAPTIC_INTENSITY = floatPreferencesKey("keyboard_haptic_intensity")
        val KEYBOARD_HAPTIC_CUSTOM_SEQUENCE = stringPreferencesKey("keyboard_haptic_custom_sequence")
        val BATTERY_SAVER_DETECTION_ENABLED = booleanPreferencesKey("battery_saver_detection_enabled")
        val AUTO_CHECK_UPDATES_ENABLED = booleanPreferencesKey("auto_check_updates_enabled")
        val PREDICTIVE_BACK_ENABLED = booleanPreferencesKey("predictive_back_enabled")
        val DEPTH_BLUR_ENABLED = booleanPreferencesKey("depth_blur_enabled")
        val MUSIC_HAPTICS_ENABLED = booleanPreferencesKey("music_haptics_enabled")
        val MUSIC_HAPTICS_SOURCE = stringPreferencesKey("music_haptics_source")
        val MUSIC_HAPTICS_SENSITIVITY = floatPreferencesKey("music_haptics_sensitivity")
        val MUSIC_HAPTICS_STRENGTH = floatPreferencesKey("music_haptics_strength")
        val HAS_SEEN_WELCOME = booleanPreferencesKey("has_seen_welcome")
        val HAS_SEEN_TELEGRAM_CHANNEL = booleanPreferencesKey("has_seen_telegram_channel")
        val APP_OPEN_COUNT = intPreferencesKey("app_open_count")
        val DONATE_POPUP_SHOWN_INSTALL = booleanPreferencesKey("donate_popup_shown_install")
        val LAST_APP_VERSION = stringPreferencesKey("last_app_version")
    }

    private companion object {
        const val TAG = "HapticsPrefs"
        fun serializeCustomSequence(seq: CustomHapticSequence): String =
            seq.beats.joinToString(";") { "${it.offsetMs}:${it.amplitude}" }
        fun parseCustomSequence(raw: String?): CustomHapticSequence {
            if (raw.isNullOrBlank()) return CustomHapticSequence()
            return try {
                val beats = raw.split(";").mapNotNull { token ->
                    val parts = token.split(":")
                    if (parts.size == 2) HapticBeat(parts[0].toLong(), parts[1].toInt()) else null
                }
                CustomHapticSequence(beats)
            } catch (_: Exception) { CustomHapticSequence() }
        }
    }
}
