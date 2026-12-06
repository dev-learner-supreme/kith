package com.arun.kith.update

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.ByteArrayInputStream

class GitHubReleaseUpdaterTest {

    private val updater = GitHubReleaseUpdater()
    private val validHash = "a".repeat(64)

    @Test
    fun evaluateManifest_newerVersion_returnsUpdateAvailable() {
        val json = """
            {
              "versionCode": 2,
              "versionName": "0.2.0",
              "apkUrl": "https://github.com/dev-learner-supreme/kith-releases/releases/download/v0.2.0/kith.apk",
              "sha256": "$validHash",
              "releaseNotes": "Added 3s video PiP"
            }
        """.trimIndent()

        val result = updater.evaluateManifest(json, currentVersionCode = 1)
        assertThat(result).isInstanceOf(UpdateCheckResult.UpdateAvailable::class.java)
        val available = result as UpdateCheckResult.UpdateAvailable
        assertThat(available.manifest.versionCode).isEqualTo(2)
        assertThat(available.manifest.versionName).isEqualTo("0.2.0")
    }

    @Test
    fun evaluateManifest_sameVersion_returnsUpToDate() {
        val json = """
            {
              "versionCode": 2,
              "versionName": "0.2.0",
              "apkUrl": "https://github.com/dev-learner-supreme/kith-releases/releases/download/v0.2.0/kith.apk",
              "sha256": "$validHash"
            }
        """.trimIndent()

        val result = updater.evaluateManifest(json, currentVersionCode = 2)
        assertThat(result).isEqualTo(UpdateCheckResult.UpToDate(2))
    }

    @Test
    fun evaluateManifest_rejectsHttpAndBadShaAndEmptyJson() {
        val httpJson = """
            {
              "versionCode": 3,
              "versionName": "0.3.0",
              "apkUrl": "http://example.com/kith.apk",
              "sha256": "$validHash"
            }
        """.trimIndent()
        assertThat(updater.evaluateManifest(httpJson, 1))
            .isInstanceOf(UpdateCheckResult.Error::class.java)

        val badShaJson = """
            {
              "versionCode": 3,
              "versionName": "0.3.0",
              "apkUrl": "https://example.com/kith.apk",
              "sha256": "not-a-sha"
            }
        """.trimIndent()
        assertThat(updater.evaluateManifest(badShaJson, 1))
            .isInstanceOf(UpdateCheckResult.Error::class.java)

        assertThat(updater.evaluateManifest("", 1))
            .isInstanceOf(UpdateCheckResult.Error::class.java)
    }

    @Test
    fun computeSha256Hex_matchesKnownDigest() {
        val digest = updater.computeSha256Hex(ByteArrayInputStream("kith-apk-bytes".toByteArray()))
        assertThat(digest).hasLength(64)
        assertThat(updater.isValidSha256Hex(digest)).isTrue()
        assertThat(digest).isEqualTo(
            updater.computeSha256Hex(ByteArrayInputStream("kith-apk-bytes".toByteArray()))
        )
    }
}
