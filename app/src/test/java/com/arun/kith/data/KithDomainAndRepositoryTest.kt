package com.arun.kith.data

import com.arun.kith.crypto.InMemoryFriendVault
import com.arun.kith.crypto.KithEnvelopeCrypto
import com.arun.kith.data.cache.InMemorySnapCache
import com.arun.kith.data.model.CaptionDesign
import com.arun.kith.data.model.CaptionFont
import com.arun.kith.data.model.FriendStatus
import com.arun.kith.data.model.KithDomainRules
import com.arun.kith.data.model.PipCorner
import com.arun.kith.data.model.SnapDecodeResult
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.data.repository.FriendTransactionPlan
import com.arun.kith.data.repository.InMemoryKithRepository
import com.arun.kith.data.repository.planAddFriendTransaction
import com.arun.kith.ui.screens.groupAccentColor
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import kotlinx.coroutines.test.runTest
import org.junit.Test

class KithDomainAndRepositoryTest {

    @Test
    fun removingFriendAlsoDropsTheirStoredPassphrase() = runTest {
        val vault = InMemoryFriendVault()
        val repo = InMemoryKithRepository(
            vault = vault,
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
        repo.setFriendPassphrase("uid_dev", listOf("remove", "fixture").joinToString("-"))
        assertThat(vault.hasPassphrase("uid_dev")).isTrue()

        repo.removeFriend("uid_dev").getOrThrow()

        assertThat(vault.hasPassphrase("uid_dev")).isFalse()
        assertThat(repo.friends.value.first { it.uid == "uid_dev" }.status)
            .isEqualTo(FriendStatus.REMOVED)
    }

    @Test
    fun groupAccentIsStableAndFromThePalette() {
        val first = groupAccentColor("group_trip")
        val again = groupAccentColor("group_trip")
        val other = groupAccentColor("group_family")

        assertThat(first).isEqualTo(again)
        assertThat(first).isNotEqualTo(other)
    }

    @Test
    fun clampVideoDuration_enforcesThreeSecondLimit() {
        assertThat(KithDomainRules.clampVideoDurationMs(-200L)).isEqualTo(0L)
        assertThat(KithDomainRules.clampVideoDurationMs(2_450L)).isEqualTo(2_450L)
        assertThat(KithDomainRules.clampVideoDurationMs(3_000L)).isEqualTo(3_000L)
        assertThat(KithDomainRules.clampVideoDurationMs(12_000L)).isEqualTo(3_000L)
    }

    @Test
    fun sendSnap_rejectsMoreThanEightRecipients() = runTest {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )

        val res = repo.sendSnap(
            mediaType = SnapMediaType.DUAL_PHOTO,
            primaryBytes = ByteArray(32) { 1 },
            reactionBytes = null,
            caption = "Too many",
            captionDesign = CaptionDesign(),
            durationMs = 0L,
            pipCorner = PipCorner.TOP_LEFT,
            recipientFriendUids = (1..9).map { "uid_$it" },
            groupId = null
        )

        assertThat(res.isFailure).isTrue()
        assertThat(res.exceptionOrNull()?.message).contains("up to 8 friends")
    }

    @Test
    fun sendSnap_recordsPipOnlyWhenReactionBytesExist() = runTest {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
        repo.setFriendPassphrase("uid_dev", "dev-secret-99")

        val flat = repo.sendSnap(
            mediaType = SnapMediaType.DUAL_PHOTO,
            primaryBytes = ByteArray(16) { 1 },
            reactionBytes = null,
            caption = "Gallery pick",
            captionDesign = CaptionDesign(),
            durationMs = 0L,
            pipCorner = PipCorner.TOP_LEFT,
            recipientFriendUids = listOf("uid_dev"),
            groupId = null
        ).getOrThrow()
        assertThat(flat.hasPip).isFalse()

        val dual = repo.sendSnap(
            mediaType = SnapMediaType.DUAL_PHOTO,
            primaryBytes = ByteArray(16) { 2 },
            reactionBytes = ByteArray(16) { 3 },
            caption = "Front and back",
            captionDesign = CaptionDesign(),
            durationMs = 0L,
            pipCorner = PipCorner.TOP_LEFT,
            recipientFriendUids = listOf("uid_dev"),
            groupId = null
        ).getOrThrow()
        assertThat(dual.hasPip).isTrue()
    }

