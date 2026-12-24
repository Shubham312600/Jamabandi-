package com.example.auth

import android.app.Activity
import android.content.Intent
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class DriveFileItem(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long?,
    val modifiedTime: String?,
    val webViewLink: String?
)

sealed class DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome()
    data class NeedsResolution(val intentSenderRequest: IntentSenderRequest) : DriveAuthOutcome()
    data class Error(val message: String) : DriveAuthOutcome()
}

class DriveAuthExpiredException(
    message: String = "Google Drive session expired. Please reconnect Drive."
) : Exception(message)

/**
 * Real Google Drive REST v3 manager for Android using Google Play Services AuthorizationClient.
 * Keeps the OAuth access token strictly in memory (never written to disk/SharedPreferences).
 */
object GoogleDriveManager {

    const val DRIVE_FOLDER_NAME = "Jamabandi Haryana"
    private const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.file"
    private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
    private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"

    private val jsonMediaType = "application/json; charset=UTF-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    // Strict in-memory token cache — cleared on sign-out, disconnect, or HTTP 401.
    @Volatile
    private var cachedAccessToken: String? = null

    @Volatile
    private var cachedFolderId: String? = null

    private val _connectedFlow = MutableStateFlow(false)
    val connectedFlow: StateFlow<Boolean> = _connectedFlow.asStateFlow()

    private val _filesFlow = MutableStateFlow<List<DriveFileItem>>(emptyList())
    val filesFlow: StateFlow<List<DriveFileItem>> = _filesFlow.asStateFlow()

    fun isConnected(): Boolean = !cachedAccessToken.isNullOrBlank()

    fun clearToken() {
        cachedAccessToken = null
        cachedFolderId = null
        _connectedFlow.value = false
        _filesFlow.value = emptyList()
    }

    suspend fun requestAuthorization(activity: Activity): DriveAuthOutcome =
        suspendCancellableCoroutine { cont ->
            runCatching {
                val request = AuthorizationRequest.builder()
                    .setRequestedScopes(listOf(Scope(DRIVE_SCOPE)))
                    .build()
                Identity.getAuthorizationClient(activity)
                    .authorize(request)
                    .addOnSuccessListener { result ->
                        if (!cont.isActive) return@addOnSuccessListener
                        if (result.hasResolution()) {
                            val pending = result.pendingIntent
                            if (pending != null) {
                                cont.resume(
                                    DriveAuthOutcome.NeedsResolution(
                                        IntentSenderRequest.Builder(pending.intentSender).build()
                                    )
                                )
                            } else {
                                cont.resume(
                                    DriveAuthOutcome.Error("Google Drive consent screen could not be opened.")
                                )
                            }
                        } else {
                            val token = result.accessToken
                            if (!token.isNullOrBlank()) {
                                cachedAccessToken = token
                                _connectedFlow.value = true
                                cont.resume(DriveAuthOutcome.Authorized(token))
                            } else {
                                cont.resume(
                                    DriveAuthOutcome.Error("Google did not return a Drive access token.")
                                )
                            }
                        }
                    }
                    .addOnFailureListener { err ->
                        if (!cont.isActive) return@addOnFailureListener
                        val msg = err.message.orEmpty()
                        val friendly = if (msg.contains("10:") || msg.contains("DEVELOPER_ERROR")) {
                            "Drive OAuth failed (SHA-1 mismatch or Google Drive API not enabled in Google Cloud Console)."
                        } else {
                            msg.ifBlank { "Unable to authorize Google Drive access." }
                        }
                        cont.resume(DriveAuthOutcome.Error(friendly))
                    }
            }.onFailure { err ->
                if (cont.isActive) {
                    cont.resume(
                        DriveAuthOutcome.Error(err.message ?: "Google Play Services Drive authorization failed.")
                    )
                }
            }
        }

