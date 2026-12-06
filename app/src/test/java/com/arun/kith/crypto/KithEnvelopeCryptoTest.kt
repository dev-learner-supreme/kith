package com.arun.kith.crypto

import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.data.model.CaptionFont
import com.arun.kith.data.model.SnapMediaType
import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.AEADBadTagException

class KithEnvelopeCryptoTest {

    private val crypto = KithEnvelopeCrypto(defaultIterations = 2_000)

    @Test
    fun encryptAndDecrypt_multipleFriendsWithDistinctPasswords_succeeds() {
        val bundle = SnapBundleCodec.pack(
            manifest = SnapManifest(
                mediaType = SnapMediaType.DUAL_PHOTO.name,
                caption = "Coffee at dusk",
                createdAtEpochMs = 1_795_842_000_000L
            ),
            primaryMediaBytes = "jpeg-primary-bytes".toByteArray(),
            reactionPhotoBytes = "jpeg-selfie-bytes".toByteArray()
        )

        val pkg = crypto.encryptSnapBundle(
            bundleBytes = bundle,
            recipientSecrets = mapOf(
                "uid_ria" to KithEnvelopeCrypto.FriendPassphrase("ria-secret-1", keyVersion = 1),
                "uid_sam" to KithEnvelopeCrypto.FriendPassphrase("sam-secret-2", keyVersion = 3)
            )
        )

        assertThat(pkg.keyEnvelopes.keys).containsExactly("uid_ria", "uid_sam")

        val decryptedForRia = crypto.decryptSnapBundle(
            encryptedBlob = pkg.encryptedBlob,
            envelope = pkg.keyEnvelopes.getValue("uid_ria"),
            passphrase = "ria-secret-1"
        )
        val unpackedRia = SnapBundleCodec.unpack(decryptedForRia)
        assertThat(unpackedRia.manifest.caption).isEqualTo("Coffee at dusk")
        assertThat(unpackedRia.primaryMediaBytes).isEqualTo("jpeg-primary-bytes".toByteArray())
        assertThat(unpackedRia.reactionPhotoBytes).isEqualTo("jpeg-selfie-bytes".toByteArray())

        val samEnvelope = pkg.keyEnvelopes.getValue("uid_sam")
        assertThat(samEnvelope.keyVersion).isEqualTo(3)
        val decryptedForSam = crypto.decryptSnapBundle(
            encryptedBlob = pkg.encryptedBlob,
            envelope = samEnvelope,
            passphrase = "sam-secret-2"
        )
        assertThat(SnapBundleCodec.unpack(decryptedForSam).manifest.caption).isEqualTo("Coffee at dusk")
    }

    @Test
    fun decrypt_wrongPassword_throwsAeadBadTag() {
        val pkg = crypto.encryptSnapBundle(
            bundleBytes = "secret-snap-payload".toByteArray(),
            recipientSecrets = mapOf("uid_ria" to KithEnvelopeCrypto.FriendPassphrase("correct-pw"))
        )

        assertThrows(AEADBadTagException::class.java) {
            crypto.decryptSnapBundle(
                encryptedBlob = pkg.encryptedBlob,
                envelope = pkg.keyEnvelopes.getValue("uid_ria"),
                passphrase = "wrong-pw"
            )
        }
    }

    @Test
    fun decrypt_tamperedBlob_throwsAeadBadTag() {
        val pkg = crypto.encryptSnapBundle(
            bundleBytes = "secret-snap-payload".toByteArray(),
            recipientSecrets = mapOf("uid_ria" to KithEnvelopeCrypto.FriendPassphrase("correct-pw"))
        )
        val tampered = pkg.encryptedBlob.copyOf()
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 0xFF).toByte()