    @Test
    fun setReactionStoresOneEntryPerRecipient() = runTest {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
        repo.setFriendPassphrase("uid_dev", "dev-secret-99")
        val sent = repo.sendSnap(
            mediaType = SnapMediaType.DUAL_PHOTO,
            primaryBytes = ByteArray(16) { 1 },
            reactionBytes = null,
            caption = "Reaction target",
            captionDesign = CaptionDesign(),
            durationMs = 0L,
            pipCorner = PipCorner.TOP_LEFT,
            recipientFriendUids = listOf("uid_dev"),
            groupId = null
        ).getOrThrow()

        repo.setReaction(sent.id, "heart")
        val reacted = repo.snaps.value.first { it.id == sent.id }
        assertThat(reacted.reactions["uid_me"]).isEqualTo("heart")

        repo.setReaction(sent.id, null)
        val cleared = repo.snaps.value.first { it.id == sent.id }
        assertThat(cleared.reactions).doesNotContainKey("uid_me")
    }

    @Test
    fun captionInput_preservesTypedSpaces_butSendNormalizationTrimsEdges() {
        assertThat(KithDomainRules.sanitizeCaptionInput("looking ")).isEqualTo("looking ")
        assertThat(KithDomainRules.sanitizeCaptionInput("looking good "))
            .isEqualTo("looking good ")
        assertThat(KithDomainRules.sanitizeCaptionInput("  hello   world  "))
            .isEqualTo("  hello   world  ")
        assertThat(KithDomainRules.sanitizeCaption(" looking good ")).isEqualTo("looking good")
        assertThat(KithDomainRules.sanitizeCaptionInput("x".repeat(140))).hasLength(120)
    }

    @Test
    fun addAndRemoveFriend_updatesMemoryBubblesAndHidesRemovedFriend() = runTest {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )

        val initialBubbles = repo.friendMemories.value.map { it.title }
        assertThat(initialBubbles).containsExactly("You & Ria", "You & Sam", "You & Dev")

        // Add Nina by friend code (with whitespace & lowercase to test normalization)
        val addRes = repo.addFriendByCode("  kith-5520 ")
        assertThat(addRes.isSuccess).isTrue()
        assertThat(repo.friendMemories.value.map { it.title }).contains("You & Nina")

