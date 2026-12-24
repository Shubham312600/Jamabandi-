package com.example.ui.screens

import android.graphics.BitmapFactory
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
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.sp
import com.example.auth.GoogleDriveManager
import com.example.data.local.PlotPresetEntity
import com.example.data.portal.CaptchaTokenState
import com.example.data.portal.FetchMode
import com.example.data.portal.FormRadioGroup
import com.example.data.portal.FormRadioOption
import com.example.data.portal.FormSelectField
import com.example.data.portal.FormSubmitButton
import com.example.data.portal.NakalDocumentExporter
import com.example.data.portal.ParsedActionLink
import com.example.data.portal.ParsedResultTable
import com.example.data.portal.PortalPdfEngine
import com.example.data.portal.PortalSection
import com.example.data.portal.SelectOption
import com.example.data.portal.SessionStatus
import com.example.i18n.AppStrings
import com.example.ui.NativeLookupUiState
import com.example.ui.components.FetcherConnectionCard
import com.example.ui.components.FetcherConnectionSnapshot
import com.example.ui.components.FetcherDropdownField
import com.example.ui.components.FetcherHealthTone
import com.example.ui.components.FetcherModuleTileStrip
import com.example.ui.components.FetcherPrimaryActionButton
import com.example.ui.components.SmartFetchWaveBackground
import com.example.ui.theme.DarkTurquoiseSecondary
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Suppress("UNUSED_PARAMETER")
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
    val isDarkScreen = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val navyHeading = if (isDarkScreen) Color(0xFFEAF3FF) else Color(0xFF032D68)
    val iconBlue = if (isDarkScreen) DarkTurquoiseSecondary else Color(0xFF004BB5)
    val cardBorder = if (isDarkScreen) Color(0xFF1F3D66) else Color(0xFFD5E7F5)
    val cardBg = if (isDarkScreen) Color(0xFF0D2140) else Color(0xFFFFFFFF)

    var pickerFieldName by remember { mutableStateOf<String?>(null) }
    var showDiagnosticsDetails by remember { mutableStateOf(false) }

    val page = uiState.page
    val isOfflineBootstrap = page != null && page.hiddenFields.isEmpty()

    val activePickerField = pickerFieldName?.let { name ->
        page?.selectFields?.firstOrNull { it.name == name }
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
                val targetUrl = page?.currentUrl?.takeIf { it.isNotBlank() } ?: uiState.targetUrl
                onOpenInWebView(targetUrl, uiState.section)
            },
            onSelect = { opt ->
                pickerFieldName = null
                onSelectDropdownOption(activeField, opt.value)
            }
        )
    }

    // Derived truthful connection snapshot — never hardcodes "Connected" or "Session active"
    val countdownText = syncTokenRemainingSeconds?.let { rem ->
        val m = rem / 60
        val s = rem % 60
        String.format(Locale.US, "%02d:%02d", m, s)
    }
    val latencyLabel = page?.fetchDurationMs?.takeIf { it > 0L }?.let { ms ->
        String.format(Locale.US, "%.1fs", ms / 1000.0)
    }
    val portalIdentity = "WEB-HALRIS Haryana | Jamabandi.nic.in"
    val connMeta: FetcherConnectionSnapshot = when {
        uiState.isLoading || uiState.isPostingBack ->
            FetcherConnectionSnapshot(
                tone = FetcherHealthTone.PENDING,
                badge = strings.lookupStatusConnecting,
                headline = portalIdentity,
                explanation = if (uiState.isLoading) strings.lookupLoadingPage else strings.lookupPostBackProgress
            )
        page == null && !uiState.errorMessage.isNullOrBlank() ->
            FetcherConnectionSnapshot(
                tone = FetcherHealthTone.ERROR,
                badge = strings.lookupStatusUnavailable,
                headline = portalIdentity,
                explanation = uiState.errorMessage.orEmpty()
            )
        page == null ->
            FetcherConnectionSnapshot(
                tone = FetcherHealthTone.NEUTRAL,
                badge = strings.lookupStatusUnknown,
                headline = portalIdentity,
                explanation = "Session status not yet confirmed with jamabandi.nic.in."
            )
        isOfflineBootstrap && !uiState.errorMessage.isNullOrBlank() ->
            FetcherConnectionSnapshot(
                tone = FetcherHealthTone.ERROR,
                badge = strings.lookupStatusUnavailable,
                headline = portalIdentity,
                explanation = uiState.errorMessage.orEmpty()
            )
        isOfflineBootstrap ->
            FetcherConnectionSnapshot(
                tone = FetcherHealthTone.NEUTRAL,
                badge = strings.lookupStatusCached,
                headline = portalIdentity,
                explanation = "Cached district list ready. Connect to jamabandi.nic.in for live session."
            )
        !uiState.errorMessage.isNullOrBlank() ->
            FetcherConnectionSnapshot(
                tone = FetcherHealthTone.ERROR,
                badge = strings.lookupStatusUnavailable,
                headline = portalIdentity,
                explanation = uiState.errorMessage.orEmpty()
            )
        captchaTokenState.hasActiveSessionCookie ->
            FetcherConnectionSnapshot(
                tone = FetcherHealthTone.CONNECTED,
                badge = strings.lookupStatusConnected,
                headline = portalIdentity,
                explanation = "Session active and ready to fetch data"
            )
        else ->
            FetcherConnectionSnapshot(
                tone = FetcherHealthTone.NEUTRAL,
                badge = strings.lookupStatusUnknown,
                headline = portalIdentity,
                explanation = "Session status not yet confirmed with jamabandi.nic.in."
            )
    }
    val sessionSummary = when {
        page == null -> "No active session"
        isOfflineBootstrap -> "Cached offline list"
        captchaTokenState.hasActiveSessionCookie -> "Session cookie active"
        else -> "No active session cookie"
    }

    // Derived CAPTCHA / submit validation helpers
    val regularFields = page?.textFields?.filterNot { it.isCaptchaField }.orEmpty()
    val captchaFields = page?.textFields?.filter { it.isCaptchaField }.orEmpty()
    val captchaEntered = captchaFields.isNotEmpty() && captchaFields.all { cf ->
        (uiState.textValues[cf.name] ?: cf.value).trim().isNotBlank()
    }
    val hasServerCaptcha = page != null && (
        page.captchaImageBytes != null ||
            page.captchaImageUrl != null ||
            !page.captchaTextPrompt.isNullOrBlank() ||
            captchaFields.isNotEmpty()
        )
    val requireCaptchaBeforeSubmit = captchaFields.isNotEmpty() && !captchaEntered

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        // Soft sky-blue wave background artwork behind Smart Fetch cards & bottom nav
        SmartFetchWaveBackground(isDark = isDarkScreen)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. PORTAL CONNECTION (mandatory first content card below Jamabandi header)
            item(key = "smart_fetch_portal_connection") {
                val hasErrorOrDiagnostics = !uiState.isLoading && (
                    !uiState.errorMessage.isNullOrBlank() ||
                        uiState.diagnosticsReport != null
                    )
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
                    cachedBadge = if (page != null && page.cachedDropdownCount > 0) {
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
                    modifier = Modifier.testTag("smart_fetch_portal_connection_card"),
                    errorActions = if (hasErrorOrDiagnostics) {
                        {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    TextButton(
                                        onClick = onReloadPage,
                                        enabled = !uiState.isLoading && !uiState.isPostingBack,
                                        modifier = Modifier.testTag("lookup_error_retry_button")
                                    ) {
                                        Text(strings.retryConnection)
                                    }
                                    TextButton(
                                        onClick = onResetSessionToken,
                                        enabled = !uiState.isLoading,
                                        modifier = Modifier.testTag("lookup_error_reset_token_button")
                                    ) {
                                        Text(strings.resetSessionTokenAction)
                                    }
                                    TextButton(
                                        onClick = onRunDiagnostics,
                                        enabled = !uiState.isRunningDiagnostics,
                                        modifier = Modifier.testTag("lookup_error_diagnostics_button")
                                    ) {
                                        Text(if (uiState.isRunningDiagnostics) "Checking..." else "Diagnostics")
                                    }
                                    TextButton(
                                        onClick = { onOpenInWebView(uiState.targetUrl, uiState.section) },
                                        modifier = Modifier.testTag("lookup_error_open_portal_button")
                                    ) {
                                        Text("Open Web Portal")
                                    }
                                }

                                uiState.diagnosticsReport?.let { report ->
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
                                    TextButton(onClick = { showDiagnosticsDetails = !showDiagnosticsDetails }) {
                                        Text(
                                            text = if (showDiagnosticsDetails) {
                                                "Hide Diagnostics (${report.totalDurationMs} ms)"
                                            } else {
                                                "View Diagnostics (${report.totalDurationMs} ms)"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (showDiagnosticsDetails) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                DiagnosticKeyValueRow("Host", report.host)
                                                DiagnosticKeyValueRow("Session", sessionLabel)
                                                DiagnosticKeyValueRow("Last success", lastSuccessLabel)
                                                report.stages.forEach { st ->
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.Top,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = if (st.ok) Icons.Filled.CheckCircle else Icons.Filled.Error,
                                                            contentDescription = null,
                                                            tint = if (st.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = "${st.stage.name} (${st.durationMs} ms): ${st.detail}",
                                                            style = MaterialTheme.typography.labelSmall,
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
                    } else null
                )
            }

            // 2. SELECT A MODULE TO FETCH (mandatory second content card, directly below Portal Connection)
            item(key = "smart_fetch_module_selector") {
                val nativeModules = PortalSection.catalogModules.filter { it.supportsNativeFetcher }
                FetcherModuleTileStrip(
                    title = strings.lookupSwitchServiceHint,
                    modules = nativeModules,
                    selectedSection = uiState.section,
                    labelProvider = { mod -> moduleLabel(mod, strings) },
                    onSelectModule = onSelectModule,
                    modifier = Modifier.testTag("smart_fetch_module_selector_card")
                )
            }

            // 3. SEARCH PARAMETERS (mandatory third content card, directly below Module Selector)
            item(key = "smart_fetch_search_parameters") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smart_fetch_search_parameters_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = iconBlue,
                                modifier = Modifier.size(23.dp)
                            )
                            Text(
                                text = strings.lookupFindRecordsTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                                fontWeight = FontWeight.Bold,
                                color = navyHeading
                            )
                        }

                        if (uiState.isLoading || uiState.isPostingBack) {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(50))
                            )
                        }

                        if (page != null && !page.serverNotice.isNullOrBlank() && page.serverNotice != uiState.errorMessage) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = page.serverNotice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }

                        if (page != null && page.selectFields.isNotEmpty()) {
                            page.selectFields.forEachIndexed { fieldIdx, selectField ->
                                val selectedVal = uiState.selectValues[selectField.name]
                                    ?: selectField.selectedValue
                                val fieldHay = "${selectField.label} ${selectField.id} ${selectField.name}".lowercase()
                                val isDistrictField = fieldHay.contains("district") ||
                                    fieldHay.contains("dist") ||
                                    fieldHay.contains("dname") ||
                                    fieldHay.contains("जिला")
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

                                val rawSelectedOption = selectField.options.firstOrNull { it.value == selectedVal }
                                val isPlaceholderSelection = selectedVal.isBlank() ||
                                    selectedVal == "-1" ||
                                    selectedVal == "0" ||
                                    rawSelectedOption?.label?.trim()?.startsWith("--") == true ||
                                    rawSelectedOption?.label?.trim()?.startsWith("select", ignoreCase = true) == true
                                val selectedLabel = when {
                                    !isPlaceholderSelection && !rawSelectedOption?.label.isNullOrBlank() ->
                                        rawSelectedOption?.label.orEmpty()
                                    isDistrictField -> "-- जिला चुने --"
                                    !rawSelectedOption?.label.isNullOrBlank() ->
                                        rawSelectedOption?.label.orEmpty()
                                    else -> strings.lookupSelectPlaceholder
                                }

                                val fieldIcon = when {
                                    isDistrictField -> Icons.Filled.LocationOn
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
                        } else {
                            // Honest placeholder while form options are loading or unavailable
                            FetcherDropdownField(
                                label = "Select District",
                                selectedLabel = "-- जिला चुने --",
                                enabled = false,
                                leadingIcon = Icons.Filled.LocationOn,
                                onClick = {}
                            )
                        }

                        // Search By Radio Pill Options (Khewat / Khatauni / Khasra etc.)
                        val radioAccent = if (isDarkScreen) DarkTurquoiseSecondary else Color(0xFF1477F2)
                        val selectedPillBg = if (isDarkScreen) Color(0xFF113B63) else Color(0xFFDBF0FE)
                        val unselectedPillBg = if (isDarkScreen) Color(0xFF102744) else Color(0xFFFFFFFF)
                        val unselectedPillBorder = if (isDarkScreen) Color(0xFF25456F) else Color(0xFFD2E4F5)

                        if (page != null && page.radioGroups.isNotEmpty()) {
                            page.radioGroups.forEach { group ->
                                val selectedRadio = uiState.radioValues[group.name] ?: group.selectedValue
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = group.label.ifBlank { "Search By" },
                                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                                        fontWeight = FontWeight.SemiBold,
                                        color = navyHeading
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        group.options.forEach { opt ->
                                            val isSelected = selectedRadio == opt.value
                                            val optHay = opt.label.lowercase()
                                            val optIcon = when {
                                                optHay.contains("khewat") || optHay.contains("owner") || optHay.contains("खेवट") || optHay.contains("मालिक") -> Icons.Filled.Groups
                                                optHay.contains("khatauni") || optHay.contains("khatoni") || optHay.contains("खतौनी") -> Icons.Filled.Description
                                                optHay.contains("khasra") || optHay.contains("murabba") || optHay.contains("killa") || optHay.contains("खसरा") -> Icons.Filled.LocationOn
                                                else -> Icons.Filled.Tag
                                            }
                                            Surface(
                                                onClick = { onSelectRadioOption(group, opt) },
                                                shape = RoundedCornerShape(50),
                                                color = if (isSelected) selectedPillBg else unselectedPillBg,
                                                border = BorderStroke(
                                                    width = if (isSelected) 1.5.dp else 1.dp,
                                                    color = if (isSelected) radioAccent else unselectedPillBorder
                                                ),
                                                modifier = Modifier
                                                    .heightIn(min = 44.dp)
                                                    .testTag("lookup_radio_${opt.value}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = optIcon,
                                                        contentDescription = null,
                                                        tint = if (isSelected) {
                                                            if (isDarkScreen) DarkTurquoiseSecondary else Color(0xFF004BB5)
                                                        } else {
                                                            if (isDarkScreen) Color(0xFFB3CAE2) else Color(0xFF0A2E5C)
                                                        },
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = opt.label,
                                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (isSelected) {
                                                            if (isDarkScreen) Color.White else Color(0xFF063C85)
                                                        } else {
                                                            if (isDarkScreen) Color(0xFFC5DAF0) else Color(0xFF0F2D54)
                                                        },
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Disabled Search By preview so layout structure stays faithful while loading/offline
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "Search By",
                                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                                    fontWeight = FontWeight.SemiBold,
                                    color = navyHeading
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    listOf(
                                        Triple("Khewat", Icons.Filled.Groups, true),
                                        Triple("Khatauni", Icons.Filled.Description, false),
                                        Triple("Khasra", Icons.Filled.LocationOn, false)
                                    ).forEach { (label, icon, previewSelected) ->
                                        Surface(
                                            enabled = false,
                                            onClick = {},
                                            shape = RoundedCornerShape(50),
                                            color = if (previewSelected) selectedPillBg.copy(alpha = 0.72f) else unselectedPillBg.copy(alpha = 0.72f),
                                            border = BorderStroke(
                                                width = if (previewSelected) 1.5.dp else 1.dp,
                                                color = if (previewSelected) radioAccent.copy(alpha = 0.55f) else unselectedPillBorder
                                            ),
                                            modifier = Modifier.heightIn(min = 44.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                                            ) {
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = null,
                                                    tint = iconBlue.copy(alpha = 0.6f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp),
                                                    fontWeight = if (previewSelected) FontWeight.SemiBold else FontWeight.Medium,
                                                    color = navyHeading.copy(alpha = 0.6f),
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Saved Plot Presets quick copy strip (only if user saved presets)
                        if (presets.isNotEmpty()) {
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

                        // Non-CAPTCHA Text / Search Inputs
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
                                    tint = iconBlue,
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

                        // Inline CAPTCHA Verification block inside Search Parameters — shown ONLY when portal requires CAPTCHA
                        if (hasServerCaptcha && page != null) {
                            val bitmap = remember(page.captchaImageBytes, page.captchaRefreshToken) {
                                page.captchaImageBytes?.takeIf { it.isNotEmpty() }?.let { bytes ->
                                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                }
                            }
                            val primaryCaptchaField = captchaFields.firstOrNull()

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("lookup_captcha_section"),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HorizontalDivider(color = cardBorder.copy(alpha = 0.7f))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Shield,
                                        contentDescription = null,
                                        tint = iconBlue,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Text(
                                        text = "CAPTCHA Verification",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = navyHeading
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (bitmap != null) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color(0xFFEAF3FC),
                                            border = BorderStroke(1.dp, cardBorder),
                                            modifier = Modifier
                                                .weight(0.44f)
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
                                            border = BorderStroke(1.dp, cardBorder),
                                            modifier = Modifier
                                                .weight(0.44f)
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
                                            border = BorderStroke(1.dp, cardBorder),
                                            modifier = Modifier
                                                .weight(0.44f)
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
                                                    color = iconBlue,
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
                                            tint = iconBlue,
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
                                                .weight(0.56f)
                                                .testTag("lookup_captcha_input")
                                        )
                                    }
                                }

                                captchaFields.drop(1).forEach { extraField ->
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

                                if (primaryCaptchaField != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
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
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, cardBorder),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .heightIn(min = 40.dp)
                                                .testTag("lookup_captcha_paste_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ContentPaste,
                                                contentDescription = strings.lookupCaptchaPaste,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = strings.lookupCaptchaPaste,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                        }
                                        if (requireCaptchaBeforeSubmit) {
                                            Text(
                                                text = "Enter the security code above before searching.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. SEARCH RECORDS PRIMARY ACTION (mandatory fourth section, directly below Search Parameters)
            item(key = "smart_fetch_search_records") {
                val primaryBtn = page?.submitButtons?.firstOrNull()
                val primaryIsReset = primaryBtn?.label?.lowercase()?.let { lbl ->
                    lbl.contains("reset") || lbl.contains("clear") || lbl.contains("back") || lbl.contains("cancel")
                } ?: false
                val buttonLabel = when {
                    primaryBtn == null && page == null -> "Search Records"
                    primaryBtn == null -> strings.lookupOpenWebViewCta
                    primaryBtn.label.isBlank() || primaryBtn.label.equals("Search", ignoreCase = true) -> "Search Records"
                    else -> primaryBtn.label
                }
                val buttonEnabled = when {
                    uiState.isLoading || uiState.isPostingBack -> false
                    page == null -> false
                    primaryBtn == null -> true
                    primaryIsReset -> true
                    else -> !requireCaptchaBeforeSubmit
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FetcherPrimaryActionButton(
                        label = buttonLabel,
                        icon = if (primaryBtn == null && page != null) Icons.Filled.Public else Icons.Filled.Search,
                        enabled = buttonEnabled,
                        loading = uiState.isPostingBack,
                        onClick = {
                            if (primaryBtn != null) {
                                onSubmitForm(primaryBtn)
                            } else if (page != null) {
                                onOpenInWebView(uiState.targetUrl, uiState.section)
                            }
                        },
                        trailingChevron = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_fetch_search_records_button")
                    )

                    if (page != null && page.submitButtons.size > 1) {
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
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, cardBorder),
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Text(btn.label)
                                }
                            }
                        }
                    }
                }
            }

            // Live Results — shown below Search Records when real tables exist
            if (page != null && page.tables.isNotEmpty()) {
                item(key = "smart_fetch_results") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        shadowElevation = 3.dp,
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
                                        tint = iconBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = strings.lookupResultsTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = navyHeading,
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
                                        border = BorderStroke(1.dp, if (isDarkScreen) DarkTurquoiseSecondary else Color(0xFF1683D8)),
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
                                        border = BorderStroke(1.dp, if (isDarkScreen) DarkTurquoiseSecondary else Color(0xFF1683D8)),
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
                                            color = if (isDarkScreen) Color(0xFF6EE7B7) else Color(0xFF065F46),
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
            if (page != null && page.actionLinks.isNotEmpty()) {
                item(key = "smart_fetch_action_links") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        shadowElevation = 3.dp,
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
                                color = navyHeading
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
                                        border = BorderStroke(1.dp, cardBorder),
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

            item { Spacer(modifier = Modifier.height(16.dp)) }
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

