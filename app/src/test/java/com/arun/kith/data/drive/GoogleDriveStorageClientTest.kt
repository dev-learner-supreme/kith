package com.arun.kith.data.drive

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Test

class GoogleDriveStorageClientTest {

    private fun clientWithHandler(handler: (okhttp3.Request) -> Response): GoogleDriveStorageClient {
        val http = OkHttpClient.Builder()
            .addInterceptor { chain -> handler(chain.request()) }
            .build()
        return GoogleDriveStorageClient(client = http)
    }

    private fun response(
        request: okhttp3.Request,
        code: Int,
        body: ByteArray,
        contentType: String = "application/json"
    ): Response {
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "Error")
            .header("Content-Type", contentType)
            .body(body.toResponseBody(contentType.toMediaType()))
            .build()
    }

    @Test
    fun ensureRootKithFolder_returnsExistingFolderWithoutCreatingDuplicate() = runTest {
        var postCount = 0
        val client = clientWithHandler { req ->
            if (req.method == "POST") postCount++
            response(
                req,
                200,
                """{"files":[{"id":"folder-123","name":"Kith"}]}""".toByteArray()
            )
        }

        val res = client.ensureRootKithFolder("token-1")
        assertThat(res.isSuccess).isTrue()
        assertThat(res.getOrNull()).isEqualTo("folder-123")
        assertThat(postCount).isEqualTo(0)
    }

    @Test
    fun ensureRootKithFolder_failsOnNon2xxLookupInsteadOfCreatingFolder() = runTest {
        var postCount = 0
        val client = clientWithHandler { req ->
            if (req.method == "POST") postCount++
            response(req, 500, """{"error":"server"}""".toByteArray())
        }

        val res = client.ensureRootKithFolder("token-1")
        assertThat(res.isFailure).isTrue()
        val err = res.exceptionOrNull()
        assertThat(err).isInstanceOf(DriveHttpException::class.java)
        assertThat((err as DriveHttpException).statusCode).isEqualTo(500)
        assertThat(postCount).isEqualTo(0)
    }

    @Test
    fun downloadEncryptedBlob_rejectsHtmlInterstitialPage() = runTest {
        val client = clientWithHandler { req ->
            response(
                req,
                200,
                "<html><body>Sign in</body></html>".toByteArray(),
                contentType = "text/html; charset=utf-8"
            )
        }

        val res = client.downloadEncryptedBlob("file-abc")
        assertThat(res.isFailure).isTrue()
        assertThat(res.exceptionOrNull()?.message).contains("HTML")
    }

    @Test
    fun downloadEncryptedBlob_rejectsEmptyBodyAndHttpErrors() = runTest {
        val emptyClient = clientWithHandler { req ->
            response(req, 200, ByteArray(0), contentType = "application/octet-stream")
        }
        assertThat(emptyClient.downloadEncryptedBlob("file-abc").isFailure).isTrue()

        val errorClient = clientWithHandler { req ->
            response(req, 404, ByteArray(0), contentType = "application/octet-stream")
        }
        val errRes = errorClient.downloadEncryptedBlob("file-abc")
        assertThat(errRes.isFailure).isTrue()
        assertThat(errRes.exceptionOrNull()).isInstanceOf(DriveHttpException::class.java)
    }

    @Test
    fun downloadEncryptedBlob_returnsBinaryPayload() = runTest {
        val payload = byteArrayOf(1, 2, 3, 4, 5)
        val client = clientWithHandler { req ->
            response(req, 200, payload, contentType = "application/octet-stream")
        }

        val res = client.downloadEncryptedBlob("file-abc")
        assertThat(res.isSuccess).isTrue()
        assertThat(res.getOrNull()).isEqualTo(payload)
    }
}
