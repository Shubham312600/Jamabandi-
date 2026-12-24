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
import com.example.BuildConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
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
 * Crash-safe Firebase Auth + Google Sign-In helper using Android Credential Manager
 * with a Firebase OAuth browser fallback for devices where Credential Manager cannot
 * resolve a Google credential. Reads configuration solely from google-services.json
 * generated Android resources (no hardcoded API keys or secrets).
 */
object GoogleAuthManager {

    @Volatile
    private var lastInitError: String? = null

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private fun resolveStringResource(context: Context, name: String): String? {
        val packages = linkedSetOf(
            context.packageName,
            context.applicationContext.packageName,
            BuildConfig.APPLICATION_ID
        )
        for (pkg in packages) {
            if (pkg.isBlank()) continue
            val value = runCatching {
                val resId = context.resources.getIdentifier(name, "string", pkg)
                if (resId == 0) return@runCatching null
                context.getString(resId).trim().takeIf { it.isNotEmpty() }
            }.getOrNull()
            if (value != null) return value
        }
        return null
    }

    private fun buildOptionsFromResources(context: Context): Pair<FirebaseOptions?, List<String>> {
        val appId = resolveStringResource(context, "google_app_id")
        val apiKey = resolveStringResource(context, "google_api_key")
        val projectId = resolveStringResource(context, "project_id")
        val storageBucket = resolveStringResource(context, "google_storage_bucket")
        val gcmSenderId = resolveStringResource(context, "gcm_defaultSenderId")

        val missing = mutableListOf<String>()
        if (appId == null) missing.add("google_app_id")
        if (apiKey == null) missing.add("google_api_key")
        if (projectId == null) missing.add("project_id")

        if (missing.isNotEmpty()) {
            return null to missing
        }

        val builder = FirebaseOptions.Builder()
            .setApplicationId(appId!!)
            .setApiKey(apiKey!!)
            .setProjectId(projectId!!)
        if (!storageBucket.isNullOrBlank()) {
            builder.setStorageBucket(storageBucket)
        }
        if (!gcmSenderId.isNullOrBlank()) {
            builder.setGcmSenderId(gcmSenderId)
        }
        return builder.build() to emptyList()
    }

    fun ensureInitialized(context: Context): Boolean {
        val appContext = context.applicationContext
        if (runCatching { FirebaseApp.getApps(appContext).isNotEmpty() }.getOrDefault(false)) {
            lastInitError = null
            return true
        }

        // First try standard resource-based auto initialization
        val autoInit = runCatching {
            FirebaseApp.initializeApp(appContext)
        }.onFailure { err ->
            lastInitError = "Firebase init error: ${err.message ?: err::class.java.simpleName}"
        }.getOrNull()

        if (autoInit != null) {
            lastInitError = null
            return true
        }

        // Explicit fallback using google-services.json generated string resources
        val (options, missing) = buildOptionsFromResources(appContext)
        if (options == null) {
            lastInitError = "Missing Firebase resources (${missing.joinToString(", ")}) for ${appContext.packageName}."
            return false
        }

        return runCatching {
            FirebaseApp.initializeApp(appContext, options)
            lastInitError = null
            true
        }.getOrElse { err ->
            lastInitError = "Firebase fallback init failed: ${err.message ?: err::class.java.simpleName}"
            false
        }
    }

    fun isFirebaseConfigured(context: Context): Boolean = ensureInitialized(context)

    fun diagnostics(context: Context): String? {
        if (isGoogleSignInReady(context)) return null
        val err = lastInitError
        if (!err.isNullOrBlank()) return err
        if (resolveWebClientId(context) == null) {
            return "Missing default_web_client_id in APK resources for ${context.packageName}."
        }
        return "Google Sign-In configuration missing in APK build."
    }

    private fun resolveWebClientId(context: Context): String? {
        return resolveStringResource(context, "default_web_client_id")
    }

    fun isGoogleSignInReady(context: Context): Boolean {
        return ensureInitialized(context) && resolveWebClientId(context) != null
    }

    fun currentUser(context: Context): GoogleAccountUser? {
        if (!ensureInitialized(context)) return null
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

    private suspend fun signInWithFirebaseOAuth(activity: Activity): GoogleAccountUser {
        val provider = OAuthProvider.newBuilder("google.com")
            .addCustomParameter("prompt", "select_account")
            .build()
        val auth = FirebaseAuth.getInstance()
        val pending = auth.pendingAuthResult
        val authResult = if (pending != null) {
            suspendCancellableCoroutine { cont ->
                pending
                    .addOnSuccessListener { result -> if (cont.isActive) cont.resume(result) }
                    .addOnFailureListener { err -> if (cont.isActive) cont.resumeWithException(err) }
            }
        } else {
            suspendCancellableCoroutine { cont ->
                auth.startActivityForSignInWithProvider(activity, provider)
                    .addOnSuccessListener { result -> if (cont.isActive) cont.resume(result) }
                    .addOnFailureListener { err -> if (cont.isActive) cont.resumeWithException(err) }
            }
        }
        val user = authResult.user
            ?: throw IllegalStateException("Sign-in succeeded but no user profile was returned.")
        return GoogleAccountUser(
            uid = user.uid,
            displayName = user.displayName,
            email = user.email,
            photoUrl = user.photoUrl?.toString()
        )
    }

    suspend fun signInWithGoogle(context: Context): Result<GoogleAccountUser> {
        if (!ensureInitialized(context)) {
            val detail = lastInitError ?: "missing google-services.json resources"
            return Result.failure(
                IllegalStateException(
                    "Google Sign-In is disabled in this APK because app/google-services.json was not present during the GitHub build ($detail). Upload app/google-services.json to your GitHub repo or save its contents in the GOOGLE_SERVICES_JSON GitHub Secret, then rebuild."
                )
            )
        }
        val webClientId = resolveWebClientId(context)
            ?: return Result.failure(
                IllegalStateException(
                    "Missing default_web_client_id for ${context.packageName}. Register your Android app SHA-1 fingerprint and enable Google Sign-In in Firebase Console, then rebuild with the updated app/google-services.json."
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
        } catch (credErr: NoCredentialException) {
            // Fallback to Firebase web OAuth flow when Credential Manager returns no credential
            try {
                Result.success(signInWithFirebaseOAuth(activity))
            } catch (fallbackErr: Throwable) {
                Result.failure(
                    IllegalStateException(
                        fallbackErr.message
                            ?: credErr.message
                            ?: "No Google account available for sign-in, or SHA-1 fingerprint does not match Firebase Console."
                    )
                )
            }
        } catch (err: GetCredentialException) {
            // Fallback to Firebase web OAuth flow if Credential Manager provider is unavailable
            try {
                Result.success(signInWithFirebaseOAuth(activity))
            } catch (fallbackErr: Throwable) {
                Result.failure(
                    IllegalStateException(
                        fallbackErr.message
                            ?: err.message
                            ?: "Google Sign-In failed on this device."
                    )
                )
            }
        } catch (err: Throwable) {
            Result.failure(
                IllegalStateException(err.message ?: "Unable to complete Google Sign-In.")
            )
        }
    }

    suspend fun signOut(context: Context) {
        GoogleDriveManager.clearToken()
        if (ensureInitialized(context)) {
            runCatching { FirebaseAuth.getInstance().signOut() }
        }
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }
}
