package com.arun.kith.data.model

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

enum class FriendStatus {
    /** Both people accepted; snaps can be sent and read. */
    ACTIVE,

    /** This user asked the other person; waiting for them to accept. */
    REQUESTED,

    /** The other person asked this user; accept or decline it. */
    PENDING,

    REMOVED
}

enum class SnapMediaType {
    DUAL_PHOTO,
    VIDEO_PIP
}

enum class PipCorner {
    TOP_LEFT,
    TOP_RIGHT
}

enum class CaptionFont {
    BLUSH,
    BUBBLE,
    SCRIPT,
    ROUNDED,
    CLASSIC,
    CLEAN,
    TYPE
}

data class CaptionDesign(
    val font: CaptionFont = CaptionFont.CLEAN,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val glow: Boolean = false,
    val x: Float = 0.5f,
    val y: Float = 0.82f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    /** ARGB colour of the caption text. White by default. */
    val colorArgb: Long = 0xFFFFFFFFL
) {
    fun normalized(): CaptionDesign = copy(
        x = x.coerceIn(0.04f, 0.96f),
        y = y.coerceIn(0.04f, 0.96f),
        scale = scale.coerceIn(0.6f, 2.2f),
        rotation = ((rotation % 360f) + 360f) % 360f
    )
}

data class KithUser(
    val uid: String,
    val displayName: String,
    val email: String,
    val friendCode: String,
    val driveConnected: Boolean = false,
    val driveFolderName: String = "Kith"
)

data class Friend(
    val uid: String,
    val displayName: String,
    val email: String,
    val friendCode: String,
    val status: FriendStatus = FriendStatus.ACTIVE,
    val hasPassphraseConfigured: Boolean = false
)

data class FriendGroup(
    val id: String,
    val name: String,
    val memberUids: List<String>,
    val createdByUid: String,
    val createdAtEpochMs: Long
)

data class SnapItem(
    val id: String,
    val senderUid: String,
    val senderName: String,
    val recipientUids: List<String>,
    val groupId: String? = null,
    val groupName: String? = null,
    val mediaType: SnapMediaType,
    /** True only when the image/clip includes a front-camera picture-in-picture. */
    val hasPip: Boolean = false,
    val caption: String = "",
    val captionDesign: CaptionDesign = CaptionDesign(),
    val durationMs: Long = 0L,
    val createdAtEpochMs: Long,
    val driveFileId: String = "",
    val viewedByMe: Boolean = false,
    val reactionBadge: String? = null,
    val pipCorner: PipCorner = PipCorner.TOP_LEFT
)

data class MemoryBubble(
    val id: String,
    val title: String,
    val isGroup: Boolean,
    val participantNames: List<String>,
    val snapCount: Int,
    val latestSnapAtEpochMs: Long?,
    val latestCaption: String,
    val snaps: List<SnapItem>
)

sealed interface AuthState {
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class InviteRequired(val email: String) : AuthState
    /** Signed in, but the session could not be restored because the network is down. */
    data class Offline(val email: String) : AuthState
    data class Ready(val user: KithUser) : AuthState
}

sealed interface SnapDecodeResult {
    data class Ready(
        val mediaType: SnapMediaType,
        val primaryBytes: ByteArray,
        val reactionBytes: ByteArray?,
        val caption: String,
        val captionDesign: CaptionDesign = CaptionDesign(),
        val durationMs: Long,
        val pipCorner: PipCorner
    ) : SnapDecodeResult

    data object PassphraseRequired : SnapDecodeResult
    data class Error(val message: String) : SnapDecodeResult
}

data class KithReactionOption(
    val id: String,
    val label: String,
    val symbol: String
)

object KithReactions {
    val curated: List<KithReactionOption> = listOf(
        KithReactionOption(id = "heart", label = "Heart", symbol = "\u2764\uFE0F"),
        KithReactionOption(id = "fire", label = "Fire", symbol = "\uD83D\uDD25"),
        KithReactionOption(id = "haha", label = "Laughing", symbol = "\uD83D\uDE02"),
        KithReactionOption(id = "hundred", label = "100", symbol = "\uD83D\uDCAF"),
        KithReactionOption(id = "heart_eyes", label = "Heart Eyes", symbol = "\uD83D\uDE0D"),
        KithReactionOption(id = "clap", label = "Clap", symbol = "\uD83D\uDC4F")
    )

    private val legacyAliases: Map<String, String> = mapOf(
        "love" to "\u2764\uFE0F",
        "heart" to "\u2764\uFE0F",
        "fire" to "\uD83D\uDD25",
        "haha" to "\uD83D\uDE02",
        "laughing" to "\uD83D\uDE02",
        "100" to "\uD83D\uDCAF",
        "hundred" to "\uD83D\uDCAF",
        "heart eyes" to "\uD83D\uDE0D",
        "clap" to "\uD83D\uDC4F"
    )

