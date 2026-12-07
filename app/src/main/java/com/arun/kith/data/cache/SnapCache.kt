package com.arun.kith.data.cache

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Cache for decrypted snap bundles.
 *
 * The bundle is encrypted with AES-256-GCM before it touches the filesystem, so a
 * copied app directory (adb backup, rooted device, stolen phone) does not leak
 * viewed photos and captions. Entries expire after seven days.
 */
interface SnapCache {
    fun write(snapId: String, bundleBytes: ByteArray)
    fun read(snapId: String): ByteArray?
    fun contains(snapId: String): Boolean = false
    fun clear()
}

class FileSnapCache(
    private val directory: File,
    private val keyProvider: () -> SecretKey,
    private val clock: () -> Long = System::currentTimeMillis,
    private val maxAgeMs: Long = DEFAULT_MAX_AGE_MS
) : SnapCache {
    private val ioLock = Any()

    override fun write(snapId: String, bundleBytes: ByteArray) {
        synchronized(ioLock) {
            runCatching {
                directory.mkdirs()
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
                val ciphertext = cipher.doFinal(bundleBytes)
                val header = ByteArray(HEADER_BYTES)
                writeLong(header, 0, clock())
                cipher.iv.copyInto(header, TIMESTAMP_BYTES)
                File(directory, fileName(snapId)).writeBytes(header + ciphertext)
            }
        }
    }

    override fun read(snapId: String): ByteArray? = synchronized(ioLock) {
        runCatching {
            val file = File(directory, fileName(snapId))
            if (!file.exists()) return@synchronized null
            val raw = file.readBytes()
            if (raw.size <= HEADER_BYTES) {
                file.delete()
                return@synchronized null
            }
            val writtenAt = readLong(raw, 0)
            if (clock() - writtenAt > maxAgeMs) {
                file.delete()
                return@synchronized null
            }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                keyProvider(),
                GCMParameterSpec(TAG_BITS, raw, TIMESTAMP_BYTES, IV_BYTES)
            )
            cipher.doFinal(raw, HEADER_BYTES, raw.size - HEADER_BYTES)
        }.getOrNull()
    }

    override fun contains(snapId: String): Boolean = synchronized(ioLock) {
        val file = File(directory, fileName(snapId))
        file.exists() && file.length() > HEADER_BYTES
    }

    override fun clear() {
        synchronized(ioLock) {
            directory.listFiles()?.forEach { it.delete() }
        }
    }

    private fun fileName(snapId: String): String =
        snapId.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".bin"

    private fun writeLong(bytes: ByteArray, offset: Int, value: Long) {
        for (index in 0 until 8) {
            bytes[offset + index] = (value ushr (56 - index * 8)).toByte()
        }
    }

    private fun readLong(bytes: ByteArray, offset: Int): Long {
        var value = 0L
        for (index in 0 until 8) {
            value = (value shl 8) or (bytes[offset + index].toLong() and 0xFF)
        }
        return value
    }

    companion object {
        const val DEFAULT_MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val TIMESTAMP_BYTES = 8
        private const val IV_BYTES = 12
        private const val HEADER_BYTES = TIMESTAMP_BYTES + IV_BYTES
        private const val TAG_BITS = 128
    }
}

class InMemorySnapCache : SnapCache {
    private val entries = LinkedHashMap<String, ByteArray>()

    val size: Int
        @Synchronized get() = entries.size

    @Synchronized
    override fun write(snapId: String, bundleBytes: ByteArray) {
        entries[snapId] = bundleBytes.copyOf()
    }

    @Synchronized
    override fun read(snapId: String): ByteArray? = entries[snapId]?.copyOf()

    @Synchronized
    override fun contains(snapId: String): Boolean = snapId in entries

    @Synchronized
    override fun clear() {
        entries.clear()
    }
}

class AndroidKeystoreSnapCache(context: Context) : SnapCache by FileSnapCache(
    directory = File(context.filesDir, "snap-cache"),
    keyProvider = { MediaCacheKey.getOrCreate() }
)

/**
 * One AES-256-GCM key per install, generated inside the Android Keystore and
 * never exportable. Deleting the app deletes the key and the cache with it.
 */
object MediaCacheKey {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "kith_media_cache_v1"
    private val lock = Any()

    fun getOrCreate(): SecretKey = synchronized(lock) {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            ?: generate()
    }

    private fun generate(): SecretKey {
        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            KEYSTORE
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }
}
