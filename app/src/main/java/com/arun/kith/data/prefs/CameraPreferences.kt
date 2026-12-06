package com.arun.kith.data.prefs

import android.content.Context
import androidx.core.content.edit

enum class CaptureMode(val label: String) {
    REAR("Rear"),
    FRONT("Front"),
    BOTH("Both")
}

/**
 * Remembers which camera(s) the next capture uses.
 *
 * Rear is the default so a photo never forces a selfie. Both is one tap away and
 * stays selected until the user changes it. This is a per-device camera
 * preference; no account data is involved.
 */
class CameraPreferences(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun captureMode(): CaptureMode {
        val stored = prefs.getString(KEY_CAPTURE_MODE, null) ?: return CaptureMode.REAR
        return runCatching { CaptureMode.valueOf(stored) }.getOrDefault(CaptureMode.REAR)
    }

    fun setCaptureMode(mode: CaptureMode) {
        prefs.edit { putString(KEY_CAPTURE_MODE, mode.name) }
    }

    private companion object {
        const val PREFS_NAME = "kith_camera_prefs"
        const val KEY_CAPTURE_MODE = "capture_mode"
    }
}
