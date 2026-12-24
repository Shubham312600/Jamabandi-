package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PlotPresetEntity
import com.example.auth.GoogleDriveManager
import com.example.data.portal.NakalDocumentExporter
import com.example.data.portal.PortalPdfEngine
import com.example.data.portal.CaptchaTokenState
import com.example.data.portal.FetchMode
import com.example.data.portal.FormRadioGroup
import com.example.data.portal.FormRadioOption
import com.example.data.portal.FormSelectField
import com.example.data.portal.FormSubmitButton
import com.example.data.portal.ParsedActionLink
import com.example.data.portal.ParsedResultTable
import com.example.data.portal.PortalSection
import com.example.data.portal.SelectOption
import com.example.data.portal.SessionStatus
import com.example.i18n.AppStrings
import com.example.ui.NativeLookupUiState
import com.example.ui.components.FetcherCaptchaHeaderAndAction
import com.example.ui.components.FetcherConnectionCard
import com.example.ui.components.FetcherConnectionSnapshot
import com.example.ui.components.FetcherDropdownField
import com.example.ui.components.FetcherHealthTone
import com.example.ui.components.FetcherHeroBanner
import com.example.ui.components.FetcherModeSegmentedBar
import com.example.ui.components.FetcherModuleTileStrip
import com.example.ui.components.FetcherPrimaryActionButton
import com.example.ui.theme.DarkTurquoiseSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NativeLookupScreen(
    strings: AppStrings,
    uiState: NativeLookupUiState,
    captchaTokenState: CaptchaTokenState,
    syncTokenRemainingSeconds: Int?,
    presets: List<PlotPresetEntity>,
    isExportingPdf: Boolean,
    onEnsureLoaded: () -> Unit,
    onSelectModule: (PortalSection) -> Unit,
    onReloadPage: () -> Unit,
    onSelectDropdownOption: (FormSelectField, String) -> Unit,
    onSelectRadioOption: (FormRadioGroup, FormRadioOption) -> Unit,
    onTextValueChanged: (String, String) -> Unit,
    onRefreshCaptcha: () -> Unit,
    onResetSessionToken: () -> Unit,
    onResyncApi: () -> Unit,
    onClearDropdownCache: () -> Unit,
    onSubmitForm: (FormSubmitButton) -> Unit,
    onExportPdf: () -> Unit,
    onExportDocx: () -> Unit = {},
    onExportXlsx: () -> Unit = {},
    onShareDocument: (String) -> Unit = {},
    onOpenInWebView: (String, PortalSection) -> Unit,
    onOpenActionLink: (ParsedActionLink) -> Unit,
    onSelectFetchMode: (FetchMode) -> Unit,
    onRunDiagnostics: () -> Unit,
    onImportDocument: (fileName: String, content: String, sizeBytes: Long) -> Unit,
    onClearImportedDocument: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        onEnsureLoaded()
    }

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var pickerFieldName by remember { mutableStateOf<String?>(null) }

    val importDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        var displayName = "record.html"
        var sizeBytes = 0L
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        val contentResult = runCatching {
            if (sizeBytes > 2L * 1024L * 1024L) {
                ""
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val maxBytes = 2 * 1024 * 1024 + 1
                    val bytes = stream.readBytes()
                    if (sizeBytes <= 0L) sizeBytes = bytes.size.toLong()
                    if (bytes.size >= maxBytes) "" else String(bytes, Charsets.UTF_8)
                }.orEmpty()
            }
        }
        val text = contentResult.getOrDefault("")
        onImportDocument(displayName, text, sizeBytes)
    }

    val launchDocumentPicker: () -> Unit = {
        runCatching {
            importDocumentLauncher.launch(arrayOf("text/html", "text/csv", "text/plain", "application/octet-stream"))
        }.onFailure {
            onShowMessage("No document picker available on this device.")
        }
    }

    val activePickerField = pickerFieldName?.let { name ->
        uiState.page?.selectFields?.firstOrNull { it.name == name }
    }
    activePickerField?.let { activeField ->
        SearchableOptionPickerDialog(
            title = activeField.label,
            options = activeField.options,
            selectedValue = uiState.selectValues[activeField.name] ?: activeField.selectedValue,
            searchHint = strings.searchRecordsPlaceholder,
            cancelLabel = strings.cancelLabel,
            onDismiss = { pickerFieldName = null },
            onRefresh = {
                pickerFieldName = null
                onReloadPage()
            },
            onOpenInWebView = {
                pickerFieldName = null
                val targetUrl = uiState.page?.currentUrl?.takeIf { it.isNotBlank() } ?: uiState.targetUrl
                onOpenInWebView(targetUrl, uiState.section)
            },
            onSelect = { opt ->
                pickerFieldName = null
                onSelectDropdownOption(activeField, opt.value)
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
                .widthIn(max = 780.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Compact Hero Header Banner
            item {
                FetcherHeroBanner(
                    title = strings.lookupTitle,
                    subtitle = strings.lookupSubtitle,
                    refreshDesc = strings.portalRefreshDesc,
                    openPortalDesc = strings.lookupOpenWebViewCta,
                    isBusy = uiState.isLoading || uiState.isPostingBack,
                    onReload = onReloadPage,
                    onOpenPortal = {
                        onOpenInWebView(
                            uiState.page?.currentUrl ?: uiState.targetUrl,
                            uiState.section
                        )
                    }
                )
            }

            // 3 Fetch Modes Segmented Selector (Official Portal / Local Import / Backend Fetch)
            item {
                FetcherModeSegmentedBar(
                    selectedMode = uiState.fetchMode,
                    strings = strings,
                    onSelectMode = onSelectFetchMode
                )
            }

            // Mode A: Official Web Portal
            if (uiState.fetchMode == FetchMode.OFFICIAL_PORTAL) {
                item {
                    OutlinedCard(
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
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Official Web Portal",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Open jamabandi.nic.in directly using your device connection and complete the official CAPTCHA and search inside the Web Portal tab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { onOpenInWebView(uiState.targetUrl, uiState.section) }
                            ) {
                                Text(strings.lookupOpenWebViewCta)
                            }
                        }
                    }
                }
            }

            // Mode B: Browser-Assisted Local Document Import
            if (uiState.fetchMode == FetchMode.BROWSER_ASSISTED) {
                item {
                    OutlinedCard(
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
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Import Downloaded Record",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Save a record from jamabandi.nic.in in your browser and import it locally (.html, .htm, .csv, or .txt, max 2 MB). Scripts are stripped before parsing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = launchDocumentPicker,
                                    modifier = Modifier.testTag("mode_b_import_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.UploadFile,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Choose File")
                                }
                                if (uiState.importedDocument != null) {
                                    OutlinedButton(onClick = onClearImportedDocument) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Clear")
                                    }
                                }
                            }
                            if (!uiState.importError.isNullOrBlank()) {
                                Text(
                                    text = uiState.importError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            uiState.importedDocument?.let { doc ->
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${doc.fileName} (${doc.fileType.uppercase(Locale.US)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                doc.warnings.forEach { w ->
                                    Text(
                                        text = w,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                if (doc.tables.isNotEmpty()) {
                                    doc.tables.forEach { tbl ->
                                        ParsedResultTableCard(
                                            table = tbl,
                                            onOpenActionLink = onOpenActionLink
                                        )
                                    }
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = doc.textPreview,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Horizontal Module Selector Icon Tiles (all native-capable Jamabandi modules)
            item {
                val nativeModules = PortalSection.catalogModules.filter { it.supportsNativeFetcher }
                FetcherModuleTileStrip(
                    title = strings.lookupSwitchServiceHint,
                    modules = nativeModules,
                    selectedSection = uiState.section,
                    labelProvider = { mod -> moduleLabel(mod, strings) },
                    onSelectModule = onSelectModule
                )
            }

            // Saved Plot Presets quick copy strip
            if (presets.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.copyToPasteHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        presets.forEach { preset ->
                            val token = preset.primaryCopyToken()
                            AssistChip(
                                onClick = {
                                    clipboard.setText(AnnotatedString(token))
                                    onShowMessage("${strings.copiedToastPrefix} $token")
                                },
                                label = { Text("${preset.label}: $token") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Loading / Postback Indicator (Backend Fetch mode only)
            if (uiState.fetchMode == FetchMode.BACKEND_INTEGRATION && (uiState.isLoading || uiState.isPostingBack)) {
                item {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (uiState.isLoading) strings.lookupLoadingPage else strings.lookupPostBackProgress,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }

            // Upgraded Smart Fetch Error & Diagnostics Panel (7 fields + 5 actions)
            if (uiState.fetchMode == FetchMode.BACKEND_INTEGRATION &&
                !uiState.isLoading &&
                ((uiState.errorMessage != null && uiState.page == null) || uiState.diagnosticsReport != null)
            ) {
                item {
                    val lastSuccessLabel = uiState.lastLiveSuccessAtMillis?.let { ts ->
                        runCatching {
                            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(ts))
                        }.getOrNull()
                    } ?: "Never"
                    val sessionLabel = when (uiState.sessionStatus) {
                        SessionStatus.ACTIVE -> "Active"
                        SessionStatus.EXPIRED -> "Expired"
                        SessionStatus.CAPTCHA_REQUIRED -> "CAPTCHA Required"
                        SessionStatus.UNREACHABLE -> "Unreachable"
                        SessionStatus.NONE -> "None"
                    }
                    val activeModeLabel = when (uiState.fetchMode) {
                        FetchMode.OFFICIAL_PORTAL -> "Official Web Portal"
                        FetchMode.BROWSER_ASSISTED -> "Browser-Assisted Import"
                        FetchMode.BACKEND_INTEGRATION -> "Backend Integration"
                    }
                    val portalReachable = uiState.page != null
                    OutlinedCard(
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
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.lookupErrorTitle,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    val codeTag = uiState.errorCode?.name
                                    val stageTag = uiState.errorStage?.name
                                    if (codeTag != null) {
                                        Text(
                                            text = if (stageTag != null) "$codeTag · $stageTag" else codeTag,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }

                            // 7 required status fields
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    DiagnosticKeyValueRow("Connection status", if (portalReachable) "Connected" else "Unavailable")
                                    DiagnosticKeyValueRow("Active fetch mode", activeModeLabel)
                                    DiagnosticKeyValueRow("Backend connectivity", "Direct device client")
                                    DiagnosticKeyValueRow("Portal connectivity", if (portalReachable) "Reachable" else "Unreachable")
                                    DiagnosticKeyValueRow("Session status", sessionLabel)
                                    DiagnosticKeyValueRow("Last successful connection", lastSuccessLabel)
                                    DiagnosticKeyValueRow(
                                        "Error explanation",
                                        uiState.errorMessage ?: uiState.diagnosticsReport?.summary ?: "Diagnostics completed."
                                    )
                                }
                            }

                            // 5 required action buttons
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onReloadPage,
                                    enabled = !uiState.isLoading && !uiState.isPostingBack,
                                    modifier = Modifier.testTag("lookup_error_retry_button")
                                ) {
                                    Text(strings.retryConnection)
                                }
                                OutlinedButton(
                                    onClick = onResetSessionToken,
                                    enabled = !uiState.isLoading,
                                    modifier = Modifier.testTag("lookup_error_reset_token_button")
                                ) {
                                    Text(strings.resetSessionTokenAction)
                                }
                                OutlinedButton(
                                    onClick = { onOpenInWebView(uiState.targetUrl, uiState.section) },
                                    modifier = Modifier.testTag("lookup_error_open_portal_button")
                                ) {
                                    Text("Open Official Portal")
                                }
                                OutlinedButton(
                                    onClick = onRunDiagnostics,
                                    enabled = !uiState.isRunningDiagnostics,
                                    modifier = Modifier.testTag("lookup_error_diagnostics_button")
                                ) {
                                    Text(if (uiState.isRunningDiagnostics) "Checking..." else "Run Diagnostics")
                                }
                                OutlinedButton(
                                    onClick = launchDocumentPicker,
                                    modifier = Modifier.testTag("lookup_error_import_button")
                                ) {
                                    Text("Import Downloaded Record")
                                }
                            }

                            // Inline Diagnostics Stage Results
                            uiState.diagnosticsReport?.let { report ->
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    text = "Diagnostics Report (${report.host} · ${report.totalDurationMs} ms)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                report.stages.forEach { st ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (st.ok) Icons.Filled.CheckCircle else Icons.Filled.Error,
                                            contentDescription = null,
                                            tint = if (st.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${st.stage.name} (${st.durationMs} ms)" + (st.errorCode?.let { " · ${it.name}" } ?: ""),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = st.detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Live Parsed ASP.NET Form (Backend Fetch mode only)
            val page = if (uiState.fetchMode == FetchMode.BACKEND_INTEGRATION) uiState.page else null
            if (page != null) {
                val latencyLabel = if (page.fetchDurationMs > 0L) {
                    val secs = page.fetchDurationMs / 1000.0
                    String.format(java.util.Locale.US, "%.1fs", secs)
                } else null
                // Single Unified Truthful Connection Status Card
                item {
                    val countdownText = syncTokenRemainingSeconds?.let { rem ->
                        val m = rem / 60
                        val s = rem % 60
                        String.format(java.util.Locale.US, "%02d:%02d", m, s)
                    }
                    val isOfflineBootstrap = page.hiddenFields.isEmpty()
                    val connMeta: FetcherConnectionSnapshot = when {
                        uiState.isLoading || uiState.isPostingBack ->
                            FetcherConnectionSnapshot(
                                tone = FetcherHealthTone.PENDING,
                                badge = strings.lookupStatusConnecting,
                                headline = if (uiState.isLoading) strings.lookupLoadingPage else strings.lookupPostBackProgress,
                                explanation = page.pageTitle
                            )
                        isOfflineBootstrap && !uiState.errorMessage.isNullOrBlank() ->
                            FetcherConnectionSnapshot(
                                tone = FetcherHealthTone.ERROR,
                                badge = strings.lookupStatusUnavailable,
                                headline = "Showing cached list — portal unreachable",
                                explanation = uiState.errorMessage.orEmpty()
                            )
                        isOfflineBootstrap ->
                            FetcherConnectionSnapshot(
                                tone = FetcherHealthTone.NEUTRAL,
                                badge = strings.lookupStatusCached,
                                headline = "Cached district list ready",
                                explanation = "Connect to jamabandi.nic.in to load live Tehsil, Village, Year, and CAPTCHA."
                            )
                        !uiState.errorMessage.isNullOrBlank() ->
                            FetcherConnectionSnapshot(
                                tone = FetcherHealthTone.ERROR,
                                badge = strings.lookupStatusUnavailable,
                                headline = "Connection interrupted",
                                explanation = uiState.errorMessage.orEmpty()
                            )
                        captchaTokenState.hasActiveSessionCookie ->
                            FetcherConnectionSnapshot(
                                tone = FetcherHealthTone.CONNECTED,
                                badge = strings.lookupStatusConnected,
                                headline = page.pageTitle.ifBlank { "Connected to Jamabandi Portal" },
                                explanation = "Live official session active on jamabandi.nic.in."
                            )
                        else ->
                            FetcherConnectionSnapshot(
                                tone = FetcherHealthTone.NEUTRAL,
                                badge = strings.lookupStatusUnknown,
                                headline = page.pageTitle.ifBlank { "Jamabandi Portal" },
                                explanation = "Session status not yet confirmed with jamabandi.nic.in."
                            )
                    }
                    val sessionSummary = when {
                        isOfflineBootstrap -> "No live session"
                        captchaTokenState.hasActiveSessionCookie -> "Session cookie active"
                        else -> "No active session cookie"
                    }
                    FetcherConnectionCard(
                        title = strings.lookupConnectionTitle,
                        badgeLabel = connMeta.badge,
                        tone = connMeta.tone,
                        headline = connMeta.headline,
                        explanation = connMeta.explanation,
                        sessionSummary = sessionSummary,
                        latencyLabel = latencyLabel,
                        countdownLabel = countdownText?.let { "${strings.syncTokenTimerNextPrefix}: $it" },
                        priorityBadge = if (uiState.section.isHighestPriority) strings.priorityFastestBadge else null,
                        cachedBadge = if (page.cachedDropdownCount > 0) {
                            val ageLabel = page.oldestCachedAtMillis?.let { ts ->
                                val mins = ((System.currentTimeMillis() - ts).coerceAtLeast(0L) / 60_000L)
                                when {
                                    mins < 1L -> "<1m ago"
                                    mins < 60L -> "${mins}m ago"
                                    mins < 2880L -> "${mins / 60L}h ago"
                                    else -> "${mins / 1440L}d ago"
                                }
                            }
                            if (ageLabel != null) "${strings.lookupCachedBadge} · $ageLabel" else strings.lookupCachedBadge
                        } else null,
                        isBusy = uiState.isLoading || uiState.isPostingBack,
                        strings = strings,
                        onResync = onResyncApi,
                        onClearCache = onClearDropdownCache,
                        onResetSession = onResetSessionToken,
                        errorActions = if (!uiState.errorMessage.isNullOrBlank()) {
                            {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    TextButton(onClick = onResyncApi) {
                                        Text(strings.resyncApiAction)
                                    }
                                    TextButton(onClick = onReloadPage) {
                                        Text(strings.retryConnection)
                                    }
                                    TextButton(
                                        onClick = { onOpenInWebView(uiState.targetUrl, uiState.section) }
                                    ) {
                                        Text(strings.lookupOpenWebViewCta)
                                    }
                                }
                            }
                        } else null
                    )
                }

                // Server Alert / Validation Notice (distinct from connection error card above)
                if (!page.serverNotice.isNullOrBlank() && page.serverNotice != uiState.errorMessage) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = page.serverNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                // Dynamic Form Controls Card
                if (page.selectFields.isNotEmpty() ||
                    page.radioGroups.isNotEmpty() ||
                    page.textFields.isNotEmpty() ||
                    page.captchaImageBytes != null ||
                    page.submitButtons.isNotEmpty()
                ) {
                    item {
                        val isDarkParams = MaterialTheme.colorScheme.background.luminance() < 0.4f
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = null,
                                        tint = if (isDarkParams) DarkTurquoiseSecondary else Color(0xFF063B83),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = strings.lookupFindRecordsTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                // Cascading Select Dropdowns
                                page.selectFields.forEachIndexed { fieldIdx, selectField ->
                                    val selectedVal = uiState.selectValues[selectField.name]
                                        ?: selectField.selectedValue
                                    val selectedLabel = selectField.options
                                        .firstOrNull { it.value == selectedVal }
                                        ?.label
                                        ?.takeIf { it.isNotBlank() }
                                        ?: strings.lookupSelectPlaceholder
                                    val fieldHay = "${selectField.label} ${selectField.id} ${selectField.name}".lowercase()
                                    val isLangField = fieldHay.contains("language") || fieldHay.contains("lang") || fieldHay.contains("भाषा")
                                    val hasPriorNonLang = page.selectFields.take(fieldIdx).any { prev ->
                                        val pHay = "${prev.label} ${prev.id} ${prev.name}".lowercase()
                                        !(pHay.contains("language") || pHay.contains("lang") || pHay.contains("भाषा"))
                                    }
                                    val isKhasraOrRecordField = fieldHay.contains("khasra") ||
                                        fieldHay.contains("khesra") ||
                                        fieldHay.contains("murabba") ||
                                        fieldHay.contains("mustatil") ||
                                        fieldHay.contains("killa") ||
                                        fieldHay.contains("survey") ||
                                        fieldHay.contains("khewat") ||
                                        fieldHay.contains("khatoni") ||
                                        fieldHay.contains("khatauni") ||
                                        fieldHay.contains("खसरा") ||
                                        fieldHay.contains("मुरब्बा") ||
                                        fieldHay.contains("मुस्ततील") ||
                                        fieldHay.contains("खेवट") ||
                                        fieldHay.contains("खतौनी")
                                    val waitingForParent = !isLangField &&
                                        !isKhasraOrRecordField &&
                                        hasPriorNonLang &&
                                        selectField.options.isEmpty()
                                    val fieldIcon = when {
                                        fieldHay.contains("district") || fieldHay.contains("dist") || fieldHay.contains("dname") || fieldHay.contains("जिला") -> Icons.Filled.LocationOn
                                        fieldHay.contains("tehsil") || fieldHay.contains("teh") || fieldHay.contains("tname") || fieldHay.contains("तहसील") -> Icons.Filled.AccountBalance
                                        fieldHay.contains("village") || fieldHay.contains("vill") || fieldHay.contains("mauza") || fieldHay.contains("vname") || fieldHay.contains("गांव") || fieldHay.contains("ग्राम") -> Icons.Filled.Home
                                        fieldHay.contains("year") || fieldHay.contains("period") || fieldHay.contains("yr") || fieldHay.contains("साल") || fieldHay.contains("वर्ष") -> Icons.Filled.CalendarMonth
                                        else -> Icons.Filled.Tag
                                    }

                                    FetcherDropdownField(
                                        label = selectField.label,
                                        selectedLabel = selectedLabel,
                                        enabled = !uiState.isLoading && !uiState.isPostingBack && !waitingForParent,
                                        leadingIcon = fieldIcon,
                                        onClick = { pickerFieldName = selectField.name }
                                    )
                                }

                                // Field helpers for real validation (Required Steps checklist intentionally removed)
                                val isOfflineBootstrap = page.hiddenFields.isEmpty()
                                val regularFields = page.textFields.filterNot { it.isCaptchaField }
                                val captchaFields = page.textFields.filter { it.isCaptchaField }
                                val captchaEntered = captchaFields.isNotEmpty() && captchaFields.all { cf ->
                                    (uiState.textValues[cf.name] ?: cf.value).trim().isNotBlank()
                                }
                                val hasServerCaptcha = page.captchaImageBytes != null ||
                                    page.captchaImageUrl != null ||
                                    !page.captchaTextPrompt.isNullOrBlank() ||
                                    captchaFields.isNotEmpty()
                                val requireCaptchaBeforeSubmit = captchaFields.isNotEmpty() && !captchaEntered

                                // Radio Button Groups (Search By Owner / Khewat / Khasra etc.)
                                val isDarkLookup = MaterialTheme.colorScheme.background.luminance() < 0.4f
                                val radioAccent = if (isDarkLookup) DarkTurquoiseSecondary else MaterialTheme.colorScheme.primary
                                page.radioGroups.forEach { group ->
                                    val selectedRadio = uiState.radioValues[group.name] ?: group.selectedValue
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = group.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            group.options.forEach { opt ->
                                                val isSelected = selectedRadio == opt.value
                                                FilterChip(
                                                    selected = isSelected,
                                                    onClick = { onSelectRadioOption(group, opt) },
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = if (isDarkLookup) Color(0xFF0E3A4A) else Color(0xFFEAF3FE),
                                                        selectedLabelColor = if (isDarkLookup) Color(0xFFC8F7F5) else Color(0xFF063B83)
                                                    ),
                                                    border = FilterChipDefaults.filterChipBorder(
                                                        enabled = true,
                                                        selected = isSelected,
                                                        selectedBorderColor = radioAccent,
                                                        selectedBorderWidth = 1.5.dp
                                                    ),
                                                    label = {
                                                        Text(
                                                            text = opt.label,
                                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                // Non-CAPTCHA Text / Search Inputs with left icon matching Search Parameters card
                                regularFields.forEachIndexed { idx, textField ->
                                    val currentVal = uiState.textValues[textField.name] ?: textField.value
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Tag,
                                            contentDescription = null,
                                            tint = if (isDarkLookup) DarkTurquoiseSecondary else Color(0xFF063B83),
                                            modifier = Modifier.size(22.dp)
                                        )
                                        OutlinedTextField(
                                            value = currentVal,
                                            onValueChange = { onTextValueChanged(textField.name, it) },
                                            label = { Text(textField.label) },
                                            placeholder = if (textField.placeholder.isNotBlank()) {
                                                { Text(textField.placeholder) }
                                            } else {
                                                null
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(
                                                imeAction = if (idx == regularFields.lastIndex && captchaFields.isEmpty()) ImeAction.Search else ImeAction.Next
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                // When CAPTCHA is NOT required, keep the primary action right inside Search Parameters
                                if (!hasServerCaptcha) {
                                    if (page.submitButtons.isNotEmpty()) {
                                        val primaryBtn = page.submitButtons.first()
                                        FetcherPrimaryActionButton(
                                            label = primaryBtn.label,
                                            icon = Icons.Filled.Search,
                                            enabled = !uiState.isPostingBack,
                                            loading = uiState.isPostingBack,
                                            onClick = { onSubmitForm(primaryBtn) },
                                            trailingChevron = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        if (page.submitButtons.size > 1) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                page.submitButtons.drop(1).forEach { btn ->
                                                    OutlinedButton(
                                                        onClick = { onSubmitForm(btn) },
                                                        enabled = !uiState.isPostingBack,
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier.heightIn(min = 48.dp)
                                                    ) {
                                                        Text(btn.label)
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        FetcherPrimaryActionButton(
                                            label = strings.lookupOpenWebViewCta,
                                            icon = Icons.Filled.Public,
                                            enabled = true,
                                            loading = false,
                                            onClick = { onOpenInWebView(uiState.targetUrl, uiState.section) },
                                            trailingChevron = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Separate CAPTCHA Verification Card — shown ONLY when portal requires CAPTCHA
                    val hasServerCaptchaOuter = page.captchaImageBytes != null ||
                        page.captchaImageUrl != null ||
                        !page.captchaTextPrompt.isNullOrBlank() ||
                        page.textFields.any { it.isCaptchaField }

                    if (hasServerCaptchaOuter) {
                        item {
                            val isDarkCap = MaterialTheme.colorScheme.background.luminance() < 0.4f
                            val captchaFieldsOuter = page.textFields.filter { it.isCaptchaField }
                            val captchaEnteredOuter = captchaFieldsOuter.isNotEmpty() && captchaFieldsOuter.all { cf ->
                                (uiState.textValues[cf.name] ?: cf.value).trim().isNotBlank()
                            }
                            val requireCaptchaOuter = captchaFieldsOuter.isNotEmpty() && !captchaEnteredOuter
                            val bitmap = remember(page.captchaImageBytes, page.captchaRefreshToken) {
                                page.captchaImageBytes?.takeIf { it.isNotEmpty() }?.let { bytes ->
                                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                }
                            }
                            val primaryCaptchaField = captchaFieldsOuter.firstOrNull()

                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("lookup_captcha_section")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Shield,
                                            contentDescription = null,
                                            tint = if (isDarkCap) DarkTurquoiseSecondary else Color(0xFF063B83),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = "CAPTCHA Verification",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    // Row 1: Real CAPTCHA Image + circular Refresh Icon + Enter CAPTCHA Input
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (bitmap != null) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = Color(0xFFEAF3FC),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
                                                modifier = Modifier
                                                    .weight(0.42f)
                                                    .height(48.dp)
                                            ) {
                                                Image(
                                                    bitmap = bitmap.asImageBitmap(),
                                                    contentDescription = strings.lookupCaptchaTitle,
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                                )
                                            }
                                        } else if (!page.captchaTextPrompt.isNullOrBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                                modifier = Modifier
                                                    .weight(0.42f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = page.captchaTextPrompt,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        } else {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier
                                                    .weight(0.42f)
                                                    .height(48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable(enabled = !uiState.isLoading && !uiState.isPostingBack) {
                                                        if (page.hiddenFields.isNotEmpty()) onRefreshCaptcha() else onReloadPage()
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = if (uiState.isPostingBack) "Loading…" else "Tap to load",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }

                                        IconButton(
                                            onClick = {
                                                if (page.hiddenFields.isNotEmpty()) onRefreshCaptcha() else onReloadPage()
                                            },
                                            enabled = !uiState.isLoading && !uiState.isPostingBack,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                                .testTag("lookup_refresh_captcha_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Refresh,
                                                contentDescription = strings.lookupCaptchaRefresh,
                                                tint = if (isDarkCap) DarkTurquoiseSecondary else Color(0xFF063B83),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        if (primaryCaptchaField != null) {
                                            val currentVal = uiState.textValues[primaryCaptchaField.name] ?: primaryCaptchaField.value
                                            OutlinedTextField(
                                                value = currentVal,
                                                onValueChange = { onTextValueChanged(primaryCaptchaField.name, it) },
                                                placeholder = {
                                                    Text(
                                                        text = "Enter CAPTCHA",
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Filled.Keyboard,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                },
                                                shape = RoundedCornerShape(14.dp),
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                                modifier = Modifier
                                                    .weight(0.58f)
                                                    .testTag("lookup_captcha_input")
                                            )
                                        }
                                    }

                                    // Additional CAPTCHA fields if portal sends more than one
                                    captchaFieldsOuter.drop(1).forEach { extraField ->
                                        val currentVal = uiState.textValues[extraField.name] ?: extraField.value
                                        OutlinedTextField(
                                            value = currentVal,
                                            onValueChange = { onTextValueChanged(extraField.name, it) },
                                            label = { Text(extraField.label) },
                                            shape = RoundedCornerShape(14.dp),
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    // Row 2: Side-by-side [Paste] & Gradient [Search >] primary button
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (primaryCaptchaField != null) {
                                            OutlinedButton(
                                                onClick = {
                                                    val pasted = clipboard.getText()?.text
                                                        ?.replace(Regex("\\s+"), "")
                                                        ?.trim()
                                                        .orEmpty()
                                                    if (pasted.isNotEmpty()) {
                                                        onTextValueChanged(primaryCaptchaField.name, pasted)
                                                    } else {
                                                        onShowMessage(strings.lookupCaptchaPasteEmpty)
                                                    }
                                                },
                                                shape = RoundedCornerShape(14.dp),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                                modifier = Modifier
                                                    .weight(0.42f)
                                                    .heightIn(min = 50.dp)
                                                    .testTag("lookup_captcha_paste_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.ContentPaste,
                                                    contentDescription = strings.lookupCaptchaPaste,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = strings.lookupCaptchaPaste,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1
                                                )
                                            }
                                        }

                                        if (page.submitButtons.isNotEmpty()) {
                                            val primaryBtn = page.submitButtons.first()
                                            val primaryIsReset = primaryBtn.label.lowercase().let { lbl ->
                                                lbl.contains("reset") || lbl.contains("clear") || lbl.contains("back") || lbl.contains("cancel")
                                            }
                                            FetcherPrimaryActionButton(
                                                label = primaryBtn.label,
                                                icon = Icons.Filled.Search,
                                                enabled = !uiState.isPostingBack && (primaryIsReset || !requireCaptchaOuter),
                                                loading = uiState.isPostingBack,
                                                onClick = { onSubmitForm(primaryBtn) },
                                                trailingChevron = true,
                                                modifier = Modifier.weight(if (primaryCaptchaField != null) 0.58f else 1f)
                                            )
                                        } else {
                                            FetcherPrimaryActionButton(
                                                label = strings.lookupOpenWebViewCta,
                                                icon = Icons.Filled.Public,
                                                enabled = true,
                                                loading = false,
                                                onClick = { onOpenInWebView(uiState.targetUrl, uiState.section) },
                                                trailingChevron = true,
                                                modifier = Modifier.weight(if (primaryCaptchaField != null) 0.58f else 1f)
                                            )
                                        }
                                    }

                                    if (page.submitButtons.size > 1) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            page.submitButtons.drop(1).forEach { btn ->
                                                OutlinedButton(
                                                    onClick = { onSubmitForm(btn) },
                                                    enabled = !uiState.isPostingBack,
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.heightIn(min = 44.dp)
                                                ) {
                                                    Text(btn.label)
                                                }
                                            }
                                        }
                                    }

                                    if (requireCaptchaOuter) {
                                        Text(
                                            text = "Enter the exact security code shown above before searching.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Live Results — hidden when no real tables exist yet (no noisy empty placeholder before search)
                if (page.tables.isNotEmpty()) {
                    item {
                        val isDarkRes = MaterialTheme.colorScheme.background.luminance() < 0.4f
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.BarChart,
                                            contentDescription = null,
                                            tint = if (isDarkRes) DarkTurquoiseSecondary else Color(0xFF063B83),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = strings.lookupResultsTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = onExportPdf,
                                            enabled = !isExportingPdf,
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, if (isDarkRes) DarkTurquoiseSecondary else Color(0xFF1683D8)),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .heightIn(min = 36.dp)
                                                .testTag("lookup_export_pdf_button")
                                        ) {
                                            if (isExportingPdf) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.Download,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "PDF",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = onExportDocx,
                                            enabled = !isExportingPdf,
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, if (isDarkRes) DarkTurquoiseSecondary else Color(0xFF1683D8)),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .heightIn(min = 36.dp)
                                                .testTag("lookup_export_docx_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Description,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "DOCX",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = onExportXlsx,
                                            enabled = !isExportingPdf,
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, Color(0xFF0E9F58)),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .heightIn(min = 36.dp)
                                                .testTag("lookup_export_xlsx_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.TableChart,
                                                contentDescription = null,
                                                tint = Color(0xFF0E9F58),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "Excel",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isDarkRes) Color(0xFF6EE7B7) else Color(0xFF065F46),
                                                maxLines = 1
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onShareDocument("docx") },
                                            enabled = !isExportingPdf,
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .heightIn(min = 36.dp)
                                                .testTag("lookup_share_record_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Share,
                                                contentDescription = "Direct Share via WhatsApp, Bluetooth, Quick Share",
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "Share",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                        val driveScope = rememberCoroutineScope()
                                        var driveSaving by remember { mutableStateOf(false) }
                                        OutlinedButton(
                                            onClick = {
                                                if (!GoogleDriveManager.isConnected()) {
                                                    android.widget.Toast.makeText(
                                                        context,
                                                        "Connect Google Drive in Settings first.",
                                                        android.widget.Toast.LENGTH_LONG
                                                    ).show()
                                                    return@OutlinedButton
                                                }
                                                driveSaving = true
                                                driveScope.launch {
                                                    val res = runCatching {
                                                        val title = page.pageTitle.ifBlank { "Jamabandi_Nakal" }
                                                        val bytes = NakalDocumentExporter.buildDocxBytes(
                                                            title = title,
                                                            sourceUrl = page.currentUrl,
                                                            metadataLine = "Saved from Smart Fetch",
                                                            serverNotice = page.serverNotice,
                                                            tables = page.tables
                                                        )
                                                        val safeName = "${PortalPdfEngine.sanitizeFileName(title)}.docx"
                                                        GoogleDriveManager.uploadBytes(
                                                            bytes = bytes,
                                                            displayName = safeName,
                                                            mimeType = NakalDocumentExporter.DOCX_MIME
                                                        ).getOrThrow()
                                                    }
                                                    driveSaving = false
                                                    val msg = res.fold(
                                                        onSuccess = { "Saved \"${it.name}\" to Google Drive!" },
                                                        onFailure = { it.message ?: "Drive upload failed." }
                                                    )
                                                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                                                }
                                            },
                                            enabled = !driveSaving && !isExportingPdf,
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .heightIn(min = 36.dp)
                                                .testTag("lookup_save_drive_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CloudUpload,
                                                contentDescription = "Save to Google Drive",
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = if (driveSaving) "Saving..." else "Drive",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                page.tables.forEach { table ->
                                    ParsedResultTableCard(
                                        table = table,
                                        onOpenActionLink = onOpenActionLink
                                    )
                                }
                            }
                        }
                    }
                }

                // Portal Document Links (only verified HTTPS links discovered from portal)
                if (page.actionLinks.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = strings.lookupActionLinksTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    page.actionLinks.forEach { link ->
                                        OutlinedButton(
                                            onClick = { onOpenActionLink(link) },
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = link.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun ParsedResultTableCard(
    table: ParsedResultTable,
    onOpenActionLink: (ParsedActionLink) -> Unit
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (table.title.isNotBlank()) {
                Text(
                    text = table.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            val colCount = maxOf(table.headers.size, table.rows.maxOfOrNull { it.size } ?: 0)
            val colWidths = remember(table.headers, table.rows) {
                (0 until colCount).map { idx ->
                    val headerText = table.headers.getOrNull(idx).orEmpty()
                    val maxCellLen = maxOf(
                        headerText.length,
                        table.rows.maxOfOrNull { it.getOrNull(idx)?.length ?: 0 } ?: 0
                    )
                    when {
                        maxCellLen <= 6 -> 68.dp
                        maxCellLen <= 14 -> 112.dp
                        else -> 168.dp
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                if (table.headers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        (0 until colCount).forEach { idx ->
                            Text(
                                text = table.headers.getOrNull(idx).orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(colWidths.getOrElse(idx) { 120.dp }),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                table.rows.forEachIndexed { idx, row ->
                    if (idx > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        (0 until colCount).forEach { colIdx ->
                            Text(
                                text = row.getOrNull(colIdx).orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.width(colWidths.getOrElse(colIdx) { 120.dp })
                            )
                        }
                    }
                }
            }

            if (table.rowLinks.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    table.rowLinks.forEach { link ->
                        AssistChip(
                            onClick = { onOpenActionLink(link) },
                            label = { Text(link.label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchableOptionPickerDialog(
    title: String,
    options: List<SelectOption>,
    selectedValue: String,
    searchHint: String,
    cancelLabel: String,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onOpenInWebView: () -> Unit,
    onSelect: (SelectOption) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(options, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) options else options.filter {
            it.label.lowercase().contains(q) || it.value.lowercase().contains(q)
        }
    }
    val hasOnlyPlaceholder = options.size <= 1 || options.all { opt ->
        val v = opt.value.trim().lowercase()
        val l = opt.label.trim().lowercase()
        v.isBlank() || v == "-1" || v == "0" || l.startsWith("select") || l.startsWith("--")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (options.size > 8) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(searchHint) },
                        leadingIcon = {
                            Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                        },
                        supportingText = {
                            Text("${filtered.size} of ${options.size} options")
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (hasOnlyPlaceholder) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "The portal has not sent options for $title yet. Make sure District, Tehsil, Village, Jamabandi Year, and the Search By option above are selected (or wait for the previous postback to finish), then reload or open this form in the Web Portal.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onRefresh,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Refresh", maxLines = 1)
                                }
                                Button(
                                    onClick = onOpenInWebView,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Web Portal", maxLines = 1)
                                }
                            }
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp)
                ) {
                    itemsIndexed(
                        items = filtered,
                        key = { idx, opt -> "${idx}_${opt.value}_${opt.label}" }
                    ) { _, opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelect(opt) }
                                .padding(horizontal = 6.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadioButton(
                                selected = opt.value == selectedValue,
                                onClick = { onSelect(opt) }
                            )
                            Text(
                                text = opt.label,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(cancelLabel)
            }
        }
    )
}

fun moduleLabel(section: PortalSection, strings: AppStrings): String = when (section) {
    PortalSection.HOME -> strings.portalHomeShortcut
    PortalSection.NAKAL -> strings.serviceNakalTitle
    PortalSection.NAKAL_VERIFY -> strings.serviceNakalVerifyTitle
    PortalSection.GIRDAWARI -> strings.serviceGirdawariTitle
    PortalSection.MUTATION -> strings.serviceMutationTitle
    PortalSection.COURT_CASES -> strings.serviceCourtCasesTitle
    PortalSection.DEED -> strings.serviceDeedTitle
    PortalSection.APPOINTMENT_SLOTS -> strings.serviceSlotsTitle
    PortalSection.COLLECTOR_RATES -> strings.serviceCollectorRatesTitle
    PortalSection.STAMP_DUTY -> strings.serviceStampDutyTitle
    PortalSection.MAP -> strings.serviceMapTitle
    PortalSection.DEED_TEMPLATES -> strings.serviceTemplatesTitle
}

@Composable
private fun DiagnosticKeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f)
        )
    }
}

