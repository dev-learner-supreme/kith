package com.arun.kith.data.export

import com.arun.kith.data.model.SnapDecodeResult
import com.arun.kith.data.model.SnapItem
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.data.repository.KithRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Writes a plaintext zip of every snap this account can decrypt. The caller must
 * warn the user that the export is unencrypted by design.
 */
object MemoryExporter {
    data class ExportResult(val exported: Int, val skipped: Int)

    suspend fun write(
        repository: KithRepository,
        snaps: List<SnapItem>,
        output: OutputStream
    ): ExportResult = withContext(Dispatchers.IO) {
        var exported = 0
        var skipped = 0
        val dayFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val zone = ZoneId.systemDefault()
        val manifest = mutableListOf<String>()

        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            for (snap in snaps) {
                val decoded = repository.loadSnapMedia(snap)
                if (decoded !is SnapDecodeResult.Ready) {
                    skipped += 1
                    continue
                }
                val day = Instant.ofEpochMilli(snap.createdAtEpochMs)
                    .atZone(zone)
                    .toLocalDate()
                    .format(dayFormat)
                val extension = if (decoded.mediaType == SnapMediaType.VIDEO_PIP) "mp4" else "jpg"
                val sender = safeName(snap.senderName.ifBlank { "friend" })
                val entryName = "kith-memories/$day/${sender}_${snap.id}.$extension"
                zip.putNextEntry(ZipEntry(entryName))
                zip.write(decoded.primaryBytes)
                zip.closeEntry()
                manifest += """
                    {"file":"$entryName","sender":"${snap.senderName}","createdAtEpochMs":${snap.createdAtEpochMs},"mediaType":"${decoded.mediaType.name}"}
                """.trim()
                exported += 1
            }
            zip.putNextEntry(ZipEntry("kith-memories/manifest.json"))
            zip.write(manifest.joinToString(prefix = "[\n", postfix = "\n]\n", separator = ",\n").toByteArray())
            zip.closeEntry()
        }
        ExportResult(exported = exported, skipped = skipped)
    }

    private fun safeName(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9._-]+"), "-").ifBlank { "friend" }
}
