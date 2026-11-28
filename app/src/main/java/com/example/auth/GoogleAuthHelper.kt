package com.example.auth

import android.content.Context
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.NeonCyan
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    trySend(currentUser)
    awaitClose { removeAuthStateListener(listener) }
}

/**
 * Attempts silent returning-user sign-in via GetGoogleIdOption (single option per request).
 */
suspend fun attemptSilentGoogleSignIn(
    activity: ComponentActivity,
    onSuccess: (FirebaseUser) -> Unit,
    onSilentComplete: () -> Unit = {}
) {
    try {
        val webClientId = activity.getString(R.string.default_web_client_id)
        if (webClientId.isBlank()) {
            onSilentComplete()
            return
        }
        val credentialManager = CredentialManager.create(activity)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(webClientId)
            .setFilterByAuthorizedAccounts(true)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val result = credentialManager.getCredential(
            request = request,
            context = activity
        )
        val user = exchangeCredentialForFirebaseUser(result.credential)
        if (user != null) {
            onSuccess(user)
        } else {
            onSilentComplete()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: NoCredentialException) {
        onSilentComplete()
    } catch (e: GetCredentialCancellationException) {
        Log.w("Auth", "Silent Google sign-in cancelled by user", e)
        onSilentComplete()
    } catch (e: GetCredentialException) {
        Log.w("Auth", "Silent Google sign-in unavailable: ${e.message}", e)
        onSilentComplete()
    } catch (e: Exception) {
        Log.w("Auth", "Silent Google sign-in skipped: ${e.message}", e)
        onSilentComplete()
    }
}

/**
 * Interactive Google Sign-In flow via GetSignInWithGoogleOption (single option per request).
 */
suspend fun signInWithGoogle(
    activity: ComponentActivity,
    onSuccess: (FirebaseUser) -> Unit,
    onError: (String) -> Unit
) {
    try {
        val webClientId = activity.getString(R.string.default_web_client_id)
        if (webClientId.isBlank()) {
            onError("Google Sign-In client ID is not configured.")
            return
        }
        val credentialManager = CredentialManager.create(activity)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = webClientId)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        val result = credentialManager.getCredential(
            request = request,
            context = activity
        )
        val user = exchangeCredentialForFirebaseUser(result.credential)
        if (user != null) {
            onSuccess(user)
        } else {
            onError("Could not verify Google account credentials.")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Log.w("Auth", "Google sign-in cancelled by user", e)
    } catch (e: GetCredentialException) {
        Log.e("Auth", "Google sign-in failed: ${e.message}", e)
        onError(e.errorMessage?.toString() ?: "Google Sign-In failed. Please try again.")
    } catch (e: Exception) {
        Log.e("Auth", "Unexpected sign-in error: ${e.message}", e)
        onError(e.localizedMessage ?: "Unable to complete sign-in.")
    }
}

private suspend fun exchangeCredentialForFirebaseUser(
    credential: androidx.credentials.Credential
): FirebaseUser? {
    if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
    ) {
        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
        val firebaseCredential = GoogleAuthProvider.getCredential(
            googleIdTokenCredential.idToken,
            null
        )
        val authResult = Firebase.auth.signInWithCredential(firebaseCredential).await()
        return authResult.user
    }
    return null
}

/**
 * Clears Credential Manager state and signs out of Firebase Auth safely under NonCancellable.
 */
suspend fun signOutGoogle(context: Context) {
    withContext(NonCancellable) {
        try {
            val credentialManager = CredentialManager.create(context.applicationContext)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.w("Auth", "Failed to clear credential state on sign-out: ${e.message}", e)
        }
        Firebase.auth.signOut()
    }
}

@Composable
fun GoogleSignInButton(
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = NeonCyan,
            contentColor = AmoledBlack,
            disabledContainerColor = NeonCyan.copy(alpha = 0.45f),
            disabledContentColor = AmoledBlack
        ),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("google_sign_in_button")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = AmoledBlack,
                    strokeWidth = 2.5.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Signing in…",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AccountCircle,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Continue with Google",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
