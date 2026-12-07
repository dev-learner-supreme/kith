package com.arun.kith.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.arun.kith.data.model.AuthState
import com.arun.kith.data.prefs.AppIconOption
import com.arun.kith.ui.AppIconBadge
import com.arun.kith.ui.KithMotion
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch

@Composable
fun AuthGateScreen(
    authState: AuthState,
    isFirebaseConfigured: Boolean,
    statusMessage: String?,
    appIcon: AppIconOption = AppIconOption.DEFAULT,
    onGoogleIdToken: (String) -> Unit,
    onRedeemInviteCode: (String) -> Unit,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var localError by remember { mutableStateOf<String?>(null) }
    var inviteCodeInput by remember { mutableStateOf("") }
    var isRedeemingInvite by remember { mutableStateOf(false) }
    val errorText = localError ?: statusMessage

    LaunchedEffect(authState) {
        localError = null
        isRedeemingInvite = false
    }
    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            isRedeemingInvite = false
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            MaterialTheme.colorScheme.background
                        ),
                        endY = 760f
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AuthBrandHeader(authState = authState, appIcon = appIcon)

                    Spacer(modifier = Modifier.height(28.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.extraLarge,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(animationSpec = KithMotion.page())
                                .padding(horizontal = 22.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Crossfade(
                                targetState = authState,
                                animationSpec = KithMotion.effects(),
                                label = "kith-auth-card-state"
                            ) { cardState ->
                                when (cardState) {
                                    AuthState.Loading -> LoadingContent()
                                    is AuthState.InviteRequired -> InviteRequiredContent(
                                        email = cardState.email,
                                        inviteCodeInput = inviteCodeInput,
                                        isRedeeming = isRedeemingInvite,
                                        onInviteCodeChange = { inviteCodeInput = it },
                                        onRedeem = {
                                            if (!isRedeemingInvite) {
                                                isRedeemingInvite = true
                                                onRedeemInviteCode(inviteCodeInput)
                                            }
                                        },
                                        onSignOut = onSignOut
                                    )
                                    is AuthState.Offline -> OfflineContent(
                                        email = cardState.email,
                                        onRetry = onRetry,
                                        onSignOut = onSignOut
                                    )
                                    AuthState.SignedOut, is AuthState.Ready -> SignInContent(
                                        isFirebaseConfigured = isFirebaseConfigured,
                                        context = context,
                                        resources = resources,
                                        scope = scope,
                                        onGoogleIdToken = onGoogleIdToken,
                                        onError = { localError = it }
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = !errorText.isNullOrBlank(),
                                enter = expandVertically(KithMotion.page()) + fadeIn(KithMotion.effects()),
                                exit = shrinkVertically(KithMotion.page()) + fadeOut(KithMotion.effects())
                            ) {
                                AuthError(errorText.orEmpty())
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "No ads. No chat.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthBrandHeader(
    authState: AuthState,
    appIcon: AppIconOption
) {
    if (authState is AuthState.InviteRequired) {
        Surface(
            modifier = Modifier.size(84.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(42.dp)
                )
            }
        }
    } else {
        AppIconBadge(
            option = appIcon,
            size = 84.dp,
            cornerRadius = 24.dp
        )
    }
    Spacer(modifier = Modifier.height(16.dp))
    Text(
        text = "Kith",
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.onBackground
    )
    Spacer(modifier = Modifier.height(8.dp))
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Text(
            text = "Invite only",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = "A private camera for you and your friends.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.widthIn(max = 320.dp)
    )
}

@Composable
private fun LoadingContent() {
    CircularProgressIndicator(modifier = Modifier.size(34.dp))
    Text(
        text = "Checking your invite",
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center
    )
    Text(
        text = "One moment.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun InviteRequiredContent(
    email: String,
    inviteCodeInput: String,
    isRedeeming: Boolean,
    onInviteCodeChange: (String) -> Unit,
    onRedeem: () -> Unit,
    onSignOut: () -> Unit
) {
    Icon(
        imageVector = Icons.Rounded.Lock,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(28.dp)
    )
    Text(
        text = "Enter your invite code",
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center
    )
    Text(
        text = "Signed in as $email",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center
    )
    Text(
        text = "Ask a friend who is already on Kith for a code.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
    OutlinedTextField(
        value = inviteCodeInput,
        onValueChange = onInviteCodeChange,
        singleLine = true,
        label = { Text("Invite code") },
        placeholder = { Text("JOIN-7X2M") },
        modifier = Modifier.fillMaxWidth()
    )
    Button(
        onClick = onRedeem,
        enabled = !isRedeeming && inviteCodeInput.isNotBlank(),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        Text(if (isRedeeming) "Unlocking..." else "Unlock Kith")
    }
    TextButton(
        onClick = onSignOut,
        enabled = !isRedeeming,
        modifier = Modifier.height(48.dp)
    ) {
        Text("Switch account")
    }
}

@Composable
private fun SignInContent(
    isFirebaseConfigured: Boolean,
    context: android.content.Context,
    resources: android.content.res.Resources,
    scope: kotlinx.coroutines.CoroutineScope,
    onGoogleIdToken: (String) -> Unit,
    onError: (String?) -> Unit
) {
    var isSigningIn by remember { mutableStateOf(false) }
    Icon(
        imageVector = Icons.Rounded.AccountCircle,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(30.dp)
    )
    Text(
        text = if (isFirebaseConfigured) "Welcome to Kith" else "Local preview",
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center
    )
    Text(
        text = if (isFirebaseConfigured) {
            "Sign in with Google. Kith is invite only."
        } else {
            "No Firebase config on this build. Open the preview to look around."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
    Button(
        enabled = !isSigningIn,
        onClick = {
            if (!isFirebaseConfigured) {
                onGoogleIdToken("local-preview")
            } else {
                val webClientResId = context.resources.getIdentifier(
                    "default_web_client_id",
                    "string",
                    context.packageName
                )
                val webClientId = if (webClientResId != 0) {
                    resources.getString(webClientResId)
                } else {
                    ""
                }
                if (webClientId.isBlank()) {
                    onError("Missing default_web_client_id in google-services.json")
                    return@Button
                }
                isSigningIn = true
                scope.launch {
                    runCatching {
                        val googleIdOption = GetGoogleIdOption.Builder()
                            .setFilterByAuthorizedAccounts(false)
                            .setServerClientId(webClientId)
                            .build()
                        val request = GetCredentialRequest.Builder()
                            .addCredentialOption(googleIdOption)
                            .build()
                        val credentialManager = CredentialManager.create(context)
                        val result = credentialManager.getCredential(context, request)
                        val cred = result.credential
                        if (cred is CustomCredential &&
                            cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                        ) {
                            val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                            onError(null)
                            onGoogleIdToken(googleCred.idToken)
                        } else {
                            onError("Unexpected credential type returned")
                        }
                    }.onFailure { err ->
                        onError(
                            when (err) {
                                is NoCredentialException ->
                                    "No Google account is available on this device"
                                is GetCredentialCancellationException ->
                                    "Google sign-in cancelled"
                                else -> err.message ?: "Google sign-in failed"
                            }
                        )
                    }
                    isSigningIn = false
                }
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        Icon(Icons.Rounded.AccountCircle, contentDescription = null)
        Spacer(modifier = Modifier.size(8.dp))
        Text(if (isFirebaseConfigured) "Continue with Google" else "Enter Local Preview")
    }
}

@Composable
private fun OfflineContent(
    email: String,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    Icon(
        imageVector = Icons.Rounded.CloudOff,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(30.dp)
    )
    Text(
        text = "You're offline",
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center
    )
    Text(
        text = if (email.isBlank()) {
            "Kith could not reach the server. Your session is safe."
        } else {
            "Kith could not reach the server for $email. Your session is safe."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center
    )
    Button(
        onClick = onRetry,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        Text("Try again")
    }
    TextButton(
        onClick = onSignOut,
        modifier = Modifier.height(48.dp)
    ) {
        Text("Sign out")
    }
}

@Composable
private fun AuthError(message: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}
