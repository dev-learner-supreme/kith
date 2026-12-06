package com.arun.kith.data.drive

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.tasks.await

sealed interface DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome
    data class NeedsConsent(val intentSenderRequest: IntentSenderRequest) : DriveAuthOutcome
    data class Failed(val message: String) : DriveAuthOutcome
}

/**
 * Handles 1-tap Google Drive authorization using Android Play Services Identity AuthorizationClient
 * with the least-privilege `drive.file` scope (accesses ONLY the `Kith/` folder created by this app).
 */
object GoogleDriveAuthHelper {
    private const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"

    suspend fun requestDriveAccess(context: Context): DriveAuthOutcome {
        return runCatching {
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
                .build()

            val result = Identity.getAuthorizationClient(context)
                .authorize(request)
                .await()

            mapAuthorizationResult(result)
        }.getOrElse { err ->
            DriveAuthOutcome.Failed(err.message ?: "Google Drive authorization failed")
        }
    }

    fun handleConsentResult(
        context: Context,
        resultCode: Int,
        data: Intent?
    ): DriveAuthOutcome {
        if (resultCode != Activity.RESULT_OK || data == null) {
            return DriveAuthOutcome.Failed("Google Drive permission cancelled")
        }
        return runCatching {
            val authResult = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            val token = authResult.accessToken
            if (token.isNullOrBlank()) {
                DriveAuthOutcome.Failed("No Google Drive access token returned")
            } else {
                DriveAuthOutcome.Authorized(token)
            }
        }.getOrElse { err ->
            DriveAuthOutcome.Failed(err.message ?: "Failed to read Google Drive consent result")
        }
    }

    private fun mapAuthorizationResult(result: AuthorizationResult): DriveAuthOutcome {
        val pendingIntent = result.pendingIntent
        if (result.hasResolution() && pendingIntent != null) {
            return DriveAuthOutcome.NeedsConsent(
                IntentSenderRequest.Builder(pendingIntent.intentSender).build()
            )
        }
        val token = result.accessToken
        return if (!token.isNullOrBlank()) {
            DriveAuthOutcome.Authorized(token)
        } else {
            DriveAuthOutcome.Failed("Google Drive did not return an access token")
        }
    }
}
