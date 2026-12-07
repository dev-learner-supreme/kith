package com.arun.kith.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

/**
 * Spark-safe background check for new snaps. Cloud Functions are not available
 * on Spark, so this worker polls the recipient query every 15 minutes (the
 * platform minimum for periodic work). While the app process is alive the
 * Firestore listener notifies immediately instead.
 */
class SnapNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (FirebaseApp.getApps(applicationContext).isEmpty()) return Result.success()
        val user = FirebaseAuth.getInstance().currentUser ?: return Result.success()

        val prefs = SnapNotificationPrefs(applicationContext)
        prefs.ensureBaseline(user.uid)
        val lastSeen = prefs.lastSeen(user.uid) ?: return Result.success()

        val snapshots = runCatching {
            FirebaseFirestore.getInstance()
                .collection("snaps")
                .whereArrayContains("recipientUids", user.uid)
                .orderBy("createdAtEpochMs", Query.Direction.DESCENDING)
                .limit(QUERY_LIMIT)
                .get()
                .await()
        }.getOrElse { return Result.retry() }

        val fresh = snapshots.documents.mapNotNull { doc ->
            val senderUid = doc.getString("senderUid") ?: return@mapNotNull null
            val createdAt = doc.getLong("createdAtEpochMs") ?: return@mapNotNull null
            if (senderUid == user.uid || createdAt <= lastSeen) return@mapNotNull null
            SnapNotice(
                senderName = doc.getString("senderName").orEmpty(),
                createdAtEpochMs = createdAt
            )
        }
        if (fresh.isEmpty()) return Result.success()

        // The activity is visible, so the inbox is the better surface. Keep the
        // marker where it is; if the user backgrounds without reading, the next
        // run still has something to report.
        if (KithAppVisibility.isForeground) return Result.success()

        val latest = fresh.maxByOrNull { it.createdAtEpochMs } ?: return Result.success()
        val senderName = latest.senderName.ifBlank { "a friend" }
        if (KithNotifications.postNewSnaps(applicationContext, fresh.size, senderName)) {
            prefs.markSeen(user.uid, latest.createdAtEpochMs)
        }
        return Result.success()
    }

    private data class SnapNotice(
        val senderName: String,
        val createdAtEpochMs: Long
    )

    private companion object {
        const val QUERY_LIMIT = 20L
    }
}
