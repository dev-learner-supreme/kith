package com.arun.kith.data.prefs

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CameraPreferencesTest {

    @Test
    fun rearCameraIsTheDefault() {
        val context = ApplicationProvider.getApplicationContext<Application>()

        assertThat(CameraPreferences(context).captureMode()).isEqualTo(CaptureMode.REAR)
    }

    @Test
    fun chosenModeSurvivesANewInstance() {
        val context = ApplicationProvider.getApplicationContext<Application>()

        CameraPreferences(context).setCaptureMode(CaptureMode.FRONT)
        assertThat(CameraPreferences(context).captureMode()).isEqualTo(CaptureMode.FRONT)

        CameraPreferences(context).setCaptureMode(CaptureMode.BOTH)
        assertThat(CameraPreferences(context).captureMode()).isEqualTo(CaptureMode.BOTH)
    }
}
