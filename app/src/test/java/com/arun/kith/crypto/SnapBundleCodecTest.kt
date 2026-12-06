package com.arun.kith.crypto

import com.arun.kith.data.model.CaptionFont
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SnapBundleCodecTest {

    @Test
    fun unpack_omittedAndUnknownManifestFields_fallBackToSafeDefaults() {
        val sparseJson = """
            {
              "version": 1,
              "captionDesign": {
                "font": "FUTURE_FONT"
              }
            }
        """.trimIndent()

        val bytes = ByteArrayOutputStream().use { out ->
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(sparseJson.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("photo.jpg"))
                zip.write(byteArrayOf(1, 2, 3))
                zip.closeEntry()
            }
            out.toByteArray()
        }

        val decoded = SnapBundleCodec.unpack(bytes)
        assertThat(decoded.manifest.caption).isEqualTo("")
        assertThat(decoded.manifest.mediaType).isEqualTo("DUAL_PHOTO")
        assertThat(decoded.manifest.pipPosition).isEqualTo("TOP_LEFT")
        assertThat(decoded.manifest.captionDesign.font).isEqualTo(CaptionFont.CLEAN)
    }
}
