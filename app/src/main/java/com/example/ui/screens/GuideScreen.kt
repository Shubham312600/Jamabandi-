package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ai.AiConnectionMode
import com.example.ai.AiRepository
import com.example.ai.GeminiKeyStore
import com.example.auth.DriveAuthOutcome
import com.example.auth.DriveFileItem
import com.example.auth.GoogleAccountUser
import com.example.auth.GoogleAuthManager
import com.example.auth.GoogleDriveManager
import com.example.data.portal.CaptchaTokenState
import com.example.data.portal.PortalSection
import com.example.data.preferences.AppThemeMode
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import com.example.ui.components.GoogleGMark
import kotlinx.coroutines.launch

private tailrec fun Context.findGuideActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findGuideActivity()
    else -> null
}

@Composable
fun GuideScreen(
    strings: AppStrings,
    language: AppLanguage,
    themeMode: AppThemeMode,
    desktopViewport: Boolean,
    syncTokenRefreshSeconds: Int,
    captchaTokenState: CaptchaTokenState,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onToggleDesktopViewport: (Boolean) -> Unit,
    onUpdateSyncTokenTimer: (Int) -> Unit,
    saveFolderPath: String?,
    onChooseSaveFolder: () -> Unit,
    onResetSaveFolder: () -> Unit,
    onResetSessionToken: () -> Unit,
    onResetDefaults: () -> Unit,
    geminiKeyStore: GeminiKeyStore,
    aiRepository: AiRepository,
    aiConnectionMode: AiConnectionMode,
    aiBackendUrl: String,
    onSelectAiConnectionMode: (AiConnectionMode) -> Unit,
    onSaveAiBackendUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isHindi = language == AppLanguage.HINDI
    var isSigningIn by remember { mutableStateOf(false) }
    var authUser by remember { mutableStateOf<GoogleAccountUser?>(GoogleAuthManager.currentUser(context)) }
    var authMessage by remember { mutableStateOf<String?>(null) }
    var authIsError by remember { mutableStateOf(false) }
    val isSignInConfigured = remember(context) { GoogleAuthManager.isGoogleSignInReady(context) }
    val isDriveConnected by GoogleDriveManager.connectedFlow.collectAsState()
    val driveFiles by GoogleDriveManager.filesFlow.collectAsState()
    var driveBusy by remember { mutableStateOf(false) }
    var driveMessage by remember { mutableStateOf<String?>(null) }
    var driveIsError by remember { mutableStateOf(false) }
    var pendingDeleteDriveFile by remember { mutableStateOf<DriveFileItem?>(null) }

    fun refreshDriveList() {
        driveBusy = true
        driveMessage = null
        driveIsError = false
        scope.launch {
            val res = GoogleDriveManager.listFiles()
            driveBusy = false
            res.onSuccess { list ->
                driveIsError = false
                driveMessage = if (isHindi) {
                    "\"${GoogleDriveManager.DRIVE_FOLDER_NAME}\" में ${list.size} फ़ाइलें।"
                } else {
                    "Synced ${list.size} file(s) from \"${GoogleDriveManager.DRIVE_FOLDER_NAME}\"."
                }
            }.onFailure { err ->
                driveIsError = true
                driveMessage = err.message ?: "Unable to load Google Drive files."
            }
        }
    }

    val driveAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val act = context.findGuideActivity() ?: return@rememberLauncherForActivityResult
        when (val outcome = GoogleDriveManager.handleAuthorizationResult(act, result.data)) {
            is DriveAuthOutcome.Authorized -> {
                driveIsError = false
                driveMessage = if (isHindi) "Google Drive कनेक्ट हो गया!" else "Google Drive connected!"
                refreshDriveList()
            }
            is DriveAuthOutcome.Error -> {
                driveBusy = false
                driveIsError = true
                driveMessage = outcome.message
            }
            is DriveAuthOutcome.NeedsResolution -> {
                driveBusy = false
            }
        }
    }

    val driveUploadPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        driveBusy = true
        driveMessage = null
        driveIsError = false
        scope.launch {
            val uploadRes = runCatching {
                val resolver = context.contentResolver
                val mime = resolver.getType(uri) ?: "application/octet-stream"
                var fileName = "Jamabandi_Upload"
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) fileName = c.getString(idx) ?: fileName
                    }
                }
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Could not read selected file.")
                if (bytes.size > 20 * 1024 * 1024) {
                    error("File is larger than 20 MB limit.")
                }
                GoogleDriveManager.uploadBytes(bytes, fileName, mime).getOrThrow()
            }
            driveBusy = false
            uploadRes.onSuccess { item ->
                driveIsError = false
                driveMessage = if (isHindi) {
                    "\"${item.name}\" Google Drive में अपलोड हुई।"
                } else {
                    "Uploaded \"${item.name}\" to ${GoogleDriveManager.DRIVE_FOLDER_NAME}."
                }
            }.onFailure { err ->
                driveIsError = true
                driveMessage = err.message ?: "Drive upload failed."
            }
        }
    }

    var geminiKeyDraft by remember { mutableStateOf("") }
    var hasGeminiKey by remember { mutableStateOf(geminiKeyStore.hasKey()) }
    var maskedGeminiKey by remember { mutableStateOf(geminiKeyStore.maskedPreview().orEmpty()) }
    var aiUrlDraft by remember(aiBackendUrl) { mutableStateOf(aiBackendUrl) }
    var aiTestBusy by remember { mutableStateOf(false) }
    var aiStatusNote by remember { mutableStateOf<String?>(null) }
    var showResetSessionConfirm by remember { mutableStateOf(false) }
    var showResetDefaultsConfirm by remember { mutableStateOf(false) }
    var customTimerText by remember(syncTokenRefreshSeconds) {
        mutableStateOf(if (syncTokenRefreshSeconds > 0) syncTokenRefreshSeconds.toString() else "")
    }
    LaunchedEffect(syncTokenRefreshSeconds) {
        customTimerText = if (syncTokenRefreshSeconds > 0) syncTokenRefreshSeconds.toString() else ""
    }

    pendingDeleteDriveFile?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!driveBusy) pendingDeleteDriveFile = null },
            title = { Text(if (isHindi) "Google Drive से फ़ाइल हटाएं?" else "Delete file from Google Drive?") },
            text = {
                Text(
                    if (isHindi) {
                        "क्या आप वाकई \"${target.name}\" को Google Drive से स्थायी रूप से हटाना चाहते हैं?"
                    } else {
                        "Are you sure you want to permanently delete \"${target.name}\" from Google Drive? This cannot be undone."
                    }
                )
            },
            confirmButton = {
                Button(
                    enabled = !driveBusy,
                    onClick = {
                        driveBusy = true
                        scope.launch {
                            val res = GoogleDriveManager.deleteFile(target.id)
                            driveBusy = false
                            pendingDeleteDriveFile = null
                            res.onSuccess {
                                driveIsError = false
                                driveMessage = if (isHindi) "\"${target.name}\" हटाई गई।" else "Deleted \"${target.name}\" from Drive."
                            }.onFailure { err ->
                                driveIsError = true
                                driveMessage = err.message ?: "Delete failed."
                            }
                        }
                    }
                ) {
                    Text(if (isHindi) "हटाएं" else "Delete")
                }
            },
            dismissButton = {
                TextButton(enabled = !driveBusy, onClick = { pendingDeleteDriveFile = null }) {
                    Text(strings.cancelLabel)
                }
            }
        )
    }

    if (showResetSessionConfirm) {
        AlertDialog(
            onDismissRequest = { showResetSessionConfirm = false },
            title = { Text(strings.resetSessionTokenAction) },
            text = {
                Text(
                    if (isHindi) {
                        "सक्रिय पोर्टल सत्र कुकी और CAPTCHA स्थिति रीसेट होगी। अगली खोज के लिए आपको पोर्टल पर पुनः सत्यापन करना पड़ सकता है।"
                    } else {
                        "This clears the active portal session cookie and CAPTCHA state. You may need to complete verification again on your next search."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetSessionConfirm = false
                        onResetSessionToken()
                    }
                ) {
                    Text(strings.resetSessionTokenAction)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetSessionConfirm = false }) {
                    Text(strings.cancelLabel)
                }
            }
        )
    }

    if (showResetDefaultsConfirm) {
        AlertDialog(
            onDismissRequest = { showResetDefaultsConfirm = false },
            title = { Text(strings.settingsResetDefaults) },
            text = {
                Text(
                    if (isHindi) {
                        "भाषा (English), थीम (System), डेस्कटॉप फ़िट और टोकन रिफ़्रेश टाइमर डिफ़ॉल्ट पर लौटेंगे। आपके सहेजे गए PDF दस्तावेज़ सुरक्षित रहेंगे।"
                    } else {
                        "Language (English), Theme (System), Desktop Fit, and Token Refresh Timer will return to defaults. Your saved PDF documents will not be deleted."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDefaultsConfirm = false
                        onResetDefaults()
                    }
                ) {
                    Text(strings.settingsResetDefaults)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDefaultsConfirm = false }) {
                    Text(strings.cancelLabel)
                }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Compact Page Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = strings.settingsTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.settingsSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 0. Google Account & Sign-In (mirrors Web AI Studio preview)
            item {
                SettingsGroupCard(
                    icon = Icons.Filled.AccountCircle,
                    title = if (isHindi) "Google खाता और साइन-इन" else "Google Account & Sign-In",
                    subtitle = if (authUser != null) {
                        if (isHindi) "आप Google खाते से साइन इन हैं।" else "Signed in with your Google account."
                    } else {
                        if (isHindi) "क्लाउड सिंक और खाते की पहचान के लिए साइन इन करें।" else "Sign in with Google to sync your account with the web app."
                    }
                ) {
                    val user = authUser
                    if (user != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF0E9F58),
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user.displayName ?: if (isHindi) "Google उपयोगकर्ता" else "Google Account",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!user.email.isNullOrBlank()) {
                                        Text(
                                            text = user.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        // Real Google Drive Manager Card
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(
                                1.dp,
                                if (isDriveConnected) Color(0xFF0E9F58).copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_google_drive_status")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isDriveConnected) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                        contentDescription = null,
                                        tint = if (isDriveConnected) Color(0xFF0E9F58) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Google Drive (${GoogleDriveManager.DRIVE_FOLDER_NAME})",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (isDriveConnected) {
                                                if (isHindi) "PDF, DOCX, Excel और SVG/PNG सीधे Drive में सहेजें।" else "Back up PDF, DOCX, Excel, and SVG/PNG directly to Drive."
                                            } else {
                                                if (isHindi) "Drive फ़ोल्डर से जुड़ने के लिए अनुमति दें।" else "Authorize access to create & sync your \"${GoogleDriveManager.DRIVE_FOLDER_NAME}\" folder."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (isDriveConnected) Color(0xFFD1FAE5) else Color(0xFFFEF3C7)
                                    ) {
                                        Text(
                                            text = if (isDriveConnected) {
                                                if (isHindi) "कनेक्ट है" else "Connected"
                                            } else {
                                                if (isHindi) "कनेक्ट नहीं" else "Not connected"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isDriveConnected) Color(0xFF065F46) else Color(0xFF92400E),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (!isDriveConnected) {
                                        Button(
                                            enabled = !driveBusy,
                                            onClick = {
                                                val act = context.findGuideActivity() ?: return@Button
                                                driveBusy = true
                                                driveMessage = null
                                                driveIsError = false
                                                scope.launch {
                                                    when (val outcome = GoogleDriveManager.requestAuthorization(act)) {
                                                        is DriveAuthOutcome.Authorized -> {
                                                            driveIsError = false
                                                            refreshDriveList()
                                                        }
                                                        is DriveAuthOutcome.NeedsResolution -> {
                                                            driveAuthLauncher.launch(outcome.intentSenderRequest)
                                                        }
                                                        is DriveAuthOutcome.Error -> {
                                                            driveBusy = false
                                                            driveIsError = true
                                                            driveMessage = outcome.message
                                                        }
                                                    }
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.testTag("settings_connect_drive_btn")
                                        ) {
                                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.size(6.dp))
                                            Text(if (isHindi) "Drive कनेक्ट करें" else "Connect Drive", style = MaterialTheme.typography.labelMedium)
                                        }
                                    } else {
                                        Button(
                                            enabled = !driveBusy,
                                            onClick = {
                                                driveUploadPicker.launch(
                                                    arrayOf(
                                                        "application/pdf",
                                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                        "image/*",
                                                        "text/plain",
                                                        "text/csv"
                                                    )
                                                )
                                            },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.size(6.dp))
                                            Text(if (isHindi) "अपलोड" else "Upload", style = MaterialTheme.typography.labelMedium)
                                        }
                                        OutlinedButton(
                                            enabled = !driveBusy,
                                            onClick = { refreshDriveList() },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text(if (isHindi) "रिफ़्रेश" else "Refresh", style = MaterialTheme.typography.labelMedium)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://drive.google.com/drive/my-drive"))
                                                    )
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text(if (isHindi) "खोलें" else "Open", style = MaterialTheme.typography.labelMedium)
                                        }
                                        OutlinedButton(
                                            enabled = !driveBusy,
                                            onClick = {
                                                GoogleDriveManager.clearToken()
                                                driveIsError = false
                                                driveMessage = if (isHindi) "Drive डिस्कनेक्ट किया गया।" else "Drive disconnected."
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(if (isHindi) "हटाएं" else "Disconnect", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }

                                if (driveBusy) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                                        Text(
                                            if (isHindi) "Google Drive सिंक हो रहा है..." else "Communicating with Google Drive...",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                driveMessage?.let { msg ->
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (driveIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                }

                                if (isDriveConnected && driveFiles.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        driveFiles.take(12).forEach { file ->
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Filled.Description,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = file.name,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = GoogleDriveManager.formatBytes(file.sizeBytes),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    if (!file.webViewLink.isNullOrBlank()) {
                                                        IconButton(
                                                            onClick = {
                                                                runCatching {
                                                                    context.startActivity(
                                                                        Intent(Intent.ACTION_VIEW, Uri.parse(file.webViewLink))
                                                                    )
                                                                }
                                                            },
                                                            modifier = Modifier.size(28.dp)
                                                        ) {
                                                            Icon(
                                                                Icons.AutoMirrored.Filled.OpenInNew,
                                                                contentDescription = "Open ${file.name}",
                                                                modifier = Modifier.size(15.dp)
                                                            )
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = { pendingDeleteDriveFile = file },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Filled.Delete,
                                                            contentDescription = "Delete ${file.name}",
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    GoogleAuthManager.signOut(context)
                                    authUser = null
                                    authIsError = false
                                    authMessage = if (isHindi) "साइन आउट किया गया।" else "Signed out."
                                }
                            },
                            modifier = Modifier.testTag("settings_google_sign_out_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(if (isHindi) "साइन आउट करें" else "Sign Out")
                        }
                    } else {
                        OutlinedButton(
                            enabled = !isSigningIn,
                            onClick = {
                                isSigningIn = true
                                authMessage = null
                                authIsError = false
                                scope.launch {
                                    val res = GoogleAuthManager.signInWithGoogle(context)
                                    isSigningIn = false
                                    res.fold(
                                        onSuccess = { signedIn ->
                                            authUser = signedIn
                                            authIsError = false
                                            authMessage = if (isHindi) {
                                                "सफलतापूर्वक साइन इन हुआ।"
                                            } else {
                                                "Signed in as ${signedIn.email ?: signedIn.displayName ?: "Google user"}."
                                            }
                                        },
                                        onFailure = { err ->
                                            authIsError = true
                                            authMessage = err.message ?: "Google Sign-In failed."
                                        }
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("settings_google_sign_in_btn")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(if (isHindi) "साइन इन हो रहा है..." else "Signing in...")
                            } else {
                                GoogleGMark(modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(10.dp))
                                Text(
                                    text = if (isHindi) "Google से साइन इन करें" else "Continue with Google",
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (!isSignInConfigured && authMessage.isNullOrBlank()) {
                            val diag = remember(context) { GoogleAuthManager.diagnostics(context) }
                            Text(
                                text = if (isHindi) {
                                    "Google Sign-In के लिए GitHub में app/google-services.json जोड़ें या GOOGLE_SERVICES_JSON Secret सेट करके दोबारा बिल्ड करें।"
                                } else {
                                    "To enable Google Sign-In in APK builds, commit app/google-services.json to GitHub or add it as the GOOGLE_SERVICES_JSON GitHub Secret and rebuild. ${diag ?: ""}".trim()
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    authMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (authIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // 1. Appearance (Language & Theme)
            item {
                SettingsGroupCard(
                    icon = Icons.Filled.Language,
                    title = if (isHindi) "प्रदर्शन और भाषा" else "Appearance",
                    subtitle = if (isHindi) {
                        "ऐप की भाषा और रंग थीम चुनें।"
                    } else {
                        "Choose app language and color theme."
                    }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.languageSettingTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = language == lang,
                                    onClick = { onSelectLanguage(lang) },
                                    label = { Text(lang.displayLabel) },
                                    modifier = Modifier.testTag("guide_lang_${lang.code}")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DarkMode,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = strings.themeSettingTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val options = listOf(
                                AppThemeMode.SYSTEM to strings.themeSystemLabel,
                                AppThemeMode.LIGHT to strings.themeLightLabel,
                                AppThemeMode.DARK to strings.themeDarkLabel
                            )
                            options.forEach { (mode, label) ->
                                FilterChip(
                                    selected = themeMode == mode,
                                    onClick = { onSelectThemeMode(mode) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("guide_theme_${mode.code}")
                                )
                            }
                        }
                    }
                }
            }

            // 2. Portal Display (Desktop Fit)
            item {
                SettingsGroupCard(
                    icon = Icons.Filled.DesktopWindows,
                    title = if (isHindi) "पोर्टल डिस्प्ले" else "Portal Display",
                    subtitle = if (isHindi) {
                        "यह केवल आधिकारिक पोर्टल व्यूपोर्ट को प्रभावित करता है।"
                    } else {
                        "Applies to the official jamabandi.nic.in portal viewport only."
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.desktopSettingTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = strings.desktopSettingSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = desktopViewport,
                            onCheckedChange = onToggleDesktopViewport,
                            modifier = Modifier.testTag("guide_desktop_switch")
                        )
                    }
                }
            }

            // 3. Documents (PDF Save Folder)
            item {
                SettingsGroupCard(
                    icon = Icons.Filled.FolderOpen,
                    title = if (isHindi) "दस्तावेज़" else "Documents",
                    subtitle = strings.saveFolderSettingTitle
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = saveFolderPath ?: strings.saveFolderFallbackSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onChooseSaveFolder,
                            modifier = Modifier.testTag("guide_choose_save_folder_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(strings.saveFolderChooseAction)
                        }
                        if (!saveFolderPath.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = onResetSaveFolder,
                                modifier = Modifier.testTag("guide_reset_save_folder_button")
                            ) {
                                Text(strings.saveFolderResetAction)
                            }
                        }
                    }
                }
            }

            // 4. AI Connection (Direct Gemini API Key or Custom HTTPS Backend)
            item {
                SettingsGroupCard(
                    icon = Icons.Filled.AutoAwesome,
                    title = "AI Connection (Gemini API)",
                    subtitle = if (aiConnectionMode == AiConnectionMode.DIRECT_GEMINI) {
                        if (hasGeminiKey) "Direct Gemini key saved ($maskedGeminiKey)" else "Paste your Gemini API key from Google AI Studio"
                    } else {
                        aiBackendUrl.ifBlank { "Custom HTTPS companion backend URL" }
                    }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AiConnectionMode.values().forEach { mode ->
                            FilterChip(
                                selected = aiConnectionMode == mode,
                                onClick = {
                                    onSelectAiConnectionMode(mode)
                                    aiStatusNote = null
                                },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    if (aiConnectionMode == AiConnectionMode.DIRECT_GEMINI) {
                        OutlinedTextField(
                            value = geminiKeyDraft,
                            onValueChange = { geminiKeyDraft = it },
                            label = { Text("Gemini API Key") },
                            placeholder = { Text(if (hasGeminiKey) "Saved: $maskedGeminiKey" else "AIza...") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                enabled = !aiTestBusy && (geminiKeyDraft.isNotBlank() || hasGeminiKey),
                                onClick = {
                                    if (geminiKeyDraft.isNotBlank()) {
                                        geminiKeyStore.saveKey(geminiKeyDraft)
                                        hasGeminiKey = geminiKeyStore.hasKey()
                                        maskedGeminiKey = geminiKeyStore.maskedPreview().orEmpty()
                                        geminiKeyDraft = ""
                                    }
                                    aiTestBusy = true
                                    aiStatusNote = "Testing Gemini key..."
                                    scope.launch {
                                        val res = aiRepository.fetchStatus()
                                        aiTestBusy = false
                                        aiStatusNote = res.fold(
                                            onSuccess = { it.note.ifBlank { "Gemini connected." } },
                                            onFailure = { it.message ?: "Key check failed." }
                                        )
                                    }
                                }
                            ) {
                                Text(if (aiTestBusy) "Testing..." else "Save & Test")
                            }
                            if (hasGeminiKey) {
                                OutlinedButton(
                                    onClick = {
                                        geminiKeyStore.clearKey()
                                        hasGeminiKey = false
                                        maskedGeminiKey = ""
                                        geminiKeyDraft = ""
                                        aiStatusNote = "Gemini API key cleared."
                                    }
                                ) {
                                    Text("Clear")
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = aiUrlDraft,
                            onValueChange = { aiUrlDraft = it },
                            label = { Text("Custom HTTPS Server URL") },
                            placeholder = { Text("https://your-server.example.com") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            enabled = !aiTestBusy,
                            onClick = {
                                val cleaned = aiUrlDraft.trim().trimEnd('/')
                                if (cleaned.isNotEmpty() && !cleaned.startsWith("https://")) {
                                    aiStatusNote = "URL must start with https://"
                                    return@Button
                                }
                                onSaveAiBackendUrl(cleaned)
                                aiTestBusy = true
                                aiStatusNote = "Checking server..."
                                scope.launch {
                                    val res = aiRepository.fetchStatus()
                                    aiTestBusy = false
                                    aiStatusNote = res.fold(
                                        onSuccess = { it.note.ifBlank { "Server connected." } },
                                        onFailure = { it.message ?: "Server unreachable." }
                                    )
                                }
                            }
                        ) {
                            Text(if (aiTestBusy) "Checking..." else "Save & Test")
                        }
                    }
                    aiStatusNote?.let { note ->
                        Text(
                            text = note,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // 5. Portal Session (neutral state only; never reveals raw cookies or tokens)
            item {
                val statusText = (if (captchaTokenState.hasActiveSessionCookie) {
                    strings.sessionCookieActiveLabel
                } else {
                    strings.sessionCookieNoneLabel
                }) + " · CAPTCHA: ${captchaTokenState.captchaState.name}"

                SettingsGroupCard(
                    icon = Icons.Filled.VerifiedUser,
                    title = strings.captchaTokenLabel,
                    subtitle = statusText
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) {
                                "सत्र कुकी मान और टोकन गोपनीय रहते हैं।"
                            } else {
                                "Session cookies and token values are never displayed."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(end = 12.dp)
                        )
                        OutlinedButton(
                            onClick = { showResetSessionConfirm = true },
                            modifier = Modifier.testTag("guide_reset_token_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(strings.resetSessionTokenAction)
                        }
                    }
                }
            }

            // 6. Token Refresh Timer
            item {
                SettingsGroupCard(
                    icon = Icons.Filled.Timer,
                    title = strings.syncTokenTimerTitle,
                    subtitle = strings.syncTokenTimerSubtitle
                ) {
                    val timerPresets = listOf(
                        0 to strings.syncTokenTimerOff,
                        30 to "30s",
                        60 to "1m",
                        120 to "2m",
                        300 to "5m"
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        timerPresets.forEach { (secs, label) ->
                            FilterChip(
                                selected = syncTokenRefreshSeconds == secs,
                                onClick = { onUpdateSyncTokenTimer(secs) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("guide_timer_preset_$secs")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val parsed = customTimerText.trim().toIntOrNull()
                        OutlinedTextField(
                            value = customTimerText,
                            onValueChange = { raw ->
                                customTimerText = raw.filter { it.isDigit() }.take(4)
                            },
                            label = { Text(strings.syncTokenTimerCustomHint) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("guide_timer_custom_input")
                        )
                        Button(
                            enabled = parsed != null,
                            onClick = {
                                if (parsed != null) {
                                    onUpdateSyncTokenTimer(parsed)
                                }
                            },
                            modifier = Modifier.testTag("guide_timer_apply_button")
                        ) {
                            Text(strings.syncTokenTimerApply)
                        }
                    }
                }
            }

            // 7. Reset Settings (separated destructive/reset card)
            item {
                SettingsGroupCard(
                    icon = Icons.Filled.RestartAlt,
                    title = strings.settingsResetDefaults,
                    subtitle = strings.settingsResetDefaultsSubtitle,
                    iconTint = MaterialTheme.colorScheme.error,
                    iconBg = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                ) {
                    OutlinedButton(
                        onClick = { showResetDefaultsConfirm = true },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("guide_reset_defaults_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = strings.settingsResetDefaults,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // 8. Official Portal Source / About Card
            item {
                OutlinedCard(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(PortalSection.PORTAL_HOME_URL))
                            )
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("official_portal_external_link"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = strings.officialSourceLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = strings.transparencyBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${strings.aboutVersionPrefix}: ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconBg: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
    content: @Composable ColumnScope.() -> Unit
) {
    OutlinedCard(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}
