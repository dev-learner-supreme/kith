package com.arun.kith.data.drive

import android.content.Context

/**
 * Persists per-user BYO Google Drive link status across app restarts.
 */
class DriveConnectionPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isDriveConnected(uid: String): Boolean {
        if (uid.isBlank()) return false
        return prefs.getBoolean(keyConnected(uid), false)
    }

    fun getDriveFolderId(uid: String): String? {
        if (uid.isBlank()) return null
        return prefs.getString(keyFolderId(uid), null)
    }

    fun saveConnected(uid: String, folderId: String) {
        if (uid.isBlank()) return
        prefs.edit()
            .putBoolean(keyConnected(uid), true)
            .putString(keyFolderId(uid), folderId)
            .apply()
    }

    fun clearConnected(uid: String) {
        if (uid.isBlank()) return
        prefs.edit()
            .remove(keyConnected(uid))
            .remove(keyFolderId(uid))
            .apply()
    }

    private fun keyConnected(uid: String) = "drive_connected_$uid"
    private fun keyFolderId(uid: String) = "drive_folder_$uid"

    companion object {
        private const val PREFS_NAME = "kith_drive_prefs"
    }
}
