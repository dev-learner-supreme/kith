package com.arun.kith.data.outbox

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.data.model.PipCorner
import com.arun.kith.data.model.SnapMediaType
import com.google.gson.Gson
import java.io.File
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * A send that could not reach Firestore/Drive yet. The media stays encrypted at
 * rest under an Android Keystore key, so a copied app directory does not expose
 * unread photos. Records are flushed when the app is open, authenticated and
 * online; background Drive consent is deliberately not attempted.
 */
data class PendingSend(
    val id: String,
    val mediaType: SnapMediaType,
    val primaryBytes: ByteArray,
    val reactionBytes: ByteArray?,
    val caption: String,
    val captionDesign: CaptionDesign,
    val durationMs: Long,
    val pipCorner: PipCorner,
    val recipientFriendUids: List<String>,
    val groupId: String?,
    val createdAtEpochMs: Long
)

class PendingSendStore(
    private val directory: File,
    private val keyProvider: () -> SecretKey = { AndroidOutboxKey.getOrCreate() }
) {
    private val gson = Gson()

    fun save(send: PendingSend): Boolean = synchronized(lock) {
        runCatching {
            directory.mkdirs()
            val stored = StoredSend(
                id = send.id,
                mediaType = send.mediaType.name,
                primaryBase64 = Base64.getEncoder().encodeToString(send.primaryBytes),
                reactionBase64 = send.reactionBytes?.let { Base64.getEncoder().encodeToString(it) },
                caption = send.caption,
                captionDesign = send.captionDesign,
                durationMs = send.durationMs,
                pipCorner = send.pipCorner.name,
                recipientFriendUids = send.recipientFriendUids,
                groupId = send.groupId,
                createdAtEpochMs = send.createdAtEpochMs
            )
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
            val ciphertext = cipher.doFinal(gson.toJson(stored).toByteArray(Charsets.UTF_8))
            File(directory, "${send.id}.send").writeBytes(cipher.iv + ciphertext)
            true
        }.getOrDefault(false)
    }

    fun loadAll(): List<PendingSend> = synchronized(lock) {
        directory.listFiles { file -> file.extension == "send" }
            ?.sortedBy { it.lastModified() }
            ?.mapNotNull { read(it) }
            .orEmpty()
    }

    fun delete(id: String) {
        synchronized(lock) {
            File(directory, "$id.send").delete()
        }
    }

    fun count(): Int = synchronized(lock) {
        directory.listFiles { file -> file.extension == "send" }?.size ?: 0
    }

    private fun read(file: File): PendingSend? = runCatching {
        val raw = file.readBytes()
        if (raw.size <= IV_BYTES) return@runCatching null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            keyProvider(),
            GCMParameterSpec(128, raw, 0, IV_BYTES)
        )
        val json = cipher.doFinal(raw, IV_BYTES, raw.size - IV_BYTES).toString(Charsets.UTF_8)
        val stored = gson.fromJson(json, StoredSend::class.java) ?: return@runCatching null
        PendingSend(
            id = stored.id,
            mediaType = SnapMediaType.valueOf(stored.mediaType),
            primaryBytes = Base64.getDecoder().decode(stored.primaryBase64),
            reactionBytes = stored.reactionBase64?.let { Base64.getDecoder().decode(it) },
            caption = stored.caption,
            captionDesign = stored.captionDesign,
            durationMs = stored.durationMs,
            pipCorner = PipCorner.valueOf(stored.pipCorner),
            recipientFriendUids = stored.recipientFriendUids,
            groupId = stored.groupId,
            createdAtEpochMs = stored.createdAtEpochMs
        )
    }.getOrNull()

    private data class StoredSend(
        val id: String,
        val mediaType: String,
        val primaryBase64: String,
        val reactionBase64: String?,
        val caption: String,
        val captionDesign: CaptionDesign,
        val durationMs: Long,
        val pipCorner: String,
        val recipientFriendUids: List<String>,
        val groupId: String?,
        val createdAtEpochMs: Long
    )

    private companion object {
        val lock = Any()
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
    }
}

/** Keystore key used only for queued sends. */
internal object AndroidOutboxKey {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "kith_outbox_key"

    fun getOrCreate(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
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

/** Test-only key provider; keeps the store testable without Android Keystore. */
private val testOutboxSecretKey: SecretKey by lazy {
    KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
}

internal fun testOutboxKey(): SecretKey = testOutboxSecretKey

@Suppress("unused")
private fun contextOutboxStore(context: Context): PendingSendStore =
    PendingSendStore(File(context.filesDir, "outbox"))
