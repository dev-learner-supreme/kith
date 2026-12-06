package com.arun.kith.data.prefs

import android.content.Context
import androidx.core.content.edit

/**
 * Remembers the release the user chose "Later" on, so an automatic update
 * prompt never nags them about that same build on every app open.
 */
class UpdatePreferences(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun skippedVersionCode(): Int = prefs.getInt(KEY_SKIPPED_VERSION, 0)

    fun skipVersion(versionCode: Int) {
        prefs.edit { putInt(KEY_SKIPPED_VERSION, versionCode) }
    }

    private companion object {
        const val PREFS_NAME = "kith_update_prefs"
        const val KEY_SKIPPED_VERSION = "skipped_version_code"
    }
}
