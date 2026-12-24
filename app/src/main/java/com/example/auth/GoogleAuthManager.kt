package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class GoogleAccountUser(
    val uid: String,
    val displayName: String?,
    val email: String?,
    val photoUrl: String?
)

/**
 * Crash-safe Firebase Auth + Google Sign-In helper using Android Credential Manager.
 * Reads configuration from google-services.json generated resources (no hardcoded secrets).
 */
object GoogleAuthManager {

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    fun isFirebaseConfigured(context: Context): Boolean {
        val appContext = context.applicationContext
        return runCatching {
            if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                true
            } else {
                FirebaseApp.initializeApp(appContext) != null
            }
        }.getOrDefault(false)
    }

    private fun resolveWebClientId(context: Context): String? {
        return runCatching {
            val resId = context.resources.getIdentifier(
                "default_web_client_id",
                "string",
                context.packageName
            )
            if (resId == 0) return null
            context.getString(resId).trim().takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    fun isGoogleSignInReady(context: Context): Boolean {
        return isFirebaseConfigured(context) && resolveWebClientId(context) != null
    }

    fun currentUser(context: Context): GoogleAccountUser? {
        if (!isFirebaseConfigured(context)) return null
        return runCatching {
            val user = FirebaseAuth.getInstance().currentUser ?: return null
            GoogleAccountUser(
                uid = user.uid,
                displayName = user.displayName,
                email = user.email,
                photoUrl = user.photoUrl?.toString()
            )
        }.getOrNull()
    }

    suspend fun signInWithGoogle(context: Context): Result<GoogleAccountUser> {
        if (!isFirebaseConfigured(context)) {
            return Result.failure(
                IllegalStateException(
                    "Google Sign-In is not configured in this APK build yet. Add google-services.json for ${context.packageName} in Firebase Console and rebuild."
                )
            )
        }
        val webClientId = resolveWebClientId(context)
            ?: return Result.failure(
                IllegalStateException(
                    "Missing default_web_client_id. Register your Android app SHA-1 fingerprint and enable Google Sign-In in Firebase Console, then rebuild with the updated google-services.json."
                )
            )
        val activity = context.findActivity()
            ?: return Result.failure(
                IllegalStateException("Google Sign-In requires an active screen context.")
            )

        return try {
            val credentialManager = CredentialManager.create(activity)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setServerClientId(webClientId)
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val response = credentialManager.getCredential(activity, request)
            val credential = response.credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return Result.failure(IllegalStateException("Unexpected credential type returned."))
            }

            val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            val firebaseCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
            val authResult = suspendCancellableCoroutine { cont ->
                FirebaseAuth.getInstance()
                    .signInWithCredential(firebaseCredential)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(result)
                    }
                    .addOnFailureListener { err ->
                        if (cont.isActive) cont.resumeWithException(err)
                    }
            }
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Sign-in succeeded but no user profile was returned."))

            Result.success(
                GoogleAccountUser(
                    uid = user.uid,
                    displayName = user.displayName,
                    email = user.email,
                    photoUrl = user.photoUrl?.toString()
                )
            )
        } catch (_: GetCredentialCancellationException) {
            Result.failure(IllegalStateException("Sign-in cancelled."))
        } catch (_: NoCredentialException) {
            Result.failure(
                IllegalStateException(
                    "No Google account available for sign-in on this device, or SHA-1 fingerprint is not registered in Firebase Console."
                )
            )
        } catch (err: GetCredentialException) {
            Result.failure(
                IllegalStateException(err.message ?: "Google Sign-In failed on this device.")
            )
        } catch (err: Throwable) {
            Result.failure(
                IllegalStateException(err.message ?: "Unable to complete Google Sign-In.")
            )
        }
    }

    suspend fun signOut(context: Context) {
        if (isFirebaseConfigured(context)) {
            runCatching { FirebaseAuth.getInstance().signOut() }
        }
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }
}
