package com.arun.kith.ui

import android.app.Application
import android.content.ComponentName
import android.content.pm.ActivityInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.arun.kith.KithRoot
import com.arun.kith.MainActivity
import com.arun.kith.data.repository.InMemoryKithRepository
import com.arun.kith.data.model.AuthState
import com.arun.kith.data.model.KithUser
import com.arun.kith.data.model.SnapDecodeResult
import com.arun.kith.data.model.SnapItem
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.ui.screens.AuthGateScreen
import com.arun.kith.ui.screens.InboxScreen
import com.arun.kith.ui.screens.FriendRemovalDialog
import com.arun.kith.ui.screens.MemoriesScreen
import com.arun.kith.ui.MemoriesSegment
import com.arun.kith.ui.theme.AppearanceMode
import com.arun.kith.ui.theme.KithTheme
import com.arun.kith.ui.theme.PaletteStyle
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class AuthAndInboxFixesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun inviteRedeemButtonDisablesWhileInFlightAndResetsOnErrorStatus() {
        var authState by mutableStateOf<AuthState>(AuthState.InviteRequired("friend@example.com"))
        var statusMessage by mutableStateOf<String?>(null)
        var redeemCalls = 0

        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                AuthGateScreen(
                    authState = authState,
                    isFirebaseConfigured = true,
                    statusMessage = statusMessage,
                    onGoogleIdToken = {},
                    onRedeemInviteCode = { redeemCalls++ },
                    onRetry = {},
                    onSignOut = {}
                )
            }
        }

        composeTestRule.onNode(hasSetTextAction()).performScrollTo().performTextInput("JOIN-7X2M")
        composeTestRule.onNodeWithText("Unlock Kith").performScrollTo().assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        assertThat(redeemCalls).isEqualTo(1)
        composeTestRule.onNodeWithText("Unlocking...").assertIsNotEnabled()

        // Error status resets the button so the user can retry with another code.
        statusMessage = "Invalid invite code"
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Unlock Kith").assertIsEnabled()
        composeTestRule.onNodeWithText("Invalid invite code").assertIsDisplayed()
    }

    @Test
    fun authGateClearsLocalErrorWhenAuthStateChanges() {
        var authState by mutableStateOf<AuthState>(AuthState.SignedOut)

        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                AuthGateScreen(
                    authState = authState,
                    isFirebaseConfigured = true,
                    statusMessage = null,
                    onGoogleIdToken = {},
                    onRedeemInviteCode = {},
                    onRetry = {},
                    onSignOut = {}
                )
            }
        }

        authState = AuthState.InviteRequired("friend@example.com")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Enter your invite code").assertIsDisplayed()
        assertThat(composeTestRule.onAllNodesWithText("Google sign-in failed").fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun friendRemovalDialogRemovesOnlyOnConfirm() {
        var removed = false

        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                FriendRemovalDialog(
                    friendName = "Ria",
                    onRemove = { removed = true },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Remove Ria?").assertIsDisplayed()
        assertThat(removed).isFalse()

        composeTestRule.onNodeWithText("Remove").performClick()
        composeTestRule.waitForIdle()
        assertThat(removed).isTrue()
    }

    @Test
    fun friendRemovalDialogCancelKeepsTheFriend() {
        var removed = false
        var dismissed = false

        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                FriendRemovalDialog(
                    friendName = "Ria",
                    onRemove = { removed = true },
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Cancel").performClick()
        composeTestRule.waitForIdle()

        assertThat(dismissed).isTrue()
        assertThat(removed).isFalse()
    }

    @Test
    fun ownSnapViewerHidesReactionsAndSnapBack() {
        val me = KithUser(
            uid = "uid_me",
            displayName = "Arun",
            email = "arun@example.com",
            friendCode = "KITH-4829"
        )
        val ownSnap = SnapItem(
            id = "snap_own",
            senderUid = "uid_me",
            senderName = "Arun",
            recipientUids = listOf("uid_ria"),
            mediaType = SnapMediaType.DUAL_PHOTO,
            caption = "Bench test",
            durationMs = 0L,
            createdAtEpochMs = 1_700_000_000_000L,
            driveFileId = "drive-1",
            viewedByMe = true
        )

        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                InboxScreen(
                    currentUser = me,
                    snaps = listOf(ownSnap),
                    activeSnapId = ownSnap.id,
                    activeSnapDecode = SnapDecodeResult.Error("Preview stub"),
                    isDecodingSnap = false,
                    onOpenSnap = {},
                    onCloseSnap = {},
                    onRetryDecrypt = {},
                    onSnapBack = { _, _ -> },
                    onSetReaction = { _, _ -> }
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Close").assertIsDisplayed()
        assertThat(composeTestRule.onAllNodesWithText("Love").fetchSemanticsNodes()).isEmpty()
        assertThat(composeTestRule.onAllNodesWithText("\u2764\uFE0F").fetchSemanticsNodes()).isEmpty()
        assertThat(composeTestRule.onAllNodesWithText("Snap Back to Arun").fetchSemanticsNodes()).isEmpty()
    }

    @Test
    @Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
    fun manageFriendsSheetDisplaysInlineStatusAndDisablesBlankAdd() {
        var statusMessage by mutableStateOf<String?>(null)
        val submitted = mutableListOf<String>()
        val me = KithUser(
            uid = "uid_me",
            displayName = "Arun",
            email = "arun@example.com",
            friendCode = "KITH-UHEN"
        )

        composeTestRule.setContent {
            KithTheme(AppearanceMode.DARK, PaletteStyle.PASTEL_PURPLE) {
                MemoriesScreen(
                    currentUser = me,
                    segment = MemoriesSegment.FRIENDS,
                    friendBubbles = emptyList(),
                    groupBubbles = emptyList(),
                    friends = emptyList(),
                    selectedBubbleId = null,
                    generatedInviteCode = "JOIN-ABC123",
                    statusMessage = statusMessage,
                    appearanceMode = AppearanceMode.DARK,
                    paletteStyle = PaletteStyle.PASTEL_PURPLE,
                    hapticsEnabled = false,
                    isFirebaseConfigured = true,
                    isCheckingUpdate = false,
                    updateStatus = null,
                    onSelectSegment = {},
                    onOpenBubble = {},
                    onOpenSnap = {},
                    onCreateInviteCode = {},
                    onAddFriend = { code ->
                        submitted += code
                        statusMessage = "No allowlisted friend found for $code"
                    },
                    onAcceptFriendRequest = {},
                    onDeclineFriendRequest = {},
                    onRemoveFriend = {},
                    onSetFriendPassphrase = { _, _ -> },
                    onCreateGroup = { _, _ -> },
                    onConnectGoogleDrive = {},
                    onDisconnectGoogleDrive = {},
                    onSetAppearanceMode = {},
                    onSetPaletteStyle = {},
                    onSetHapticsEnabled = {},
                    onCheckForUpdate = {},
                    onInstallUpdate = { _, _ -> },
                    onExportMemories = {},
                    onSignOut = {}
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Manage Friends").performClick()
        composeTestRule.mainClock.advanceTimeBy(600L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Add").assertIsNotEnabled()

        composeTestRule.onNodeWithText("JOIN-ABC123")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Copied to clipboard").assertExists()
        composeTestRule.onNodeWithText("Share invite").assertIsDisplayed()

        composeTestRule.onNode(hasSetTextAction()).performTextInput("KITH-EUKXNX")
        composeTestRule.onNodeWithText("Add").assertIsEnabled()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.waitForIdle()

        assertThat(submitted).containsExactly("KITH-EUKXNX")
        composeTestRule.onNodeWithText("No allowlisted friend found for KITH-EUKXNX").assertExists()
    }

    @Test
    fun inboxOnlyLabelsDualWhenTheSnapHasAPip() {
        val me = KithUser("uid_me", "Arun", "arun@example.com", "KITH-4829")
        val snaps = listOf(
            SnapItem(
                id = "pip_photo",
                senderUid = "uid_tanya",
                senderName = "Tanya",
                recipientUids = listOf("uid_me"),
                mediaType = SnapMediaType.DUAL_PHOTO,
                hasPip = true,
                createdAtEpochMs = 1_700_000_000_000L
            ),
            SnapItem(
                id = "flat_photo",
                senderUid = "uid_ria",
                senderName = "Ria",
                recipientUids = listOf("uid_me"),
                mediaType = SnapMediaType.DUAL_PHOTO,
                hasPip = false,
                createdAtEpochMs = 1_700_000_100_000L
            ),
            SnapItem(
                id = "clip",
                senderUid = "uid_sam",
                senderName = "Sam",
                recipientUids = listOf("uid_me"),
                mediaType = SnapMediaType.VIDEO_PIP,
                hasPip = true,
                durationMs = 2_800L,
                createdAtEpochMs = 1_700_000_200_000L
            )
        )

        composeTestRule.setContent {
            KithTheme(AppearanceMode.LIGHT, PaletteStyle.PASTEL_PURPLE) {
                InboxScreen(
                    currentUser = me,
                    snaps = snaps,
                    activeSnapId = null,
                    activeSnapDecode = null,
                    isDecodingSnap = false,
                    onOpenSnap = {},
                    onCloseSnap = {},
                    onRetryDecrypt = {},
                    onSnapBack = { _, _ -> },
                    onSetReaction = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onAllNodesWithText("Dual").assertCountEquals(1)
        composeTestRule.onAllNodesWithText("Photo").assertCountEquals(1)
        composeTestRule.onAllNodesWithText("2.8s").assertCountEquals(1)
    }

    @Test
    fun clearInboxDismissesEveryUnopenedSnap() {
        val repo = InMemoryKithRepository(seedSampleData = true)
        composeTestRule.setContent {
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.LIGHT
            )
        }
        composeTestRule.onNodeWithText("Inbox").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Clear").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Your circle is quiet").assertIsDisplayed()
        assertThat(repo.snaps.value.filter { it.senderUid != "uid_me" }.all { it.viewedByMe }).isTrue()
    }

    @Test
    fun notificationOpenRequestSelectsTheInbox() {
        val repo = InMemoryKithRepository(seedSampleData = true)
        composeTestRule.setContent {
            KithRoot(
                repository = repo,
                forcedAppearanceMode = AppearanceMode.LIGHT,
                openInboxRequest = 1
            )
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText(
            "Moments shared directly with you or your groups. No chat threads."
        ).assertIsDisplayed()
    }

    @Test
    fun mainActivityUsesSingleTopForNotificationTaps() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val info = context.packageManager.getActivityInfo(
            ComponentName(context, MainActivity::class.java),
            0
        )
        assertThat(info.launchMode).isEqualTo(ActivityInfo.LAUNCH_SINGLE_TOP)
    }

    @Test
    fun openedInboxSnapLeavesTheQueueAndEmptyStateAppears() {
        val me = KithUser("uid_me", "Arun", "arun@example.com", "KITH-4829")
        var incoming by mutableStateOf(
            SnapItem(
                id = "snap_open_me",
                senderUid = "uid_tanya",
                senderName = "Tanya",
                recipientUids = listOf("uid_me"),
                mediaType = SnapMediaType.DUAL_PHOTO,
                createdAtEpochMs = 1_700_000_000_000L,
                viewedByMe = false
            )
        )

        composeTestRule.setContent {
            KithTheme(AppearanceMode.LIGHT, PaletteStyle.PASTEL_PURPLE) {
                InboxScreen(
                    currentUser = me,
                    snaps = listOf(incoming),
                    activeSnapId = null,
                    activeSnapDecode = null,
                    isDecodingSnap = false,
                    onOpenSnap = {},
                    onCloseSnap = {},
                    onRetryDecrypt = {},
                    onSnapBack = { _, _ -> },
                    onSetReaction = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Tanya").assertIsDisplayed()
        composeTestRule.onNodeWithText("Your circle is quiet").assertDoesNotExist()

        composeTestRule.runOnUiThread { incoming = incoming.copy(viewedByMe = true) }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Tanya").assertDoesNotExist()
        composeTestRule.onNodeWithText("Your circle is quiet").assertIsDisplayed()
    }
}