        // Remove Sam -> Sam's bubble hides immediately and Sam is removed from groups
        repo.removeFriend("uid_sam")
        assertThat(repo.friendMemories.value.map { it.title }).doesNotContain("You & Sam")
        assertThat(repo.groups.value.first().memberUids).doesNotContain("uid_sam")
    }

    @Test
    fun groupSnapsStaySeparateFromOneOnOneFriendBubbles() = runTest {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )

        val riaBubbleBefore = repo.friendMemories.value.first { it.id == "friend_uid_ria" }
        val groupBubbleBefore = repo.groupMemories.value.first { it.id == "group_grp_weekend" }
        assertThat(riaBubbleBefore.snapCount).isEqualTo(2)
        assertThat(groupBubbleBefore.snapCount).isEqualTo(1)

        // Send a new 3s clip to Weekend Crew (which includes Ria & Sam)
        val sendRes = repo.sendSnap(
            mediaType = SnapMediaType.VIDEO_PIP,
            primaryBytes = ByteArray(32) { 1 },
            reactionBytes = ByteArray(16) { 2 },
            caption = "Group sunset",
            captionDesign = CaptionDesign(),
            durationMs = 7_500L, // Should clamp to 3000ms
            pipCorner = PipCorner.TOP_RIGHT,
            recipientFriendUids = emptyList(),
            groupId = "grp_weekend"
        )
        assertThat(sendRes.isSuccess).isTrue()
        assertThat(sendRes.getOrThrow().durationMs).isEqualTo(3_000L)

        // Group bubble increases by 1; Ria's 1-on-1 bubble count stays unchanged.
        val riaBubbleAfter = repo.friendMemories.value.first { it.id == "friend_uid_ria" }
        val groupBubbleAfter = repo.groupMemories.value.first { it.id == "group_grp_weekend" }
        assertThat(riaBubbleAfter.snapCount).isEqualTo(2)
        assertThat(groupBubbleAfter.snapCount).isEqualTo(2)
    }

    @Test
    fun sendSnap_requiresPassphraseForFriend() = runTest {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )

        // Dev has no encryption password configured in seeded state
        val res = repo.sendSnap(
            mediaType = SnapMediaType.DUAL_PHOTO,
            primaryBytes = ByteArray(32) { 1 },
            reactionBytes = null,
            caption = "Test",
            captionDesign = CaptionDesign(),
            durationMs = 0L,
            pipCorner = PipCorner.TOP_LEFT,
            recipientFriendUids = listOf("uid_dev"),
            groupId = null
        )
        assertThat(res.isFailure).isTrue()

        repo.setFriendPassphrase("uid_dev", "dev-secret-99")
        val retry = repo.sendSnap(
            mediaType = SnapMediaType.DUAL_PHOTO,
            primaryBytes = ByteArray(32) { 1 },
            reactionBytes = null,
            caption = "Test",
            captionDesign = CaptionDesign(),
            durationMs = 0L,
            pipCorner = PipCorner.TOP_LEFT,
            recipientFriendUids = listOf("uid_dev"),
            groupId = null
        )
        assertThat(retry.isSuccess).isTrue()
    }

    @Test
    fun byoDrive_requiredBeforeSending_andReconnectsCleanly() = runTest {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )

        repo.disconnectGoogleDrive()
        val blocked = repo.sendSnap(
            mediaType = SnapMediaType.DUAL_PHOTO,
            primaryBytes = ByteArray(32) { 1 },
            reactionBytes = null,
            caption = "No Drive yet",
            captionDesign = CaptionDesign(),
            durationMs = 0L,
            pipCorner = PipCorner.TOP_LEFT,
            recipientFriendUids = listOf("uid_ria"),
            groupId = null
        )
        assertThat(blocked.isFailure).isTrue()

        val connected = repo.connectGoogleDrive("token-123")
        assertThat(connected.isSuccess).isTrue()
        val sent = repo.sendSnap(
            mediaType = SnapMediaType.DUAL_PHOTO,
            primaryBytes = ByteArray(32) { 1 },
            reactionBytes = null,
            caption = "Saved to My Drive/Kith/",
            captionDesign = CaptionDesign(),
            durationMs = 0L,
            pipCorner = PipCorner.TOP_LEFT,
            recipientFriendUids = listOf("uid_ria"),
            groupId = null
        )
        assertThat(sent.isSuccess).isTrue()
    }

    @Test
    fun captionDesign_normalizesPositionScaleAndRotation() {
        val normalized = CaptionDesign(
            x = -1f,
            y = 2f,
            scale = 10f,
            rotation = -27f
        ).normalized()

        assertThat(normalized.x).isEqualTo(0.04f)
        assertThat(normalized.y).isEqualTo(0.96f)
        assertThat(normalized.scale).isEqualTo(2.2f)
        assertThat(normalized.rotation).isEqualTo(333f)
        assertThat(normalized.colorArgb).isEqualTo(0xFFFFFFFFL)
    }

    @Test
    fun captionDesign_persistsThroughSendAndDecode() = runTest {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )

        val sent = repo.sendSnap(
            mediaType = SnapMediaType.DUAL_PHOTO,
            primaryBytes = ByteArray(32) { 1 },
            reactionBytes = null,
            caption = "Placed high",
            captionDesign = CaptionDesign(
                font = CaptionFont.SCRIPT,
                bold = true,
                underline = true,
                x = 0.3f,
                y = 0.2f,
                scale = 1.3f,
                rotation = 8f,
                colorArgb = 0xFFFFB300L
            ),
            durationMs = 0L,
            pipCorner = PipCorner.TOP_LEFT,
            recipientFriendUids = listOf("uid_ria"),
            groupId = null
        ).getOrThrow()

        assertThat(sent.captionDesign.font).isEqualTo(CaptionFont.SCRIPT)
        assertThat(sent.captionDesign.bold).isTrue()
        val decoded = repo.loadSnapMedia(sent) as SnapDecodeResult.Ready
        assertThat(decoded.captionDesign.font).isEqualTo(CaptionFont.SCRIPT)
        assertThat(decoded.captionDesign.underline).isTrue()
        assertThat(decoded.captionDesign.x).isEqualTo(0.3f)
        assertThat(decoded.captionDesign.colorArgb).isEqualTo(0xFFFFB300L)
    }

    @Test
    fun friendRequestsMustBeAcceptedBeforeASnapCanBeSent() = runTest {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true,
            autoAcceptFriendRequests = false
        )

        val requested = repo.addFriendByCode("KITH-5520").getOrThrow()
        assertThat(requested.displayName).isEqualTo("Nina")
        assertThat(requested.status).isEqualTo(FriendStatus.REQUESTED)
        assertThat(repo.friends.value.filter { it.status == FriendStatus.ACTIVE }.map { it.uid }).doesNotContain("uid_nina")

        repo.setFriendPassphrase(requested.uid, "shared-secret")
        val blocked = repo.sendSnap(
            mediaType = SnapMediaType.DUAL_PHOTO,
            primaryBytes = ByteArray(32) { 2 },
            reactionBytes = null,
            caption = "too early",
            captionDesign = CaptionDesign(),
            durationMs = 0L,
            pipCorner = PipCorner.TOP_LEFT,
            recipientFriendUids = listOf(requested.uid),
            groupId = null
        )
        assertThat(blocked.isFailure).isTrue()
        assertThat(blocked.exceptionOrNull()?.message)
            .isEqualTo("Only accepted friends can receive snaps")

        repo.acceptFriendRequest(requested.uid).getOrThrow()
        assertThat(repo.friends.value.filter { it.status == FriendStatus.ACTIVE }.map { it.uid }).contains("uid_nina")

        val sent = repo.sendSnap(
            mediaType = SnapMediaType.DUAL_PHOTO,
            primaryBytes = ByteArray(32) { 2 },
            reactionBytes = null,
            caption = "welcome",
            captionDesign = CaptionDesign(),
            durationMs = 0L,
            pipCorner = PipCorner.TOP_LEFT,
            recipientFriendUids = listOf(requested.uid),
            groupId = null
        )
        assertThat(sent.isSuccess).isTrue()
    }

    @Test
    fun decliningAFriendRequestHidesTheBubbleAndBlocksSending() = runTest {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true,
            autoAcceptFriendRequests = false
        )
        val requested = repo.addFriendByCode("KITH-5520").getOrThrow()

        repo.declineFriendRequest(requested.uid).getOrThrow()

        val declined = repo.friends.value.first { it.uid == "uid_nina" }
        assertThat(declined.status).isEqualTo(FriendStatus.REMOVED)
        assertThat(repo.friendMemories.value.none { it.id.contains("uid_nina") }).isTrue()
        assertThat(repo.friends.value.filter { it.status == FriendStatus.ACTIVE }.map { it.uid }).doesNotContain("uid_nina")
    }

    @Test
    fun signOutClearsTheDecryptedMediaCache() = runTest {
        val cache = InMemorySnapCache()
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true,
            snapCache = cache
        )
        cache.write("snap_cached", ByteArray(32) { 7 })
        assertThat(cache.size).isEqualTo(1)

        repo.signOut()

        assertThat(cache.size).isEqualTo(0)
        assertThat(cache.read("snap_cached")).isNull()
    }

    @Test
    fun appInviteCode_canOnlyBeRedeemedOnceEvenUnderConcurrentAttempts() = runTest {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )
        val code = repo.createAppInviteCode().getOrThrow()

        val results = withContext(Dispatchers.Default) {
            (1..8).map {
                async { repo.redeemAppInviteCode(code) }
            }.awaitAll()
        }

        assertThat(results.count { it.isSuccess }).isEqualTo(1)
        assertThat(results.count { it.isFailure }).isEqualTo(7)
    }

    @Test
    fun appInviteCode_isSingleUse_andUnlocksSignedOutUser() = runTest {
        val repo = InMemoryKithRepository(
            vault = InMemoryFriendVault(),
            crypto = KithEnvelopeCrypto(defaultIterations = 1_000),
            seedSampleData = true
        )

        val code = repo.createAppInviteCode().getOrThrow()
        assertThat(code).startsWith("JOIN-")

        repo.signOut()
        assertThat(repo.redeemAppInviteCode("JOIN-WRONG").isFailure).isTrue()
        assertThat(repo.redeemAppInviteCode(code).isSuccess).isTrue()
        assertThat(repo.redeemAppInviteCode(code).isFailure).isTrue()
    }

    @Test
    fun planAddFriendTransaction_preventsSelfAcceptingOwnPendingRequest() {
        // Fresh request: initiator -> REQUESTED, peer -> PENDING
        assertThat(planAddFriendTransaction(myStatus = null, theirStatus = null))
            .isEqualTo(FriendTransactionPlan(FriendStatus.REQUESTED, FriendStatus.PENDING))

        // Re-request after decline/removal: initiator -> REQUESTED, peer -> PENDING
        assertThat(planAddFriendTransaction(FriendStatus.REMOVED, FriendStatus.REMOVED))
            .isEqualTo(FriendTransactionPlan(FriendStatus.REQUESTED, FriendStatus.PENDING))

        // Duplicate tap while peer still hasn't replied (their doc is PENDING): must NOT become ACTIVE!
        assertThat(planAddFriendTransaction(FriendStatus.REQUESTED, FriendStatus.PENDING))
            .isEqualTo(FriendTransactionPlan(FriendStatus.REQUESTED, null))

        // Mutual add when peer already requested us (their doc is REQUESTED): both become ACTIVE
        assertThat(planAddFriendTransaction(FriendStatus.PENDING, FriendStatus.REQUESTED))
            .isEqualTo(FriendTransactionPlan(FriendStatus.ACTIVE, FriendStatus.ACTIVE))

        // One-sided reconnect when peer still considers us ACTIVE: own becomes ACTIVE cleanly
        assertThat(planAddFriendTransaction(FriendStatus.REMOVED, FriendStatus.ACTIVE))
            .isEqualTo(FriendTransactionPlan(FriendStatus.ACTIVE, null))
    }
}
