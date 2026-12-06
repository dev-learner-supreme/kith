package com.arun.kith.diagnostics

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DiagnosticsQueueTest {

    @Before
    fun resetDiagnosticsState() {
        Diagnostics.resetForTests()
    }

    @Test
    fun caughtErrorIsWrittenToTheDiskQueueEvenWithoutFirebase() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        Diagnostics.install(context)
        Diagnostics.breadcrumb("send:start")

        Diagnostics.recordCaughtError(
            tag = "send",
            throwable = IllegalStateException("upload failed for a reason"),
            extra = mapOf("mediaType" to "DUAL_PHOTO")
        )

        val files = File(context.filesDir, "diagnostics").listFiles().orEmpty()
        assertThat(files).isNotEmpty()
        val newest = files.maxByOrNull { it.lastModified() }
        assertThat(newest).isNotNull()
        val payload = newest!!.readText()

        assertThat(payload).contains("\"kind\":\"error\"")
        assertThat(payload).contains("\"tag\":\"send\"")
        assertThat(payload).contains("upload failed for a reason")
        assertThat(payload).contains("java.lang.IllegalStateException")
        assertThat(payload).contains("send:start")
        assertThat(payload).contains("\"mediaType\":\"DUAL_PHOTO\"")
        assertThat(payload).contains("\"schemaVersion\":1")
        assertThat(payload).contains("\"installId\"")
        assertThat(payload).contains("\"sessionId\"")
    }
}
