package com.arun.kith.data.drive

import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID

data class DriveUploadResult(
    val driveFileId: String,
    val folderId: String,
    val fileName: String
)

class DriveHttpException(
    val statusCode: Int,
    message: String
) : IllegalStateException(message)

private data class DriveFileMetadataResponse(
    val id: String?,
    val name: String?
)

private data class DriveFolderListResponse(
    val files: List<DriveFileMetadataResponse> = emptyList()
)

private data class DriveCreateFileRequest(
    val name: String,
    val mimeType: String,
    val parents: List<String>? = null
)

private data class DriveAnyonePermissionRequest(
    val type: String = "anyone",
    val role: String = "reader"
)

/**
 * Pure BYO Google Drive client (`drive.file` scope).
 *
 * Creates a single `Kith/` folder at the user's Google Drive root (`My Drive/Kith/`)
 * and stores only AES-256-GCM encrypted UUID `.bin` blobs inside it.
 */
class GoogleDriveStorageClient(
    private val client: OkHttpClient = OkHttpClient(),
    private val gson: Gson = Gson()
) {

    /**
     * Ensures the `Kith` folder exists at the user's Drive root and returns its folder ID.
     */
    suspend fun ensureRootKithFolder(accessToken: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching { findOrCreateKithFolder(accessToken) }
    }

    suspend fun uploadToUserDrive(
        accessToken: String,
        encryptedBytes: ByteArray,
        uuidFileName: String = "${UUID.randomUUID()}.bin"
    ): Result<DriveUploadResult> = withContext(Dispatchers.IO) {
        runCatching {
            val folderId = findOrCreateKithFolder(accessToken)
            val initBody = gson.toJson(
                DriveCreateFileRequest(
                    name = uuidFileName,
                    mimeType = "application/octet-stream",
                    parents = listOf(folderId)
                )
            )
            val initRequest = Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable")
                .header("Authorization", "Bearer $accessToken")
                .post(initBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            val sessionUrl = client.newCall(initRequest).execute().use { response ->
                if (!response.isSuccessful) {
                    throw DriveHttpException(
                        response.code,
                        "Failed to initiate BYO Drive upload: HTTP ${response.code}"
                    )
                }
                response.header("Location")
                    ?: error("Missing resumable Location header from Google Drive")
            }

            val uploadReq = Request.Builder()
                .url(sessionUrl)
                .put(encryptedBytes.toRequestBody("application/octet-stream".toMediaType()))
                .header("Content-Length", encryptedBytes.size.toString())
                .build()

            val fileId = client.newCall(uploadReq).execute().use { response ->
                if (!response.isSuccessful) {
                    throw DriveHttpException(
                        response.code,
                        "Drive upload failed: HTTP ${response.code}"
                    )
                }
                val parsed = gson.fromJson(
                    response.body?.string().orEmpty(),
                    DriveFileMetadataResponse::class.java
                )
                parsed?.id?.takeIf { it.isNotBlank() }
                    ?: error("Drive upload response missing file id")
            }

            // Grant link-readable access to the encrypted .bin blob so recipients with `drive.file`
            // can download it without needing restricted `drive.readonly` scopes.
            grantLinkReaderPermission(accessToken, fileId)
            DriveUploadResult(
                driveFileId = fileId,
                folderId = folderId,
                fileName = uuidFileName
            )
        }
    }

    /**
     * Downloads an encrypted `.bin` blob by its Drive file ID (the payload remains AES-256-GCM encrypted).
     */
    suspend fun downloadEncryptedBlob(driveFileId: String): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            require(driveFileId.isNotBlank()) { "Missing Drive file id" }
            val request = Request.Builder()
                .url("https://drive.google.com/uc?export=download&id=$driveFileId")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw DriveHttpException(
                        response.code,
                        "Drive download failed: HTTP ${response.code}"
                    )
                }
                val contentType = response.header("Content-Type").orEmpty().lowercase()
                if (contentType.startsWith("text/html")) {
                    error("Google Drive returned an HTML page instead of the encrypted snap")
                }
                val bytes = response.body?.bytes() ?: ByteArray(0)
                if (bytes.isEmpty()) {
                    error("Empty response from Drive")
                }
                bytes
            }
        }
    }

    private fun findOrCreateKithFolder(accessToken: String): String {
        val queryUrl = "https://www.googleapis.com/drive/v3/files" +
            "?q=name%3D'Kith'%20and%20'root'%20in%20parents%20and%20mimeType%3D'application%2Fvnd.google-apps.folder'%20and%20trashed%3Dfalse" +
            "&fields=files(id,name)"
        val listReq = Request.Builder()
            .url(queryUrl)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        client.newCall(listReq).execute().use { response ->
            if (!response.isSuccessful) {
                throw DriveHttpException(
                    response.code,
                    "Failed to look up Kith folder on Google Drive: HTTP ${response.code}"
                )
            }
            val parsed = gson.fromJson(
                response.body?.string().orEmpty(),
                DriveFolderListResponse::class.java
            )
            val existingId = parsed?.files?.firstOrNull()?.id
            if (!existingId.isNullOrBlank()) return existingId
        }

        val createBody = gson.toJson(
            DriveCreateFileRequest(
                name = "Kith",
                mimeType = "application/vnd.google-apps.folder",
                parents = listOf("root")
            )
        )
        val createReq = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files")
            .header("Authorization", "Bearer $accessToken")
            .post(createBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(createReq).execute().use { response ->
            if (!response.isSuccessful) {
                throw DriveHttpException(
                    response.code,
                    "Failed to create Kith folder at Drive root: HTTP ${response.code}"
                )
            }
            val parsed = gson.fromJson(
                response.body?.string().orEmpty(),
                DriveFileMetadataResponse::class.java
            )
            return parsed?.id ?: error("Missing folder id from Google Drive")
        }
    }

    private fun grantLinkReaderPermission(accessToken: String, fileId: String) {
        val body = gson.toJson(DriveAnyonePermissionRequest())
        val request = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files/$fileId/permissions")
            .header("Authorization", "Bearer $accessToken")
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw DriveHttpException(
                    response.code,
                    "Failed to set Drive blob reader permission: HTTP ${response.code}"
                )
            }
        }
    }
}
