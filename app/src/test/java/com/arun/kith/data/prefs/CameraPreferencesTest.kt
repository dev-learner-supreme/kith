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
    fun selfieCameraIsOnByDefault() {
        val context = ApplicationProvider.getApplicationContext<Application>()

        assertThat(CameraPreferences(context).isFrontCameraEnabled()).isTrue()
    }

    @Test
    fun choiceSurvivesANewInstance() {
        val context = ApplicationProvider.getApplicationContext<Application>()

        CameraPreferences(context).setFrontCameraEnabled(false)

        assertThat(CameraPreferences(context).isFrontCameraEnabled()).isFalse()

        CameraPreferences(context).setFrontCameraEnabled(true)
        assertThat(CameraPreferences(context).isFrontCameraEnabled()).isTrue()
    }
}
