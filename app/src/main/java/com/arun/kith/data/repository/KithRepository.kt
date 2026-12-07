package com.arun.kith.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import com.arun.kith.crypto.AndroidKeystoreFriendVault
import com.arun.kith.crypto.FriendPassphraseVault
import com.arun.kith.crypto.InMemoryFriendVault
import com.arun.kith.crypto.KithEnvelopeCrypto
import com.arun.kith.crypto.SnapBundleCodec
import com.arun.kith.crypto.SnapManifest
import com.arun.kith.data.drive.DriveAuthOutcome
import com.arun.kith.data.cache.AndroidKeystoreSnapCache
import com.arun.kith.data.cache.InMemorySnapCache
import com.arun.kith.data.cache.SnapCache
import com.arun.kith.data.drive.DriveConnectionPrefs
import com.arun.kith.data.drive.DriveHttpException
import com.arun.kith.data.outbox.PendingSend
import com.arun.kith.data.outbox.PendingSendStore
import com.arun.kith.data.drive.GoogleDriveAuthHelper
import com.arun.kith.data.drive.GoogleDriveStorageClient
import com.arun.kith.data.model.AuthState
import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.data.model.CaptionFont
import com.arun.kith.data.model.Friend
import com.arun.kith.data.model.FriendGroup
import com.arun.kith.data.model.FriendStatus
import com.arun.kith.data.model.KithDomainRules
import com.arun.kith.data.model.KithReactions
import com.arun.kith.data.model.KithUser
import com.arun.kith.data.model.MemoryBubble
import com.arun.kith.data.model.PipCorner
import com.arun.kith.data.model.SnapDecodeResult
import com.arun.kith.data.model.SnapItem
import com.arun.kith.data.model.SeenReceipt
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.diagnostics.Diagnostics
import com.arun.kith.notifications.KithAppVisibility
import com.arun.kith.notifications.KithNotifications
import com.arun.kith.notifications.SnapNotificationPlanner
import com.arun.kith.notifications.SnapNotificationPrefs
import com.arun.kith.notifications.SnapNotificationScheduler
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.FirebaseNetworkException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID
import javax.crypto.AEADBadTagException

interface KithRepository {
    val authState: StateFlow<AuthState>
    val friends: StateFlow<List<Friend>>
    val groups: StateFlow<List<FriendGroup>>
    val snaps: StateFlow<List<SnapItem>>
    val friendMemories: StateFlow<List<MemoryBubble>>
    val groupMemories: StateFlow<List<MemoryBubble>>
    val syncHealth: StateFlow<SyncHealth>
    val isFirebaseConfigured: Boolean

    suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit>
    suspend fun retryBootstrap()
    fun retrySync()
    suspend fun signOut()
    suspend fun createAppInviteCode(): Result<String>
    suspend fun redeemAppInviteCode(inviteCode: String): Result<Unit>
    suspend fun connectGoogleDrive(accessToken: String): Result<String>
    suspend fun disconnectGoogleDrive(): Result<Unit>
    suspend fun addFriendByCode(friendCode: String): Result<Friend>
    suspend fun acceptFriendRequest(friendUid: String): Result<Unit>
    suspend fun declineFriendRequest(friendUid: String): Result<Unit>
    suspend fun removeFriend(friendUid: String): Result<Unit>
    suspend fun setFriendPassphrase(friendUid: String, passphrase: String): Result<Unit>
    suspend fun createGroup(name: String, memberUids: List<String>): Result<FriendGroup>
    suspend fun sendSnap(
        mediaType: SnapMediaType,
        primaryBytes: ByteArray,
        reactionBytes: ByteArray?,
        caption: String,
        captionDesign: CaptionDesign,
        durationMs: Long,
        pipCorner: PipCorner,
        recipientFriendUids: List<String>,
        groupId: String?,
        snapId: String? = null
    ): Result<SnapItem>

    /** True when Android reports a validated internet connection. */
    fun isNetworkAvailable(): Boolean

    /** True for failures worth retrying later without user input. */
    fun isQueueableSendFailure(err: Throwable): Boolean

    /** Encrypts and stores a send for the next online, authenticated session. */
    suspend fun enqueuePendingSend(send: PendingSend): Result<Unit>

    /** Tries every queued send; returns the number delivered. */
    suspend fun flushPendingSends(): Result<Int>

    suspend fun loadSnapMedia(
        snap: SnapItem,
        overridePassphrase: String? = null
    ): SnapDecodeResult

    fun hasCachedSnap(snapId: String): Boolean = false

    /** One-shot inbox fetch used when a notification opens the app. */
    suspend fun refreshIncomingSnaps() = Unit

    suspend fun markSnapViewed(snapId: String): Result<Unit>

    /** Sender-only receipts for who opened a snap. */
    suspend fun loadSeenReceipts(snapId: String): Result<List<SeenReceipt>> =
        Result.success(emptyList())

    suspend fun setReaction(snapId: String, reactionId: String?)
}

/**
 * Local in-memory repository used for offline development, previewing flows before
 * google-services.json is added, and deterministic unit/Robolectric UI tests.
 */
