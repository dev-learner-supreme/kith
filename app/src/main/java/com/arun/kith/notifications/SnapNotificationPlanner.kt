package com.arun.kith.notifications

import com.arun.kith.data.model.SnapItem

data class NewSnapSummary(
    val count: Int,
    val latestSenderName: String,
    val latestCreatedAtEpochMs: Long
)

/**
 * Pure decision logic for local notifications, kept free of Android types so it
 * can be unit tested. Own snaps and anything at or before the last seen marker
 * are ignored.
 */
object SnapNotificationPlanner {
    fun summarize(
        incoming: List<SnapItem>,
        currentUid: String,
        lastSeenEpochMs: Long?
    ): NewSnapSummary? {
        if (lastSeenEpochMs == null) return null
        val fresh = incoming.filter { snap ->
            snap.senderUid != currentUid && snap.createdAtEpochMs > lastSeenEpochMs
        }
        if (fresh.isEmpty()) return null
        val latest = fresh.maxByOrNull { it.createdAtEpochMs } ?: return null
        return NewSnapSummary(
            count = fresh.size,
            latestSenderName = latest.senderName.ifBlank { "a friend" },
            latestCreatedAtEpochMs = latest.createdAtEpochMs
        )
    }
}
