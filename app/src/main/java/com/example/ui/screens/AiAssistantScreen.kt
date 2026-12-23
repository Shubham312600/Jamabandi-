package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiAgentCoordinator
import com.example.ai.AiAttachmentMeta
import com.example.ai.AiChatMessage
import com.example.ai.AiConnectionMode
import com.example.ai.AiMemoryNote
import com.example.ai.AiModelOption
import com.example.ai.AiPersona
import com.example.ai.AiRepository
import com.example.ai.AiToolCategory
import com.example.ai.GeminiKeyStore
import com.example.ai.JamabandiToolRegistry
import com.example.ai.NakalCalculator
import com.example.ai.PendingToolCall
import com.example.ai.ToolApprovalPolicy
import com.example.ai.ToolExecutionResult
import kotlinx.coroutines.launch
import org.json.JSONObject

private val RoyalNavyDeep = Color(0xFF071426)
private val RoyalNavyCard = Color(0xFF0B2344)
private val CyanAccent = Color(0xFF20C7C2)
private val RoyalBlue = Color(0xFF0B4A9E)

private enum class AiSubTab(val label: String) {
    CHAT("Chat"),
    NAKAL("Nakal"),
    TOOLS("AI Tools"),
    MEMORY("Memory")
}

@Composable
fun AiAssistantScreen(
    aiRepository: AiRepository,
    geminiKeyStore: GeminiKeyStore,
    connectionMode: AiConnectionMode,
    backendUrl: String,
    selectedModelId: String,
    onSelectConnectionMode: (AiConnectionMode) -> Unit,
    onSaveBackendUrl: (String) -> Unit,
    onSelectModel: (AiModelOption) -> Unit,
    languageCode: String,
    currentPageRevision: Long,
    onOpenSmartFetchNakal: () -> Unit,
    onOpenWebPortal: () -> Unit,
    onShowMessage: (String) -> Unit,
    onExecuteLocalTool: (toolName: String, args: JSONObject, callId: String) -> ToolExecutionResult,
    initialSubTabKey: String = "chat",
    initialDraft: String = "",
    initialPersona: AiPersona? = null,
    launchNonce: Long = 0L
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var subTab by remember { mutableStateOf(AiSubTab.CHAT) }
    var selectedPersona by remember { mutableStateOf(AiPersona.LAND_GUIDE) }
    val selectedModel = remember(selectedModelId) { AiModelOption.fromId(selectedModelId) }
    var draft by remember { mutableStateOf("") }
    androidx.compose.runtime.LaunchedEffect(launchNonce) {
        if (launchNonce > 0L) {
            subTab = when (initialSubTabKey) {
                "nakal" -> AiSubTab.NAKAL
                "tools" -> AiSubTab.TOOLS
                "memory" -> AiSubTab.MEMORY
                else -> AiSubTab.CHAT
            }
            if (initialPersona != null) {
                selectedPersona = initialPersona
            }
            if (initialDraft.isNotBlank()) {
                draft = initialDraft
            }
        }
    }
    var isSending by remember { mutableStateOf(false) }
    var uploadConsent by remember { mutableStateOf(false) }
    var memoryEnabled by remember { mutableStateOf(false) }
    var newMemoryText by remember { mutableStateOf("") }
    var toolCategoryFilter by remember { mutableStateOf<AiToolCategory?>(null) }

    // On-device Gemini API key & server setup state
    var hasSavedKey by remember { mutableStateOf(geminiKeyStore.hasKey()) }
    var maskedKey by remember { mutableStateOf(geminiKeyStore.maskedPreview().orEmpty()) }
    var showSetupPanel by remember {
        mutableStateOf(
            if (connectionMode == AiConnectionMode.DIRECT_GEMINI) !geminiKeyStore.hasKey()
            else backendUrl.isBlank()
        )
    }
    var keyDraft by remember { mutableStateOf("") }
    var urlDraft by remember(backendUrl) { mutableStateOf(backendUrl) }
    var isTestingKey by remember { mutableStateOf(false) }
    var setupStatusMessage by remember { mutableStateOf<String?>(null) }
    var setupIsError by remember { mutableStateOf(false) }

    // Offline Nakal share calculator
    var shareAreaInput by remember { mutableStateOf("") }
    var shareUnit by remember { mutableStateOf("kanal") }
    var shareFractionInput by remember { mutableStateOf("") }

    val messages = remember { mutableStateListOf<AiChatMessage>() }
    val attachments = remember { mutableStateListOf<AiAttachmentMeta>() }
    val memoryNotes = remember { mutableStateListOf<AiMemoryNote>() }
    var activeTurnToken by remember { mutableStateOf<String?>(null) }

    val coordinator = remember(currentPageRevision) {
        AiAgentCoordinator(
            currentPageRevisionProvider = { currentPageRevision },
            executor = onExecuteLocalTool
        )
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (attachments.size >= 4) {
            onShowMessage("Maximum 4 attachments allowed per message.")
            return@rememberLauncherForActivityResult
        }
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val allowed = setOf("application/pdf", "image/png", "image/jpeg", "image/webp")
        if (mime !in allowed) {
            onShowMessage("Supported types: PDF, PNG, JPEG, WebP.")
            return@rememberLauncherForActivityResult
        }
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()
        if (bytes == null || bytes.isEmpty() || bytes.size > 5 * 1024 * 1024) {
            onShowMessage("File is empty or exceeds the 5 MB limit.")
            return@rememberLauncherForActivityResult
        }
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        attachments.add(
            AiAttachmentMeta(
                id = "att_${System.currentTimeMillis()}",
                name = uri.lastPathSegment?.substringAfterLast('/') ?: "document",
                mimeType = mime,
                sizeBytes = bytes.size,
                base64Data = encoded
            )
        )
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val text = matches?.firstOrNull().orEmpty()
            if (text.isNotBlank()) {
                draft = if (draft.isBlank()) text else "$draft $text"
            }
        }
    }

    fun sendPrompt(overrideText: String? = null) {
        val text = (overrideText ?: draft).trim()
        if (text.isBlank() && attachments.isEmpty()) return
        if (attachments.isNotEmpty() && !uploadConsent) {
            onShowMessage("Tick the consent checkbox before sending attached documents.")
            return
        }
        messages.add(
            AiChatMessage(
                id = "u_${System.currentTimeMillis()}",
                isUser = true,
                text = text.ifBlank { "Inspect attached document(s)." }
            )
        )
        val outgoingAttachments = attachments.toList()
        attachments.clear()
        uploadConsent = false
        draft = ""
        isSending = true

        val appCtx = JSONObject().apply {
            put("currentScreen", "ai")
            put("language", languageCode)
            put("pageRevision", currentPageRevision)
        }

        scope.launch {
            val reply = aiRepository.sendChat(
                message = text,
                persona = selectedPersona,
                history = messages.toList(),
                appContext = appCtx,
                attachments = outgoingAttachments,
                memoryNotes = if (memoryEnabled) memoryNotes.toList() else emptyList(),
                model = selectedModel
            )
            isSending = false
            if (!reply.ok) {
                messages.add(
                    AiChatMessage(
                        id = "e_${System.currentTimeMillis()}",
                        isUser = false,
                        text = reply.errorMessage ?: "AI backend unavailable right now.",
                        errorCode = reply.errorCode
                    )
                )
                return@launch
            }
            activeTurnToken = reply.turnStateToken
            messages.add(
                AiChatMessage(
                    id = "a_${System.currentTimeMillis()}",
                    isUser = false,
                    text = reply.reply.orEmpty(),
                    pendingToolCalls = reply.pendingToolCalls,
                    provenanceNote = "Verify critical land record values on official jamabandi.nic.in."
                )
            )
        }
    }

    fun approveToolCall(call: PendingToolCall) {
        val res = coordinator.executeApprovedCall(call)
        messages.add(
            AiChatMessage(
                id = "t_${System.currentTimeMillis()}",
                isUser = false,
                text = "${if (res.ok) "✓" else "✕"} ${res.summary}",
                toolResults = listOf(res)
            )
        )
        val token = activeTurnToken ?: return
        scope.launch {
            val cont = aiRepository.continueTurn(
                turnStateToken = token,
                results = listOf(res),
                persona = selectedPersona,
                appContext = JSONObject().apply {
                    put("currentScreen", "ai")
                    put("language", languageCode)
                    put("pageRevision", currentPageRevision)
                },
                model = selectedModel
            )
            if (cont.ok && !cont.reply.isNullOrBlank()) {
                activeTurnToken = cont.turnStateToken
                messages.add(
                    AiChatMessage(
                        id = "ac_${System.currentTimeMillis()}",
                        isUser = false,
                        text = cont.reply,
                        pendingToolCalls = cont.pendingToolCalls
                    )
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Royal Navy & Cyan header card (no fictional data / no Pro badge)
        Card(
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.35f)),
            colors = CardDefaults.cardColors(containerColor = RoyalNavyDeep)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(RoyalNavyDeep, RoyalNavyCard)))
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CyanAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.5f)),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CyanAccent)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (languageCode == "hi") "AI सहायक और नकल इंटेलिजेंस" else "AI Assistant & Nakal Intelligence",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = when {
                                connectionMode == AiConnectionMode.DIRECT_GEMINI && hasSavedKey ->
                                    "Connected · Direct Gemini ($maskedKey)"
                                connectionMode == AiConnectionMode.DIRECT_GEMINI ->
                                    "Not connected · Add your Gemini API key below"
                                backendUrl.isNotBlank() ->
                                    "Custom Server Mode"
                                else ->
                                    "Not connected · Enter server URL or Gemini key"
                            },
                            color = if (
                                (connectionMode == AiConnectionMode.DIRECT_GEMINI && hasSavedKey) ||
                                (connectionMode == AiConnectionMode.COMPANION_SERVER && backendUrl.isNotBlank())
                            ) Color(0xFF7AF0EB) else Color(0xFFFCD34D),
                            fontSize = 11.sp
                        )
                    }
                    OutlinedButton(
                        onClick = { showSetupPanel = !showSetupPanel },
                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = if (showSetupPanel) "Hide" else "API Setup",
                            color = CyanAccent,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Sub-tab selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiSubTab.values().forEach { tab ->
                FilterChip(
                    selected = subTab == tab,
                    onClick = { subTab = tab },
                    label = { Text(tab.label, fontSize = 12.sp) }
                )
            }
        }

        when (subTab) {
            AiSubTab.CHAT -> {
                if (showSetupPanel) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.45f)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Connect Gemini AI",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Paste your own Gemini API key from Google AI Studio to connect directly over HTTPS (stored encrypted on this phone only).",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AiConnectionMode.values().forEach { mode ->
                                    FilterChip(
                                        selected = connectionMode == mode,
                                        onClick = {
                                            onSelectConnectionMode(mode)
                                            setupStatusMessage = null
                                        },
                                        label = { Text(mode.label, fontSize = 11.sp) }
                                    )
                                }
                            }
                            if (connectionMode == AiConnectionMode.DIRECT_GEMINI) {
                                OutlinedTextField(
                                    value = keyDraft,
                                    onValueChange = { keyDraft = it },
                                    label = { Text("Gemini API Key (AIza...)") },
                                    placeholder = {
                                        Text(if (hasSavedKey) "Saved: $maskedKey (paste to replace)" else "Paste your key here")
                                    },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        enabled = !isTestingKey && (keyDraft.isNotBlank() || hasSavedKey),
                                        onClick = {
                                            if (keyDraft.isNotBlank()) {
                                                geminiKeyStore.saveKey(keyDraft)
                                                hasSavedKey = geminiKeyStore.hasKey()
                                                maskedKey = geminiKeyStore.maskedPreview().orEmpty()
                                                keyDraft = ""
                                            }
                                            isTestingKey = true
                                            setupStatusMessage = "Testing Gemini connection..."
                                            setupIsError = false
                                            scope.launch {
                                                val res = aiRepository.fetchStatus()
                                                isTestingKey = false
                                                res.fold(
                                                    onSuccess = { info ->
                                                        setupIsError = !info.available
                                                        setupStatusMessage = info.note.ifBlank { "Connected to Gemini API." }
                                                        if (info.available) {
                                                            onShowMessage("Gemini connected successfully!")
                                                            showSetupPanel = false
                                                        }
                                                    },
                                                    onFailure = { err ->
                                                        setupIsError = true
                                                        setupStatusMessage = err.message ?: "Unable to verify Gemini API key."
                                                    }
                                                )
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = RoyalNavyCard)
                                    ) {
                                        Text(if (isTestingKey) "Testing..." else "Save & Test", color = CyanAccent, fontSize = 12.sp)
                                    }
                                    if (hasSavedKey) {
                                        OutlinedButton(
                                            onClick = {
                                                geminiKeyStore.clearKey()
                                                hasSavedKey = false
                                                maskedKey = ""
                                                keyDraft = ""
                                                setupIsError = false
                                                setupStatusMessage = "API key cleared from this device."
                                            }
                                        ) {
                                            Text("Clear Key", fontSize = 12.sp)
                                        }
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = urlDraft,
                                    onValueChange = { urlDraft = it },
                                    label = { Text("Custom HTTPS Backend URL") },
                                    placeholder = { Text("https://your-server.example.com") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "Note: AI Studio preview URLs require browser cookies and will not work from mobile apps.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        enabled = !isTestingKey,
                                        onClick = {
                                            val cleaned = urlDraft.trim().trimEnd('/')
                                            if (cleaned.isNotEmpty() && !cleaned.startsWith("https://")) {
                                                setupIsError = true
                                                setupStatusMessage = "Server URL must start with https://"
                                                return@Button
                                            }
                                            onSaveBackendUrl(cleaned)
                                            isTestingKey = true
                                            setupStatusMessage = "Checking server..."
                                            setupIsError = false
                                            scope.launch {
                                                val res = aiRepository.fetchStatus()
                                                isTestingKey = false
                                                res.fold(
                                                    onSuccess = { info ->
                                                        setupIsError = !info.available
                                                        setupStatusMessage = info.note.ifBlank { "Server responded." }
                                                        if (info.available) showSetupPanel = false
                                                    },
                                                    onFailure = { err ->
                                                        setupIsError = true
                                                        setupStatusMessage = err.message ?: "Unable to reach server."
                                                    }
                                                )
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = RoyalNavyCard)
                                    ) {
                                        Text(if (isTestingKey) "Checking..." else "Save & Test", color = CyanAccent, fontSize = 12.sp)
                                    }
                                }
                            }
                            setupStatusMessage?.let { statusMsg ->
                                Text(
                                    text = statusMsg,
                                    fontSize = 11.sp,
                                    color = if (setupIsError) Color(0xFFDC2626) else Color(0xFF0F766E)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AiModelOption.values().forEach { modelOpt ->
                        FilterChip(
                            selected = selectedModel == modelOpt,
                            onClick = { onSelectModel(modelOpt) },
                            label = { Text(modelOpt.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AiPersona.values().forEach { persona ->
                        FilterChip(
                            selected = selectedPersona == persona,
                            onClick = { selectedPersona = persona },
                            label = { Text(persona.label, fontSize = 11.sp) }
                        )
                    }
                }

                if (messages.isEmpty()) {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Ask Jamabandi AI or open Smart Fetch",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                "Official records always come from jamabandi.nic.in with manual CAPTCHA entry.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    "Explain Khewat & Khasra",
                                    "Estimate Stamp Duty ₹50L urban",
                                    "Open Jamabandi Nakal"
                                ).forEach { prompt ->
                                    OutlinedButton(onClick = { sendPrompt(prompt) }) {
                                        Text(prompt, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                messages.forEach { msg ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (msg.isUser) RoyalBlue else MaterialTheme.colorScheme.surface
                        ),
                        border = if (msg.errorCode != null) BorderStroke(1.dp, Color(0xFFEF4444)) else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = msg.text,
                                color = if (msg.isUser) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontSize = 13.sp
                            )
                            msg.provenanceNote?.let { note ->
                                Text(note, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            msg.pendingToolCalls.forEach { call ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "${call.title} (${ToolApprovalPolicy.riskBadgeText(call.riskTier)})",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = Color(0xFF78350F)
                                            )
                                        }
                                        Text(call.argumentsJson, fontSize = 10.sp, color = Color(0xFF451A03))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { approveToolCall(call) },
                                                colors = ButtonDefaults.buttonColors(containerColor = RoyalNavyCard)
                                            ) {
                                                Text("Approve", color = CyanAccent, fontSize = 11.sp)
                                            }
                                            OutlinedButton(onClick = { onShowMessage("Denied ${call.title}") }) {
                                                Text("Deny", fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (attachments.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = uploadConsent, onCheckedChange = { uploadConsent = it })
                        Text(
                            "Consent to send ${attachments.size} attached file(s) to server AI.",
                            fontSize = 11.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = { filePicker.launch(arrayOf("application/pdf", "image/*")) }) {
                        Icon(Icons.Default.AttachFile, contentDescription = "Attach PDF or image")
                    }
                    IconButton(
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (languageCode == "hi") "hi-IN" else "en-IN")
                            }
                            runCatching { voiceLauncher.launch(intent) }
                                .onFailure { onShowMessage("Voice input unavailable on this device.") }
                        }
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = "Voice input")
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Ask about Nakal, Stamp Duty...", fontSize = 12.sp) },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    Button(
                        onClick = { sendPrompt() },
                        enabled = !isSending,
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalNavyCard)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = "Send", tint = CyanAccent)
                    }
                }
            }

            AiSubTab.NAKAL -> {
                // 4 Primary Nakal Intelligence Action Cards
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NakalActionCard(
                            title = "Fetch Nakal",
                            subtitle = "Open Smart Fetch & manual CAPTCHA",
                            icon = Icons.Default.Search,
                            modifier = Modifier.weight(1f),
                            highlight = true,
                            onClick = onOpenSmartFetchNakal
                        )
                        NakalActionCard(
                            title = "Read Nakal",
                            subtitle = "Attach PDF/image in Chat for extraction",
                            icon = Icons.Default.Description,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                subTab = AiSubTab.CHAT
                                filePicker.launch(arrayOf("application/pdf", "image/*"))
                            }
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NakalActionCard(
                            title = "Compare Records",
                            subtitle = "Review metadata side by side via Web Portal",
                            icon = Icons.Default.CompareArrows,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenWebPortal
                        )
                        NakalActionCard(
                            title = "Ask About Nakal",
                            subtitle = "Grounded Q&A in Chat",
                            icon = Icons.Default.AutoAwesome,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                subTab = AiSubTab.CHAT
                                draft = "Explain my Jamabandi Nakal owners, shares, and Khasra entries."
                            }
                        )
                    }

                    // Offline deterministic share calculator
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Calculate, contentDescription = null, tint = CyanAccent)
                                Text("Share Fraction Calculator (Offline)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = shareAreaInput,
                                    onValueChange = { shareAreaInput = it },
                                    label = { Text("Area") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                                OutlinedTextField(
                                    value = shareFractionInput,
                                    onValueChange = { shareFractionInput = it },
                                    label = { Text("Share (3/1581)") },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("kanal", "marla", "acre", "sq_yd").forEach { unit ->
                                    FilterChip(
                                        selected = shareUnit == unit,
                                        onClick = { shareUnit = unit },
                                        label = { Text(unit, fontSize = 11.sp) }
                                    )
                                }
                            }
                            if (shareAreaInput.isNotBlank() && shareFractionInput.isNotBlank()) {
                                val res = NakalCalculator.calculateRecordedShare(shareAreaInput, shareUnit, shareFractionInput)
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = RoyalNavyDeep),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = if (res.valid) {
                                            "${res.formula}\n${res.sharePercent}% • ${res.shareKanal} kanal • ${res.shareMarla} marla"
                                        } else {
                                            res.error ?: "Invalid input"
                                        },
                                        color = if (res.valid) CyanAccent else Color(0xFFFCD34D),
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AiSubTab.TOOLS -> {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = toolCategoryFilter == null,
                        onClick = { toolCategoryFilter = null },
                        label = { Text("All (${JamabandiToolRegistry.allTools.size})", fontSize = 11.sp) }
                    )
                    AiToolCategory.values().forEach { cat ->
                        FilterChip(
                            selected = toolCategoryFilter == cat,
                            onClick = { toolCategoryFilter = cat },
                            label = { Text(cat.label, fontSize = 11.sp) }
                        )
                    }
                }
                val filtered = JamabandiToolRegistry.allTools.filter {
                    toolCategoryFilter == null || it.category == toolCategoryFilter
                }
                filtered.forEach { tool ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tool.title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(
                                    ToolApprovalPolicy.riskBadgeText(tool.riskTier),
                                    fontSize = 10.sp,
                                    color = CyanAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(tool.description, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(tool.name, fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            AiSubTab.MEMORY -> {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Security, contentDescription = null, tint = CyanAccent)
                                Column {
                                    Text("Opt-in Memory", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Off by default for land-record privacy", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Switch(checked = memoryEnabled, onCheckedChange = { memoryEnabled = it })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = newMemoryText,
                                onValueChange = { newMemoryText = it },
                                placeholder = { Text("e.g. Prefer Kanal & Marla units", fontSize = 12.sp) },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            Button(
                                onClick = {
                                    val clean = newMemoryText.trim()
                                    if (clean.isNotBlank()) {
                                        memoryNotes.add(0, AiMemoryNote("m_${System.currentTimeMillis()}", "preference", clean.take(200)))
                                        newMemoryText = ""
                                    }
                                }
                            ) {
                                Text("Add")
                            }
                        }
                        if (memoryNotes.isEmpty()) {
                            Text("No saved memory notes.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            memoryNotes.forEach { note ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("• ${note.text}", fontSize = 12.sp, modifier = Modifier.weight(1f))
                                    OutlinedButton(onClick = { memoryNotes.remove(note) }) {
                                        Text("Remove", fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun NakalActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) RoyalNavyCard else MaterialTheme.colorScheme.surface
        ),
        border = if (highlight) BorderStroke(1.dp, CyanAccent.copy(alpha = 0.5f)) else null,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null, tint = if (highlight) CyanAccent else RoyalBlue)
            Text(
                title,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = if (highlight) Color.White else MaterialTheme.colorScheme.onSurface
            )
            Text(
                subtitle,
                fontSize = 11.sp,
                color = if (highlight) Color(0xFFCBD5E1) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
