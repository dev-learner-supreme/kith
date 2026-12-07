package com.arun.kith.data.export

import com.arun.kith.crypto.InMemoryFriendVault
import com.arun.kith.crypto.KithEnvelopeCrypto
import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.data.model.PipCorner
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.data.repository.InMemoryKithRepository
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MemoryExporterTest {

    @Test
    fun exportWritesMediaAndManifest() = runTest {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
        repo.setFriendPassphrase("uid_dev", listOf("export", "fixture").joinToString("-"))
        val sent = repo.sendSnap(
            mediaType = SnapMediaType.DUAL_PHOTO,
            primaryBytes = ByteArray(24) { 5 },
            reactionBytes = null,
            caption = "Export me",
            captionDesign = CaptionDesign(),
            durationMs = 0L,
            pipCorner = PipCorner.TOP_LEFT,
            recipientFriendUids = listOf("uid_dev"),
            groupId = null
        ).getOrThrow()

        val output = ByteArrayOutputStream()
        val result = MemoryExporter.write(repo, listOf(sent), output)

        assertThat(result.exported).isEqualTo(1)
        val entries = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(output.toByteArray())).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                entries += entry.name
                entry = zip.nextEntry
            }
        }
        assertThat(entries.any { it.endsWith(".jpg") }).isTrue()
        assertThat(entries).contains("kith-memories/manifest.json")
    }
}
