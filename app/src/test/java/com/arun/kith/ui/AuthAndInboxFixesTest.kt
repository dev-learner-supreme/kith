package com.arun.kith.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.arun.kith.data.model.AuthState
import com.arun.kith.data.model.KithUser
import com.arun.kith.data.model.SnapDecodeResult
import com.arun.kith.data.model.SnapItem
import com.arun.kith.data.model.SnapMediaType
import com.arun.kith.ui.screens.AuthGateScreen
import com.arun.kith.ui.screens.InboxScreen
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
                    onSnapBack = {},
                    onSetReaction = { _, _ -> }
                )
            }
        }

        composeTestRule.onNodeWithContentDescription("Close").assertIsDisplayed()
        assertThat(composeTestRule.onAllNodesWithText("Love").fetchSemanticsNodes()).isEmpty()
        assertThat(composeTestRule.onAllNodesWithText("Snap Back to Arun").fetchSemanticsNodes()).isEmpty()
    }
}
