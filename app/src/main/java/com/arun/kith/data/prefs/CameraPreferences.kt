package com.arun.kith.data.prefs

import android.content.Context
import androidx.core.content.edit

/**
 * Remembers whether the selfie camera is included in the next capture.
 *
 * The default is on, because the dual shot is Kith's signature, but the choice
 * is one tap away and stays off until the user turns it back on. No account data
 * is involved; this is a per-device camera preference.
 */
class CameraPreferences(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isFrontCameraEnabled(): Boolean = prefs.getBoolean(KEY_FRONT_CAMERA, true)

    fun setFrontCameraEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_FRONT_CAMERA, enabled) }
    }

    private companion object {
        const val PREFS_NAME = "kith_camera_prefs"
        const val KEY_FRONT_CAMERA = "front_camera_enabled"
    }
}
