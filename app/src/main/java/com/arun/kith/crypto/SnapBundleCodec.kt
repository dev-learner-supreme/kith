package com.arun.kith.crypto

import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.data.model.CaptionFont
import com.arun.kith.data.model.KithDomainRules
import com.arun.kith.data.model.SnapMediaType
import com.google.gson.Gson
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class SnapManifest(
    val version: Int = 1,
    val mediaType: String = SnapMediaType.DUAL_PHOTO.name,
    val caption: String = "",
    val captionDesign: CaptionDesign = CaptionDesign(),
    val createdAtEpochMs: Long = 0L,
    val durationMs: Long = 0L,
    val pipPosition: String = "TOP_LEFT"
)

private data class RawCaptionDesign(
    val font: CaptionFont? = null,
    val bold: Boolean? = null,
    val italic: Boolean? = null,
    val underline: Boolean? = null,
    val glow: Boolean? = null,
    val x: Float? = null,
    val y: Float? = null,
    val scale: Float? = null,
    val rotation: Float? = null,
    val colorArgb: Long? = null
) {
    fun toCaptionDesign(): CaptionDesign = CaptionDesign(
        font = font ?: CaptionFont.CLEAN,
        bold = bold ?: false,
        italic = italic ?: false,
        underline = underline ?: false,
        glow = glow ?: false,
        x = x ?: 0.5f,
        y = y ?: 0.82f,
        scale = scale ?: 1f,
        rotation = rotation ?: 0f,
        colorArgb = colorArgb ?: 0xFFFFFFFFL
    ).normalized()
}

private data class RawSnapManifest(
    val version: Int? = null,
    val mediaType: String? = null,
    val caption: String? = null,
    val captionDesign: RawCaptionDesign? = null,
    val createdAtEpochMs: Long? = null,
    val durationMs: Long? = null,
    val pipPosition: String? = null
) {
    fun toSnapManifest(): SnapManifest = SnapManifest(
        version = version ?: 1,
        mediaType = mediaType?.takeIf { it.isNotBlank() } ?: SnapMediaType.DUAL_PHOTO.name,
        caption = caption.orEmpty(),
        captionDesign = captionDesign?.toCaptionDesign() ?: CaptionDesign(),
        createdAtEpochMs = createdAtEpochMs ?: 0L,
        durationMs = durationMs ?: 0L,
        pipPosition = pipPosition?.takeIf { it.isNotBlank() } ?: "TOP_LEFT"
    )
}

data class DecodedSnapBundle(
    val manifest: SnapManifest,
    val primaryMediaBytes: ByteArray,
    val reactionPhotoBytes: ByteArray? = null
)

/**
 * Packs and unpacks encrypted snap ZIP bundles so captions and media bytes stay inside AEAD.
 */
object SnapBundleCodec {
    private const val MANIFEST_ENTRY = "manifest.json"
    private const val PHOTO_ENTRY = "photo.jpg"
    private const val VIDEO_ENTRY = "video.mp4"
    private const val REACTION_ENTRY = "reaction.jpg"

    private val gson = Gson()

    fun pack(
        manifest: SnapManifest,
        primaryMediaBytes: ByteArray,
        reactionPhotoBytes: ByteArray? = null
    ): ByteArray {
        require(primaryMediaBytes.isNotEmpty()) { "Primary snap media cannot be empty" }
        val sanitized = manifest.copy(
            caption = KithDomainRules.sanitizeCaption(manifest.caption),
            durationMs = if (manifest.mediaType == SnapMediaType.VIDEO_PIP.name) {
                KithDomainRules.clampVideoDurationMs(manifest.durationMs)
            } else {
                0L
            }
        )

        val primaryName = if (sanitized.mediaType == SnapMediaType.VIDEO_PIP.name) {
            VIDEO_ENTRY
        } else {
            PHOTO_ENTRY
        }

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            writeEntry(zip, MANIFEST_ENTRY, gson.toJson(sanitized).toByteArray(Charsets.UTF_8))
            writeEntry(zip, primaryName, primaryMediaBytes)
            if (reactionPhotoBytes != null && reactionPhotoBytes.isNotEmpty()) {
                writeEntry(zip, REACTION_ENTRY, reactionPhotoBytes)
            }
        }
        return out.toByteArray()
    }

    fun unpack(bundleBytes: ByteArray): DecodedSnapBundle {
        require(bundleBytes.isNotEmpty()) { "Snap bundle bytes cannot be empty" }

        var manifest: SnapManifest? = null
        var primaryMedia: ByteArray? = null
        var reactionPhoto: ByteArray? = null

        ZipInputStream(ByteArrayInputStream(bundleBytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                require(!name.contains("..") && !name.startsWith("/")) {
                    "Rejected unsafe ZIP entry path: $name"
                }
                when (name) {
                    MANIFEST_ENTRY -> {
                        val json = zip.readBytes().toString(Charsets.UTF_8)
                        manifest = gson.fromJson(json, RawSnapManifest::class.java)?.toSnapManifest()
                    }
                    PHOTO_ENTRY, VIDEO_ENTRY -> {
                        primaryMedia = zip.readBytes()
                    }
                    REACTION_ENTRY -> {
                        reactionPhoto = zip.readBytes()
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val resolvedManifest = requireNotNull(manifest) { "Missing manifest.json in snap bundle" }
        val resolvedMedia = requireNotNull(primaryMedia) { "Missing media file in snap bundle" }

        return DecodedSnapBundle(
            manifest = resolvedManifest.copy(
                caption = KithDomainRules.sanitizeCaption(resolvedManifest.caption),
                durationMs = KithDomainRules.clampVideoDurationMs(resolvedManifest.durationMs)
            ),
            primaryMediaBytes = resolvedMedia,
            reactionPhotoBytes = reactionPhoto
        )
    }

    private fun writeEntry(zip: ZipOutputStream, name: String, bytes: ByteArray) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(bytes)
        zip.closeEntry()
    }
}
