package com.arun.kith.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView

private val LocalKithHapticsEnabled = staticCompositionLocalOf { true }

internal class KithHaptics(
    private val view: View,
    private val enabled: Boolean
) {
    fun selection() {
        perform(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun capture() {
        perform(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun confirmation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            perform(HapticFeedbackConstants.CONFIRM)
        } else {
            perform(HapticFeedbackConstants.LONG_PRESS)
        }
    }

    private fun perform(feedbackConstant: Int) {
        if (enabled) view.performHapticFeedback(feedbackConstant)
    }
}

@Composable
internal fun KithHapticsProvider(
    enabled: Boolean,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalKithHapticsEnabled provides enabled,
        content = content
    )
}

@Composable
internal fun rememberKithHaptics(): KithHaptics {
    val view = LocalView.current
    val enabled = LocalKithHapticsEnabled.current
    return remember(view, enabled) { KithHaptics(view, enabled) }
}
