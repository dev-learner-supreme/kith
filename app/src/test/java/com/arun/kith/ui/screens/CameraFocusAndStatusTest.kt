package com.arun.kith.ui.screens

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.arun.kith.data.prefs.CaptureMode
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CameraFocusAndStatusTest {

    @Test
    fun capturingLabelMatchesSingleAndDualCaptureModes() {
        assertThat(capturingProgressLabel(CaptureMode.BOTH, effectivePrimaryFront = false))
            .isEqualTo("Capturing front & rear...")
        assertThat(capturingProgressLabel(CaptureMode.BOTH, effectivePrimaryFront = true))
            .isEqualTo("Capturing front & rear...")

        assertThat(capturingProgressLabel(CaptureMode.REAR, effectivePrimaryFront = false))
            .isEqualTo("Capturing rear...")
        assertThat(capturingProgressLabel(CaptureMode.FRONT, effectivePrimaryFront = true))
            .isEqualTo("Capturing front...")
    }

    @Test
    fun focusRingCentersOnTapAndClampsInsideViewfinder() {
        val center = focusRingTopLeftPx(
            tapX = 200f,
            tapY = 300f,
            widthPx = 1000,
            heightPx = 1400,
            ringSizePx = 100f
        )
        assertThat(center).isEqualTo(150 to 250)

        val topLeftEdge = focusRingTopLeftPx(
            tapX = 8f,
            tapY = 12f,
            widthPx = 1000,
            heightPx = 1400,
            ringSizePx = 100f
        )
        assertThat(topLeftEdge).isEqualTo(0 to 0)

        val bottomRightEdge = focusRingTopLeftPx(
            tapX = 995f,
            tapY = 1390f,
            widthPx = 1000,
            heightPx = 1400,
            ringSizePx = 100f
        )
        assertThat(bottomRightEdge).isEqualTo(900 to 1300)
    }

    @Test
    fun focusRingHandlesUnmeasuredOrInvalidCoordinatesSafely() {
        assertThat(focusRingTopLeftPx(100f, 100f, 0, 0, 100f)).isEqualTo(0 to 0)
        assertThat(focusRingTopLeftPx(Float.NaN, 100f, 1000, 1400, 100f)).isEqualTo(0 to 0)
        assertThat(focusRingTopLeftPx(50f, 50f, 60, 60, 100f)).isEqualTo(0 to 0)
    }

    @Test
    fun tapFocusActionSetsAutoFocusOnlyWithoutExposureMetering() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val previewView = createCameraPreview(context)
        val action = buildTapFocusAction(previewView, x = 120f, y = 240f)

        assertThat(action.meteringPointsAf).hasSize(1)
        assertThat(action.meteringPointsAe).isEmpty()
        assertThat(action.meteringPointsAwb).isEmpty()
        assertThat(action.autoCancelDurationInMillis).isEqualTo(3_000L)
    }
}
