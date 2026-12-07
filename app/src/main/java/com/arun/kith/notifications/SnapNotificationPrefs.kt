package com.arun.kith.notifications

import android.content.Context

/**
 * Remembers the newest snap timestamp a notification covered, per account, so a
 * re-created listener or a background check cannot alert about the same snap
 * twice. The first run records a baseline instead of notifying about history.
 */
class SnapNotificationPrefs(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun ensureBaseline(uid: String, now: Long = System.currentTimeMillis()) {
        if (!prefs.contains(key(uid))) {
            prefs.edit().putLong(key(uid), now).apply()
        }
    }

    fun lastSeen(uid: String): Long? {
        val value = prefs.getLong(key(uid), 0L)
        return value.takeIf { it > 0L }
    }

    /** Only moves forward; returns true when the stored value changed. */
    fun markSeen(uid: String, epochMs: Long): Boolean {
        if (epochMs <= 0L) return false
        val current = lastSeen(uid) ?: 0L
        if (epochMs <= current) return false
        prefs.edit().putLong(key(uid), epochMs).apply()
        return true
    }

    private fun key(uid: String) = "last_seen_$uid"

    private companion object {
        const val PREFS = "kith.snap_notifications"
    }
}
