package com.arun.kith.data.cache

import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class FileSnapCacheTest {

    private val directory: File = Files.createTempDirectory("kith-cache-test").toFile()
    private val key: SecretKey = KeyGenerator.getInstance("AES").apply {
        init(256)
    }.generateKey()

    @After
    fun tearDown() {
        directory.deleteRecursively()
    }

    @Test
    fun roundTripReturnsTheSameBytes() {
        val cache = FileSnapCache(directory = directory, keyProvider = { key })
        val plaintext = "PK\u0003\u0004 zip bundle with a caption".toByteArray()

        cache.write("snap_a1", plaintext)

        assertThat(cache.read("snap_a1")).isEqualTo(plaintext)
    }

    @Test
    fun bytesOnDiskAreNotThePlaintext() {
        val cache = FileSnapCache(directory = directory, keyProvider = { key })
        val marker = "SuperSecretCaptionMarker".toByteArray()
        val plaintext = ByteArray(4_096) { marker[it % marker.size] }

        cache.write("snap_a1", plaintext)

        val onDisk = File(directory, "snap_a1.bin").readBytes()
        assertThat(onDisk.size).isGreaterThan(plaintext.size)
        assertThat(String(onDisk, Charsets.ISO_8859_1)).doesNotContain("SuperSecretCaptionMarker")
        assertThat(onDisk).isNotEqualTo(plaintext)

        val otherKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val wrongKeyCache = FileSnapCache(directory = directory, keyProvider = { otherKey })
        assertThat(wrongKeyCache.read("snap_a1")).isNull()
    }

    @Test
    fun expiredEntriesAreDeleted() {
        var now = 1_000_000L
        val cache = FileSnapCache(
            directory = directory,
            keyProvider = { key },
            clock = { now },
            maxAgeMs = 1_000L
        )
        cache.write("snap_a1", "hello".toByteArray())
        assertThat(cache.read("snap_a1")).isNotNull()

        now += 1_001L

        assertThat(cache.read("snap_a1")).isNull()
        assertThat(directory.listFiles().orEmpty()).isEmpty()
    }

    @Test
    fun corruptFilesAreIgnoredAndRemoved() {
        directory.mkdirs()
        File(directory, "snap_a1.bin").writeBytes(byteArrayOf(1, 2, 3))
        val cache = FileSnapCache(directory = directory, keyProvider = { key })

        assertThat(cache.read("snap_a1")).isNull()
        assertThat(directory.listFiles().orEmpty()).isEmpty()
    }

    @Test
    fun clearRemovesEverything() {
        val cache = FileSnapCache(directory = directory, keyProvider = { key })
        cache.write("snap_a1", "one".toByteArray())
        cache.write("snap_b2", "two".toByteArray())

        cache.clear()

        assertThat(directory.listFiles().orEmpty()).isEmpty()
    }

    @Test
    fun snapIdsCannotEscapeTheCacheDirectory() {
        val cache = FileSnapCache(directory = directory, keyProvider = { key })
        cache.write("../../escape", "safe".toByteArray())

        val files = directory.listFiles().orEmpty()
        assertThat(files).hasLength(1)
        assertThat(files.first().parentFile).isEqualTo(directory)
        assertThat(directory.parentFile.listFiles().orEmpty().none {
            it.name == "escape.bin"
        }).isTrue()
        assertThat(cache.read("../../escape")).isEqualTo("safe".toByteArray())
    }
}