class InMemoryKithRepository(
    private val vault: FriendPassphraseVault = InMemoryFriendVault(),
    private val crypto: KithEnvelopeCrypto = KithEnvelopeCrypto(defaultIterations = 10_000),
    override val isFirebaseConfigured: Boolean = false,
    seedSampleData: Boolean = true,
    private val snapCache: SnapCache = InMemorySnapCache(),
    private val autoAcceptFriendRequests: Boolean = true
) : KithRepository {

    /** Tests can turn this off to exercise the outbox. */
    var networkAvailable: Boolean = true
    private val pendingSends = mutableListOf<PendingSend>()
    private val seenReceipts = mutableMapOf<String, MutableMap<String, Long>>()

    private var currentUser = KithUser(
        uid = "uid_me",
        displayName = "Arun",
        email = "arun@example.com",
        friendCode = "KITH-4829",
        driveConnected = true
    )

    private val _authState = MutableStateFlow<AuthState>(AuthState.Ready(currentUser))
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _friends = MutableStateFlow<List<Friend>>(emptyList())
    override val friends: StateFlow<List<Friend>> = _friends.asStateFlow()

    private val _groups = MutableStateFlow<List<FriendGroup>>(emptyList())
    override val groups: StateFlow<List<FriendGroup>> = _groups.asStateFlow()

    private val _snaps = MutableStateFlow<List<SnapItem>>(emptyList())
    override val snaps: StateFlow<List<SnapItem>> = _snaps.asStateFlow()

    private val _friendMemories = MutableStateFlow<List<MemoryBubble>>(emptyList())
    override val friendMemories: StateFlow<List<MemoryBubble>> = _friendMemories.asStateFlow()

    private val _groupMemories = MutableStateFlow<List<MemoryBubble>>(emptyList())
    override val groupMemories: StateFlow<List<MemoryBubble>> = _groupMemories.asStateFlow()

    private val _syncHealth = MutableStateFlow(SyncHealth())
    override val syncHealth: StateFlow<SyncHealth> = _syncHealth.asStateFlow()

    override fun retrySync() {}

    private val issuedInvites = mutableSetOf("JOIN-DEMO")
    private val inviteMutex = Mutex()
    private val localMediaBySnapId = LinkedHashMap<String, Pair<ByteArray, ByteArray?>>()

    private val directoryByCode = mapOf(
        "KITH-9012" to Friend(
            uid = "uid_ria",
            displayName = "Ria",
            email = "ria@example.com",
            friendCode = "KITH-9012"
        ),
        "KITH-3341" to Friend(
            uid = "uid_sam",
            displayName = "Sam",
            email = "sam@example.com",
            friendCode = "KITH-3341"
        ),
        "KITH-7710" to Friend(
            uid = "uid_dev",
            displayName = "Dev",
            email = "dev@example.com",
            friendCode = "KITH-7710"
        ),
        "KITH-5520" to Friend(
            uid = "uid_nina",
            displayName = "Nina",
            email = "nina@example.com",
            friendCode = "KITH-5520"
        )
    )

    init {
        if (seedSampleData) {
            seedDefaults()
        }
    }

    private fun seedDefaults() {
        val now = System.currentTimeMillis()
        vault.savePassphrase("uid_ria", "aurora-maple-7")
        vault.savePassphrase("uid_sam", "filter-coffee-3")

        _friends.value = listOf(
            Friend(
                uid = "uid_ria",
                displayName = "Ria",
                email = "ria@example.com",
                friendCode = "KITH-9012",
                hasPassphraseConfigured = true
            ),
            Friend(
                uid = "uid_sam",
                displayName = "Sam",
                email = "sam@example.com",
                friendCode = "KITH-3341",
                hasPassphraseConfigured = true
            ),
            Friend(
                uid = "uid_dev",
                displayName = "Dev",
                email = "dev@example.com",
                friendCode = "KITH-7710",
                hasPassphraseConfigured = false
            )
        )

        _groups.value = listOf(
            FriendGroup(
                id = "grp_weekend",
                name = "Weekend Crew",
                memberUids = listOf("uid_me", "uid_ria", "uid_sam"),
                createdByUid = "uid_me",
                createdAtEpochMs = now - 86_400_000L * 4
            )
        )

        _snaps.value = listOf(
            SnapItem(
                id = "snap_1",
                senderUid = "uid_ria",
                senderName = "Ria",
                recipientUids = listOf("uid_me"),
                mediaType = SnapMediaType.DUAL_PHOTO,
                caption = "Evening tea on the terrace",
                createdAtEpochMs = now - 35 * 60_000L,
                viewedByMe = false
            ),
            SnapItem(
                id = "snap_2",
                senderUid = "uid_sam",
                senderName = "Sam",
                recipientUids = listOf("uid_me"),
                mediaType = SnapMediaType.VIDEO_PIP,
                caption = "3s rain check outside the lab",
                durationMs = 2_800L,
                createdAtEpochMs = now - 3 * 3_600_000L,
                viewedByMe = false,
                reactionBadge = "100"
            ),
            SnapItem(
                id = "snap_3",
                senderUid = "uid_me",
                senderName = "Arun",
                recipientUids = listOf("uid_ria"),
                mediaType = SnapMediaType.DUAL_PHOTO,
                caption = "Late night soldering bench",
                createdAtEpochMs = now - 26 * 3_600_000L,
                viewedByMe = true
            ),
            SnapItem(
                id = "snap_4",
                senderUid = "uid_me",
                senderName = "Arun",
                recipientUids = listOf("uid_ria", "uid_sam"),
                groupId = "grp_weekend",
                groupName = "Weekend Crew",
                mediaType = SnapMediaType.VIDEO_PIP,
                caption = "Trail head before sunrise",
                durationMs = 3_000L,
                createdAtEpochMs = now - 48 * 3_600_000L,
                viewedByMe = true
            )
        )
        recomputeMemories()
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> {
        _authState.value = AuthState.Ready(currentUser)
        return Result.success(Unit)
    }

    override suspend fun retryBootstrap() {
        _authState.value = AuthState.Ready(currentUser)
    }

    override suspend fun signOut() {
        snapCache.clear()
        _authState.value = AuthState.SignedOut
    }

    override suspend fun createAppInviteCode(): Result<String> {
        val code = inviteMutex.withLock {
            CodeAllocator.allocate(prefix = "JOIN-") { candidate ->
                candidate in issuedInvites
            }.also { issuedInvites.add(it) }
        }
        return Result.success(code)
    }

    override suspend fun redeemAppInviteCode(inviteCode: String): Result<Unit> {
        val normalized = KithDomainRules.normalizeFriendCode(inviteCode)
        val claimed = inviteMutex.withLock { issuedInvites.remove(normalized) }
        if (!claimed) {
            return Result.failure(IllegalArgumentException("Invalid or already used invite code"))
        }
        _authState.value = AuthState.Ready(currentUser)
        return Result.success(Unit)
    }

    override suspend fun connectGoogleDrive(accessToken: String): Result<String> {
        if (accessToken.isBlank()) {
            return Result.failure(IllegalArgumentException("Missing Drive token"))
        }
        currentUser = currentUser.copy(driveConnected = true)
        if (_authState.value is AuthState.Ready) {
            _authState.value = AuthState.Ready(currentUser)
        }
        return Result.success("local_kith_folder")
    }

    override suspend fun disconnectGoogleDrive(): Result<Unit> {
        currentUser = currentUser.copy(driveConnected = false)
        if (_authState.value is AuthState.Ready) {
            _authState.value = AuthState.Ready(currentUser)
        }
        return Result.success(Unit)
    }

    override suspend fun addFriendByCode(friendCode: String): Result<Friend> {
        val normalized = KithDomainRules.normalizeFriendCode(friendCode)
        if (normalized.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a friend code like KITH-5520"))
        }
        val existingRemoved = _friends.value.firstOrNull {
            it.friendCode == normalized && it.status == FriendStatus.REMOVED
        }
        if (existingRemoved != null) {
            val reactivated = existingRemoved.copy(status = FriendStatus.ACTIVE)
            _friends.update { list -> list.map { if (it.uid == reactivated.uid) reactivated else it } }
            recomputeMemories()
            return Result.success(reactivated)
        }

        val alreadyActive = _friends.value.firstOrNull {
            it.friendCode == normalized && it.status == FriendStatus.ACTIVE
        }
        if (alreadyActive != null) {
            return Result.failure(IllegalStateException("${alreadyActive.displayName} is already your friend"))
        }

        val match = directoryByCode[normalized]
            ?: return Result.failure(IllegalArgumentException("No allowlisted friend found for $normalized"))

        val requestedStatus = if (autoAcceptFriendRequests) {
            FriendStatus.ACTIVE
        } else {
            FriendStatus.REQUESTED
        }
        val added = match.copy(
            status = requestedStatus,
            hasPassphraseConfigured = vault.hasPassphrase(match.uid)
        )
        _friends.update { it + added }
        recomputeMemories()
        return Result.success(added)
    }

    override suspend fun acceptFriendRequest(friendUid: String): Result<Unit> {
        _friends.update { list ->
            list.map { friend ->
                if (friend.uid == friendUid) {
                    val next = when (friend.status) {
                        FriendStatus.PENDING, FriendStatus.REQUESTED -> FriendStatus.ACTIVE
                        else -> friend.status
                    }
                    friend.copy(status = next)
                } else {
                    friend
                }
            }
        }
        recomputeMemories()
        return Result.success(Unit)
    }

    override suspend fun declineFriendRequest(friendUid: String): Result<Unit> {
        _friends.update { list ->
            list.map { friend ->
                if (friend.uid == friendUid) {
                    friend.copy(status = FriendStatus.REMOVED)
                } else {
                    friend
                }
            }
        }
        recomputeMemories()
        return Result.success(Unit)
    }

    override suspend fun removeFriend(friendUid: String): Result<Unit> {
        _friends.update { list ->
            list.map { friend ->
                if (friend.uid == friendUid) friend.copy(status = FriendStatus.REMOVED) else friend
            }
        }
        _groups.update { list ->
            list.map { group ->
                group.copy(memberUids = group.memberUids.filterNot { it == friendUid })
            }
        }
        vault.removePassphrase(friendUid)
        recomputeMemories()
        return Result.success(Unit)
    }

    override suspend fun setFriendPassphrase(friendUid: String, passphrase: String): Result<Unit> {
        if (passphrase.isBlank()) {
            return Result.failure(IllegalArgumentException("Passphrase cannot be blank"))
        }
        vault.savePassphrase(friendUid, passphrase.trim())
        _friends.update { list ->
            list.map { if (it.uid == friendUid) it.copy(hasPassphraseConfigured = true) else it }
        }
        return Result.success(Unit)
    }

    override suspend fun createGroup(name: String, memberUids: List<String>): Result<FriendGroup> {
        val cleanName = KithDomainRules.sanitizeGroupName(name)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Group name cannot be empty"))
        }
        val activeFriendUids = _friends.value
            .filter { it.status == FriendStatus.ACTIVE }
            .map { it.uid }
            .toSet()
        val selectedMembers = memberUids.filter { it in activeFriendUids }.distinct()
        if (selectedMembers.isEmpty()) {
            return Result.failure(IllegalArgumentException("Pick at least one friend for the group"))
        }
        if (selectedMembers.size > KithDomainRules.MAX_GROUP_MEMBERS - 1) {
            return Result.failure(
                IllegalArgumentException(
                    "A group can include up to ${KithDomainRules.MAX_GROUP_MEMBERS - 1} friends"
                )
            )
        }

        val group = FriendGroup(
            id = "grp_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            memberUids = (listOf(currentUser.uid) + selectedMembers).distinct(),
            createdByUid = currentUser.uid,
            createdAtEpochMs = System.currentTimeMillis()
        )
        _groups.update { listOf(group) + it }
        recomputeMemories()
        return Result.success(group)
    }

    override suspend fun sendSnap(
        mediaType: SnapMediaType,
        primaryBytes: ByteArray,
        reactionBytes: ByteArray?,
        caption: String,
        captionDesign: CaptionDesign,
        durationMs: Long,
        pipCorner: PipCorner,
        recipientFriendUids: List<String>,
        groupId: String?,
        snapId: String?
    ): Result<SnapItem> {
        if (!currentUser.driveConnected) {
            return Result.failure(IllegalStateException("Connect your Google Drive in Memories -> Settings first"))
        }
        val selectedGroup = groupId?.let { id -> _groups.value.firstOrNull { it.id == id } }
        val resolvedRecipients = (selectedGroup?.memberUids?.filter { it != currentUser.uid } ?: recipientFriendUids)
            .distinct()

        if (resolvedRecipients.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one active friend or group"))
        }
        if (resolvedRecipients.size > KithDomainRules.MAX_RECIPIENTS) {
            return Result.failure(
                IllegalArgumentException(
                    "Pick up to ${KithDomainRules.MAX_RECIPIENTS} friends per snap"
                )
            )
        }
        val activeUids = _friends.value
            .filter { it.status == FriendStatus.ACTIVE }
            .map { it.uid }
        if (resolvedRecipients.any { it !in activeUids }) {
            return Result.failure(
                IllegalStateException("Only accepted friends can receive snaps")
            )
        }

        val secrets = LinkedHashMap<String, KithEnvelopeCrypto.FriendPassphrase>()
        for (uid in resolvedRecipients) {
            val secret = vault.getPassphrase(uid)
                ?: return Result.failure(
                    IllegalStateException("Set an encryption password for all selected friends first")
                )
            secrets[uid] = secret
        }

        val cleanCaption = KithDomainRules.sanitizeCaption(caption)
        val clampedDuration = if (mediaType == SnapMediaType.VIDEO_PIP) {
            KithDomainRules.clampVideoDurationMs(durationMs)
        } else {
            0L
        }
        val now = System.currentTimeMillis()
        val bundle = SnapBundleCodec.pack(
            manifest = SnapManifest(
                mediaType = mediaType.name,
                caption = cleanCaption,
                captionDesign = captionDesign.normalized(),
                createdAtEpochMs = now,
                durationMs = clampedDuration,
                pipPosition = pipCorner.name
            ),
            primaryMediaBytes = primaryBytes,
            reactionPhotoBytes = reactionBytes
        )
        crypto.encryptSnapBundle(bundle, secrets)

        val resolvedSnapId = snapId ?: "snap_${UUID.randomUUID().toString().take(8)}"
        localMediaBySnapId[resolvedSnapId] = primaryBytes to reactionBytes

        val item = SnapItem(
            id = resolvedSnapId,
            senderUid = currentUser.uid,
            senderName = currentUser.displayName,
            recipientUids = resolvedRecipients,
            groupId = selectedGroup?.id,
            groupName = selectedGroup?.name,
            mediaType = mediaType,
            hasPip = reactionBytes != null,
            caption = cleanCaption,
            captionDesign = captionDesign.normalized(),
            durationMs = clampedDuration,
            createdAtEpochMs = now,
            driveFileId = "local_${UUID.randomUUID().toString().take(8)}",
            viewedByMe = true,
            pipCorner = pipCorner
        )
        _snaps.update { listOf(item) + it }
        recomputeMemories()
        return Result.success(item)
    }

    override suspend fun loadSnapMedia(
        snap: SnapItem,
        overridePassphrase: String?
    ): SnapDecodeResult {
        val stored = localMediaBySnapId[snap.id]
        val primaryBytes = stored?.first ?: renderSamplePreviewJpeg(snap.senderName, snap.caption)
        val reactionBytes = stored?.second
        return SnapDecodeResult.Ready(
            mediaType = snap.mediaType,
            primaryBytes = primaryBytes,
            reactionBytes = reactionBytes,
            caption = snap.caption,
            captionDesign = snap.captionDesign,
            durationMs = snap.durationMs,
            pipCorner = snap.pipCorner
        )
    }

    override fun hasCachedSnap(snapId: String): Boolean = true

    override suspend fun markSnapViewed(snapId: String): Result<Unit> = runCatching {
        val snap = _snaps.value.firstOrNull { it.id == snapId } ?: error("Snap not found")
        if (currentUser.uid in snap.recipientUids) {
            seenReceipts.getOrPut(snapId) { mutableMapOf() }[currentUser.uid] =
                System.currentTimeMillis()
        }
        _snaps.update { list ->
            list.map { if (it.id == snapId) it.copy(viewedByMe = true) else it }
        }
        recomputeMemories()
    }

    override suspend fun loadSeenReceipts(snapId: String): Result<List<SeenReceipt>> = runCatching {
        seenReceipts[snapId].orEmpty().map { (uid, seenAt) -> SeenReceipt(uid, seenAt) }
    }

    override suspend fun setReaction(snapId: String, reactionId: String?) {
        val option = KithReactions.option(reactionId)
        _snaps.update { list ->
            list.map { snap ->
                if (snap.id != snapId) return@map snap
                val next = snap.reactions.toMutableMap()
                if (option == null) next.remove(currentUser.uid) else next[currentUser.uid] = option.id
                snap.copy(reactions = next, reactionBadge = option?.symbol)
            }
        }
        recomputeMemories()
    }

    override fun isNetworkAvailable(): Boolean = networkAvailable

    override fun isQueueableSendFailure(err: Throwable): Boolean = err is java.io.IOException

    override suspend fun enqueuePendingSend(send: PendingSend): Result<Unit> = runCatching {
        if (pendingSends.none { it.id == send.id }) pendingSends.add(send)
    }

    override suspend fun flushPendingSends(): Result<Int> = runCatching {
        var delivered = 0
        val queued = pendingSends.toList()
        for (send in queued) {
            val result = sendSnap(
                mediaType = send.mediaType,
                primaryBytes = send.primaryBytes,
                reactionBytes = send.reactionBytes,
                caption = send.caption,
                captionDesign = send.captionDesign,
                durationMs = send.durationMs,
                pipCorner = send.pipCorner,
                recipientFriendUids = send.recipientFriendUids,
                groupId = send.groupId,
                snapId = send.id
            )
            if (result.isSuccess) {
                pendingSends.removeAll { it.id == send.id }
                delivered += 1
            } else {
                break
            }
        }
        delivered
    }

    private fun recomputeMemories() {
        _friendMemories.value = KithDomainRules.buildFriendMemoryBubbles(
            currentUserUid = currentUser.uid,
            friends = _friends.value,
            snaps = _snaps.value
        )
        _groupMemories.value = KithDomainRules.buildGroupMemoryBubbles(
            currentUserUid = currentUser.uid,
            friends = _friends.value,
            groups = _groups.value,
            snaps = _snaps.value
        )
    }

    private fun renderSamplePreviewJpeg(sender: String, caption: String): ByteArray {
        val bmp = Bitmap.createBitmap(720, 960, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(22, 32, 38))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(79, 209, 165)
            textSize = 44f
        }
        canvas.drawText(sender, 60f, 440f, paint)
        paint.color = Color.WHITE
        paint.textSize = 30f
        canvas.drawText(caption.ifBlank { "Sample preview snap" }, 60f, 500f, paint)
        return ByteArrayOutputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
            out.toByteArray()
        }
    }
}

