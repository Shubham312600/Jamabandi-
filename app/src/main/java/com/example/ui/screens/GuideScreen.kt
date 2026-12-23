package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ai.AiConnectionMode
import com.example.ai.AiRepository
import com.example.ai.GeminiKeyStore
import com.example.data.portal.CaptchaTokenState
import com.example.data.portal.PortalSection
import com.example.data.preferences.AppThemeMode
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import kotlinx.coroutines.launch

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
    var geminiKeyDraft by remember { mutableStateOf("") }
    var hasGeminiKey by remember { mutableStateOf(geminiKeyStore.hasKey()) }
    var maskedGeminiKey by remember { mutableStateOf(geminiKeyStore.maskedPreview().orEmpty()) }
    var aiUrlDraft by remember(aiBackendUrl) { mutableStateOf(aiBackendUrl) }
    var aiTestBusy by remember { mutableStateOf(false) }
    var aiStatusNote by remember { mutableStateOf<String?>(null) }
    var customTimerText by remember(syncTokenRefreshSeconds) {
        mutableStateOf(if (syncTokenRefreshSeconds > 0) syncTokenRefreshSeconds.toString() else "")
    }
    LaunchedEffect(syncTokenRefreshSeconds) {
        customTimerText = if (syncTokenRefreshSeconds > 0) syncTokenRefreshSeconds.toString() else ""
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = strings.settingsTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = strings.settingsSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Single-Elevation Settings Card
            item {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Language Setting
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.languageSettingTitle,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = strings.languageSettingSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

                        // Theme Mode Setting
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DarkMode,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.themeSettingTitle,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = strings.themeSettingSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Portal Layout Width
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DesktopWindows,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.desktopSettingTitle,
                                    style = MaterialTheme.typography.titleSmall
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

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // PDF Save Folder (/storage/emulated/0/Jamabandi via SAF on Android 11+)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.saveFolderSettingTitle,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = saveFolderPath ?: strings.saveFolderFallbackSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Session Token
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.captchaTokenLabel,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = (if (captchaTokenState.hasActiveSessionCookie) strings.sessionCookieActiveLabel else strings.sessionCookieNoneLabel) +
                                        " · CAPTCHA: ${captchaTokenState.captchaState.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = onResetSessionToken,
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

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Custom Sync Token Refresh Timer
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.syncTokenTimerTitle,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = strings.syncTokenTimerSubtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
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

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // AI Connection (Direct Gemini API Key or Custom Server URL)
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "AI Connection (Gemini API)",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (aiConnectionMode == AiConnectionMode.DIRECT_GEMINI) {
                                            if (hasGeminiKey) "Direct Gemini connected ($maskedGeminiKey)" else "Paste your Gemini API key from Google AI Studio"
                                        } else {
                                            aiBackendUrl.ifBlank { "Custom HTTPS companion backend URL" }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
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

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Reset to Defaults
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.RestartAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.settingsResetDefaults,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = strings.settingsResetDefaultsSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = onResetDefaults,
                                modifier = Modifier.testTag("guide_reset_defaults_button")
                            ) {
                                Text(strings.settingsResetDefaults)
                            }
                        }
                    }
                }
            }

            // Official Portal Source Card
            item {
                OutlinedCard(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(PortalSection.PORTAL_HOME_URL))
                            )
                        }
                    },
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
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.officialSourceLabel,
                                style = MaterialTheme.typography.titleSmall,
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
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
