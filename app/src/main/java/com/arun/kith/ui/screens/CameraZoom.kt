package com.arun.kith.ui.screens

/**
 * CameraX's linear zoom is 0..1, where 0 is 1x and 1 is the maximum zoom the
 * device supports. Pinch gestures report a multiplicative scale, so turn each
 * step into a linear increment and clamp it.
 */
internal fun nextLinearZoom(current: Float, pinchScale: Float): Float {
    if (!pinchScale.isFinite() || pinchScale <= 0f) return current.coerceIn(0f, 1f)
    return (current + (pinchScale - 1f) * 0.75f).coerceIn(0f, 1f)
}
