package com.example.service

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

object GoogleAuthHelper {
    private const val TAG = "Auth"

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    fun isFirebaseReady(context: Context): Boolean {
        val appContext = context.applicationContext ?: context
        return try {
            FirebaseApp.getApps(appContext).isNotEmpty() || FirebaseApp.initializeApp(appContext) != null
        } catch (e: Exception) {
            Log.w(TAG, "FirebaseApp unavailable in current environment", e)
            false
        }
    }

    fun observeAuthState(context: Context): Flow<FirebaseUser?> {
        if (!isFirebaseReady(context)) {
            return flowOf(null)
        }
        return Firebase.auth.authStateFlow()
    }

    fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser)
        }
        addAuthStateListener(listener)
        awaitClose { removeAuthStateListener(listener) }
    }

    fun currentUserOrNull(context: Context): FirebaseUser? {
        if (!isFirebaseReady(context)) return null
        return runCatching { Firebase.auth.currentUser }.getOrNull()
    }

    private fun resolveWebClientId(context: Context): String? {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        if (resId == 0) return null
        return runCatching { context.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private suspend fun exchangeCredentialForFirebaseUser(credential: Credential): Result<FirebaseUser> {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val user = Firebase.auth.signInWithCredential(firebaseCredential).awaitResult().user
                ?: return Result.failure(IllegalStateException("Google Sign-In returned no user"))
            return Result.success(user)
        }
        return Result.failure(IllegalStateException("Unsupported credential type returned"))
    }

    /**
     * Silent auto sign-in for returning users who previously authorized Google Sign-In.
     * Never blocks offline functionality when no authorized credential exists.
     */
    suspend fun attemptAutoSignIn(context: Context): FirebaseUser? {
        if (!isFirebaseReady(context)) return null
        val existing = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (existing != null) return existing

        val activity = context.findActivity() ?: return null
        val webClientId = resolveWebClientId(activity)
        if (webClientId.isNullOrBlank()) return null

        val credentialManager = CredentialManager.create(activity)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val result = credentialManager.getCredential(context = activity, request = request)
            exchangeCredentialForFirebaseUser(result.credential).getOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            null
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Auto sign-in cancelled by user", e)
            null
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Auto sign-in skipped: ${e.message}")
            null
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "Invalid Google ID token during auto sign-in", e)
            null
        } catch (e: Exception) {
            Log.w(TAG, "Auto sign-in unavailable: ${e.message}")
            null
        }
    }

    /**
     * Interactive Google Sign-In triggered explicitly by the user's "Sign in with Google" button.
     * Uses GetSignInWithGoogleOption first, and falls back to GetGoogleIdOption (unfiltered)
     * if Credential Manager reports a non-cancellation error on certain Android devices.
     */
    suspend fun onGoogleSignInClicked(context: Context): Result<FirebaseUser> {
        if (!isFirebaseReady(context)) {
            val hasGoogleAppId = context.resources.getIdentifier(
                "google_app_id",
                "string",
                context.packageName
            ) != 0
            val reason = if (!hasGoogleAppId) {
                "Firebase config missing in APK (add GOOGLE_SERVICES_JSON secret in GitHub and rebuild)"
            } else {
                "Firebase is not initialized"
            }
            return Result.failure(IllegalStateException(reason))
        }
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("Unable to open sign-in dialog from current context"))

        val webClientId = resolveWebClientId(activity)
        if (webClientId.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Google Sign-In client ID not configured"))
        }

        val credentialManager = CredentialManager.create(activity)
        val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
        val primaryRequest = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val result = try {
                credentialManager.getCredential(context = activity, request = primaryRequest)
            } catch (primaryErr: GetCredentialException) {
                if (primaryErr is GetCredentialCancellationException) throw primaryErr
                Log.w(TAG, "Primary Sign-In flow failed (${primaryErr.type}: ${primaryErr.message}); trying Google ID fallback")
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                credentialManager.getCredential(context = activity, request = fallbackRequest)
            }
            exchangeCredentialForFirebaseUser(result.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Sign-in cancelled by user", e)
            Result.failure(e)
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Google Sign-In failed (${e.type}): ${e.message}", e)
            Result.failure(e)
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "Failed to parse Google ID token", e)
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Firebase sign-in failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Safely clears Credential Manager state under NonCancellable before signing out of Firebase Auth.
     */
    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state", e)
            }
            if (isFirebaseReady(context)) {
                runCatching { Firebase.auth.signOut() }
            }
        }
    }
}
