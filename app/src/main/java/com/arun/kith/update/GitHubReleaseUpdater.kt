package com.arun.kith.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

data class ReleaseManifest(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val releaseNotes: String = "",
    val mandatory: Boolean = false
)

/**
 * Nullable mirror of [ReleaseManifest] for Gson deserialization.
 * Gson allocates objects with Unsafe when fields are missing from JSON, which
 * skips Kotlin default parameter values and leaves non-null fields null.
 */
private data class RawReleaseManifest(
    val versionCode: Int? = null,
    val versionName: String? = null,
    val apkUrl: String? = null,
    val sha256: String? = null,
    val releaseNotes: String? = null,
    val mandatory: Boolean? = null
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val manifest: ReleaseManifest) : UpdateCheckResult
    data class UpToDate(val currentVersionCode: Int) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface ApkDownloadResult {
    data class Verified(val apkFile: File) : ApkDownloadResult
    data class Failed(val message: String) : ApkDownloadResult
}

/**
 * Checks GitHub public releases-only metadata (version.json), downloads the signed APK,
 * and verifies SHA-256 before launching Android's package installer via FileProvider.
 */
class GitHubReleaseUpdater(
    private val client: OkHttpClient = OkHttpClient(),
    private val gson: Gson = Gson()
) {

    fun evaluateManifest(rawJson: String, currentVersionCode: Int): UpdateCheckResult {
        if (rawJson.isBlank()) {
            return UpdateCheckResult.Error("Empty release manifest")
        }

        val raw = runCatching {
            gson.fromJson(rawJson, RawReleaseManifest::class.java)
        }.getOrElse {
            return UpdateCheckResult.Error("Invalid release manifest JSON: ${it.message}")
        } ?: return UpdateCheckResult.Error("Missing release manifest")

        val manifest = ReleaseManifest(
            versionCode = raw.versionCode ?: 0,
            versionName = raw.versionName.orEmpty(),
            apkUrl = raw.apkUrl.orEmpty(),
            sha256 = raw.sha256.orEmpty(),
            releaseNotes = raw.releaseNotes.orEmpty(),
            mandatory = raw.mandatory ?: false
        )

        if (manifest.versionCode <= 0 || manifest.versionName.isBlank()) {
            return UpdateCheckResult.Error("Manifest missing valid version fields")
        }
        if (!manifest.apkUrl.startsWith("https://")) {
            return UpdateCheckResult.Error("Refusing non-HTTPS APK URL")
        }
        if (!isValidSha256Hex(manifest.sha256)) {
            return UpdateCheckResult.Error("Manifest missing valid 64-char SHA-256 digest")
        }

        return if (manifest.versionCode > currentVersionCode) {
            UpdateCheckResult.UpdateAvailable(manifest)
        } else {
            UpdateCheckResult.UpToDate(currentVersionCode)
        }
    }

    suspend fun checkForUpdate(
        versionJsonUrl: String,
        currentVersionCode: Int
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (!versionJsonUrl.startsWith("https://")) {
            return@withContext UpdateCheckResult.Error("Version manifest URL must use HTTPS")
        }

        runCatching {
            val request = Request.Builder().url(versionJsonUrl).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.Error("Update check failed: HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                evaluateManifest(body, currentVersionCode)
            }
        }.getOrElse { err ->
            UpdateCheckResult.Error("Network error checking updates: ${err.message}")
        }
    }

    suspend fun downloadAndVerifyApk(
        context: Context,
        manifest: ReleaseManifest
    ): ApkDownloadResult = withContext(Dispatchers.IO) {
        if (!manifest.apkUrl.startsWith("https://")) {
            return@withContext ApkDownloadResult.Failed("Refusing non-HTTPS APK download")
        }
        if (!isValidSha256Hex(manifest.sha256)) {
            return@withContext ApkDownloadResult.Failed("Invalid expected SHA-256 hash")
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "kith-${manifest.versionCode}.apk")
        val tempFile = File(updatesDir, "kith-${manifest.versionCode}.apk.part")

        runCatching {
            val request = Request.Builder().url(manifest.apkUrl).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext ApkDownloadResult.Failed("Download failed: HTTP ${response.code}")
                }
                val bodyStream = response.body?.byteStream()
                    ?: return@withContext ApkDownloadResult.Failed("Empty APK response body")

                tempFile.outputStream().use { out ->
                    bodyStream.copyTo(out)
                }
            }

            val actualHash = tempFile.inputStream().use(::computeSha256Hex)
            if (!actualHash.equals(manifest.sha256.trim(), ignoreCase = true)) {
                tempFile.delete()
                return@withContext ApkDownloadResult.Failed(
                    "APK checksum mismatch (expected ${manifest.sha256.take(12)}..., got ${actualHash.take(12)}...)"
                )
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            ApkDownloadResult.Verified(targetFile)
        }.getOrElse { err ->
            tempFile.delete()
            ApkDownloadResult.Failed("Download error: ${err.message}")
        }
    }

    fun buildInstallIntent(context: Context, apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun computeSha256Hex(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(8192)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun isValidSha256Hex(hash: String): Boolean {
        val trimmed = hash.trim()
        return trimmed.length == 64 && trimmed.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }
}
