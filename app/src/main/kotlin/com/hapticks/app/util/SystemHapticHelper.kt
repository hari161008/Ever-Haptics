package com.hapticks.app.util

import android.content.Context
import android.os.VibrationAttributes
import android.provider.Settings

/**
 * Helper to inspect system-level vibration toggles and provide fallback [VibrationAttributes]
 * when specific system channels (e.g. ring, notification, alarm) are switched off in device settings.
 */
object SystemHapticHelper {

    fun isRingVibrationEnabled(context: Context): Boolean {
        val cr = context.contentResolver
        val intensity = try { Settings.System.getInt(cr, "ring_vibration_intensity", -1) } catch (_: Throwable) { -1 }
        if (intensity == 0) return false
        val vibrateWhenRinging = try { Settings.System.getInt(cr, Settings.System.VIBRATE_WHEN_RINGING, -1) } catch (_: Throwable) { -1 }
        if (vibrateWhenRinging == 0) return false
        return true
    }

    fun isNotificationVibrationEnabled(context: Context): Boolean {
        val cr = context.contentResolver
        val intensity = try { Settings.System.getInt(cr, "notification_vibration_intensity", -1) } catch (_: Throwable) { -1 }
        if (intensity == 0) return false
        return true
    }

    fun isAlarmVibrationEnabled(context: Context): Boolean {
        val cr = context.contentResolver
        val intensity = try { Settings.System.getInt(cr, "alarm_vibration_intensity", -1) } catch (_: Throwable) { -1 }
        if (intensity == 0) return false
        return true
    }

    fun isTouchHapticEnabled(context: Context): Boolean {
        val cr = context.contentResolver
        val intensity = try { Settings.System.getInt(cr, "haptic_feedback_intensity", -1) } catch (_: Throwable) { -1 }
        if (intensity == 0) return false
        val enabled = try { Settings.System.getInt(cr, Settings.System.HAPTIC_FEEDBACK_ENABLED, -1) } catch (_: Throwable) { -1 }
        if (enabled == 0) return false
        return true
    }

    fun isMediaVibrationEnabled(context: Context): Boolean {
        val cr = context.contentResolver
        val intensity = try { Settings.System.getInt(cr, "media_vibration_intensity", -1) } catch (_: Throwable) { -1 }
        if (intensity == 0) return false
        return true
    }

    /**
     * Resolves the appropriate [VibrationAttributes] for a given usage.
     * If the primary usage channel is disabled in system settings (e.g. ring or notification haptics is off),
     * this falls back to an enabled haptic channel (such as touch feedback or media vibration)
     * so that Ever Haptics can continue delivering user-configured haptics.
     */
    fun resolveVibrationAttributes(context: Context, primaryUsage: Int): VibrationAttributes {
        val isPrimaryEnabled = when (primaryUsage) {
            VibrationAttributes.USAGE_RINGTONE -> isRingVibrationEnabled(context)
            VibrationAttributes.USAGE_NOTIFICATION -> isNotificationVibrationEnabled(context)
            VibrationAttributes.USAGE_ALARM -> isAlarmVibrationEnabled(context)
            VibrationAttributes.USAGE_TOUCH -> isTouchHapticEnabled(context)
            VibrationAttributes.USAGE_MEDIA -> isMediaVibrationEnabled(context)
            else -> true
        }

        if (isPrimaryEnabled) {
            return try {
                VibrationAttributes.createForUsage(primaryUsage)
            } catch (_: Throwable) {
                VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
            }
        }

        // Primary channel is disabled by user in Android settings.
        // Route to an enabled channel so the custom tactile feedback is not dropped.
        val fallbackUsage = when {
            isTouchHapticEnabled(context) -> VibrationAttributes.USAGE_TOUCH
            isMediaVibrationEnabled(context) -> VibrationAttributes.USAGE_MEDIA
            isAlarmVibrationEnabled(context) && primaryUsage != VibrationAttributes.USAGE_ALARM -> VibrationAttributes.USAGE_ALARM
            isNotificationVibrationEnabled(context) && primaryUsage != VibrationAttributes.USAGE_NOTIFICATION -> VibrationAttributes.USAGE_NOTIFICATION
            isRingVibrationEnabled(context) && primaryUsage != VibrationAttributes.USAGE_RINGTONE -> VibrationAttributes.USAGE_RINGTONE
            else -> VibrationAttributes.USAGE_TOUCH
        }

        return try {
            VibrationAttributes.createForUsage(fallbackUsage)
        } catch (_: Throwable) {
            VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
        }
    }
}
