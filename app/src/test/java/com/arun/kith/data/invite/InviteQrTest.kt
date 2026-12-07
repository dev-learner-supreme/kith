package com.arun.kith.data.invite

import com.google.common.truth.Truth.assertThat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InviteQrTest {

    @Test
    fun qrDecodesBackToTheInvitePayload() {
        val code = "JOIN-ABC234"
        val bitmap = InviteQr.bitmap(code, sizePx = 512)
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val source = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
        val result = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)))

        assertThat(result.text).isEqualTo(InviteQr.payload(code))
    }

    @Test
    fun payloadIsStable() {
        assertThat(InviteQr.payload(" JOIN-ABC234 ")).isEqualTo("kith://invite?code=JOIN-ABC234")
    }
}
