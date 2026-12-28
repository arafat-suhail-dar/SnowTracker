
package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.Credential
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.ktx.auth
import com.google.firebase.ktx.Firebase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "SnowTrackerAuth"

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun getWebClientId(context: Context): String? {
    return try {
        context.getString(R.string.default_web_client_id)
            .takeIf { it.isNotBlank() }
    } catch (e: Exception) {
        Log.e(AUTH_TAG, "Web client ID missing", e)
        null
    }
}

private suspend fun authenticateWithGoogleCredential(
    credential: Credential
) {
    if (
        credential !is CustomCredential ||
        credential.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
        throw IllegalStateException("Unexpected Google credential type.")
    }

    val googleCredential = try {
        GoogleIdTokenCredential.createFrom(credential.data)
    } catch (e: GoogleIdTokenParsingException) {
        throw IllegalStateException("Unable to read Google ID token.", e)
    }

    val idToken = googleCredential.idToken

    if (idToken.isBlank()) {
        throw IllegalStateException("Google returned an empty ID token.")
    }

    val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)

    Firebase.auth.signInWithCredential(firebaseCredential).await()
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }

    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }

    val clientId = getWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }

    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val result = credentialManager.getCredential(activity, request)
            authenticateWithGoogleCredential(result.credential)
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Automatic sign-in unavailable", e)
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {},
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In. Activity unavailable.")
        return
    }

    val clientId = getWebClientId(context) ?: run {
        onAuthError("Google Sign-In configuration missing: default_web_client_id.")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(
        serverClientId = clientId
    ).build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val result = credentialManager.getCredential(activity, request)

            authenticateWithGoogleCredential(result.credential)

            onAuthSuccess()

        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In cancelled", e)
            onAuthCancelled()

        } catch (e: CancellationException) {
            throw e

        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)

            val message = when (e) {
                is FirebaseAuthException ->
                    "Firebase error: ${e.errorCode}: ${e.message}"

                else ->
                    "${e.javaClass.simpleName}: ${e.localizedMessage ?: "Unknown error"}"
            }

            onAuthError(message)
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(
                    ClearCredentialStateRequest()
                )
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state", e)
            } finally {
                Firebase.auth.signOut()
                onComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val credentialManager = remember(context) {
        CredentialManager.create(context)
    }

    val glass = LocalSnowGlass.current

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
        )
    }

    DynamicWeatherBackground(
        condition = WeatherConditionType.SNOWING
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FrostedGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                shape = RoundedCornerShape(32.dp),
                strong = true,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_snowtracker_logo),
                        contentDescription = "SnowTracker emblem",
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(22.dp)),
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = "SnowTracker",
                        style = MaterialTheme.typography.headlineLarge,
                        color = glass.onGlassPrimary,
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AcUnit,
                            contentDescription = null,
                            tint = IceCyan,
                            modifier = Modifier.size(16.dp),
                        )

                        Text(
                            text = "Track Every Snowflake.",
                            style = MaterialTheme.typography.labelLarge,
                            color = IceCyan,
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Live forecasts, snowfall depth tracking, Snow Alarms, and your personal winter journal for Sopore, Jammu & Kashmir and beyond.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.onGlassSecondary,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    Button(
                        onClick = {
                            isLoading = true
                            errorMessage = null

                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,

                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },

                                onAuthError = { message ->
                                    isLoading = false
                                    errorMessage = message
                                },

                                onAuthCancelled = {
                                    isLoading = false
                                },
                            )
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("google_sign_in_button"),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Login,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = "Sign in with Google",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlertCoral,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("auth_error_text"),
                        )
                    }
                }
            }
        }
    }
}