    fun displaySymbol(rawBadge: String?): String? {
        val trimmed = rawBadge?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return legacyAliases[trimmed.lowercase()] ?: trimmed
    }

    fun matches(currentBadge: String?, option: KithReactionOption): Boolean {
        val normalized = displaySymbol(currentBadge) ?: return false
        return normalized == option.symbol
    }
}

object KithDomainRules {
    const val MAX_VIDEO_DURATION_MS = 3_000L
    const val MAX_CAPTION_LENGTH = 120
    const val MAX_GROUP_NAME_LENGTH = 28

    /** Matches the Firestore rule cap that keeps a write under the 10-access limit. */
    const val MAX_RECIPIENTS = 8
    const val MAX_GROUP_MEMBERS = 8

    /** Invites stay redeemable for one week, matching the Firestore rule. */
    const val INVITE_VALIDITY_MS = 7L * 24 * 60 * 60 * 1000

    fun clampVideoDurationMs(durationMs: Long): Long {
        return durationMs.coerceIn(0L, MAX_VIDEO_DURATION_MS)
    }

    fun sanitizeCaptionInput(raw: String): String {
        return raw
            .replace('\n', ' ')
            .replace('\r', ' ')
            .replace('\t', ' ')
            .take(MAX_CAPTION_LENGTH)
    }

    fun sanitizeCaption(raw: String): String {
        return sanitizeCaptionInput(raw).trim()
    }

    fun sanitizeGroupName(raw: String): String {
        return raw.replace("\n", " ").trim().take(MAX_GROUP_NAME_LENGTH)
    }

    fun normalizeFriendCode(raw: String): String {
        return raw.trim().uppercase().replace(" ", "")
    }

    fun buildFriendMemoryBubbles(
        currentUserUid: String,
        friends: List<Friend>,
        snaps: List<SnapItem>
    ): List<MemoryBubble> {
        val activeFriends = friends.filter { it.status == FriendStatus.ACTIVE }
        return activeFriends.map { friend ->
            val sharedSnaps = snaps
                .filter { snap ->
                    snap.groupId == null &&
                        ((snap.senderUid == currentUserUid && friend.uid in snap.recipientUids) ||
                            (snap.senderUid == friend.uid && currentUserUid in snap.recipientUids))
                }
                .sortedByDescending { it.createdAtEpochMs }

            MemoryBubble(
                id = "friend_${friend.uid}",
                title = "You & ${friend.displayName}",
                isGroup = false,
                participantNames = listOf("You", friend.displayName),
                snapCount = sharedSnaps.size,
                latestSnapAtEpochMs = sharedSnaps.firstOrNull()?.createdAtEpochMs,
                latestCaption = sharedSnaps.firstOrNull()?.caption.orEmpty(),
                snaps = sharedSnaps
            )
        }.sortedByDescending { it.latestSnapAtEpochMs ?: 0L }
    }

    fun buildGroupMemoryBubbles(
        currentUserUid: String,
        friends: List<Friend>,
        groups: List<FriendGroup>,
        snaps: List<SnapItem>
    ): List<MemoryBubble> {
        val nameByUid = friends.associate { it.uid to it.displayName }
        return groups
            .filter { currentUserUid in it.memberUids }
            .map { group ->
                val groupSnaps = snaps
                    .filter { it.groupId == group.id }
                    .sortedByDescending { it.createdAtEpochMs }

                val participantNames = group.memberUids.map { uid ->
                    if (uid == currentUserUid) "You" else (nameByUid[uid] ?: "Friend")
                }

                MemoryBubble(
                    id = "group_${group.id}",
                    title = group.name,
                    isGroup = true,
                    participantNames = participantNames,
                    snapCount = groupSnaps.size,
                    latestSnapAtEpochMs = groupSnaps.firstOrNull()?.createdAtEpochMs,
                    latestCaption = groupSnaps.firstOrNull()?.caption.orEmpty(),
                    snaps = groupSnaps
                )
            }
            .sortedByDescending { it.latestSnapAtEpochMs ?: 0L }
    }

    fun formatHumanDate(
        epochMs: Long,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val targetDate = Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalDate()
        val today = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val daysBetween = ChronoUnit.DAYS.between(targetDate, today)
        val timeText = Instant.ofEpochMilli(epochMs)
            .atZone(zoneId)
            .format(DateTimeFormatter.ofPattern("h:mm a"))

        return when (daysBetween) {
            0L -> "Today, $timeText"
            1L -> "Yesterday, $timeText"
            else -> Instant.ofEpochMilli(epochMs)
                .atZone(zoneId)
                .format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a"))
        }
    }
}
