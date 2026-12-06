package com.arun.kith.ui.screens

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CameraZoomTest {

    @Test
    fun pinchOutZoomIncreasesAndStaysInRange() {
        assertThat(nextLinearZoom(0f, 1.4f)).isGreaterThan(0f)
        assertThat(nextLinearZoom(0.9f, 1.4f)).isEqualTo(1f)
    }

    @Test
    fun pinchInZoomDecreasesAndStopsAtOneX() {
        assertThat(nextLinearZoom(0.5f, 0.6f)).isLessThan(0.5f)
        assertThat(nextLinearZoom(0.1f, 0.2f)).isEqualTo(0f)
    }

    @Test
    fun noPinchKeepsTheCurrentZoom() {
        assertThat(nextLinearZoom(0.42f, 1f)).isWithin(0.0001f).of(0.42f)
    }

    @Test
    fun invalidGestureValuesCannotBreakTheCamera() {
        assertThat(nextLinearZoom(0.4f, Float.NaN)).isEqualTo(0.4f)
        assertThat(nextLinearZoom(0.4f, -1f)).isEqualTo(0.4f)
        assertThat(nextLinearZoom(2f, 2f)).isEqualTo(1f)
    }
}