/**
 * Pure Firebase Spark-compatible + BYO Google Drive repository:
 * - AuthN/AuthZ via Firebase Google Sign-In + allowlist + member-issued `invites/{code}`
 * - Live Firestore snapshot listeners for friends, groups, and incoming/outgoing snaps
 * - Encrypted `.bin` blobs stored strictly inside each sender's own `My Drive/Kith/` folder
 */
class FirebaseKithRepository(
    context: Context,
    private val driveClient: GoogleDriveStorageClient = GoogleDriveStorageClient(),
    private val crypto: KithEnvelopeCrypto = KithEnvelopeCrypto(),
    private val vault: FriendPassphraseVault = AndroidKeystoreFriendVault(context),
    private val drivePrefs: DriveConnectionPrefs = DriveConnectionPrefs(context),
    private val snapCache: SnapCache = AndroidKeystoreSnapCache(context)
) : KithRepository {

    private val appContext = context.applicationContext
    override val isFirebaseConfigured: Boolean = FirebaseApp.getApps(appContext).isNotEmpty()

    private val notificationPrefs = SnapNotificationPrefs(appContext)
    private val outboxStore by lazy { PendingSendStore(File(appContext.filesDir, "outbox")) }
    private val outboxMutex = Mutex()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val firestore by lazy { FirebaseFirestore.getInstance() }
    private var cachedDriveToken: String? = null
    @Volatile
    private var listeningUid: String? = null

    private var rawIncomingSnaps: List<SnapItem> = emptyList()
    private var rawOutgoingSnaps: List<SnapItem> = emptyList()
    private val viewedSnapIds = ConcurrentHashMap.newKeySet<String>()
    private val checkedKeyReadSnapIds = ConcurrentHashMap.newKeySet<String>()
    private val reportedKeyReadCodes = ConcurrentHashMap.newKeySet<String>()
    private val loadMutexBySnap = ConcurrentHashMap<String, Mutex>()

    private val listenerManager = ListenerSessionManager(
        scope = scope,
        onWarn = { tag, msg, err -> runCatching { Log.w(tag, msg, err) } },
        onBreadcrumb = { event -> Diagnostics.breadcrumb(event) },
        onRecordError = { tag, err, extra -> Diagnostics.recordCaughtError(tag, err, extra) },
        attachStream = ::attachManagedStream
    )

    private val _authState = MutableStateFlow<AuthState>(
        if (isFirebaseConfigured && auth.currentUser != null) AuthState.Loading else AuthState.SignedOut
    )
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _friends = MutableStateFlow<List<Friend>>(emptyList())
    override val friends: StateFlow<List<Friend>> = _friends.asStateFlow()

    private val _groups = MutableStateFlow<List<FriendGroup>>(emptyList())
    override val groups: StateFlow<List<FriendGroup>> = _groups.asStateFlow()

    private val _snaps = MutableStateFlow<List<SnapItem>>(emptyList())
    override val snaps: StateFlow<List<SnapItem>> = _snaps.asStateFlow()

    private val _friendMemories = MutableStateFlow<List<MemoryBubble>>(emptyList())
    override val friendMemories: StateFlow<List<MemoryBubble>> = _friendMemories.asStateFlow()

    private val _groupMemories = MutableStateFlow<List<MemoryBubble>>(emptyList())
    override val groupMemories: StateFlow<List<MemoryBubble>> = _groupMemories.asStateFlow()

    override val syncHealth: StateFlow<SyncHealth> = listenerManager.syncHealth

    override fun retrySync() {
        if (!isFirebaseConfigured) return
        if (listeningUid != null) {
            listenerManager.retryAllDegraded()
        }
    }

    init {
        if (isFirebaseConfigured) {
            runCatching {
                appContext.getSystemService(ConnectivityManager::class.java)
                    ?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                        override fun onAvailable(network: Network) {
                            scope.launch { flushPendingSends() }
                        }
                    })
            }
        }
        if (isFirebaseConfigured && auth.currentUser != null) {
            scope.launch { bootstrapSignedInUser() }
        }
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<Unit> = runCatching {
        check(isFirebaseConfigured) { "Add app/google-services.json first to connect Firebase." }
        _authState.value = AuthState.Loading
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential).await()
        bootstrapSignedInUser()
    }.onFailure {
        // A failed sign-in must return to the action screen instead of leaving
        // the UI stuck on Loading after the exception is shown in a snackbar.
        _authState.value = AuthState.SignedOut
    }

    private suspend fun bootstrapSignedInUser() {
        val firebaseUser = auth.currentUser ?: run {
            _authState.value = AuthState.SignedOut
            return
        }
        val email = firebaseUser.email.orEmpty().lowercase()
        try {
            bootstrapUser(firebaseUser, email)
        } catch (err: Throwable) {
            if (err is kotlinx.coroutines.CancellationException) throw err
            _authState.value = if (AuthFailure.isTransient(err)) {
                AuthState.Offline(email)
            } else {
                AuthState.SignedOut
            }
        }
    }

    private suspend fun bootstrapUser(firebaseUser: FirebaseUser, email: String) {
        val allowDoc = firestore.collection("allowlist").document(email).get().await()
        if (!allowDoc.exists()) {
            detachListeners()
            _authState.value = AuthState.InviteRequired(email)
            return
        }

        val userDoc = firestore.collection("users").document(firebaseUser.uid).get().await()
        val friendCode = userDoc.getString("friendCode")?.takeIf { it.isNotBlank() }
            ?: CodeAllocator.allocate(prefix = "KITH-") { candidate ->
                firestore.collection("friendCodes").document(candidate).get().await().exists()
            }
        val remoteDriveConnected = userDoc.getBoolean("driveConnected") == true
        val localDriveConnected = drivePrefs.isDriveConnected(firebaseUser.uid)
        val isDriveLinked = localDriveConnected || remoteDriveConnected || !cachedDriveToken.isNullOrBlank()

        if (isDriveLinked && !localDriveConnected) {
            val remoteFolder = userDoc.getString("driveFolderId").orEmpty()
            drivePrefs.saveConnected(firebaseUser.uid, remoteFolder)
        }

        val user = KithUser(
            uid = firebaseUser.uid,
            displayName = firebaseUser.displayName ?: email.substringBefore("@"),
            email = email,
            friendCode = friendCode,
            driveConnected = isDriveLinked
        )
        val batch = firestore.batch()
        batch.set(
            firestore.collection("users").document(user.uid),
            mapOf(
                "displayName" to user.displayName,
                "email" to user.email,
                "friendCode" to user.friendCode,
                "driveConnected" to isDriveLinked
            ),
            com.google.firebase.firestore.SetOptions.merge()
        )
        batch.set(
            firestore.collection("friendCodes").document(user.friendCode),
            mapOf(
                "uid" to user.uid,
                "displayName" to user.displayName,
                "email" to user.email
            )
        )
        batch.commit().await()
        _authState.value = AuthState.Ready(user)
        notificationPrefs.ensureBaseline(user.uid)
        SnapNotificationScheduler.schedule(appContext)
        attachListeners(user.uid)
        scope.launch { flushPendingSends() }

        val invitedByUid = allowDoc.getString("invitedByUid").orEmpty()
        val inviteCode = allowDoc.getString("inviteCode").orEmpty()
        if (invitedByUid.isNotBlank() && inviteCode.isNotBlank() && invitedByUid != user.uid) {
            runCatching {
                connectWithInviterIfNeeded(user, invitedByUid, inviteCode)
            }.onFailure { err ->
                Diagnostics.recordCaughtError("invite-autoconnect", err)
            }
        }

        // Restore only the Drive link state here. Requesting OAuth during every app
        // bootstrap can show the account/consent selector again. Tokens are refreshed
        // lazily by resolveFreshDriveToken() when the user actually sends a snap.
    }

    override suspend fun retryBootstrap() {
        if (!isFirebaseConfigured) return
        if (auth.currentUser == null) {
            _authState.value = AuthState.SignedOut
            return
        }
        _authState.value = AuthState.Loading
        bootstrapSignedInUser()
    }

    override suspend fun signOut() {
        detachListeners()
        SnapNotificationScheduler.cancel(appContext)
        snapCache.clear()
        cachedDriveToken = null
        rawIncomingSnaps = emptyList()
        rawOutgoingSnaps = emptyList()
        viewedSnapIds.clear()
        checkedKeyReadSnapIds.clear()
        reportedKeyReadCodes.clear()
        if (isFirebaseConfigured) {
            auth.signOut()
        }
        _friends.value = emptyList()
        _groups.value = emptyList()
        _snaps.value = emptyList()
        _friendMemories.value = emptyList()
        _groupMemories.value = emptyList()
        _authState.value = AuthState.SignedOut
    }

    override suspend fun createAppInviteCode(): Result<String> = runCatching {
        check(isFirebaseConfigured) { "Firebase is not configured yet" }
        val user = (_authState.value as? AuthState.Ready)?.user ?: error("Not signed in")
        val code = CodeAllocator.allocate(prefix = "JOIN-") { candidate ->
            firestore.collection("invites").document(candidate).get().await().exists()
        }
        val now = System.currentTimeMillis()
        firestore.collection("invites").document(code).set(
            mapOf(
                "createdByUid" to user.uid,
                "createdByName" to user.displayName,
                "used" to false,
                "createdAtEpochMs" to now,
                "expiresAtEpochMs" to now + KithDomainRules.INVITE_VALIDITY_MS
            )
        ).await()
        code
    }

    override suspend fun redeemAppInviteCode(inviteCode: String): Result<Unit> = runCatching {
        check(isFirebaseConfigured) { "Firebase is not configured yet" }
        val firebaseUser = auth.currentUser ?: error("Sign in with Google first")
        val email = firebaseUser.email.orEmpty().lowercase()
        val code = KithDomainRules.normalizeFriendCode(inviteCode)
        require(code.isNotBlank()) { "Enter a valid invite code" }

        val now = System.currentTimeMillis()
        firestore.runTransaction { transaction ->
            val inviteRef = firestore.collection("invites").document(code)
            val inviteSnap = transaction.get(inviteRef)
            check(inviteSnap.exists()) { "Invite code not found" }
            check(inviteSnap.getBoolean("used") == false) { "Invite code has already been used" }
            val expiresAt = inviteSnap.getLong("expiresAtEpochMs")
            check(expiresAt == null || now < expiresAt) { "Invite code has expired" }
            val inviter = inviteSnap.getString("createdByUid").orEmpty()

            transaction.update(
                inviteRef,
                mapOf(
                    "used" to true,
                    "usedByUid" to firebaseUser.uid,
                    "usedAtEpochMs" to now
                )
            )
            transaction.set(
                firestore.collection("allowlist").document(email),
                mapOf(
                    "inviteCode" to code,
                    "invitedByUid" to inviter,
                    "joinedAtEpochMs" to now
                )
            )
            inviter
        }.await()

        // bootstrapSignedInUser() runs connectWithInviterIfNeeded() once user & friendCode exist.
        bootstrapSignedInUser()
    }

    private suspend fun connectWithInviterIfNeeded(
        current: KithUser,
        inviterUid: String,
        inviteCode: String
    ) {
        val myFriendRef = firestore.collection("users").document(current.uid)
            .collection("friends").document(inviterUid)
        if (myFriendRef.get().await().exists()) {
            return
        }
        val inviterDoc = firestore.collection("users").document(inviterUid).get().await()
        if (!inviterDoc.exists()) return
        val inviterCode = inviterDoc.getString("friendCode").orEmpty()
        val inviterName = inviterDoc.getString("displayName") ?: "Friend"
        val inviterEmail = inviterDoc.getString("email").orEmpty()

        val theirFriendRef = firestore.collection("users").document(inviterUid)
            .collection("friends").document(current.uid)
        val now = System.currentTimeMillis()

        val batch = firestore.batch()
        batch.set(
            myFriendRef,
            mapOf(
                "uid" to inviterUid,
                "displayName" to inviterName,
                "email" to inviterEmail,
                "friendCode" to inviterCode,
                "status" to FriendStatus.ACTIVE.name,
                "inviteCode" to inviteCode,
                "updatedAtEpochMs" to now
            )
        )
        batch.set(
            theirFriendRef,
            mapOf(
                "uid" to current.uid,
                "displayName" to current.displayName,
                "email" to current.email,
                "friendCode" to current.friendCode,
                "status" to FriendStatus.ACTIVE.name,
                "inviteCode" to inviteCode,
                "updatedAtEpochMs" to now
            )
        )
        batch.commit().await()
    }

    override suspend fun connectGoogleDrive(accessToken: String): Result<String> = runCatching {
        check(accessToken.isNotBlank()) { "Missing Google Drive access token" }
        val user = (_authState.value as? AuthState.Ready)?.user ?: error("Not signed in")
        val folderId = driveClient.ensureRootKithFolder(accessToken).getOrThrow()
        cachedDriveToken = accessToken
        drivePrefs.saveConnected(user.uid, folderId)
        firestore.collection("users").document(user.uid).set(
            mapOf(
                "driveConnected" to true,
                "driveFolderId" to folderId
            ),
            com.google.firebase.firestore.SetOptions.merge()
        ).await()
        _authState.value = AuthState.Ready(user.copy(driveConnected = true))
        folderId
    }

    override suspend fun disconnectGoogleDrive(): Result<Unit> = runCatching {
        cachedDriveToken = null
        val user = (_authState.value as? AuthState.Ready)?.user
        if (user != null) {
            drivePrefs.clearConnected(user.uid)
            runCatching {
                firestore.collection("users").document(user.uid).set(
                    mapOf("driveConnected" to false),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
            }
            _authState.value = AuthState.Ready(user.copy(driveConnected = false))
        }
    }

    override suspend fun addFriendByCode(friendCode: String): Result<Friend> = runCatching {
        check(isFirebaseConfigured) { "Firebase is not configured yet" }
        val current = (_authState.value as? AuthState.Ready)?.user ?: error("Not signed in")
        val normalized = KithDomainRules.normalizeFriendCode(friendCode)
        require(normalized.isNotBlank()) { "Friend code cannot be blank" }

        val codeDoc = firestore.collection("friendCodes").document(normalized).get().await()
        check(codeDoc.exists()) { "No allowlisted friend found for $normalized" }

        val targetUid = codeDoc.getString("uid") ?: error("Invalid friend code doc")
        check(targetUid != current.uid) { "Cannot add yourself as a friend" }
        val targetName = codeDoc.getString("displayName") ?: "Friend"
        val targetEmail = codeDoc.getString("email") ?: ""

        val now = System.currentTimeMillis()
        val myRef = firestore.collection("users").document(current.uid)
            .collection("friends").document(targetUid)
        val theirRef = firestore.collection("users").document(targetUid)
            .collection("friends").document(current.uid)
        val mine = mapOf(
            "uid" to targetUid,
            "displayName" to targetName,
            "email" to targetEmail,
            "friendCode" to normalized
        )
        val theirs = mapOf(
            "uid" to current.uid,
            "displayName" to current.displayName,
            "email" to current.email,
            "friendCode" to current.friendCode
        )

        val resultingStatus = firestore.runTransaction { transaction ->
            val existingMine = transaction.get(myRef)
            val myStatus = existingMine.takeIf { it.exists() }?.let { snap ->
                runCatching { FriendStatus.valueOf(snap.getString("status").orEmpty()) }.getOrNull()
            }
            val existingTheir = transaction.get(theirRef)
            val theirStatus = existingTheir.takeIf { it.exists() }?.let { snap ->
                runCatching { FriendStatus.valueOf(snap.getString("status").orEmpty()) }.getOrNull()
            }
            if (myStatus == FriendStatus.ACTIVE && theirStatus == FriendStatus.ACTIVE) {
                error("$targetName is already your friend")
            }

            val plan = planAddFriendTransaction(myStatus = myStatus, theirStatus = theirStatus)
            transaction.set(
                myRef,
                mine + mapOf("status" to plan.myNextStatus.name, "updatedAtEpochMs" to now)
            )
            if (plan.theirNextStatus != null) {
                transaction.set(
                    theirRef,
                    theirs + mapOf("status" to plan.theirNextStatus.name, "updatedAtEpochMs" to now)
                )
            }
            plan.myNextStatus
        }.await()

        Friend(
            uid = targetUid,
            displayName = targetName,
            email = targetEmail,
            friendCode = normalized,
            status = resultingStatus,
            hasPassphraseConfigured = vault.hasPassphrase(targetUid)
        )
    }

    override suspend fun acceptFriendRequest(friendUid: String): Result<Unit> = runCatching {
        check(isFirebaseConfigured) { "Firebase is not configured yet" }
        val current = (_authState.value as? AuthState.Ready)?.user ?: error("Not signed in")
        val now = System.currentTimeMillis()
        val myRef = firestore.collection("users").document(current.uid)
            .collection("friends").document(friendUid)
        val theirRef = firestore.collection("users").document(friendUid)
            .collection("friends").document(current.uid)
        val batch = firestore.batch()
        batch.update(myRef, mapOf("status" to FriendStatus.ACTIVE.name, "updatedAtEpochMs" to now))
        batch.update(theirRef, mapOf("status" to FriendStatus.ACTIVE.name, "updatedAtEpochMs" to now))
        batch.commit().await()
    }

    override suspend fun declineFriendRequest(friendUid: String): Result<Unit> = runCatching {
        check(isFirebaseConfigured) { "Firebase is not configured yet" }
        val current = (_authState.value as? AuthState.Ready)?.user ?: error("Not signed in")
        val now = System.currentTimeMillis()
        val myRef = firestore.collection("users").document(current.uid)
            .collection("friends").document(friendUid)
        val theirRef = firestore.collection("users").document(friendUid)
            .collection("friends").document(current.uid)
        val batch = firestore.batch()
        batch.update(myRef, mapOf("status" to FriendStatus.REMOVED.name, "updatedAtEpochMs" to now))
        batch.update(theirRef, mapOf("status" to FriendStatus.REMOVED.name, "updatedAtEpochMs" to now))
        batch.commit().await()
    }

    override suspend fun removeFriend(friendUid: String): Result<Unit> = runCatching {
        check(isFirebaseConfigured) { "Firebase is not configured yet" }
        val uid = auth.currentUser?.uid ?: error("Not signed in")

        // Revoke the ex-friend's envelopes on snaps I sent before changing the
        // edge. If this fails (offline), the whole removal fails and can retry,
        // rather than pretending access was revoked.
        val sent = firestore.collection("snaps")
            .whereEqualTo("senderUid", uid)
            .get()
            .await()
            .documents
        sent.chunked(400).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { doc ->
                @Suppress("UNCHECKED_CAST")
                val recipients = (doc.get("recipientUids") as? List<String>).orEmpty()
                if (friendUid in recipients) {
                    batch.delete(
                        firestore.collection("snaps").document(doc.id)
                            .collection("keys").document(friendUid)
                    )
                }
            }
            batch.commit().await()
        }

        val now = System.currentTimeMillis()
        val batch = firestore.batch()
        batch.update(
            firestore.collection("users").document(uid)
                .collection("friends").document(friendUid),
            mapOf("status" to FriendStatus.REMOVED.name, "updatedAtEpochMs" to now)
        )
        batch.update(
            firestore.collection("users").document(friendUid)
                .collection("friends").document(uid),
            mapOf("status" to FriendStatus.REMOVED.name, "updatedAtEpochMs" to now)
        )
        batch.commit().await()
        vault.removePassphrase(friendUid)
    }

    override suspend fun setFriendPassphrase(friendUid: String, passphrase: String): Result<Unit> = runCatching {
        vault.savePassphrase(friendUid, passphrase.trim())
        _friends.update { list ->
            list.map { if (it.uid == friendUid) it.copy(hasPassphraseConfigured = true) else it }
        }
    }

    override suspend fun createGroup(name: String, memberUids: List<String>): Result<FriendGroup> = runCatching {
        check(isFirebaseConfigured) { "Firebase is not configured yet" }
        val uid = auth.currentUser?.uid ?: error("Not signed in")
        val cleanName = KithDomainRules.sanitizeGroupName(name)
        val members = (listOf(uid) + memberUids).distinct()
        require(members.size <= KithDomainRules.MAX_GROUP_MEMBERS) {
            "A group can include up to ${KithDomainRules.MAX_GROUP_MEMBERS - 1} friends"
        }
        val docRef = firestore.collection("groups").document()
        val now = System.currentTimeMillis()
        val group = FriendGroup(
            id = docRef.id,
            name = cleanName,
            memberUids = members,
            createdByUid = uid,
            createdAtEpochMs = now
        )
        docRef.set(
            mapOf(
                "name" to group.name,
                "memberUids" to group.memberUids,
                "createdByUid" to group.createdByUid,
                "createdAtEpochMs" to group.createdAtEpochMs
            )
        ).await()
        group
    }

    override suspend fun sendSnap(
        mediaType: SnapMediaType,
        primaryBytes: ByteArray,
        reactionBytes: ByteArray?,
        caption: String,
        captionDesign: CaptionDesign,
        durationMs: Long,
        pipCorner: PipCorner,
        recipientFriendUids: List<String>,
        groupId: String?,
        snapId: String?
    ): Result<SnapItem> = runCatching {
        check(isFirebaseConfigured) { "Firebase is not configured yet" }
        val user = (authState.value as? AuthState.Ready)?.user ?: error("Not signed in")
        val driveToken = resolveFreshDriveToken(user)

        val resolvedGroup = groupId?.let { id -> _groups.value.firstOrNull { it.id == id } }
        val resolvedRecipients = (resolvedGroup?.memberUids?.filter { it != user.uid } ?: recipientFriendUids)
            .distinct()
        require(resolvedRecipients.isNotEmpty()) { "Pick at least one recipient" }
        require(resolvedRecipients.size <= KithDomainRules.MAX_RECIPIENTS) {
            "Pick up to ${KithDomainRules.MAX_RECIPIENTS} friends per snap"
        }
        val acceptedUids = _friends.value
            .filter { it.status == FriendStatus.ACTIVE }
            .map { it.uid }
            .toSet()
        require(resolvedRecipients.all { it in acceptedUids }) {
            "Only accepted friends can receive snaps"
        }

        val secrets = resolvedRecipients.associateWith { uid ->
            vault.getPassphrase(uid) ?: error("Missing encryption passphrase for friend $uid")
        }

        val now = System.currentTimeMillis()
        val clampedDuration = if (mediaType == SnapMediaType.VIDEO_PIP) {
            KithDomainRules.clampVideoDurationMs(durationMs)
        } else {
            0L
        }
        val bundle = SnapBundleCodec.pack(
            manifest = SnapManifest(
                mediaType = mediaType.name,
                caption = caption,
                captionDesign = captionDesign.normalized(),
                createdAtEpochMs = now,
                durationMs = clampedDuration,
                pipPosition = pipCorner.name
            ),
            primaryMediaBytes = primaryBytes,
            reactionPhotoBytes = reactionBytes
        )
        val encrypted = crypto.encryptSnapBundle(bundle, secrets)
        val uuidName = "${UUID.randomUUID()}.bin"

        val uploaded = executeDriveUploadWithRefresh(
            initialToken = driveToken,
            requestFreshToken = { GoogleDriveAuthHelper.requestDriveAccess(appContext) },
            onTokenRefreshed = { fresh -> cachedDriveToken = fresh },
            onNeedsConsent = { markDriveNeedsReconnect(user) }
        ) { token ->
            driveClient.uploadToUserDrive(
                accessToken = token,
                encryptedBytes = encrypted.encryptedBlob,
                uuidFileName = uuidName
            ).getOrThrow()
        }

        val snapDoc = snapId?.let { firestore.collection("snaps").document(it) }
            ?: firestore.collection("snaps").document()
        val batch = firestore.batch()
        batch.set(
            snapDoc,
            mapOf(
                "senderUid" to user.uid,
                "senderName" to user.displayName,
                "recipientUids" to resolvedRecipients,
                "groupId" to resolvedGroup?.id,
                "groupName" to resolvedGroup?.name,
                "mediaType" to mediaType.name,
                "hasPip" to (reactionBytes != null),
                "captionFont" to captionDesign.font.name,
                "captionBold" to captionDesign.bold,
                "captionItalic" to captionDesign.italic,
                "captionUnderline" to captionDesign.underline,
                "captionGlow" to captionDesign.glow,
                "captionX" to captionDesign.x,
                "captionY" to captionDesign.y,
                "captionScale" to captionDesign.scale,
                "captionRotation" to captionDesign.rotation,
                "captionColorArgb" to captionDesign.colorArgb,
                "durationMs" to clampedDuration,
                "driveFileId" to uploaded.driveFileId,
                "createdAtEpochMs" to now,
                "pipCorner" to pipCorner.name
            )
        )
        for ((recipientUid, envelope) in encrypted.keyEnvelopes) {
            batch.set(
                snapDoc.collection("keys").document(recipientUid),
                mapOf(
                    "wrappedCekBase64" to envelope.wrappedCekBase64,
                    "cekIvBase64" to envelope.cekIvBase64,
                    "kdfSaltBase64" to envelope.kdfSaltBase64,
                    "kdfIterations" to envelope.kdfIterations,
                    "keyVersion" to envelope.keyVersion
                )
            )
        }
        batch.commit().await()

        // Cache sender's own decrypted bytes locally so their Memory bubble opens immediately.
        cacheDecryptedSnap(snapDoc.id, bundle)

        SnapItem(
            id = snapDoc.id,
            senderUid = user.uid,
            senderName = user.displayName,
            recipientUids = resolvedRecipients,
            groupId = resolvedGroup?.id,
            groupName = resolvedGroup?.name,
            mediaType = mediaType,
            hasPip = reactionBytes != null,
            caption = KithDomainRules.sanitizeCaption(caption),
            captionDesign = captionDesign.normalized(),
            durationMs = clampedDuration,
            createdAtEpochMs = now,
            driveFileId = uploaded.driveFileId,
            viewedByMe = true,
            pipCorner = pipCorner
        )
    }

    override fun hasCachedSnap(snapId: String): Boolean = snapCache.contains(snapId)

    override suspend fun loadSnapMedia(
        snap: SnapItem,
        overridePassphrase: String?
    ): SnapDecodeResult = withContext(Dispatchers.IO) {
        val snapMutex = loadMutexBySnap.computeIfAbsent(snap.id) { Mutex() }
        snapMutex.withLock {
            loadSnapMediaInternal(snap, overridePassphrase)
        }
    }

    private suspend fun loadSnapMediaInternal(
        snap: SnapItem,
        overridePassphrase: String?
    ): SnapDecodeResult {
        readCachedSnap(snap)?.let { return it }

        val user = (authState.value as? AuthState.Ready)?.user
            ?: return SnapDecodeResult.Error("Not signed in")

        if (snap.driveFileId.isBlank()) {
            return SnapDecodeResult.Error("Snap has no Drive file reference")
        }

        val passphrase = overridePassphrase?.trim()?.takeIf { it.isNotEmpty() }
            ?: vault.getPassphrase(snap.senderUid)?.passphrase
            ?: return SnapDecodeResult.PassphraseRequired

        val keyDoc = runCatching {
            firestore.collection("snaps").document(snap.id)
                .collection("keys").document(user.uid)
                .get().await()
        }.getOrElse {
            return SnapDecodeResult.Error("Failed to fetch decryption envelope")
        }

        if (!keyDoc.exists()) {
            return SnapDecodeResult.Error("No decryption key found for this account")
        }

        val envelope = KithEnvelopeCrypto.WrappedKeyEnvelope(
            wrappedCekBase64 = keyDoc.getString("wrappedCekBase64").orEmpty(),
            cekIvBase64 = keyDoc.getString("cekIvBase64").orEmpty(),
            kdfSaltBase64 = keyDoc.getString("kdfSaltBase64").orEmpty(),
            kdfIterations = (keyDoc.getLong("kdfIterations") ?: 310_000L).toInt(),
            keyVersion = (keyDoc.getLong("keyVersion") ?: 1L).toInt()
        )

        val encryptedBlob = driveClient.downloadEncryptedBlob(snap.driveFileId).getOrElse { err ->
            return SnapDecodeResult.Error(err.message ?: "Drive download failed")
        }

        val decryptedZip = try {
            crypto.decryptSnapBundle(encryptedBlob, envelope, passphrase)
        } catch (_: AEADBadTagException) {
            return SnapDecodeResult.PassphraseRequired
        } catch (err: Throwable) {
            return SnapDecodeResult.Error(err.message ?: "Decryption failed")
        }

        // Persist working passphrase in local Keystore vault for this sender.
        if (overridePassphrase != null) {
            vault.savePassphrase(snap.senderUid, passphrase, envelope.keyVersion)
            _friends.update { list ->
                list.map { if (it.uid == snap.senderUid) it.copy(hasPassphraseConfigured = true) else it }
            }
        }

        cacheDecryptedSnap(snap.id, decryptedZip)
        return decodeBundleZip(snap, decryptedZip)
    }

    private fun decodeBundleZip(snap: SnapItem, decryptedZip: ByteArray): SnapDecodeResult {
        val decoded = SnapBundleCodec.unpack(decryptedZip)
        return SnapDecodeResult.Ready(
            mediaType = runCatching { SnapMediaType.valueOf(decoded.manifest.mediaType) }
                .getOrDefault(snap.mediaType),
            primaryBytes = decoded.primaryMediaBytes,
            reactionBytes = decoded.reactionPhotoBytes,
            caption = decoded.manifest.caption,
            captionDesign = decoded.manifest.captionDesign.normalized(),
            durationMs = decoded.manifest.durationMs,
            pipCorner = runCatching { PipCorner.valueOf(decoded.manifest.pipPosition) }
                .getOrDefault(snap.pipCorner)
        )
    }

    override suspend fun markSnapViewed(snapId: String): Result<Unit> = runCatching {
        check(isFirebaseConfigured) { "Firebase is not configured" }
        val uid = auth.currentUser?.uid ?: error("Not signed in")
        // Write first: if this fails (offline, denied), the snap must stay in the
        // inbox instead of disappearing locally and returning after a restart.
        val now = System.currentTimeMillis()
        val snapRef = firestore.collection("snaps").document(snapId)
        val snap = _snaps.value.firstOrNull { it.id == snapId }
            ?: error("Snap is not loaded")
        val batch = firestore.batch()
        batch.update(
            snapRef.collection("keys").document(uid),
            "viewedAtEpochMs",
            now
        )
        batch.set(
            firestore.collection("seenReceipts").document("${snapId}_$uid"),
            mapOf(
                "snapId" to snapId,
                "uid" to uid,
                "senderUid" to snap.senderUid,
                "seenAtEpochMs" to now
            )
        )
        batch.commit().await()
        viewedSnapIds.add(snapId)
        mergeAndRecomputeSnaps(uid)
        rawIncomingSnaps.firstOrNull { it.id == snapId }?.let { snap ->
            notificationPrefs.markSeen(uid, snap.createdAtEpochMs)
        }
    }

    override suspend fun loadSeenReceipts(snapId: String): Result<List<SeenReceipt>> = runCatching {
        check(isFirebaseConfigured) { "Firebase is not configured" }
        firestore.collection("seenReceipts")
            .whereEqualTo("senderUid", auth.currentUser?.uid ?: error("Not signed in"))
            .get()
            .await()
            .documents
            .filter { it.getString("snapId") == snapId }
            .mapNotNull { doc ->
                val seenAt = doc.getLong("seenAtEpochMs") ?: return@mapNotNull null
                val receiptUid = doc.getString("uid") ?: return@mapNotNull null
                SeenReceipt(uid = receiptUid, seenAtEpochMs = seenAt)
            }
    }

    override suspend fun setReaction(snapId: String, reactionId: String?) {
        if (!isFirebaseConfigured) return
        val uid = auth.currentUser?.uid ?: return
        val option = KithReactions.option(reactionId)
        runCatching {
            val reactionValue: Any = option?.id ?: com.google.firebase.firestore.FieldValue.delete()
            val legacyValue: Any = option?.symbol ?: com.google.firebase.firestore.FieldValue.delete()
            firestore.collection("snaps").document(snapId)
                .update(
                    com.google.firebase.firestore.FieldPath.of("reactions", uid), reactionValue,
                    "reactionBadge", legacyValue
                )
                .await()
        }
    }

    private fun attachListeners(uid: String) {
        detachListeners()
        listeningUid = uid
        listenerManager.start(ListenerStream.entries)
    }

    private fun attachManagedStream(
        stream: ListenerStream,
        onEvent: () -> Unit,
        onError: (Throwable) -> Unit
    ): () -> Unit {
        val uid = listeningUid ?: return {}
        val registration = when (stream) {
            ListenerStream.FRIENDS -> firestore.collection("users").document(uid)
                .collection("friends")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        onError(error)
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    _friends.value = snapshot.documents.mapNotNull { doc ->
                        val fUid = doc.getString("uid") ?: doc.id
                        val status = runCatching {
                            FriendStatus.valueOf(doc.getString("status") ?: FriendStatus.ACTIVE.name)
                        }.getOrDefault(FriendStatus.ACTIVE)
                        Friend(
                            uid = fUid,
                            displayName = doc.getString("displayName") ?: "Friend",
                            email = doc.getString("email").orEmpty(),
                            friendCode = doc.getString("friendCode").orEmpty(),
                            status = status,
                            hasPassphraseConfigured = vault.hasPassphrase(fUid)
                        )
                    }
                    recomputeMemories(uid)
                    onEvent()
                }

            ListenerStream.GROUPS -> firestore.collection("groups")
                .whereArrayContains("memberUids", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        onError(error)
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    _groups.value = snapshot.documents.map { doc ->
                        @Suppress("UNCHECKED_CAST")
                        val members = (doc.get("memberUids") as? List<String>).orEmpty()
                        FriendGroup(
                            id = doc.id,
                            name = doc.getString("name") ?: "Group",
                            memberUids = members,
                            createdByUid = doc.getString("createdByUid").orEmpty(),
                            createdAtEpochMs = doc.getLong("createdAtEpochMs") ?: 0L
                        )
                    }
                    recomputeMemories(uid)
                    onEvent()
                }

            ListenerStream.SNAPS_INCOMING -> firestore.collection("snaps")
                .whereArrayContains("recipientUids", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        onError(error)
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    rawIncomingSnaps = snapshot.documents.mapNotNull { parseSnapDoc(it) }
                    mergeAndRecomputeSnaps(uid)
                    syncIncomingViewedState(uid, rawIncomingSnaps)
                    maybeNotifyNewSnaps(uid)
                    onEvent()
                }

            ListenerStream.SNAPS_OUTGOING -> firestore.collection("snaps")
                .whereEqualTo("senderUid", uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        onError(error)
                        return@addSnapshotListener
                    }
                    if (snapshot == null) return@addSnapshotListener
                    rawOutgoingSnaps = snapshot.documents.mapNotNull { parseSnapDoc(it) }
                    mergeAndRecomputeSnaps(uid)
                    onEvent()
                }
        }
        return { registration.remove() }
    }

    override fun isNetworkAvailable(): Boolean {
        val manager = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    override fun isQueueableSendFailure(err: Throwable): Boolean =
        err is java.io.IOException ||
            err is FirebaseNetworkException ||
            (err is FirebaseFirestoreException && err.code in listOf(
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                FirebaseFirestoreException.Code.ABORTED,
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
            )) ||
            (err is DriveHttpException && (err.statusCode >= 500 || err.statusCode == 429))

    override suspend fun enqueuePendingSend(send: PendingSend): Result<Unit> = runCatching {
        check(outboxStore.save(send)) { "Could not save the snap to the outbox" }
        if (isNetworkAvailable() && _authState.value is AuthState.Ready) {
            scope.launch { flushPendingSends() }
        }
    }

    override suspend fun flushPendingSends(): Result<Int> = outboxMutex.withLock {
        runCatching {
            if (!isNetworkAvailable() || _authState.value !is AuthState.Ready) return@runCatching 0
            if (_friends.value.none { it.status == FriendStatus.ACTIVE }) {
                // Bootstrap attaches listeners asynchronously; sending needs the
                // active friend set. Wait briefly rather than dropping the queue.
                withTimeoutOrNull(5_000L) {
                    _friends.first { list -> list.any { it.status == FriendStatus.ACTIVE } }
                }
            }
            var delivered = 0
            for (send in outboxStore.loadAll()) {
                val result = sendSnap(
                    mediaType = send.mediaType,
                    primaryBytes = send.primaryBytes,
                    reactionBytes = send.reactionBytes,
                    caption = send.caption,
                    captionDesign = send.captionDesign,
                    durationMs = send.durationMs,
                    pipCorner = send.pipCorner,
                    recipientFriendUids = send.recipientFriendUids,
                    groupId = send.groupId,
                    snapId = send.id
                )
                if (result.isSuccess) {
                    outboxStore.delete(send.id)
                    delivered += 1
                } else {
                    // Keep the item: a missing passphrase, expired Drive consent or
                    // removed friend is recoverable, and silently deleting a queued
                    // photo would be worse than retrying later.
                    val err = result.exceptionOrNull()
                    if (err != null) Diagnostics.recordCaughtError("outbox-retry", err)
                    break
                }
            }
            delivered
        }
    }

    override suspend fun refreshIncomingSnaps() = withContext(Dispatchers.IO) {
        if (!isFirebaseConfigured) return@withContext
        if (_authState.value !is AuthState.Ready) return@withContext
        val uid = auth.currentUser?.uid ?: return@withContext
        if (listeningUid == null) attachListeners(uid)
        runCatching {
            val snapshot = firestore.collection("snaps")
                .whereArrayContains("recipientUids", uid)
                .get()
                .await()
            rawIncomingSnaps = snapshot.documents.mapNotNull { parseSnapDoc(it) }
            mergeAndRecomputeSnaps(uid)
            syncIncomingViewedState(uid, rawIncomingSnaps)
        }.onFailure { err ->
            Diagnostics.recordCaughtError("inbox-refresh", err)
        }
    }

    private fun maybeNotifyNewSnaps(uid: String) {
        if (KithAppVisibility.isForeground) return
        if (!KithNotifications.canPost(appContext)) return
        val lastSeen = notificationPrefs.lastSeen(uid) ?: return
        val summary = SnapNotificationPlanner.summarize(rawIncomingSnaps, uid, lastSeen) ?: return
        if (KithNotifications.postNewSnaps(appContext, summary.count, summary.latestSenderName)) {
            notificationPrefs.markSeen(uid, summary.latestCreatedAtEpochMs)
        }
    }

    private fun parseSnapDoc(doc: com.google.firebase.firestore.DocumentSnapshot): SnapItem? {
        val senderUid = doc.getString("senderUid") ?: return null
        @Suppress("UNCHECKED_CAST")
        val recipients = (doc.get("recipientUids") as? List<String>).orEmpty()
        val mediaType = runCatching {
            SnapMediaType.valueOf(doc.getString("mediaType") ?: SnapMediaType.DUAL_PHOTO.name)
        }.getOrDefault(SnapMediaType.DUAL_PHOTO)
        val pipCorner = runCatching {
            PipCorner.valueOf(doc.getString("pipCorner") ?: PipCorner.TOP_LEFT.name)
        }.getOrDefault(PipCorner.TOP_LEFT)
        val captionDesign = CaptionDesign(
            font = runCatching {
                CaptionFont.valueOf(doc.getString("captionFont") ?: CaptionFont.CLEAN.name)
            }.getOrDefault(CaptionFont.CLEAN),
            bold = doc.getBoolean("captionBold") ?: false,
            italic = doc.getBoolean("captionItalic") ?: false,
            underline = doc.getBoolean("captionUnderline") ?: false,
            glow = doc.getBoolean("captionGlow") ?: false,
            x = (doc.getDouble("captionX") ?: 0.5).toFloat(),
            y = (doc.getDouble("captionY") ?: 0.82).toFloat(),
            scale = (doc.getDouble("captionScale") ?: 1.0).toFloat(),
            rotation = (doc.getDouble("captionRotation") ?: 0.0).toFloat(),
            colorArgb = doc.getLong("captionColorArgb") ?: 0xFFFFFFFFL
        )

        return SnapItem(
            id = doc.id,
            senderUid = senderUid,
            senderName = doc.getString("senderName") ?: "Friend",
            recipientUids = recipients,
            groupId = doc.getString("groupId"),
            groupName = doc.getString("groupName"),
            mediaType = mediaType,
            hasPip = doc.getBoolean("hasPip") ?: false,
            caption = "",
            captionDesign = captionDesign.normalized(),
            durationMs = doc.getLong("durationMs") ?: 0L,
            createdAtEpochMs = doc.getLong("createdAtEpochMs") ?: 0L,
            driveFileId = doc.getString("driveFileId").orEmpty(),
            viewedByMe = false,
            reactions = (doc.get("reactions") as? Map<*, *>)
                ?.entries
                ?.mapNotNull { entry ->
                    val key = entry.key as? String ?: return@mapNotNull null
                    val value = entry.value as? String ?: return@mapNotNull null
                    key to value
                }
                ?.toMap()
                .orEmpty(),
            reactionBadge = doc.getString("reactionBadge"),
            pipCorner = pipCorner
        )
    }

    private fun syncIncomingViewedState(uid: String, incoming: List<SnapItem>) {
        incoming.forEach { snap ->
            if (snap.id in viewedSnapIds || !checkedKeyReadSnapIds.add(snap.id)) return@forEach
            scope.launch {
                val viewedAt = runCatching {
                    firestore.collection("snaps").document(snap.id)
                        .collection("keys").document(uid)
                        .get().await()
                        .getLong("viewedAtEpochMs")
                }.getOrElse { err ->
                    checkedKeyReadSnapIds.remove(snap.id)
                    val code = ListenerRetryPolicy.errorCodeName(err)
                    runCatching {
                        Log.w("KithSync", "syncIncomingViewedState failed snap=${snap.id} code=$code", err)
                    }
                    Diagnostics.breadcrumb("key-read-err:$code")
                    if (reportedKeyReadCodes.add(code)) {
                        Diagnostics.recordCaughtError(
                            "snap-viewed-sync",
                            err,
                            mapOf("code" to code, "snapId" to snap.id)
                        )
                    }
                    return@launch
                }
                if (viewedAt != null && viewedSnapIds.add(snap.id)) {
                    mergeAndRecomputeSnaps(uid)
                }
            }
        }
    }

    private fun mergeAndRecomputeSnaps(uid: String) {
        _snaps.value = mergeSnapLists(
            incoming = rawIncomingSnaps,
            outgoing = rawOutgoingSnaps,
            viewedIds = viewedSnapIds
        )
        recomputeMemories(uid)
    }

    private fun recomputeMemories(uid: String) {
        _friendMemories.value = KithDomainRules.buildFriendMemoryBubbles(
            currentUserUid = uid,
            friends = _friends.value,
            snaps = _snaps.value
        )
        _groupMemories.value = KithDomainRules.buildGroupMemoryBubbles(
            currentUserUid = uid,
            friends = _friends.value,
            groups = _groups.value,
            snaps = _snaps.value
        )
    }

    private fun detachListeners() {
        listeningUid = null
        listenerManager.stop()
    }

    private fun cacheDecryptedSnap(snapId: String, bundleBytes: ByteArray) {
        snapCache.write(snapId, bundleBytes)
    }

    private suspend fun resolveFreshDriveToken(user: KithUser): String {
        cachedDriveToken?.let { return it }
        if (!user.driveConnected && !drivePrefs.isDriveConnected(user.uid)) {
            error("Connect your Google Drive in Memories -> Settings first")
        }
        return when (val outcome = GoogleDriveAuthHelper.requestDriveAccess(appContext)) {
            is DriveAuthOutcome.Authorized -> {
                cachedDriveToken = outcome.accessToken
                outcome.accessToken
            }
            is DriveAuthOutcome.NeedsConsent -> {
                markDriveNeedsReconnect(user)
                error("Google Drive permission expired. Reconnect Google Drive in Memories -> Settings.")
            }
            is DriveAuthOutcome.Failed -> {
                error("Could not refresh Google Drive access: ${outcome.message}")
            }
        }
    }

    private fun markDriveNeedsReconnect(user: KithUser) {
        cachedDriveToken = null
        drivePrefs.clearConnected(user.uid)
        val current = (_authState.value as? AuthState.Ready)?.user
        if (current != null && current.uid == user.uid && current.driveConnected) {
            _authState.value = AuthState.Ready(current.copy(driveConnected = false))
        }
    }

    private fun readCachedSnap(snap: SnapItem): SnapDecodeResult.Ready? {
        val cached = snapCache.read(snap.id) ?: return null
        return runCatching {
            val decoded = SnapBundleCodec.unpack(cached)
            SnapDecodeResult.Ready(
                mediaType = runCatching { SnapMediaType.valueOf(decoded.manifest.mediaType) }
                    .getOrDefault(snap.mediaType),
                primaryBytes = decoded.primaryMediaBytes,
                reactionBytes = decoded.reactionPhotoBytes,
                caption = decoded.manifest.caption,
                captionDesign = decoded.manifest.captionDesign.normalized(),
                durationMs = decoded.manifest.durationMs,
                pipCorner = runCatching { PipCorner.valueOf(decoded.manifest.pipPosition) }
                    .getOrDefault(snap.pipCorner)
            )
        }.getOrNull()
    }
}

