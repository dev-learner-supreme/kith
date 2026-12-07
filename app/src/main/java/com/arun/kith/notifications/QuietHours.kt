package com.arun.kith.notifications

import android.content.Context

/**
 * Quiet hours are a local preference. Notifications are suppressed inside the
 * window and the last-seen marker is not advanced, so the next allowed check
 * still reports the missed snaps.
 */
object QuietHours {
    const val DEFAULT_START_MINUTES = 22 * 60
    const val DEFAULT_END_MINUTES = 7 * 60

    fun isQuiet(nowMinutes: Int, startMinutes: Int, endMinutes: Int): Boolean {
        val now = nowMinutes.coerceIn(0, 24 * 60 - 1)
        val start = startMinutes.coerceIn(0, 24 * 60 - 1)
        val end = endMinutes.coerceIn(0, 24 * 60 - 1)
        if (start == end) return false
        return if (start < end) {
            now in start until end
        } else {
            now >= start || now < end
        }
    }

    fun format(minutes: Int): String {
        val normalized = minutes.coerceIn(0, 24 * 60 - 1)
        val hour = normalized / 60
        val minute = normalized % 60
        return "%02d:%02d".format(hour, minute)
    }
}

class NotificationPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun quietHoursEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)
    fun setQuietHoursEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun quietStartMinutes(): Int = prefs.getInt(KEY_START, QuietHours.DEFAULT_START_MINUTES)
    fun setQuietStartMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_START, minutes.coerceIn(0, 24 * 60 - 1)).apply()
    }

    fun quietEndMinutes(): Int = prefs.getInt(KEY_END, QuietHours.DEFAULT_END_MINUTES)
    fun setQuietEndMinutes(minutes: Int) {
        prefs.edit().putInt(KEY_END, minutes.coerceIn(0, 24 * 60 - 1)).apply()
    }

    fun isQuietNow(nowMinutes: Int = currentMinutes()): Boolean =
        quietHoursEnabled() && QuietHours.isQuiet(nowMinutes, quietStartMinutes(), quietEndMinutes())

    private fun currentMinutes(): Int {
        val calendar = java.util.Calendar.getInstance()
        return calendar.get(java.util.Calendar.HOUR_OF_DAY) * 60 +
            calendar.get(java.util.Calendar.MINUTE)
    }

    private companion object {
        const val PREFS = "kith.notification_prefs"
        const val KEY_ENABLED = "quiet_enabled"
        const val KEY_START = "quiet_start"
        const val KEY_END = "quiet_end"
    }
}
