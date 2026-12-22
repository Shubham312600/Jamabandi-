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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PlotPresetEntity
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
    var pickerField by remember { mutableStateOf<FormSelectField?>(null) }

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

    pickerField?.let { activeField ->
        SearchableOptionPickerDialog(
            title = activeField.label,
            options = activeField.options,
            selectedValue = uiState.selectValues[activeField.name] ?: activeField.selectedValue,
            searchHint = strings.searchRecordsPlaceholder,
            cancelLabel = strings.cancelLabel,
            onDismiss = { pickerField = null },
            onRefresh = {
                pickerField = null
                onReloadPage()
            },
            onOpenInWebView = {
                pickerField = null
                val targetUrl = uiState.page?.currentUrl?.takeIf { it.isNotBlank() } ?: uiState.targetUrl
                onOpenInWebView(targetUrl, uiState.section)
            },
            onSelect = { opt ->
                pickerField = null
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
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.lookupTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.lookupSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onReloadPage,
                            modifier = Modifier.testTag("lookup_reload_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = strings.portalRefreshDesc
                            )
                        }
                        IconButton(
                            onClick = {
                                onOpenInWebView(
                                    uiState.page?.currentUrl ?: uiState.targetUrl,
                                    uiState.section
                                )
                            },
                            modifier = Modifier.testTag("lookup_open_webview_icon")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = strings.lookupOpenWebViewCta,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 3 Fetch Modes Selector (Mode A / Mode B / Mode C)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = uiState.fetchMode == FetchMode.OFFICIAL_PORTAL,
                        onClick = { onSelectFetchMode(FetchMode.OFFICIAL_PORTAL) },
                        label = { Text("Official Portal") },
                        modifier = Modifier.testTag("fetch_mode_official")
                    )
                    FilterChip(
                        selected = uiState.fetchMode == FetchMode.BROWSER_ASSISTED,
                        onClick = { onSelectFetchMode(FetchMode.BROWSER_ASSISTED) },
                        label = { Text("Local Import") },
                        modifier = Modifier.testTag("fetch_mode_assisted")
                    )
                    FilterChip(
                        selected = uiState.fetchMode == FetchMode.BACKEND_INTEGRATION,
                        onClick = { onSelectFetchMode(FetchMode.BACKEND_INTEGRATION) },
                        label = { Text("Backend Fetch") },
                        modifier = Modifier.testTag("fetch_mode_backend")
                    )
                }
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

            // Module Selector Chips (all native-capable Jamabandi modules)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.lookupSwitchServiceHint,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val nativeModules = PortalSection.catalogModules.filter { it.supportsNativeFetcher }
                        nativeModules.forEach { mod ->
                            FilterChip(
                                selected = uiState.section == mod,
                                onClick = { onSelectModule(mod) },
                                label = { Text(moduleLabel(mod, strings)) },
                                modifier = Modifier.testTag("lookup_chip_${mod.id}")
                            )
                        }
                    }
                }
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
                // Live Session Badge + Page Title + Cookie Status + Cache/Speed Pill
                item {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = page.pageTitle,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val countdownText = syncTokenRemainingSeconds?.let { rem ->
                                        val m = rem / 60
                                        val s = rem % 60
                                        String.format(java.util.Locale.US, "%02d:%02d", m, s)
                                    }
                                    val isOfflineBootstrap = page.hiddenFields.isEmpty()
                                    Text(
                                        text = buildString {
                                            if (uiState.section.isHighestPriority) append("${strings.priorityFastestBadge} • ")
                                            when {
                                                isOfflineBootstrap && !uiState.errorMessage.isNullOrBlank() ->
                                                    append("Cached list • Connection failed")
                                                isOfflineBootstrap ->
                                                    append("Cached list • Connecting...")
                                                !uiState.errorMessage.isNullOrBlank() ->
                                                    append("Connection interrupted")
                                                captchaTokenState.hasActiveSessionCookie ->
                                                    append("Session cookie active")
                                                else ->
                                                    append("No active session cookie")
                                            }
                                            if (countdownText != null) append(" • ${strings.syncTokenTimerNextPrefix}: $countdownText")
                                            if (latencyLabel != null) append(" • $latencyLabel")
                                            if (page.cachedDropdownCount > 0) append(" • ${strings.lookupCachedBadge}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = onResyncApi,
                                    modifier = Modifier.testTag("lookup_resync_api_button")
                                ) {
                                    Text(
                                        text = strings.resyncApiAction,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                TextButton(
                                    onClick = onClearDropdownCache,
                                    modifier = Modifier.testTag("lookup_clear_cache_button")
                                ) {
                                    Text(
                                        text = strings.lookupClearCacheAction,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                TextButton(
                                    onClick = onResetSessionToken,
                                    modifier = Modifier.testTag("lookup_reset_token_button")
                                ) {
                                    Text(
                                        text = strings.resetSessionTokenAction,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }

                // Server Alert / Validation Notice
                if (!page.serverNotice.isNullOrBlank() || !uiState.errorMessage.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = uiState.errorMessage ?: page.serverNotice.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                if (!uiState.errorMessage.isNullOrBlank()) {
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
                            }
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
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Cascading Select Dropdowns
                                page.selectFields.forEach { selectField ->
                                    val selectedVal = uiState.selectValues[selectField.name]
                                        ?: selectField.selectedValue
                                    val selectedLabel = selectField.options
                                        .firstOrNull { it.value == selectedVal }
                                        ?.label
                                        ?: strings.lookupSelectPlaceholder

                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = selectField.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedCard(
                                            onClick = { pickerField = selectField },
                                            modifier = Modifier.fillMaxWidth(),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = selectedLabel,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Icon(
                                                    imageVector = Icons.Filled.ArrowDropDown,
                                                    contentDescription = null
                                                )
                                            }
                                        }
                                    }
                                }

                                // Derive step completion & required field states for Jamabandi lookup flow
                                val isOfflineBootstrap = page.hiddenFields.isEmpty()
                                val regularFields = page.textFields.filterNot { it.isCaptchaField }
                                val captchaFields = page.textFields.filter { it.isCaptchaField }

                                fun isLanguageSelect(f: FormSelectField): Boolean {
                                    val hay = "${f.label} ${f.id} ${f.name}".lowercase()
                                    return hay.contains("language") || hay.contains("lang") || hay.contains("भाषा")
                                }

                                fun isMeaningfulSelection(field: FormSelectField?): Boolean {
                                    if (field == null) return false
                                    val chosen = (uiState.selectValues[field.name] ?: field.selectedValue).trim()
                                    if (chosen.isBlank() || chosen == "-1" || chosen == "0" || chosen == "00" || chosen == "--") return false
                                    val optLabel = field.options.firstOrNull { it.value == chosen }?.label?.trim()?.lowercase().orEmpty()
                                    if (optLabel.isBlank()) return true
                                    return !optLabel.startsWith("select ") &&
                                        !optLabel.startsWith("please select") &&
                                        !optLabel.startsWith("--select") &&
                                        !optLabel.startsWith("-- select") &&
                                        !optLabel.startsWith("choose ") &&
                                        optLabel != "select" &&
                                        optLabel != "--" &&
                                        !optLabel.contains("चुनें")
                                }

                                val nonLangSelects = page.selectFields.filterNot(::isLanguageSelect)
                                fun findSelectByKeywords(keywords: List<String>): FormSelectField? =
                                    nonLangSelects.firstOrNull { f ->
                                        val hay = "${f.label} ${f.id} ${f.name}".lowercase()
                                        keywords.any { kw -> hay.contains(kw) }
                                    }

                                val districtField = findSelectByKeywords(listOf("district", "dist", "dname", "dcode", "जिला")) ?: nonLangSelects.getOrNull(0)
                                val tehsilField = findSelectByKeywords(listOf("tehsil", "teh", "tname", "tcode", "तहसील"))
                                val villageField = findSelectByKeywords(listOf("village", "vill", "mauza", "vname", "vcode", "गांव", "ग्राम"))
                                val yearField = findSelectByKeywords(listOf("year", "jamabandi", "period", "yr", "साल", "वर्ष"))

                                val districtDone = isMeaningfulSelection(districtField)
                                val tehsilDone = isMeaningfulSelection(tehsilField)
                                val villageDone = isMeaningfulSelection(villageField)
                                val yearDone = isMeaningfulSelection(yearField)
                                val searchByDone = page.radioGroups.isNotEmpty() && page.radioGroups.any { grp ->
                                    (uiState.radioValues[grp.name] ?: grp.selectedValue).isNotBlank()
                                }
                                val searchValueDone = regularFields.isNotEmpty() && regularFields.any { tf ->
                                    (uiState.textValues[tf.name] ?: tf.value).trim().isNotBlank()
                                }
                                val captchaChallengeLoaded = page.captchaImageBytes != null || !page.captchaTextPrompt.isNullOrBlank()
                                val captchaEntered = captchaFields.isNotEmpty() && captchaFields.all { cf ->
                                    (uiState.textValues[cf.name] ?: cf.value).trim().isNotBlank()
                                }

                                fun selectedOptionLabel(field: FormSelectField?): String? {
                                    if (!isMeaningfulSelection(field) || field == null) return null
                                    val chosen = (uiState.selectValues[field.name] ?: field.selectedValue).trim()
                                    return field.options.firstOrNull { it.value == chosen }?.label?.trim()?.takeIf { it.isNotBlank() }
                                }

                                // Progressive step tracker & Required Fields Checklist after Jamabandi Year
                                if (uiState.section == PortalSection.NAKAL || (page.radioGroups.isEmpty() && regularFields.isEmpty() && page.selectFields.isNotEmpty())) {
                                    val steps = if (uiState.section == PortalSection.NAKAL) {
                                        listOf(
                                            "District" to districtDone,
                                            "Tehsil" to tehsilDone,
                                            "Village" to villageDone,
                                            "Year" to yearDone,
                                            "Search By" to searchByDone,
                                            "Details" to searchValueDone,
                                            "CAPTCHA" to captchaEntered,
                                            "Fetch" to page.tables.isNotEmpty()
                                        )
                                    } else {
                                        listOf(
                                            "Filters" to page.selectFields.any { isMeaningfulSelection(it) },
                                            "Details" to searchValueDone,
                                            "CAPTCHA" to captchaEntered,
                                            "Fetch" to page.tables.isNotEmpty()
                                        )
                                    }
                                    val activeStepIdx = steps.indexOfFirst { !it.second }.let { if (it < 0) steps.lastIndex else it }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("lookup_cascading_steps_hint")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Required steps (unlocks after Jamabandi Year)",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                            Text(
                                                text = steps.mapIndexed { idx, (label, done) ->
                                                    when {
                                                        done -> "✓ $label"
                                                        idx == activeStepIdx -> "[$label]"
                                                        else -> label
                                                    }
                                                }.joinToString(" → "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.92f)
                                            )
                                            if (uiState.section == PortalSection.NAKAL) {
                                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                                val reqRows = listOf(
                                                    Triple("District *", districtDone, selectedOptionLabel(districtField) ?: "Required"),
                                                    Triple("Tehsil *", tehsilDone, selectedOptionLabel(tehsilField) ?: if (districtDone) "Waiting from portal" else "Select District first"),
                                                    Triple("Village *", villageDone, selectedOptionLabel(villageField) ?: if (tehsilDone) "Waiting from portal" else "Select Tehsil first"),
                                                    Triple("Jamabandi Year *", yearDone, selectedOptionLabel(yearField) ?: if (villageDone) "Waiting from portal" else "Select Village first"),
                                                    Triple("Search By *", searchByDone, if (searchByDone) "Selected" else "Owner / Khewat / Khasra / Date"),
                                                    Triple("Search Value *", searchValueDone, if (searchValueDone) "Entered" else "Enter matching name or number"),
                                                    Triple("CAPTCHA Code *", captchaEntered, if (captchaEntered) "Entered" else if (captchaChallengeLoaded) "Type code below" else "Loads after Year / Search By")
                                                )
                                                reqRows.forEach { (label, ok, status) ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = label,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Medium,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                                        )
                                                        Text(
                                                            text = if (ok) "✓ $status" else status,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Radio Button Groups (Search By Owner / Khewat / Khasra etc.)
                                page.radioGroups.forEach { group ->
                                    val selectedRadio = uiState.radioValues[group.name] ?: group.selectedValue
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = group.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            group.options.forEach { opt ->
                                                FilterChip(
                                                    selected = selectedRadio == opt.value,
                                                    onClick = { onSelectRadioOption(group, opt) },
                                                    label = { Text(opt.label) }
                                                )
                                            }
                                        }
                                    }
                                }

                                // Non-CAPTCHA Text / Search Inputs
                                regularFields.forEach { textField ->
                                    val currentVal = uiState.textValues[textField.name] ?: textField.value
                                    OutlinedTextField(
                                        value = currentVal,
                                        onValueChange = { onTextValueChanged(textField.name, it) },
                                        label = { Text(textField.label) },
                                        placeholder = if (textField.placeholder.isNotBlank()) {
                                            { Text(textField.placeholder) }
                                        } else {
                                            null
                                        },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                // Dedicated Manual CAPTCHA Verification Screen / Section (always visible after Jamabandi Year for Nakal)
                                val hasServerCaptcha = page.captchaImageBytes != null ||
                                    page.captchaImageUrl != null ||
                                    !page.captchaTextPrompt.isNullOrBlank() ||
                                    captchaFields.isNotEmpty()
                                val showCaptchaCard = hasServerCaptcha || uiState.section == PortalSection.NAKAL

                                if (showCaptchaCard) {
                                    val bitmap = remember(page.captchaImageBytes, page.captchaRefreshToken) {
                                        page.captchaImageBytes?.takeIf { it.isNotEmpty() }?.let { bytes ->
                                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("lookup_captcha_section")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${strings.lookupCaptchaTitle} *",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = when {
                                                        bitmap != null || !page.captchaTextPrompt.isNullOrBlank() -> "Live from portal"
                                                        !uiState.errorMessage.isNullOrBlank() -> "Connection error"
                                                        isOfflineBootstrap -> "Not connected"
                                                        !yearDone -> "After Jamabandi Year"
                                                        else -> "Pending from portal"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (bitmap != null || !page.captchaTextPrompt.isNullOrBlank()) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.secondary
                                                    }
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                if (bitmap != null) {
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = Color.White,
                                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                                    ) {
                                                        Image(
                                                            bitmap = bitmap.asImageBitmap(),
                                                            contentDescription = strings.lookupCaptchaTitle,
                                                            contentScale = ContentScale.Fit,
                                                            modifier = Modifier
                                                                .height(54.dp)
                                                                .widthIn(min = 130.dp, max = 220.dp)
                                                                .padding(4.dp)
                                                        )
                                                    }
                                                } else if (!page.captchaTextPrompt.isNullOrBlank()) {
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                                    ) {
                                                        Text(
                                                            text = page.captchaTextPrompt,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                                        )
                                                    }
                                                } else {
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = MaterialTheme.colorScheme.surface,
                                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Text(
                                                            text = when {
                                                                !uiState.errorMessage.isNullOrBlank() ->
                                                                    "Live CAPTCHA could not load because jamabandi.nic.in reset or closed the connection. Tap Retry or complete CAPTCHA in the Web Portal."
                                                                isOfflineBootstrap ->
                                                                    "Showing cached District only. Connect to jamabandi.nic.in to load Tehsil, Village, Jamabandi Year, Search By options, and the official CAPTCHA."
                                                                !yearDone ->
                                                                    "Select District, Tehsil, Village, and Jamabandi Year above to unlock the required Search By options and official CAPTCHA challenge."
                                                                else ->
                                                                    "Waiting for the official CAPTCHA challenge from jamabandi.nic.in. Choose a Search By option or tap Load / Refresh Captcha."
                                                            },
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                                        )
                                                    }
                                                }
                                                TextButton(
                                                    onClick = {
                                                        if (hasServerCaptcha && !isOfflineBootstrap) {
                                                            onRefreshCaptcha()
                                                        } else {
                                                            onReloadPage()
                                                        }
                                                    },
                                                    enabled = !uiState.isLoading && !uiState.isPostingBack,
                                                    modifier = Modifier.testTag("lookup_refresh_captcha_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Refresh,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(if (hasServerCaptcha) strings.lookupCaptchaRefresh else "Load Captcha")
                                                }
                                            }

                                            // CAPTCHA Input Fields directly under Captcha Challenge
                                            captchaFields.forEach { textField ->
                                                val currentVal = uiState.textValues[textField.name] ?: textField.value
                                                OutlinedTextField(
                                                    value = currentVal,
                                                    onValueChange = { onTextValueChanged(textField.name, it) },
                                                    label = { Text("${strings.lookupCaptchaInputHint} *") },
                                                    placeholder = if (textField.placeholder.isNotBlank()) {
                                                        { Text(textField.placeholder) }
                                                    } else {
                                                        null
                                                    },
                                                    singleLine = true,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("lookup_captcha_input")
                                                )
                                            }

                                            if (!hasServerCaptcha) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .horizontalScroll(rememberScrollState()),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedButton(
                                                        onClick = onResyncApi,
                                                        enabled = !uiState.isLoading && !uiState.isPostingBack
                                                    ) {
                                                        Text(strings.resyncApiAction)
                                                    }
                                                    OutlinedButton(
                                                        onClick = { onOpenInWebView(uiState.targetUrl, uiState.section) }
                                                    ) {
                                                        Text(strings.lookupOpenWebViewCta)
                                                    }
                                                }
                                            } else if (captchaFields.isNotEmpty() && !captchaEntered) {
                                                Text(
                                                    text = "Enter the exact security code shown above before fetching the record.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                    }
                                }

                                // Submit / Search Buttons
                                if (page.submitButtons.isNotEmpty()) {
                                    val requireCaptchaBeforeSubmit = captchaFields.isNotEmpty() && !captchaEntered
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        page.submitButtons.forEachIndexed { idx, btn ->
                                            val isResetAction = btn.label.lowercase().let { lbl ->
                                                lbl.contains("reset") || lbl.contains("clear") || lbl.contains("back") || lbl.contains("cancel")
                                            }
                                            val enabled = !uiState.isPostingBack && (isResetAction || idx != 0 || !requireCaptchaBeforeSubmit)
                                            if (idx == 0) {
                                                Button(
                                                    onClick = { onSubmitForm(btn) },
                                                    enabled = enabled
                                                ) {
                                                    Text(btn.label)
                                                }
                                            } else {
                                                OutlinedButton(
                                                    onClick = { onSubmitForm(btn) },
                                                    enabled = enabled
                                                ) {
                                                    Text(btn.label)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Parsed Result Tables from Server
                if (page.tables.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.lookupResultsTitle,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Button(
                                onClick = onExportPdf,
                                enabled = !isExportingPdf,
                                modifier = Modifier.testTag("lookup_export_pdf_button")
                            ) {
                                if (isExportingPdf) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.PictureAsPdf,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.lookupExportPdfCta)
                            }
                        }
                    }

                    items(page.tables) { table ->
                        ParsedResultTableCard(
                            table = table,
                            onOpenActionLink = onOpenActionLink
                        )
                    }
                } else {
                    item {
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.lookupNoTablesYet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                TextButton(
                                    onClick = { onOpenInWebView(page.currentUrl, uiState.section) }
                                ) {
                                    Text(strings.lookupOpenWebViewCta)
                                }
                            }
                        }
                    }
                }

                // Actionable Document / PDF Links Discovered on Page
                if (page.actionLinks.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = strings.lookupActionLinksTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                page.actionLinks.forEach { link ->
                                    AssistChip(
                                        onClick = { onOpenActionLink(link) },
                                        label = { Text(link.label) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    )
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
        if (q.isEmpty()) options else options.filter { it.label.lowercase().contains(q) }
    }
    val hasOnlyPlaceholder = options.size <= 1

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
                    items(filtered) { opt ->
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

