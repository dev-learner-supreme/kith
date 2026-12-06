package com.arun.kith.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface FriendPassphraseVault {
    fun savePassphrase(friendUid: String, passphrase: String, keyVersion: Int = 1)
    fun getPassphrase(friendUid: String): KithEnvelopeCrypto.FriendPassphrase?
    fun removePassphrase(friendUid: String)
    fun hasPassphrase(friendUid: String): Boolean
}

/**
 * Stores per-friend passphrases on-device encrypted under an Android Keystore AES-256-GCM key.
 * Passphrases never leave the phone or enter Firestore.
 */
class AndroidKeystoreFriendVault(context: Context) : FriendPassphraseVault {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun savePassphrase(friendUid: String, passphrase: String, keyVersion: Int) {
        require(friendUid.isNotBlank()) { "Friend UID cannot be blank" }
        require(passphrase.isNotBlank()) { "Passphrase cannot be blank" }

        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
        val encrypted = cipher.doFinal(passphrase.toByteArray(Charsets.UTF_8))
        val payload = Base64.getEncoder().encodeToString(cipher.iv) +
            ":" +
            Base64.getEncoder().encodeToString(encrypted) +
            ":" +
            keyVersion

        prefs.edit().putString(keyFor(friendUid), payload).apply()
    }

    override fun getPassphrase(friendUid: String): KithEnvelopeCrypto.FriendPassphrase? {
        val raw = prefs.getString(keyFor(friendUid), null) ?: return null
        val parts = raw.split(":")
        if (parts.size != 3) return null

        return runCatching {
            val decoder = Base64.getDecoder()
            val iv = decoder.decode(parts[0])
            val ciphertext = decoder.decode(parts[1])
            val version = parts[2].toIntOrNull() ?: 1

            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateMasterKey(),
                GCMParameterSpec(128, iv)
            )
            val plaintext = cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
            KithEnvelopeCrypto.FriendPassphrase(passphrase = plaintext, keyVersion = version)
        }.getOrNull()
    }

    override fun removePassphrase(friendUid: String) {
        prefs.edit().remove(keyFor(friendUid)).apply()
    }

    override fun hasPassphrase(friendUid: String): Boolean = prefs.contains(keyFor(friendUid))

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun keyFor(friendUid: String) = "pw_$friendUid"

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "kith_friend_vault_key"
        private const val PREFS_NAME = "kith_friend_vault"
        private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    }
}

class InMemoryFriendVault : FriendPassphraseVault {
    private val map = LinkedHashMap<String, KithEnvelopeCrypto.FriendPassphrase>()

    override fun savePassphrase(friendUid: String, passphrase: String, keyVersion: Int) {
        require(friendUid.isNotBlank())
        require(passphrase.isNotBlank())
        map[friendUid] = KithEnvelopeCrypto.FriendPassphrase(passphrase, keyVersion)
    }

    override fun getPassphrase(friendUid: String): KithEnvelopeCrypto.FriendPassphrase? = map[friendUid]

    override fun removePassphrase(friendUid: String) {
        map.remove(friendUid)
    }

    override fun hasPassphrase(friendUid: String): Boolean = map.containsKey(friendUid)
}
