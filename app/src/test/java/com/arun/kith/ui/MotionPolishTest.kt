package com.arun.kith.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.arun.kith.data.model.AuthState
import com.arun.kith.data.model.KithUser
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.data.model.SnapItem
import com.arun.kith.ui.screens.AuthGateScreen
import com.arun.kith.ui.screens.InboxScreen
import com.arun.kith.ui.screens.MemoriesScreen
import com.arun.kith.ui.theme.AppearanceMode
import com.arun.kith.ui.theme.KithTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class MotionPolishTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun authGateTransitionsCalmlyAcrossStatesAndErrors() {
        var authState by mutableStateOf<AuthState>(AuthState.Loading)
        var statusMessage by mutableStateOf<String?>(null)

        composeRule.setContent {
            KithTheme(AppearanceMode.DARK) {
                AuthGateScreen(
                    authState = authState,
                    isFirebaseConfigured = true,
                    statusMessage = statusMessage,
                    onGoogleIdToken = {},
                    onRedeemInviteCode = {},
                    onRetry = {},
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("One moment.").assertIsDisplayed()

        composeRule.runOnUiThread {
            authState = AuthState.InviteRequired("tanya@example.com")
            statusMessage = "Invite code required"
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Invite code required").assertIsDisplayed()
        composeRule.onNodeWithText("Unlock Kith").assertIsDisplayed()

        composeRule.runOnUiThread {
            statusMessage = null
        }
        composeRule.waitForIdle()
        assertThat(composeRule.onAllNodesWithText("Invite code required").fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun authReadyStateShowsLoadingInsteadOfFlickeringTheSignInCard() {
        composeRule.setContent {
            KithTheme(AppearanceMode.DARK) {
                AuthGateScreen(
                    authState = AuthState.Ready(
                        KithUser("uid_me", "Arun", "arun@example.com", "KITH-4829")
                    ),
                    isFirebaseConfigured = true,
                    statusMessage = null,
                    onGoogleIdToken = {},
                    onRedeemInviteCode = {},
                    onRetry = {},
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Checking your invite").assertIsDisplayed()
        composeRule.onNodeWithText("Welcome to Kith").assertDoesNotExist()
        composeRule.onNodeWithText("Continue with Google").assertDoesNotExist()
    }

    @Test
    fun authLoadingCardIsCenteredAndDoesNotStackSignIn() {
        composeRule.setContent {
            KithTheme(AppearanceMode.DARK) {
                AuthGateScreen(
                    authState = AuthState.Loading,
                    isFirebaseConfigured = true,
                    statusMessage = null,
                    onGoogleIdToken = {},
                    onRedeemInviteCode = {},
                    onRetry = {},
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Continue with Google").assertDoesNotExist()
        composeRule.onNodeWithText("Kith").assertDoesNotExist()

        val root = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val title = composeRule.onNodeWithText("Checking your invite")
            .fetchSemanticsNode().boundsInRoot
        assertThat(title.center.x).isWithin(1f).of(root.center.x)
    }

    @Test
    fun memoriesSegmentTransitionShowsAndHidesCreateGroupButton() {
        val me = KithUser("uid_me", "Arun", "arun@example.com", "KITH-4829")
        var segment by mutableStateOf(MemoriesSegment.FRIENDS)

        composeRule.setContent {
            KithTheme(AppearanceMode.DARK) {
                MemoriesScreen(
                    currentUser = me,
                    segment = segment,
                    friendBubbles = emptyList(),
                    groupBubbles = emptyList(),
                    friends = emptyList(),
                    selectedBubbleId = null,
                    generatedInviteCode = null,
                    appearanceMode = AppearanceMode.DARK,
                    paletteStyle = com.arun.kith.ui.theme.PaletteStyle.PASTEL_PURPLE,
                    hapticsEnabled = false,
                    isFirebaseConfigured = false,
                    isCheckingUpdate = false,
                    updateStatus = null,
                    onSelectSegment = { segment = it },
                    onOpenBubble = {},
                    onOpenSnap = {},
                    onCreateInviteCode = {},
                    onAddFriend = {},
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
        composeRule.waitForIdle()
        assertThat(composeRule.onAllNodesWithText("Create Friend Group").fetchSemanticsNodes()).isEmpty()

        composeRule.runOnUiThread { segment = MemoriesSegment.GROUPS }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Create Friend Group").assertIsDisplayed()

        composeRule.runOnUiThread { segment = MemoriesSegment.FRIENDS }
        composeRule.waitForIdle()
        assertThat(composeRule.onAllNodesWithText("Create Friend Group").fetchSemanticsNodes()).isEmpty()
    }

    @Test
    fun inboxCrossfadesCleanlyBetweenEmptyAndPopulatedList() {
        val me = KithUser("uid_me", "Arun", "arun@example.com", "KITH-4829")
        var snaps by mutableStateOf<List<SnapItem>>(emptyList())

        composeRule.setContent {
            KithTheme(AppearanceMode.DARK) {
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
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Your circle is quiet").assertIsDisplayed()

        composeRule.runOnUiThread {
            snaps = listOf(
                SnapItem(
                    id = "s_anim",
                    senderUid = "uid_ria",
                    senderName = "Ria",
                    recipientUids = listOf("uid_me"),
                    mediaType = SnapMediaType.DUAL_PHOTO,
                    createdAtEpochMs = System.currentTimeMillis()
                )
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Ria").assertIsDisplayed()
        assertThat(composeRule.onAllNodesWithText("Your circle is quiet").fetchSemanticsNodes()).isEmpty()
    }
}