        assertThrows(AEADBadTagException::class.java) {
            crypto.decryptSnapBundle(
                encryptedBlob = tampered,
                envelope = pkg.keyEnvelopes.getValue("uid_ria"),
                passphrase = "correct-pw"
            )
        }
    }

    @Test
    fun encrypt_sameInputTwice_usesFreshRandomIvs() {
        val secrets = mapOf("uid_ria" to KithEnvelopeCrypto.FriendPassphrase("pw"))
        val first = crypto.encryptSnapBundle("same-bytes".toByteArray(), secrets)
        val second = crypto.encryptSnapBundle("same-bytes".toByteArray(), secrets)

        assertThat(first.encryptedBlob.copyOfRange(0, 12))
            .isNotEqualTo(second.encryptedBlob.copyOfRange(0, 12))
        assertThat(first.keyEnvelopes.getValue("uid_ria").cekIvBase64)
            .isNotEqualTo(second.keyEnvelopes.getValue("uid_ria").cekIvBase64)
    }

    @Test
    fun encrypt_emptyInputs_throwsIllegalArgument() {
        assertThrows(IllegalArgumentException::class.java) {
            crypto.encryptSnapBundle(
                bundleBytes = ByteArray(0),
                recipientSecrets = mapOf("uid_ria" to KithEnvelopeCrypto.FriendPassphrase("pw"))
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            crypto.encryptSnapBundle(
                bundleBytes = "bytes".toByteArray(),
                recipientSecrets = emptyMap()
            )
        }
    }

    @Test
    fun bundleCodec_clampsDurationAndCaption_andBlocksZipSlip() {
        val packed = SnapBundleCodec.pack(
            manifest = SnapManifest(
                mediaType = SnapMediaType.VIDEO_PIP.name,
                caption = "x".repeat(200),
                captionDesign = CaptionDesign(
                    font = CaptionFont.SCRIPT,
                    x = 0.4f,
                    y = 0.2f,
                    scale = 1.4f,
                    rotation = 12f,
                    colorArgb = 0xFF3F51B5L
                ),
                durationMs = 8_500L
            ),
            primaryMediaBytes = "mp4-bytes".toByteArray(),
            reactionPhotoBytes = "jpg-bytes".toByteArray()
        )
        val unpacked = SnapBundleCodec.unpack(packed)
        assertThat(unpacked.manifest.caption.length).isEqualTo(120)
        assertThat(unpacked.manifest.captionDesign.font).isEqualTo(CaptionFont.SCRIPT)
        assertThat(unpacked.manifest.captionDesign.x).isEqualTo(0.4f)
        assertThat(unpacked.manifest.captionDesign.scale).isEqualTo(1.4f)
        assertThat(unpacked.manifest.captionDesign.colorArgb).isEqualTo(0xFF3F51B5L)
        assertThat(unpacked.manifest.durationMs).isEqualTo(3_000L)

        val evilZip = ByteArrayOutputStream().apply {
            ZipOutputStream(this).use { zip ->
                zip.putNextEntry(ZipEntry("../../etc/passwd"))
                zip.write("bad".toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()

        assertThrows(IllegalArgumentException::class.java) {
            SnapBundleCodec.unpack(evilZip)
        }
    }

    @Test
    fun encryptAndDecrypt_nonAsciiUnicodePassphrase_succeeds() {
        val secret = "\uD83D\uDCF8\uD83D\uDE80"
        val payload = "dual-snap-payload".toByteArray()
        val pkg = crypto.encryptSnapBundle(
            bundleBytes = payload,
            recipientSecrets = mapOf("uid_tanya" to KithEnvelopeCrypto.FriendPassphrase(secret))
        )

        val decrypted = crypto.decryptSnapBundle(
            encryptedBlob = pkg.encryptedBlob,
            envelope = pkg.keyEnvelopes.getValue("uid_tanya"),
            passphrase = secret
        )
        assertThat(decrypted).isEqualTo(payload)

        // Variation selector mismatch (\u2764 vs \u2764\uFE0F) must fail authentication rather than mis-decoding.
        val selectorSecret = "\u2764\uFE0F"
        val selectorPkg = crypto.encryptSnapBundle(
            bundleBytes = payload,
            recipientSecrets = mapOf("uid_tanya" to KithEnvelopeCrypto.FriendPassphrase(selectorSecret))
        )
        assertThat(
            crypto.decryptSnapBundle(
                selectorPkg.encryptedBlob,
                selectorPkg.keyEnvelopes.getValue("uid_tanya"),
                "\u2764\uFE0F"
            )
        ).isEqualTo(payload)
        assertThrows(AEADBadTagException::class.java) {
            crypto.decryptSnapBundle(
                selectorPkg.encryptedBlob,
                selectorPkg.keyEnvelopes.getValue("uid_tanya"),
                "\u2764"
            )
        }
    }
}
