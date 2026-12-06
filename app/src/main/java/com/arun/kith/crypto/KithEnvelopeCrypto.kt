package com.arun.kith.crypto

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Envelope encryption for Kith snaps using AES-256-GCM and PBKDF2-HMAC-SHA256.
 *
 * Encrypts the snap ZIP bundle once with a random 256-bit Content Encryption Key (CEK),
 * then wraps that 32-byte CEK separately for each recipient using a Key Encryption Key (KEK)
 * derived from that recipient's per-friend passphrase.
 */
class KithEnvelopeCrypto(
    private val defaultIterations: Int = DEFAULT_PBKDF2_ITERATIONS,
    private val secureRandom: SecureRandom = SecureRandom()
) {

    data class FriendPassphrase(
        val passphrase: String,
        val keyVersion: Int = 1
    )

    data class WrappedKeyEnvelope(
        val wrappedCekBase64: String,
        val cekIvBase64: String,
        val kdfSaltBase64: String,
        val kdfIterations: Int,
        val keyVersion: Int
    )

    data class EncryptedSnapPackage(
        val encryptedBlob: ByteArray,
        val keyEnvelopes: Map<String, WrappedKeyEnvelope>
    )

    fun encryptSnapBundle(
        bundleBytes: ByteArray,
        recipientSecrets: Map<String, FriendPassphrase>
    ): EncryptedSnapPackage {
        require(bundleBytes.isNotEmpty()) { "Snap bundle cannot be empty" }
        require(recipientSecrets.isNotEmpty()) { "At least one recipient is required" }

        val cekBytes = ByteArray(KEY_SIZE_BYTES).also(secureRandom::nextBytes)
        val payloadIv = ByteArray(GCM_IV_BYTES).also(secureRandom::nextBytes)
        val encryptedPayload = aesGcmEncrypt(cekBytes, payloadIv, bundleBytes)
        val encryptedBlob = payloadIv + encryptedPayload

        val envelopes = LinkedHashMap<String, WrappedKeyEnvelope>(recipientSecrets.size)
        for ((uid, secret) in recipientSecrets) {
            require(secret.passphrase.isNotEmpty()) { "Passphrase for $uid cannot be blank" }
            val salt = ByteArray(SALT_BYTES).also(secureRandom::nextBytes)
            val kekBytes = deriveKek(secret.passphrase, salt, defaultIterations)
            val cekIv = ByteArray(GCM_IV_BYTES).also(secureRandom::nextBytes)
            val wrappedCek = aesGcmEncrypt(kekBytes, cekIv, cekBytes)

            val encoder = Base64.getEncoder()
            envelopes[uid] = WrappedKeyEnvelope(
                wrappedCekBase64 = encoder.encodeToString(wrappedCek),
                cekIvBase64 = encoder.encodeToString(cekIv),
                kdfSaltBase64 = encoder.encodeToString(salt),
                kdfIterations = defaultIterations,
                keyVersion = secret.keyVersion
            )
            kekBytes.fill(0)
        }
        cekBytes.fill(0)

        return EncryptedSnapPackage(
            encryptedBlob = encryptedBlob,
            keyEnvelopes = envelopes
        )
    }

    fun decryptSnapBundle(
        encryptedBlob: ByteArray,
        envelope: WrappedKeyEnvelope,
        passphrase: String
    ): ByteArray {
        require(encryptedBlob.size > GCM_IV_BYTES + GCM_TAG_BYTES) {
            "Encrypted blob is too short to contain IV and authentication tag"
        }
        require(passphrase.isNotEmpty()) { "Passphrase cannot be empty" }
        require(envelope.kdfIterations > 0) { "Invalid KDF iteration count" }

        val decoder = Base64.getDecoder()
        val salt = decoder.decode(envelope.kdfSaltBase64)
        val cekIv = decoder.decode(envelope.cekIvBase64)
        val wrappedCek = decoder.decode(envelope.wrappedCekBase64)

        val kekBytes = deriveKek(passphrase, salt, envelope.kdfIterations)
        val cekBytes = try {
            aesGcmDecrypt(kekBytes, cekIv, wrappedCek)
        } finally {
            kekBytes.fill(0)
        }

        return try {
            val payloadIv = encryptedBlob.copyOfRange(0, GCM_IV_BYTES)
            val ciphertext = encryptedBlob.copyOfRange(GCM_IV_BYTES, encryptedBlob.size)
            aesGcmDecrypt(cekBytes, payloadIv, ciphertext)
        } finally {
            cekBytes.fill(0)
        }
    }

    private fun deriveKek(passphrase: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_SIZE_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun aesGcmEncrypt(keyBytes: ByteArray, iv: ByteArray, plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(keyBytes, "AES"),
            GCMParameterSpec(GCM_TAG_BITS, iv)
        )
        return cipher.doFinal(plaintext)
    }

    private fun aesGcmDecrypt(keyBytes: ByteArray, iv: ByteArray, ciphertext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(keyBytes, "AES"),
            GCMParameterSpec(GCM_TAG_BITS, iv)
        )
        return cipher.doFinal(ciphertext)
    }

    companion object {
        const val DEFAULT_PBKDF2_ITERATIONS = 310_000
        private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_SIZE_BITS = 256
        private const val KEY_SIZE_BYTES = 32
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = 16
        private const val SALT_BYTES = 16
    }
}
