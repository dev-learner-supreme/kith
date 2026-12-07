package com.arun.kith.data.prefs

import android.content.Context

/** Remembers that a signed-in account has seen the short first-run screen. */
class FirstRunPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun hasCompleted(uid: String): Boolean = prefs.getBoolean(key(uid), false)

    fun markCompleted(uid: String) {
        prefs.edit().putBoolean(key(uid), true).apply()
    }

    private fun key(uid: String) = "completed_$uid"

    private companion object {
        const val PREFS = "kith.first_run"
    }
}
