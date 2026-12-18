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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.PlotPresetEntity
import com.example.data.portal.CaptchaTokenState
import com.example.data.portal.FormRadioGroup
import com.example.data.portal.FormRadioOption
import com.example.data.portal.FormSelectField
import com.example.data.portal.FormSubmitButton
import com.example.data.portal.ParsedResultTable
import com.example.data.portal.PortalSection
import com.example.data.portal.SelectOption
import com.example.i18n.AppStrings
import com.example.ui.NativeLookupUiState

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
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        onEnsureLoaded()
    }

    val clipboard = LocalClipboardManager.current
    var pickerField by remember { mutableStateOf<FormSelectField?>(null) }

    pickerField?.let { activeField ->
        SearchableOptionPickerDialog(
            title = activeField.label,
            options = activeField.options,
            selectedValue = uiState.selectValues[activeField.name] ?: activeField.selectedValue,
            searchHint = strings.searchRecordsPlaceholder,
            cancelLabel = strings.cancelLabel,
            onDismiss = { pickerField = null },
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

            // Loading / Postback Indicator
            if (uiState.isLoading || uiState.isPostingBack) {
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

            // Error / Offline State
            if (uiState.errorMessage != null && uiState.page == null && !uiState.isLoading) {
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
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = strings.lookupErrorTitle,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${uiState.errorMessage}\n\nNote: jamabandi.nic.in (NIC Haryana) may block non-Indian cloud emulator IPs or require an Indian mobile/broadband connection. You can still test opening it in the Web Portal.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onResyncApi,
                                    modifier = Modifier.testTag("lookup_error_resync_button")
                                ) {
                                    Text(strings.resyncApiAction)
                                }
                                OutlinedButton(onClick = onReloadPage) {
                                    Text(strings.retryConnection)
                                }
                                OutlinedButton(
                                    onClick = onResetSessionToken,
                                    modifier = Modifier.testTag("lookup_error_reset_token_button")
                                ) {
                                    Text(strings.resetSessionTokenAction)
                                }
                                OutlinedButton(
                                    onClick = { onOpenInWebView(uiState.targetUrl, uiState.section) }
                                ) {
                                    Text(strings.lookupErrorFallbackCta)
                                }
                            }
                            Text(
                                text = "${strings.captchaTokenLabel}: ${captchaTokenState.token} (#${captchaTokenState.refreshCount})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Live Parsed ASP.NET Form
            val page = uiState.page
            if (page != null) {
                val activeToken = page.captchaRefreshToken.ifBlank { captchaTokenState.token }
                val latencyLabel = if (page.fetchDurationMs > 0L) {
                    val secs = page.fetchDurationMs / 1000.0
                    String.format(java.util.Locale.US, "%.1fs", secs)
                } else null
                // Live Session Badge + Page Title + Captcha Token + Cache/Speed Pill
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
                                    Text(
                                        text = buildString {
                                            if (uiState.section.isHighestPriority) append("${strings.priorityFastestBadge} • ")
                                            append("${strings.captchaTokenLabel}: $activeToken (#${captchaTokenState.refreshCount})")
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
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = uiState.errorMessage ?: page.serverNotice.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                if (!uiState.errorMessage.isNullOrBlank()) {
                                    Row {
                                        TextButton(onClick = onResyncApi) {
                                            Text(strings.resyncApiAction)
                                        }
                                        TextButton(onClick = onReloadPage) {
                                            Text(strings.retryConnection)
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
                                val regularFields = page.textFields.filterNot { it.isCaptchaField }
                                val captchaFields = page.textFields.filter { it.isCaptchaField }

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

                                // Live Captcha Image / Fallback Section
                                val hasCaptchaSection = page.captchaImageBytes != null ||
                                    page.captchaImageUrl != null ||
                                    !page.captchaTextPrompt.isNullOrBlank() ||
                                    captchaFields.isNotEmpty()

                                if (hasCaptchaSection) {
                                    val bitmap = remember(page.captchaImageBytes, page.captchaRefreshToken) {
                                        page.captchaImageBytes?.takeIf { it.isNotEmpty() }?.let { bytes ->
                                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                        }
                                    }
                                    val tokenDisplay = page.captchaRefreshToken.ifBlank { captchaTokenState.token }
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = strings.lookupCaptchaTitle,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = tokenDisplay,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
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
                                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Text(
                                                        text = "Captcha not received — tap Refresh or Reset Token",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                                    )
                                                }
                                            }
                                            TextButton(
                                                onClick = onRefreshCaptcha,
                                                modifier = Modifier.testTag("lookup_refresh_captcha_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Refresh,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(strings.lookupCaptchaRefresh)
                                            }
                                        }
                                    }
                                }

                                // CAPTCHA Input Fields directly under Captcha Image
                                captchaFields.forEach { textField ->
                                    val currentVal = uiState.textValues[textField.name] ?: textField.value
                                    OutlinedTextField(
                                        value = currentVal,
                                        onValueChange = { onTextValueChanged(textField.name, it) },
                                        label = { Text(strings.lookupCaptchaInputHint) },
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

                                // Submit / Search Buttons
                                if (page.submitButtons.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        page.submitButtons.forEachIndexed { idx, btn ->
                                            if (idx == 0) {
                                                Button(
                                                    onClick = { onSubmitForm(btn) },
                                                    enabled = !uiState.isPostingBack
                                                ) {
                                                    Text(btn.label)
                                                }
                                            } else {
                                                OutlinedButton(
                                                    onClick = { onSubmitForm(btn) },
                                                    enabled = !uiState.isPostingBack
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
                            onOpenLink = { url -> onOpenInWebView(url, uiState.section) }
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
                                        onClick = { onOpenInWebView(link.url, uiState.section) },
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
    onOpenLink: (String) -> Unit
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
                            onClick = { onOpenLink(link.url) },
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
    onSelect: (SelectOption) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(options, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) options else options.filter { it.label.lowercase().contains(q) }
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
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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