internal fun mergeSnapLists(
    incoming: List<SnapItem>,
    outgoing: List<SnapItem>,
    viewedIds: Set<String>
): List<SnapItem> {
    val resolvedIncoming = incoming.map { snap ->
        if (snap.id in viewedIds && !snap.viewedByMe) snap.copy(viewedByMe = true) else snap
    }
    val resolvedOutgoing = outgoing.map { snap ->
        if (!snap.viewedByMe) snap.copy(viewedByMe = true) else snap
    }
    return (resolvedIncoming + resolvedOutgoing)
        .associateBy { it.id }
        .values
        .sortedByDescending { it.createdAtEpochMs }
}

internal suspend fun <T> executeDriveUploadWithRefresh(
    initialToken: String,
    requestFreshToken: suspend () -> DriveAuthOutcome,
    onTokenRefreshed: (String) -> Unit,
    onNeedsConsent: () -> Unit,
    upload: suspend (String) -> T
): T {
    return try {
        upload(initialToken)
    } catch (err: DriveHttpException) {
        if (err.statusCode != 401) throw err
        when (val outcome = requestFreshToken()) {
            is DriveAuthOutcome.Authorized -> {
                if (outcome.accessToken == initialToken) throw err
                onTokenRefreshed(outcome.accessToken)
                upload(outcome.accessToken)
            }
            is DriveAuthOutcome.NeedsConsent -> {
                onNeedsConsent()
                error("Google Drive permission expired. Reconnect Google Drive in Memories -> Settings.")
            }
            is DriveAuthOutcome.Failed -> {
                error("Could not refresh Google Drive access: ${outcome.message}")
            }
        }
    }
}

internal data class FriendTransactionPlan(
    val myNextStatus: FriendStatus,
    val theirNextStatus: FriendStatus?
)

internal fun planAddFriendTransaction(
    myStatus: FriendStatus?,
    theirStatus: FriendStatus?
): FriendTransactionPlan = when (theirStatus) {
    FriendStatus.ACTIVE -> FriendTransactionPlan(
        myNextStatus = FriendStatus.ACTIVE,
        theirNextStatus = null
    )
    FriendStatus.REQUESTED -> FriendTransactionPlan(
        // The peer already initiated a request to us; entering their code accepts it.
        myNextStatus = FriendStatus.ACTIVE,
        theirNextStatus = FriendStatus.ACTIVE
    )
    FriendStatus.PENDING -> FriendTransactionPlan(
        // Keep the existing PENDING request untouched so a duplicate tap cannot self-accept.
        myNextStatus = FriendStatus.REQUESTED,
        theirNextStatus = null
    )
    FriendStatus.REMOVED, null -> FriendTransactionPlan(
        myNextStatus = FriendStatus.REQUESTED,
        theirNextStatus = FriendStatus.PENDING
    )
}

