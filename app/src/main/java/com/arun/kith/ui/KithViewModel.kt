package com.arun.kith.ui

import android.content.Context

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.arun.kith.BuildConfig
import com.arun.kith.camera.PhotoAdjustments
import com.arun.kith.diagnostics.Diagnostics
import com.arun.kith.data.model.AuthState
import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.data.model.Friend
import com.arun.kith.data.model.FriendGroup
import com.arun.kith.data.model.FriendStatus
import com.arun.kith.data.model.KithDomainRules
import com.arun.kith.data.model.MemoryBubble
import com.arun.kith.data.model.PipCorner
import com.arun.kith.data.model.SnapDecodeResult
import com.arun.kith.data.model.SnapItem
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.data.export.MemoryExporter
import com.arun.kith.data.outbox.PendingSend
import com.arun.kith.data.repository.KithRepository
import com.arun.kith.data.repository.SyncHealth
import com.arun.kith.ui.media.SnapMediaCache
import com.arun.kith.ui.theme.AppearanceMode
import com.arun.kith.ui.theme.PaletteStyle
import com.arun.kith.ui.theme.ThemePreferences
import com.arun.kith.update.ApkDownloadResult
import com.arun.kith.update.GitHubReleaseUpdater
import com.arun.kith.update.ReleaseManifest
import com.arun.kith.update.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

enum class KithTab {
    INBOX,
    CAMERA,
    MEMORIES
}

enum class MemoriesSegment {
    FRIENDS,
    GROUPS
}

data class CameraDraftState(
    val mediaType: SnapMediaType = SnapMediaType.DUAL_PHOTO,
    val pipCorner: PipCorner = PipCorner.TOP_LEFT,
    val primaryFront: Boolean = false,
    val caption: String = "",
    val captionDesign: CaptionDesign = CaptionDesign(),
    val preselectedFriendUid: String? = null,
    val capturedBytes: ByteArray? = null,
    val reactionBytes: ByteArray? = null,
    val capturedDurationMs: Long = 0L,
    val concurrentDualSupported: Boolean? = null,
    val hueDegrees: Float = 0f,
    val exposureEv: Float = 0f
)

enum class MemoryTileStatus {
    LOADING,
    READY,
    LOCKED,
    ERROR
}

data class MemoryTileState(
    val snapId: String,
    val status: MemoryTileStatus,
    val senderUid: String,
    val senderName: String,
    val caption: String = "",
    val errorMessage: String? = null,
    val version: Int = 0
)

data class KithUiState(
    val activeTab: KithTab = KithTab.CAMERA,
    val memoriesSegment: MemoriesSegment = MemoriesSegment.FRIENDS,
    val selectedBubbleId: String? = null,
    val bubbleTileStates: Map<String, MemoryTileState> = emptyMap(),
    val activeMemorySnapId: String? = null,
    val activeSnapViewerId: String? = null,
    val activeSnapDecode: SnapDecodeResult? = null,
    val isDecodingSnap: Boolean = false,
    val seenByNames: List<String> = emptyList(),
    val seenByLoaded: Boolean = false,
    val generatedInviteCode: String? = null,
    val appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    val paletteStyle: PaletteStyle = PaletteStyle.PASTEL_PURPLE,
    val hapticsEnabled: Boolean = true,
    val cameraDraft: CameraDraftState = CameraDraftState(),
    val statusMessage: String? = null,
    val updateStatus: UpdateCheckResult? = null,
    val isCheckingUpdate: Boolean = false,
    val downloadedApkPath: String? = null
)

