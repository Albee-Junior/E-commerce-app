package com.example.security

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class VerifiedGoogleIdentity(
    val firebaseUid: String,
    val email: String,
    val displayName: String,
    val emailVerified: Boolean,
    val googleSubjectId: String
)

object GoogleAuthManager {

    private const val TAG = "VerveGoogleAuth"

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthenticated: (VerifiedGoogleIdentity) -> Unit,
        onUnauthenticated: () -> Unit
    ) {
        val current = Firebase.auth.currentUser
        if (current != null) {
            val email = current.email.orEmpty()
            if (email.isNotBlank()) {
                val subjectId = current.providerData
                    .firstOrNull { it.providerId == GoogleAuthProvider.PROVIDER_ID }
                    ?.uid ?: current.uid
                onAuthenticated(
                    VerifiedGoogleIdentity(
                        firebaseUid = current.uid,
                        email = email,
                        displayName = current.displayName ?: email.substringBefore("@"),
                        emailVerified = current.isEmailVerified,
                        googleSubjectId = subjectId
                    )
                )
                return
            }
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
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
                val cred = credentialManager.getCredential(context, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val tokenCred = GoogleIdTokenCredential.createFrom(cred.data)
                    val authResult = Firebase.auth
                        .signInWithCredential(GoogleAuthProvider.getCredential(tokenCred.idToken, null))
                        .await()
                    val firebaseUser = authResult.user
                    val email = firebaseUser?.email ?: tokenCred.id
                    val sub = firebaseUser?.providerData
                        ?.firstOrNull { it.providerId == GoogleAuthProvider.PROVIDER_ID }
                        ?.uid ?: firebaseUser?.uid ?: tokenCred.id
                    if (firebaseUser != null && email.isNotBlank()) {
                        onAuthenticated(
                            VerifiedGoogleIdentity(
                                firebaseUid = firebaseUser.uid,
                                email = email,
                                displayName = firebaseUser.displayName ?: tokenCred.displayName ?: email.substringBefore("@"),
                                emailVerified = firebaseUser.isEmailVerified,
                                googleSubjectId = sub
                            )
                        )
                    } else {
                        onUnauthenticated()
                    }
                } else {
                    onUnauthenticated()
                }
            } catch (e: Exception) {
                Log.d(TAG, "Silent Google auto sign-in unavailable: ${e.message}")
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (VerifiedGoogleIdentity) -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit = {}
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
            return
        }
        val activity = context as? Activity
        if (activity == null) {
            onAuthError("Unable to launch Google Sign-In without an active screen")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val tokenCred = GoogleIdTokenCredential.createFrom(cred.data)
                    val authResult = Firebase.auth
                        .signInWithCredential(GoogleAuthProvider.getCredential(tokenCred.idToken, null))
                        .await()
                    val firebaseUser = authResult.user
                    val email = firebaseUser?.email ?: tokenCred.id
                    val sub = firebaseUser?.providerData
                        ?.firstOrNull { it.providerId == GoogleAuthProvider.PROVIDER_ID }
                        ?.uid ?: firebaseUser?.uid ?: ""
                    if (firebaseUser != null && email.isNotBlank() && sub.isNotBlank()) {
                        onAuthSuccess(
                            VerifiedGoogleIdentity(
                                firebaseUid = firebaseUser.uid,
                                email = email,
                                displayName = firebaseUser.displayName ?: tokenCred.displayName ?: email.substringBefore("@"),
                                emailVerified = firebaseUser.isEmailVerified,
                                googleSubjectId = sub
                            )
                        )
                    } else {
                        onAuthError("Google account did not return a verified email or subject identifier.")
                    }
                } else {
                    onAuthError("Unexpected credential type returned by Google Sign-In")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: Exception) {
                Log.e("Auth", "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Google Sign-In failed")
            }
        }
    }

    suspend fun signOutFirebaseAndCredentials(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
            }
        }
    }
}