    fun handleAuthorizationResult(activity: Activity, resultData: Intent?): DriveAuthOutcome {
        return runCatching {
            if (resultData == null) {
                return DriveAuthOutcome.Error("Google Drive permission was cancelled.")
            }
            val result = Identity.getAuthorizationClient(activity)
                .getAuthorizationResultFromIntent(resultData)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                cachedAccessToken = token
                _connectedFlow.value = true
                DriveAuthOutcome.Authorized(token)
            } else {
                DriveAuthOutcome.Error("Google Drive permission did not return an access token.")
            }
        }.getOrElse { err ->
            DriveAuthOutcome.Error(err.message ?: "Could not complete Google Drive authorization.")
        }
    }

    private fun requireToken(): String {
        return cachedAccessToken?.takeIf { it.isNotBlank() }
            ?: throw DriveAuthExpiredException("Connect Google Drive in Settings first.")
    }

    private fun buildFriendlyHttpError(action: String, code: Int, body: String): String {
        if (code == 401) {
            clearToken()
            return "Google Drive session expired. Please reconnect Drive in Settings."
        }
        val apiMsg = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        if (code == 403 && (apiMsg.contains("has not been used", true) || apiMsg.contains("disabled", true))) {
            return "Enable the Google Drive API in your Google Cloud project, wait 1 minute, and retry."
        }
        return if (apiMsg.isNotBlank()) {
            "$action failed ($code): $apiMsg"
        } else {
            "$action failed (HTTP $code)."
        }
    }

    suspend fun ensureJamabandiFolder(token: String = requireToken()): Result<String> =
        withContext(Dispatchers.IO) {
            cachedFolderId?.takeIf { it.isNotBlank() }?.let {
                return@withContext Result.success(it)
            }
            runCatching {
                val escapedName = DRIVE_FOLDER_NAME.replace("'", "\\'")
                val query = URLEncoder.encode(
                    "name = '$escapedName' and mimeType = 'application/vnd.google-apps.folder' and trashed = false",
                    "UTF-8"
                )
                val searchReq = Request.Builder()
                    .url("$DRIVE_FILES_URL?q=$query&fields=files(id,name)&pageSize=5")
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()
                httpClient.newCall(searchReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val msg = buildFriendlyHttpError("Drive folder check", resp.code, body)
                        if (resp.code == 401) throw DriveAuthExpiredException(msg)
                        error(msg)
                    }
                    val files = JSONObject(body).optJSONArray("files") ?: JSONArray()
                    if (files.length() > 0) {
                        val existingId = files.optJSONObject(0)?.optString("id").orEmpty()
                        if (existingId.isNotBlank()) {
                            cachedFolderId = existingId
                            return@runCatching existingId
                        }
                    }
                }

                val createJson = JSONObject().apply {
                    put("name", DRIVE_FOLDER_NAME)
                    put("mimeType", "application/vnd.google-apps.folder")
                }
                val createReq = Request.Builder()
                    .url("$DRIVE_FILES_URL?fields=id,name")
                    .header("Authorization", "Bearer $token")
                    .post(createJson.toString().toRequestBody(jsonMediaType))
                    .build()
                httpClient.newCall(createReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val msg = buildFriendlyHttpError("Create Drive folder", resp.code, body)
                        if (resp.code == 401) throw DriveAuthExpiredException(msg)
                        error(msg)
                    }
                    val id = JSONObject(body).optString("id").orEmpty()
                    if (id.isBlank()) error("Drive folder creation did not return an ID.")
                    cachedFolderId = id
                    id
                }
            }
        }

    suspend fun listFiles(): Result<List<DriveFileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = requireToken()
            val folderId = ensureJamabandiFolder(token).getOrThrow()
            val q = URLEncoder.encode("'$folderId' in parents and trashed = false", "UTF-8")
            val fields = URLEncoder.encode("files(id,name,mimeType,size,modifiedTime,webViewLink)", "UTF-8")
            val req = Request.Builder()
                .url("$DRIVE_FILES_URL?q=$q&fields=$fields&orderBy=modifiedTime%20desc&pageSize=50")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = buildFriendlyHttpError("List Drive files", resp.code, body)
                    if (resp.code == 401) throw DriveAuthExpiredException(msg)
                    error(msg)
                }
                val arr = JSONObject(body).optJSONArray("files") ?: JSONArray()
                val out = mutableListOf<DriveFileItem>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    if (id.isBlank()) continue
                    val sizeStr = obj.optString("size", "")
                    out.add(
                        DriveFileItem(
                            id = id,
                            name = obj.optString("name", "Unnamed file"),
                            mimeType = obj.optString("mimeType", "application/octet-stream"),
                            sizeBytes = sizeStr.toLongOrNull(),
                            modifiedTime = obj.optString("modifiedTime").takeIf { it.isNotBlank() },
                            webViewLink = obj.optString("webViewLink").takeIf { it.isNotBlank() }
                        )
                    )
                }
                _filesFlow.value = out
                out
            }
        }
    }

    suspend fun uploadFile(
        file: File,
        mimeType: String,
        displayName: String = file.name
    ): Result<DriveFileItem> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = file.readBytes()
            uploadBytes(bytes, displayName, mimeType).getOrThrow()
        }
    }

    suspend fun uploadBytes(
        bytes: ByteArray,
        displayName: String,
        mimeType: String
    ): Result<DriveFileItem> = withContext(Dispatchers.IO) {
        runCatching {
            val token = requireToken()
            val folderId = ensureJamabandiFolder(token).getOrThrow()
            val safeName = displayName
                .replace(Regex("""[\\/:*?"<>|]+"""), "_")
                .trim()
                .take(120)
                .ifBlank { "Jamabandi_File" }

            val metadata = JSONObject().apply {
                put("name", safeName)
                put("parents", JSONArray().put(folderId))
                put("mimeType", mimeType)
            }
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("metadata", null, metadata.toString().toRequestBody(jsonMediaType))
                .addFormDataPart("file", safeName, bytes.toRequestBody(mimeType.toMediaType()))
                .build()

            val req = Request.Builder()
                .url("$DRIVE_UPLOAD_URL?uploadType=multipart&fields=id,name,mimeType,size,modifiedTime,webViewLink")
                .header("Authorization", "Bearer $token")
                .post(multipart)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = buildFriendlyHttpError("Upload to Drive", resp.code, body)
                    if (resp.code == 401) throw DriveAuthExpiredException(msg)
                    error(msg)
                }
                val obj = JSONObject(body)
                val item = DriveFileItem(
                    id = obj.optString("id"),
                    name = obj.optString("name", safeName),
                    mimeType = obj.optString("mimeType", mimeType),
                    sizeBytes = obj.optString("size", "").toLongOrNull(),
                    modifiedTime = obj.optString("modifiedTime").takeIf { it.isNotBlank() },
                    webViewLink = obj.optString("webViewLink").takeIf { it.isNotBlank() }
                )
                _filesFlow.value = listOf(item) + _filesFlow.value.filterNot { it.id == item.id }
                item
            }
        }
    }

    suspend fun downloadFile(fileId: String, destFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = requireToken()
                val req = Request.Builder()
                    .url("$DRIVE_FILES_URL/${URLEncoder.encode(fileId, "UTF-8")}?alt=media")
                    .header("Authorization", "Bearer $token")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val msg = buildFriendlyHttpError("Download from Drive", resp.code, body)
                        if (resp.code == 401) throw DriveAuthExpiredException(msg)
                        error(msg)
                    }
                    val bytes = resp.body?.bytes() ?: error("Empty file downloaded from Drive.")
                    destFile.parentFile?.mkdirs()
                    destFile.writeBytes(bytes)
                    destFile
                }
            }
        }

    suspend fun deleteFile(fileId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val token = requireToken()
            val req = Request.Builder()
                .url("$DRIVE_FILES_URL/${URLEncoder.encode(fileId, "UTF-8")}")
                .header("Authorization", "Bearer $token")
                .delete()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 204) {
                    val body = resp.body?.string().orEmpty()
                    val msg = buildFriendlyHttpError("Delete Drive file", resp.code, body)
                    if (resp.code == 401) throw DriveAuthExpiredException(msg)
                    error(msg)
                }
                _filesFlow.value = _filesFlow.value.filterNot { it.id == fileId }
            }
        }
    }

    fun formatBytes(bytes: Long?): String {
        if (bytes == null || bytes < 0L) return "—"
        if (bytes < 1024L) return "$bytes B"
        if (bytes < 1024L * 1024L) return String.format("%.1f KB", bytes / 1024.0)
        return String.format("%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