class KithViewModel(
    private val repository: KithRepository,
    private val themePreferences: ThemePreferences? = null,
    private val updater: GitHubReleaseUpdater = GitHubReleaseUpdater(),
    private val updateChecker: suspend (String, Int) -> UpdateCheckResult =
        { url, code -> updater.checkForUpdate(url, code) },
    private val mediaCache: SnapMediaCache = SnapMediaCache(),
    private val appContext: Context? = null
) : ViewModel() {

    private var autoUpdateCheckStarted = false
    private var bubblePrefetchJob: Job? = null

    val authState: StateFlow<AuthState> = repository.authState
    val friends: StateFlow<List<Friend>> = repository.friends
    val groups: StateFlow<List<FriendGroup>> = repository.groups
    val snaps: StateFlow<List<SnapItem>> = repository.snaps
    val friendMemories: StateFlow<List<MemoryBubble>> = repository.friendMemories
    val groupMemories: StateFlow<List<MemoryBubble>> = repository.groupMemories
    val syncHealth: StateFlow<SyncHealth> = repository.syncHealth
    val isFirebaseConfigured: Boolean = repository.isFirebaseConfigured

    private val _uiState = MutableStateFlow(
        KithUiState(
            appearanceMode = themePreferences?.loadAppearanceMode() ?: AppearanceMode.SYSTEM,
            paletteStyle = themePreferences?.loadPaletteStyle() ?: PaletteStyle.PASTEL_PURPLE,
            hapticsEnabled = themePreferences?.loadHapticsEnabled() ?: true
        )
    )
    val uiState: StateFlow<KithUiState> = _uiState.asStateFlow()

    val activeFriends: StateFlow<List<Friend>> = friends
        .combine(_uiState) { list, _ -> list.filter { it.status == FriendStatus.ACTIVE } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Active, requested and pending friends, for the Manage Friends sheet. */
    val allFriends: StateFlow<List<Friend>> = friends
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun selectTab(tab: KithTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectMemoriesSegment(segment: MemoriesSegment) {
        _uiState.update { it.copy(memoriesSegment = segment, selectedBubbleId = null) }
    }

    fun openBubble(bubbleId: String?) {
        bubblePrefetchJob?.cancel()
        if (bubbleId == null) {
            _uiState.update {
                it.copy(
                    selectedBubbleId = null,
                    bubbleTileStates = emptyMap(),
                    activeMemorySnapId = null
                )
            }
            return
        }
        val bubble = (friendMemories.value + groupMemories.value).firstOrNull { it.id == bubbleId }
        val initialTiles = bubble?.snaps.orEmpty().associate { snap ->
            val cachedReady = mediaCache.getDecoded(snap.id)
            val cachedThumb = mediaCache.getThumbnail(snap.id)
            val status = if (cachedThumb != null) MemoryTileStatus.READY else MemoryTileStatus.LOADING
            snap.id to MemoryTileState(
                snapId = snap.id,
                status = status,
                senderUid = snap.senderUid,
                senderName = snap.senderName,
                caption = cachedReady?.caption ?: snap.caption,
                version = if (cachedThumb != null) 1 else 0
            )
        }
        _uiState.update {
            it.copy(
                selectedBubbleId = bubbleId,
                bubbleTileStates = initialTiles,
                activeMemorySnapId = null
            )
        }
        if (bubble != null && bubble.snaps.isNotEmpty()) {
            startBubbleAutoDecrypt(bubble.id, bubble.snaps)
        }
    }

    fun openMemorySnapViewer(snapId: String?) {
        _uiState.update { it.copy(activeMemorySnapId = snapId) }
    }

    fun getMemoryThumbnail(snapId: String): Bitmap? = mediaCache.getThumbnail(snapId)

    fun getCachedDecodedSnap(snapId: String): SnapDecodeResult.Ready? = mediaCache.getDecoded(snapId)

    fun getFullMemoryBitmap(snapId: String): Bitmap? = mediaCache.getFullBitmap(snapId)

    fun putFullMemoryBitmap(snapId: String, bitmap: Bitmap) {
        mediaCache.putFullBitmap(snapId, bitmap)
    }

    suspend fun loadSnapForPager(snap: SnapItem): SnapDecodeResult {
        mediaCache.getDecoded(snap.id)?.let { cached ->
            if (cached.mediaType == SnapMediaType.DUAL_PHOTO && mediaCache.getFullBitmap(snap.id) == null) {
                withContext(Dispatchers.Default) {
                    android.graphics.BitmapFactory.decodeByteArray(
                        cached.primaryBytes,
                        0,
                        cached.primaryBytes.size
                    )?.let { mediaCache.putFullBitmap(snap.id, it) }
                }
            }
            return cached
        }
        val result = repository.loadSnapMedia(snap)
        if (result is SnapDecodeResult.Ready) {
            mediaCache.getOrCreateThumbnail(snap.id, result)
            if (result.mediaType == SnapMediaType.DUAL_PHOTO && mediaCache.getFullBitmap(snap.id) == null) {
                withContext(Dispatchers.Default) {
                    android.graphics.BitmapFactory.decodeByteArray(
                        result.primaryBytes,
                        0,
                        result.primaryBytes.size
                    )?.let { mediaCache.putFullBitmap(snap.id, it) }
                }
            }
            updateTileState(snap, result)
        } else {
            updateTileState(snap, result)
        }
        return result
    }

    suspend fun unlockMemorySnap(snap: SnapItem, passphrase: String): SnapDecodeResult {
        val result = repository.loadSnapMedia(snap, overridePassphrase = passphrase)
        if (result is SnapDecodeResult.Ready) {
            mediaCache.getOrCreateThumbnail(snap.id, result)
            updateTileState(snap, result)
            val currentBubbleId = _uiState.value.selectedBubbleId
            if (currentBubbleId != null) {
                val sameSenderLocked = (friendMemories.value + groupMemories.value)
                    .firstOrNull { it.id == currentBubbleId }
                    ?.snaps
                    ?.filter { candidate ->
                        candidate.id != snap.id &&
                            candidate.senderUid == snap.senderUid &&
                            _uiState.value.bubbleTileStates[candidate.id]?.status == MemoryTileStatus.LOCKED
                    }
                    .orEmpty()
                if (sameSenderLocked.isNotEmpty()) {
                    viewModelScope.launch(Dispatchers.IO) {
                        val gate = Semaphore(2)
                        coroutineScope {
                            sameSenderLocked.map { candidate ->
                                async {
                                    gate.withPermit {
                                        decryptSingleTile(currentBubbleId, candidate)
                                    }
                                }
                            }.awaitAll()
                        }
                    }
                }
            }
        } else {
            updateTileState(snap, result)
        }
        return result
    }

    private fun startBubbleAutoDecrypt(bubbleId: String, bubbleSnaps: List<SnapItem>) {
        val (cachedFirst, remoteLater) = bubbleSnaps.partition { snap ->
            mediaCache.getDecoded(snap.id) != null || repository.hasCachedSnap(snap.id)
        }
        bubblePrefetchJob = viewModelScope.launch(Dispatchers.IO) {
            for (snap in cachedFirst) {
                if (_uiState.value.selectedBubbleId != bubbleId) return@launch
                decryptSingleTile(bubbleId, snap)
            }
            val semaphore = Semaphore(2)
            coroutineScope {
                remoteLater.map { snap ->
                    async {
                        semaphore.withPermit {
                            if (_uiState.value.selectedBubbleId == bubbleId) {
                                decryptSingleTile(bubbleId, snap)
                            }
                        }
                    }
                }.awaitAll()
            }
        }
    }

    private suspend fun decryptSingleTile(bubbleId: String, snap: SnapItem) {
        if (_uiState.value.selectedBubbleId != bubbleId) return
        val result = mediaCache.getDecoded(snap.id) ?: repository.loadSnapMedia(snap)
        if (result is SnapDecodeResult.Ready) {
            mediaCache.getOrCreateThumbnail(snap.id, result)
        }
        if (_uiState.value.selectedBubbleId == bubbleId) {
            updateTileState(snap, result)
        }
    }

    private fun updateTileState(snap: SnapItem, result: SnapDecodeResult) {
        _uiState.update { state ->
            if (snap.id !in state.bubbleTileStates && state.selectedBubbleId == null) {
                return@update state
            }
            val previousVersion = state.bubbleTileStates[snap.id]?.version ?: 0
            val nextTile = when (result) {
                is SnapDecodeResult.Ready -> MemoryTileState(
                    snapId = snap.id,
                    status = MemoryTileStatus.READY,
                    senderUid = snap.senderUid,
                    senderName = snap.senderName,
                    caption = result.caption,
                    version = previousVersion + 1
                )
                is SnapDecodeResult.PassphraseRequired -> MemoryTileState(
                    snapId = snap.id,
                    status = MemoryTileStatus.LOCKED,
                    senderUid = snap.senderUid,
                    senderName = snap.senderName,
                    version = previousVersion + 1
                )
                is SnapDecodeResult.Error -> MemoryTileState(
                    snapId = snap.id,
                    status = MemoryTileStatus.ERROR,
                    senderUid = snap.senderUid,
                    senderName = snap.senderName,
                    errorMessage = result.message,
                    version = previousVersion + 1
                )
            }
            state.copy(bubbleTileStates = state.bubbleTileStates + (snap.id to nextTile))
        }
    }

    fun exportMemories(uri: android.net.Uri) {
        val context = appContext ?: return
        val currentSnaps = snaps.value
        viewModelScope.launch {
            _uiState.update { it.copy(statusMessage = "Exporting ${currentSnaps.size} moments...") }
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: error("Could not open the export file")
                    stream.use { MemoryExporter.write(repository, currentSnaps, it) }
                }
            }
            result.fold(
                onSuccess = { export ->
                    _uiState.update {
                        it.copy(
                            statusMessage = buildString {
                                append("Exported ${export.exported} moments")
                                if (export.skipped > 0) append(", skipped ${export.skipped}")
                            }
                        )
                    }
                },
                onFailure = { err ->
                    Diagnostics.recordCaughtError("export", err)
                    _uiState.update {
                        it.copy(statusMessage = err.message ?: "Export failed")
                    }
                }
            )
        }
    }

    fun refreshInbox() {
        viewModelScope.launch { repository.refreshIncomingSnaps() }
    }

    fun retrySync() {
        repository.retrySync()
    }

    fun dismissSnap(snapId: String) {
        viewModelScope.launch {
            repository.markSnapViewed(snapId).onFailure { err ->
                Diagnostics.recordCaughtError("dismiss", err)
                _uiState.update { it.copy(statusMessage = err.message ?: "Could not dismiss snap") }
            }
        }
    }

    fun clearInbox() {
        viewModelScope.launch {
            val user = (repository.authState.value as? AuthState.Ready)?.user ?: return@launch
            val ids = snaps.value
                .filter { it.senderUid != user.uid && !it.viewedByMe }
                .map { it.id }
            var failure: Throwable? = null
            for (id in ids) {
                repository.markSnapViewed(id).onFailure { failure = it }
            }
            _uiState.update {
                it.copy(
                    statusMessage = failure?.message ?: if (ids.isEmpty()) null else "Inbox cleared"
                )
            }
        }
    }

    fun openSnapViewer(snapId: String?) {
        _uiState.update {
            it.copy(
                activeSnapViewerId = snapId,
                activeSnapDecode = null,
                isDecodingSnap = snapId != null,
                seenByNames = emptyList(),
                seenByLoaded = snapId == null
            )
        }
        if (snapId != null) {
            viewModelScope.launch {
                repository.markSnapViewed(snapId)
                val snap = snaps.value.firstOrNull { it.id == snapId }
                if (snap != null) {
                    val me = (authState.value as? AuthState.Ready)?.user?.uid
                    if (me != null && snap.senderUid == me) {
                        viewModelScope.launch {
                            repository.loadSeenReceipts(snapId).onSuccess { receipts ->
                                val names = receipts.map { receipt ->
                                    friends.value.firstOrNull { it.uid == receipt.uid }?.displayName
                                        ?: "A friend"
                                }.distinct()
                                if (_uiState.value.activeSnapViewerId == snapId) {
                                    _uiState.update {
                                        it.copy(seenByNames = names, seenByLoaded = true)
                                    }
                                }
                            }.onFailure {
                                if (_uiState.value.activeSnapViewerId == snapId) {
                                    _uiState.update { it.copy(seenByLoaded = true) }
                                }
                            }
                        }
                    }
                    val decoded = repository.loadSnapMedia(snap)
                    if (decoded is SnapDecodeResult.Error) {
                        Diagnostics.recordCaughtError(
                            "snap-decode",
                            IllegalStateException(decoded.message)
                        )
                    }
                    _uiState.update { it.copy(isDecodingSnap = false, activeSnapDecode = decoded) }
                } else {
                    _uiState.update { it.copy(isDecodingSnap = false) }
                }
            }
        }
    }

    fun retryDecryptActiveSnap(passphrase: String) {
        val snapId = _uiState.value.activeSnapViewerId ?: return
        val snap = snaps.value.firstOrNull { it.id == snapId } ?: return
        _uiState.update { it.copy(isDecodingSnap = true) }
        viewModelScope.launch {
            val decoded = repository.loadSnapMedia(snap, overridePassphrase = passphrase)
            _uiState.update { it.copy(isDecodingSnap = false, activeSnapDecode = decoded) }
        }
    }

    fun createAppInviteCode() {
        viewModelScope.launch {
            repository.createAppInviteCode().fold(
                onSuccess = { code ->
                    _uiState.update {
                        it.copy(
                            generatedInviteCode = code,
                            statusMessage = "Invite code $code ready"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(statusMessage = err.message ?: "Could not generate invite code")
                    }
                }
            )
        }
    }

    fun redeemAppInviteCode(inviteCode: String) {
        viewModelScope.launch {
            repository.redeemAppInviteCode(inviteCode).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            statusMessage = "You're in. Add a friend and set a shared password."
                        )
                    }
                },
                onFailure = { err ->
                    Diagnostics.recordCaughtError("invite", err)
                    _uiState.update {
                        it.copy(statusMessage = err.message ?: "Invalid invite code")
                    }
                }
            )
        }
    }

    fun snapBackTo(friendUid: String, preloadedCaption: String? = null) {
        val sanitized = preloadedCaption
            ?.let(KithDomainRules::sanitizeCaptionInput)
            ?.takeIf { it.isNotBlank() }
        _uiState.update {
            it.copy(
                activeSnapViewerId = null,
                activeSnapDecode = null,
                isDecodingSnap = false,
                activeTab = KithTab.CAMERA,
                cameraDraft = it.cameraDraft.copy(
                    preselectedFriendUid = friendUid,
                    caption = sanitized ?: "",
                    captionDesign = if (sanitized != null) {
                        CaptionDesign(scale = 1.4f).normalized()
                    } else {
                        CaptionDesign()
                    }
                )
            )
        }
    }

    fun setMediaType(mediaType: SnapMediaType) {
        _uiState.update {
            if (it.cameraDraft.capturedBytes != null) {
                it
            } else {
                it.copy(cameraDraft = it.cameraDraft.copy(mediaType = mediaType))
            }
        }
    }

    fun togglePrimaryCamera() {
        _uiState.update {
            it.copy(cameraDraft = it.cameraDraft.copy(primaryFront = !it.cameraDraft.primaryFront))
        }
    }

    fun setPrimaryFront(front: Boolean) {
        _uiState.update {
            it.copy(cameraDraft = it.cameraDraft.copy(primaryFront = front))
        }
    }

    fun togglePipCorner() {
        _uiState.update {
            val next = if (it.cameraDraft.pipCorner == PipCorner.TOP_LEFT) {
                PipCorner.TOP_RIGHT
            } else {
                PipCorner.TOP_LEFT
            }
            it.copy(cameraDraft = it.cameraDraft.copy(pipCorner = next))
        }
    }

    fun setConcurrentDualSupport(supported: Boolean) {
        _uiState.update {
            it.copy(cameraDraft = it.cameraDraft.copy(concurrentDualSupported = supported))
        }
    }

    fun updateCaption(rawCaption: String) {
        val sanitized = KithDomainRules.sanitizeCaptionInput(rawCaption)
        _uiState.update {
            it.copy(cameraDraft = it.cameraDraft.copy(caption = sanitized))
        }
    }

    fun setCaptionDesign(design: CaptionDesign) {
        _uiState.update {
            it.copy(cameraDraft = it.cameraDraft.copy(captionDesign = design.normalized()))
        }
    }

    fun updatePhotoAdjustments(hueDegrees: Float, exposureEv: Float) {
        _uiState.update {
            it.copy(
                cameraDraft = it.cameraDraft.copy(
                    hueDegrees = hueDegrees.coerceIn(
                        PhotoAdjustments.MIN_HUE_DEGREES,
                        PhotoAdjustments.MAX_HUE_DEGREES
                    ),
                    exposureEv = exposureEv.coerceIn(
                        PhotoAdjustments.MIN_EXPOSURE_EV,
                        PhotoAdjustments.MAX_EXPOSURE_EV
                    )
                )
            )
        }
    }

    fun onMediaCaptured(
        primaryBytes: ByteArray,
        reactionBytes: ByteArray?,
        durationMs: Long
    ) {
        _uiState.update {
            it.copy(
                cameraDraft = it.cameraDraft.copy(
                    capturedBytes = primaryBytes,
                    reactionBytes = reactionBytes,
                    capturedDurationMs = KithDomainRules.clampVideoDurationMs(durationMs),
                    hueDegrees = 0f,
                    exposureEv = 0f
                )
            )
        }
    }

    fun discardCapture() {
        _uiState.update {
            it.copy(
                cameraDraft = CameraDraftState(
                    mediaType = it.cameraDraft.mediaType,
                    pipCorner = it.cameraDraft.pipCorner,
                    primaryFront = it.cameraDraft.primaryFront,
                    captionDesign = CaptionDesign(),
                    concurrentDualSupported = it.cameraDraft.concurrentDualSupported
                )
            )
        }
    }

    fun sendCapturedSnap(recipientFriendUids: List<String>, groupId: String?) {
        val draft = _uiState.value.cameraDraft
        val bytes = draft.capturedBytes
        if (bytes == null || bytes.isEmpty()) {
            reportError("Capture a photo or video before sending.")
            return
        }
        Diagnostics.breadcrumb("send:start")
        viewModelScope.launch {
            val primaryToSend = if (
                draft.mediaType == SnapMediaType.DUAL_PHOTO &&
                !PhotoAdjustments.isIdentity(draft.hueDegrees, draft.exposureEv)
            ) {
                withContext(Dispatchers.Default) {
                    PhotoAdjustments.applyToJpegBytes(
                        bytes,
                        draft.hueDegrees,
                        draft.exposureEv
                    )
                }
            } else {
                bytes
            }
            val pending = PendingSend(
                id = java.util.UUID.randomUUID().toString(),
                mediaType = draft.mediaType,
                primaryBytes = primaryToSend,
                reactionBytes = draft.reactionBytes,
                caption = draft.caption,
                captionDesign = draft.captionDesign,
                durationMs = draft.capturedDurationMs,
                pipCorner = draft.pipCorner,
                recipientFriendUids = recipientFriendUids,
                groupId = groupId,
                createdAtEpochMs = System.currentTimeMillis()
            )

            suspend fun finishDraft(message: String) {
                _uiState.update {
                    it.copy(
                        cameraDraft = CameraDraftState(
                            mediaType = draft.mediaType,
                            pipCorner = draft.pipCorner,
                            primaryFront = draft.primaryFront,
                            captionDesign = CaptionDesign(),
                            concurrentDualSupported = draft.concurrentDualSupported
                        ),
                        statusMessage = message
                    )
                }
            }

            suspend fun queuePending(reason: String) {
                repository.enqueuePendingSend(pending).fold(
                    onSuccess = {
                        Diagnostics.breadcrumb("send:queued")
                        finishDraft("$reason It will send when you are online.")
                    },
                    onFailure = { err ->
                        Diagnostics.recordCaughtError("outbox", err)
                        _uiState.update {
                            it.copy(statusMessage = "Could not save the snap to the outbox: ${err.message}")
                        }
                    }
                )
            }

            if (!repository.isNetworkAvailable()) {
                queuePending("Saved to outbox.")
                return@launch
            }

            val result = repository.sendSnap(
                mediaType = draft.mediaType,
                primaryBytes = primaryToSend,
                reactionBytes = draft.reactionBytes,
                caption = draft.caption,
                captionDesign = draft.captionDesign,
                durationMs = draft.capturedDurationMs,
                pipCorner = draft.pipCorner,
                recipientFriendUids = recipientFriendUids,
                groupId = groupId
            )
            result.fold(
                onSuccess = {
                    Diagnostics.breadcrumb("send:success")
                    finishDraft(
                        if (draft.mediaType == SnapMediaType.VIDEO_PIP) {
                            "3s clip encrypted and sent"
                        } else {
                            "Snap encrypted and sent"
                        }
                    )
                },
                onFailure = { err ->
                    if (repository.isQueueableSendFailure(err)) {
                        queuePending("Connection lost. Saved to outbox.")
                    } else {
                        Diagnostics.recordCaughtError("send", err)
                        _uiState.update { it.copy(statusMessage = err.message ?: "Failed to send snap") }
                    }
                }
            )
        }
    }

    fun addFriend(friendCode: String) {
        viewModelScope.launch {
            repository.addFriendByCode(friendCode).fold(
                onSuccess = { friend ->
                    val message = when (friend.status) {
                        FriendStatus.REQUESTED ->
                            "Request sent to ${friend.displayName}. They need to accept."
                        else -> "Added ${friend.displayName}"
                    }
                    _uiState.update { it.copy(statusMessage = message) }
                },
                onFailure = { err ->
                    Diagnostics.recordCaughtError("friend-add", err)
                    _uiState.update { it.copy(statusMessage = err.message ?: "Could not add friend") }
                }
            )
        }
    }

    fun acceptFriendRequest(friendUid: String) {
        viewModelScope.launch {
            repository.acceptFriendRequest(friendUid).fold(
                onSuccess = {
                    _uiState.update { it.copy(statusMessage = "Friend added") }
                },
                onFailure = { err ->
                    Diagnostics.recordCaughtError("friend-accept", err)
                    _uiState.update {
                        it.copy(statusMessage = err.message ?: "Could not accept request")
                    }
                }
            )
        }
    }

    fun declineFriendRequest(friendUid: String) {
        viewModelScope.launch {
            repository.declineFriendRequest(friendUid).fold(
                onSuccess = {
                    _uiState.update { it.copy(statusMessage = "Request declined") }
                },
                onFailure = { err ->
                    Diagnostics.recordCaughtError("friend-decline", err)
                    _uiState.update {
                        it.copy(statusMessage = err.message ?: "Could not decline request")
                    }
                }
            )
        }
    }

    fun removeFriend(friendUid: String) {
        viewModelScope.launch {
            repository.removeFriend(friendUid).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            selectedBubbleId = null,
                            statusMessage = "Friend removed and memory bubble hidden"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusMessage = err.message ?: "Could not remove friend") }
                }
            )
        }
    }

    fun setFriendPassphrase(friendUid: String, passphrase: String) {
        viewModelScope.launch {
            repository.setFriendPassphrase(friendUid, passphrase).fold(
                onSuccess = {
                    _uiState.update { it.copy(statusMessage = "Saved encryption password locally") }
                    val openBubbleId = _uiState.value.selectedBubbleId
                    if (openBubbleId != null) {
                        val locked = (friendMemories.value + groupMemories.value)
                            .firstOrNull { it.id == openBubbleId }
                            ?.snaps
                            ?.filter { s ->
                                s.senderUid == friendUid &&
                                    _uiState.value.bubbleTileStates[s.id]?.status == MemoryTileStatus.LOCKED
                            }
                            .orEmpty()
                        if (locked.isNotEmpty()) {
                            viewModelScope.launch(Dispatchers.IO) {
                                locked.forEach { decryptSingleTile(openBubbleId, it) }
                            }
                        }
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusMessage = err.message ?: "Could not save password") }
                }
            )
        }
    }

    fun createGroup(name: String, memberUids: List<String>) {
        viewModelScope.launch {
            repository.createGroup(name, memberUids).fold(
                onSuccess = { group ->
                    _uiState.update {
                        it.copy(
                            memoriesSegment = MemoriesSegment.GROUPS,
                            statusMessage = "Created group ${group.name}"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusMessage = err.message ?: "Could not create group") }
                }
            )
        }
    }

    fun connectGoogleDrive(accessToken: String) {
        viewModelScope.launch {
            repository.connectGoogleDrive(accessToken).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(statusMessage = "Connected My Drive/Kith/ for encrypted snaps")
                    }
                },
                onFailure = { err ->
                    Diagnostics.recordCaughtError("drive", err)
                    _uiState.update {
                        it.copy(statusMessage = err.message ?: "Could not connect Google Drive")
                    }
                }
            )
        }
    }

    fun disconnectGoogleDrive() {
        viewModelScope.launch {
            repository.disconnectGoogleDrive()
            _uiState.update { it.copy(statusMessage = "Disconnected Google Drive") }
        }
    }

    fun setReaction(snapId: String, reactionId: String?) {
        viewModelScope.launch {
            repository.setReaction(snapId, reactionId)
        }
    }

    fun signInWithGoogleIdToken(idToken: String) {
        viewModelScope.launch {
            repository.signInWithGoogleIdToken(idToken).onFailure { err ->
                Diagnostics.recordCaughtError("signin", err)
                _uiState.update { it.copy(statusMessage = err.message ?: "Sign-in failed") }
            }
        }
    }

    fun retrySignIn() {
        viewModelScope.launch {
            runCatching { repository.retryBootstrap() }
                .onFailure { Diagnostics.recordCaughtError("auth-retry", it) }
        }
    }

    fun signOut() {
        bubblePrefetchJob?.cancel()
        mediaCache.clear()
        _uiState.update {
            it.copy(
                selectedBubbleId = null,
                bubbleTileStates = emptyMap(),
                activeMemorySnapId = null
            )
        }
        viewModelScope.launch { repository.signOut() }
    }

    fun maybeAutoCheckForUpdates() {
        if (autoUpdateCheckStarted) return
        autoUpdateCheckStarted = true
        checkForAppUpdate(showErrors = false)
    }

    fun checkForAppUpdate(showErrors: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdate = true) }
            val result = updateChecker(
                BuildConfig.RELEASES_VERSION_URL,
                BuildConfig.VERSION_CODE
            )
            _uiState.update {
                it.copy(
                    isCheckingUpdate = false,
                    updateStatus = result,
                    statusMessage = when (result) {
                        is UpdateCheckResult.UpToDate -> "You are on the latest version (${BuildConfig.VERSION_NAME})"
                        is UpdateCheckResult.UpdateAvailable -> "Update ${result.manifest.versionName} available"
                        is UpdateCheckResult.Error ->
                            if (showErrors) result.message else null
                    }
                )
            }
        }
    }

    fun downloadUpdate(context: Context, manifest: ReleaseManifest) {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdate = true) }
            when (val res = updater.downloadAndVerifyApk(context, manifest)) {
                is ApkDownloadResult.Verified -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            downloadedApkPath = res.apkFile.absolutePath,
                            statusMessage = "APK verified with SHA-256"
                        )
                    }
                    context.startActivity(updater.buildInstallIntent(context, res.apkFile))
                }
                is ApkDownloadResult.Failed -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            statusMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun setAppearanceMode(mode: AppearanceMode) {
        themePreferences?.saveAppearanceMode(mode)
        _uiState.update { it.copy(appearanceMode = mode) }
    }

    fun setPaletteStyle(style: PaletteStyle) {
        themePreferences?.savePaletteStyle(style)
        _uiState.update { it.copy(paletteStyle = style) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        themePreferences?.saveHapticsEnabled(enabled)
        _uiState.update { it.copy(hapticsEnabled = enabled) }
    }

    fun reportError(message: String) {
        Diagnostics.breadcrumb("ui:error")
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun showStatusMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    class Factory(
        private val repository: KithRepository,
        private val themePreferences: ThemePreferences? = null,
        private val appContext: Context? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return KithViewModel(repository, themePreferences, appContext = appContext) as T
        }
    }
}
