package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.speech.RecognizerIntent
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.example.ai.AiAgentCoordinator
import com.example.ai.AiAttachmentMeta
import com.example.ai.AiCharacterExpression
import com.example.ai.AiCharacterMode
import com.example.ai.AiCharacterPrefsStore
import com.example.ai.AiChatMessage
import com.example.ai.AiConnectionMode
import com.example.ai.AiMemoryNote
import com.example.ai.AiModelOption
import com.example.ai.AiPersona
import com.example.ai.AiRepository
import com.example.ai.AiToolCategory
import com.example.ai.ChatHistoryStore
import com.example.ai.GeminiKeyStore
import com.example.ai.JamabandiToolRegistry
import com.example.ai.NakalCalculator
import com.example.ai.PendingToolCall
import com.example.ai.PersistedChatSession
import com.example.ai.RichResponseParser
import com.example.ai.ToolApprovalPolicy
import com.example.ai.ToolExecutionResult
import com.example.data.local.SavedRecordEntity
import com.example.data.portal.NakalDocumentExporter
import com.example.data.portal.ParsedResultTable
import com.example.ui.components.AiRobotAvatar
import com.example.ui.components.FloatingPillToast
import com.example.ui.components.AiBuilderStudioCard
import com.example.ui.components.GoogleGMark
import com.example.ui.components.NamasteShimmerSweep
import com.example.ui.components.OnlineStatusPill
import com.example.ui.components.RichMessageContent
import com.example.ui.components.SoftBlueBackgroundCurve
import com.example.ui.components.SoftBlueTokens
import com.example.ui.components.TypingDotsBubble
import com.example.ui.components.isNamasteGreeting
import com.example.ui.components.pressScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AiSubTab(val labelEn: String, val labelHi: String) {
    CHAT("Chat", "चैट"),
    NAKAL("Nakal", "नकल"),
    TOOLS("AI Tools", "AI टूल्स"),
    ACTIVITY("Recent Activity", "गतिविधि"),
    MEMORY("Memory", "मेमोरी")
}

private data class ChatSessionRecord(
    val id: String,
    val title: String,
    val updatedAtMillis: Long,
    val messages: List<AiChatMessage>
)

private data class StructuredRow(val label: String, val value: String)

private fun formatChatTime(millis: Long): String = runCatching {
    SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date(millis))
}.getOrDefault("")

private fun formatActivityDate(millis: Long): String = runCatching {
    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(millis))
}.getOrDefault("")

private fun extractStructuredRows(msg: AiChatMessage): List<StructuredRow> {
    val rows = mutableListOf<StructuredRow>()
    msg.toolResults.forEach { res ->
        val raw = res.dataJson ?: return@forEach
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return@forEach
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = obj.opt(key)
            if (value == null || value == JSONObject.NULL) continue
            val textVal = value.toString().trim()
            if (textVal.isEmpty() || textVal.length > 120 || textVal.startsWith("{") || textVal.startsWith("[")) {
                continue
            }
            val prettyLabel = key
                .replace("_", " ")
                .replace(Regex("([a-z])([A-Z])"), "$1 $2")
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ENGLISH) else it.toString() }
            rows.add(StructuredRow(prettyLabel, textVal))
        }
    }
    return rows.take(8)
}

private fun pickFieldIcon(label: String): ImageVector {
    val lower = label.lowercase(Locale.ENGLISH)
    return when {
        lower.contains("khewat") || lower.contains("khata") || lower.contains("khasra") -> Icons.Filled.Description
        lower.contains("owner") || lower.contains("share") || lower.contains("khatauni") -> Icons.Filled.Groups
        lower.contains("village") || lower.contains("mauza") -> Icons.Filled.Home
        lower.contains("tehsil") || lower.contains("loc") -> Icons.Filled.LocationOn
        lower.contains("district") -> Icons.Filled.Business
        lower.contains("date") || lower.contains("year") || lower.contains("time") -> Icons.Filled.CalendarToday
        else -> Icons.Filled.Info
    }
}

/**
 * Generates a real non-certified informational summary PDF from an assistant message
 * using Android's native PdfDocument API (minSdk 24, zero new dependencies) and opens
 * the system share sheet via FileProvider.
 */
private fun exportMessageToInformationalPdf(
    context: Context,
    message: AiChatMessage,
    rows: List<StructuredRow>,
    onResult: (String) -> Unit
) {
    runCatching {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas: AndroidCanvas = page.canvas

        val headerPaint = Paint().apply {
            color = AndroidColor.rgb(0, 124, 224)
            isAntiAlias = true
        }
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 84f, headerPaint)

        val titlePaint = TextPaint().apply {
            color = AndroidColor.WHITE
            textSize = 18f
            isFakeBoldText = true
            isAntiAlias = true
        }
        canvas.drawText("Jamabandi AI Assistant — Informational Summary", 36f, 44f, titlePaint)

        val subPaint = TextPaint().apply {
            color = AndroidColor.rgb(217, 241, 254)
            textSize = 10.5f
            isAntiAlias = true
        }
        val stamped = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(message.createdAtMillis))
        canvas.drawText("Generated: $stamped  •  Not a certified government Nakal", 36f, 66f, subPaint)

        var y = 116f
        val bodyPaint = TextPaint().apply {
            color = AndroidColor.rgb(10, 46, 82)
            textSize = 11.5f
            isAntiAlias = true
        }
        val cleanBody = RichResponseParser.toPlainExportText(message.text).ifBlank { message.text }
        val bodyLayout = StaticLayout.Builder.obtain(
            cleanBody,
            0,
            cleanBody.length,
            bodyPaint,
            pageWidth - 72
        )
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.15f)
            .build()

        canvas.save()
        canvas.translate(36f, y)
        bodyLayout.draw(canvas)
        canvas.restore()
        y += bodyLayout.height + 24f

        if (rows.isNotEmpty() && y < pageHeight - 140f) {
            val sectionPaint = TextPaint().apply {
                color = AndroidColor.rgb(0, 60, 113)
                textSize = 12.5f
                isFakeBoldText = true
                isAntiAlias = true
            }
            canvas.drawText("Structured Fields", 36f, y, sectionPaint)
            y += 18f

            val labelPaint = TextPaint().apply {
                color = AndroidColor.rgb(55, 99, 133)
                textSize = 11f
                isAntiAlias = true
            }
            val valPaint = TextPaint().apply {
                color = AndroidColor.rgb(0, 60, 113)
                textSize = 11f
                isFakeBoldText = true
                isAntiAlias = true
            }
            rows.forEach { r ->
                if (y < pageHeight - 100f) {
                    canvas.drawText("${r.label}:", 36f, y, labelPaint)
                    canvas.drawText(r.value.take(64), 190f, y, valPaint)
                    y += 18f
                }
            }
        }

        val noteBg = Paint().apply {
            color = AndroidColor.rgb(227, 243, 253)
            isAntiAlias = true
        }
        val noteTop = (pageHeight - 86f).coerceAtLeast(y + 16f).coerceAtMost(pageHeight - 76f)
        canvas.drawRoundRect(36f, noteTop, pageWidth - 36f, noteTop + 46f, 10f, 10f, noteBg)
        val notePaint = TextPaint().apply {
            color = AndroidColor.rgb(36, 87, 120)
            textSize = 9.5f
            isAntiAlias = true
        }
        canvas.drawText(
            "Note: Informational AI summary only. Verify official land records at jamabandi.nic.in.",
            48f,
            noteTop + 28f,
            notePaint
        )

        doc.finishPage(page)

        val recordsDir = File(context.filesDir, "records").apply { mkdirs() }
        val pdfFile = File(recordsDir, "jamabandi_ai_summary_${System.currentTimeMillis()}.pdf")
        FileOutputStream(pdfFile).use { out -> doc.writeTo(out) }
        doc.close()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Jamabandi AI Summary")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share or Save Summary PDF"))
        onResult("PDF summary ready.")
    }.onFailure { err ->
        onResult("Could not export PDF: ${err.message ?: "unknown error"}")
    }
}

private fun buildMessageExportTables(message: AiChatMessage, rows: List<StructuredRow>): List<ParsedResultTable> {
    return if (rows.isNotEmpty()) {
        listOf(
            ParsedResultTable(
                title = "Structured Summary",
                headers = listOf("Field", "Value"),
                rows = rows.map { listOf(it.label, it.value) }
            )
        )
    } else {
        val cleanText = runCatching { RichResponseParser.toPlainExportText(message.text) }.getOrDefault(message.text)
        listOf(
            ParsedResultTable(
                title = "AI Response Summary",
                headers = listOf("Detail"),
                rows = cleanText.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(80).map { listOf(it) }
            )
        )
    }
}

private fun exportMessageAsDocument(
    context: Context,
    message: AiChatMessage,
    rows: List<StructuredRow>,
    format: String,
    shareImmediately: Boolean,
    onResult: (String) -> Unit
) {
    runCatching {
        val ext = if (format.equals("xlsx", ignoreCase = true)) "xlsx" else "docx"
        val mime = if (ext == "xlsx") NakalDocumentExporter.XLSX_MIME else NakalDocumentExporter.DOCX_MIME
        val cleanBody = runCatching { RichResponseParser.toPlainExportText(message.text) }.getOrDefault(message.text)
        val stamped = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date(message.createdAtMillis))
        val tables = buildMessageExportTables(message, rows)
        val bytes = if (ext == "xlsx") {
            NakalDocumentExporter.buildXlsxBytes(
                title = "Jamabandi AI Summary (Informational Only)",
                sourceUrl = "https://jamabandi.nic.in/",
                metadataLine = "Generated: $stamped",
                serverNotice = "Informational AI summary only. Verify official records at jamabandi.nic.in.",
                bodyText = cleanBody,
                tables = tables
            )
        } else {
            NakalDocumentExporter.buildDocxBytes(
                title = "Jamabandi AI Summary (Informational Only)",
                sourceUrl = "https://jamabandi.nic.in/",
                metadataLine = "Generated: $stamped",
                serverNotice = "Informational AI summary only. Verify official records at jamabandi.nic.in.",
                bodyText = cleanBody,
                tables = tables
            )
        }
        val recordsDir = File(context.filesDir, "records").apply { mkdirs() }
        val outFile = File(recordsDir, "jamabandi_ai_summary_${System.currentTimeMillis()}.$ext")
        FileOutputStream(outFile).use { it.write(bytes) }
        if (shareImmediately) {
            val ok = NakalDocumentExporter.shareDocumentFile(
                context = context,
                file = outFile,
                mimeType = mime,
                title = "Jamabandi AI Summary (${ext.uppercase()})"
            )
            onResult(if (ok) "${ext.uppercase()} share sheet ready." else "Saved ${outFile.name}")
        } else {
            val ok = NakalDocumentExporter.shareDocumentFile(
                context = context,
                file = outFile,
                mimeType = mime,
                title = "Save or Share Jamabandi ${ext.uppercase()}"
            )
            onResult(if (ok) "${ext.uppercase()} ready to save or share." else "Saved ${outFile.name}")
        }
    }.onFailure { err ->
        onResult("Could not export ${format.uppercase()}: ${err.message ?: "unknown error"}")
    }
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
    recentRecords: List<SavedRecordEntity> = emptyList(),
    onOpenRecord: (SavedRecordEntity) -> Unit = {},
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
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val isHindi = languageCode == "hi"
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val listState = rememberLazyListState()

    var subTab by remember { mutableStateOf(AiSubTab.CHAT) }
    var selectedPersona by remember { mutableStateOf(AiPersona.LAND_GUIDE) }
    val selectedModel = remember(selectedModelId) { AiModelOption.fromId(selectedModelId) }
    var draft by remember { mutableStateOf("") }

    LaunchedEffect(launchNonce) {
        if (launchNonce > 0L) {
            subTab = when (initialSubTabKey) {
                "nakal" -> AiSubTab.NAKAL
                "tools" -> AiSubTab.TOOLS
                "activity" -> AiSubTab.ACTIVITY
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

    // On-device Gemini API key & server setup state (collapsed by default for clean Home chat UI)
    var hasSavedKey by remember { mutableStateOf(geminiKeyStore.hasKey()) }
    var maskedKey by remember { mutableStateOf(geminiKeyStore.maskedPreview().orEmpty()) }
    var showSetupPanel by remember { mutableStateOf(false) }
    var showModelMenu by remember { mutableStateOf(false) }
    var showHistoryModal by remember { mutableStateOf(false) }
    var isFullScreen by rememberSaveable { mutableStateOf(false) }
    var keyDraft by remember { mutableStateOf("") }
    var urlDraft by remember(backendUrl) { mutableStateOf(backendUrl) }
    var isTestingKey by remember { mutableStateOf(false) }
    var setupStatusMessage by remember { mutableStateOf<String?>(null) }
    var setupIsError by remember { mutableStateOf(false) }

    // Offline Nakal share calculator
    var shareAreaInput by remember { mutableStateOf("") }
    var shareUnit by remember { mutableStateOf("kanal") }
    var shareFractionInput by remember { mutableStateOf("") }

    // Persistent on-device chat history & AI character preferences
    val historyStore = remember(context) { ChatHistoryStore(context) }
    val characterPrefsStore = remember(context) { AiCharacterPrefsStore(context) }
    var characterMode by remember { mutableStateOf(characterPrefsStore.loadMode()) }
    var reducedMotion by remember { mutableStateOf(characterPrefsStore.loadReducedMotion()) }
    var characterExpression by remember { mutableStateOf(AiCharacterExpression.IDLE) }

    val messages = remember { mutableStateListOf<AiChatMessage>() }
    val chatSessions = remember {
        mutableStateListOf<ChatSessionRecord>().apply {
            historyStore.loadSessions().forEach { saved ->
                add(
                    ChatSessionRecord(
                        id = saved.id,
                        title = saved.title,
                        updatedAtMillis = saved.updatedAtMillis,
                        messages = saved.messages
                    )
                )
            }
        }
    }
    var activeSessionId by remember { mutableStateOf("sess_${System.currentTimeMillis()}") }
    var msgSeq by remember { mutableLongStateOf(0L) }
    val nextMsgId: (String) -> String = { prefix ->
        msgSeq += 1L
        "${prefix}_${System.currentTimeMillis()}_$msgSeq"
    }
    val attachments = remember { mutableStateListOf<AiAttachmentMeta>() }
    val memoryNotes = remember { mutableStateListOf<AiMemoryNote>() }
    var activeTurnToken by remember { mutableStateOf<String?>(null) }
    var copiedMsgId by remember { mutableStateOf<String?>(null) }
    var detailModalMsg by remember { mutableStateOf<AiChatMessage?>(null) }
    var robotTapCount by remember { mutableIntStateOf(0) }
    var lastRobotTapAt by remember { mutableLongStateOf(0L) }
    var robotCelebrate by remember { mutableStateOf(false) }
    var namasteToast by remember { mutableStateOf<String?>(null) }
    var namasteGlowId by remember { mutableIntStateOf(0) }
    var sonarBurstId by remember { mutableIntStateOf(0) }
    var sendLaunchId by remember { mutableIntStateOf(0) }

    val sendGlide = remember { Animatable(0f) }
    LaunchedEffect(sendLaunchId) {
        if (sendLaunchId > 0) {
            sendGlide.snapTo(0f)
            sendGlide.animateTo(18f, tween(130, easing = FastOutSlowInEasing))
            sendGlide.snapTo(-10f)
            sendGlide.animateTo(0f, tween(180, easing = FastOutSlowInEasing))
        }
    }

    LaunchedEffect(robotCelebrate) {
        if (robotCelebrate) {
            delay(2400)
            robotCelebrate = false
            namasteToast = null
        }
    }

    LaunchedEffect(copiedMsgId) {
        if (copiedMsgId != null) {
            delay(1800)
            copiedMsgId = null
        }
    }

    val isNearBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount <= 2 || lastVisible >= info.totalItemsCount - 3
        }
    }

    LaunchedEffect(messages.size, isSending) {
        if (subTab == AiSubTab.CHAT && (messages.isNotEmpty() || isSending) && isNearBottom) {
            val targetIndex = messages.size + (if (isSending) 1 else 0)
            runCatching { listState.animateScrollToItem(targetIndex.coerceAtLeast(0)) }
        }
    }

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

    fun handleRobotTap() {
        val now = System.currentTimeMillis()
        robotTapCount = if (now - lastRobotTapAt > 1400L) 1 else robotTapCount + 1
        lastRobotTapAt = now
        if (robotTapCount >= 3) {
            robotTapCount = 0
            robotCelebrate = true
            namasteToast = if (isHindi) {
                "नमस्ते! आज क्या भूमि रिकॉर्ड देखें?"
            } else {
                "Namaste! Happy to help with your land records."
            }
        }
    }

    fun flushSessionsToDisk() {
        runCatching {
            historyStore.saveSessions(
                chatSessions.map { sess ->
                    PersistedChatSession(
                        id = sess.id,
                        title = sess.title,
                        updatedAtMillis = sess.updatedAtMillis,
                        messages = sess.messages
                    )
                }
            )
        }
    }

    fun persistCurrentSessionIfNeeded() {
        runCatching {
            if (messages.isEmpty()) return
            val firstUser = messages.firstOrNull { it.isUser }?.text?.trim().orEmpty()
            val title = if (firstUser.isNotBlank()) firstUser.take(44) else "Land Record Chat"
            val updated = ChatSessionRecord(
                id = activeSessionId,
                title = title,
                updatedAtMillis = messages.lastOrNull()?.createdAtMillis ?: System.currentTimeMillis(),
                messages = messages.toList()
            )
            val idx = chatSessions.indexOfFirst { it.id == activeSessionId }
            if (idx >= 0) {
                chatSessions[idx] = updated
                if (idx > 0) {
                    chatSessions.removeAt(idx)
                    chatSessions.add(0, updated)
                }
            } else {
                chatSessions.add(0, updated)
            }
            flushSessionsToDisk()
        }
    }

    fun startNewChatSession() {
        persistCurrentSessionIfNeeded()
        messages.clear()
        attachments.clear()
        activeTurnToken = null
        activeSessionId = "sess_${System.currentTimeMillis()}"
        showHistoryModal = false
    }

    fun resumeChatSession(session: ChatSessionRecord) {
        if (session.id == activeSessionId) {
            showHistoryModal = false
            return
        }
        persistCurrentSessionIfNeeded()
        activeSessionId = session.id
        messages.clear()
        messages.addAll(session.messages)
        activeTurnToken = null
        showHistoryModal = false
    }

    fun sendPrompt(overrideText: String? = null) {
        val text = (overrideText ?: draft).trim()
        if (text.isBlank() && attachments.isEmpty()) return
        if (attachments.isNotEmpty() && !uploadConsent) {
            onShowMessage("Tick the consent checkbox before sending attached documents.")
            return
        }
        sendLaunchId += 1
        if (isNamasteGreeting(text)) {
            namasteGlowId += 1
        }
        messages.add(
            AiChatMessage(
                id = nextMsgId("u"),
                isUser = true,
                text = text.ifBlank { "Inspect attached document(s)." }
            )
        )
        persistCurrentSessionIfNeeded()
        characterExpression = AiCharacterExpression.THINKING
        scope.launch {
            runCatching { listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0)) }
        }
        val outgoingAttachments = attachments.toList()
        attachments.clear()
        uploadConsent = false
        draft = ""
        isSending = true

        val appCtx = JSONObject().apply {
            put("currentScreen", "ai")
            put("language", languageCode)
            put("pageRevision", currentPageRevision)
            put("characterMode", characterMode.id)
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
                characterExpression = AiCharacterExpression.ERROR
                messages.add(
                    AiChatMessage(
                        id = nextMsgId("e"),
                        isUser = false,
                        text = reply.errorMessage ?: "AI backend unavailable right now.",
                        errorCode = reply.errorCode
                    )
                )
                persistCurrentSessionIfNeeded()
                return@launch
            }
            activeTurnToken = reply.turnStateToken
            characterExpression = AiCharacterExpression.EXPLAINING
            messages.add(
                AiChatMessage(
                    id = nextMsgId("a"),
                    isUser = false,
                    text = reply.reply.orEmpty(),
                    pendingToolCalls = reply.pendingToolCalls,
                    provenanceNote = if (isHindi) {
                        "महत्वपूर्ण भूमि रिकॉर्ड मान आधिकारिक jamabandi.nic.in पर सत्यापित करें।"
                    } else {
                        "Verify critical land record values on official jamabandi.nic.in."
                    }
                )
            )
            persistCurrentSessionIfNeeded()
        }
    }

    fun approveToolCall(call: PendingToolCall) {
        val res = coordinator.executeApprovedCall(call)
        messages.add(
            AiChatMessage(
                id = nextMsgId("t"),
                isUser = false,
                text = "${if (res.ok) "✓" else "✕"} ${res.summary}",
                toolResults = listOf(res)
            )
        )
        persistCurrentSessionIfNeeded()
        val token = activeTurnToken ?: return
        scope.launch {
            isSending = true
            characterExpression = AiCharacterExpression.THINKING
            val cont = aiRepository.continueTurn(
                turnStateToken = token,
                results = listOf(res),
                persona = selectedPersona,
                appContext = JSONObject().apply {
                    put("currentScreen", "ai")
                    put("language", languageCode)
                    put("pageRevision", currentPageRevision)
                    put("characterMode", characterMode.id)
                },
                model = selectedModel
            )
            isSending = false
            if (cont.ok && !cont.reply.isNullOrBlank()) {
                activeTurnToken = cont.turnStateToken
                characterExpression = AiCharacterExpression.SUCCESS
                messages.add(
                    AiChatMessage(
                        id = nextMsgId("ac"),
                        isUser = false,
                        text = cont.reply,
                        pendingToolCalls = cont.pendingToolCalls
                    )
                )
                persistCurrentSessionIfNeeded()
            }
        }
    }

    val isConnected = (connectionMode == AiConnectionMode.DIRECT_GEMINI && hasSavedKey) ||
        (connectionMode == AiConnectionMode.COMPANION_SERVER && backendUrl.isNotBlank())
    val statusText = when {
        connectionMode == AiConnectionMode.DIRECT_GEMINI && hasSavedKey ->
            if (isHindi) "ऑनलाइन" else "Online"
        connectionMode == AiConnectionMode.COMPANION_SERVER && backendUrl.isNotBlank() ->
            if (isHindi) "सर्वर मोड" else "Server"
        else -> if (isHindi) "सेटअप करें" else "Setup AI"
    }

    val bgBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(SoftBlueTokens.DarkSkyTop, SoftBlueTokens.DarkSkyMid, SoftBlueTokens.DarkSkyBottom)
        } else {
            listOf(SoftBlueTokens.SkyTop, SoftBlueTokens.SkyMid, SoftBlueTokens.SkyBottom)
        }
    )
    val cardBg = if (isDark) SoftBlueTokens.DarkCardBg else SoftBlueTokens.CardBg
    val cardBorder = if (isDark) SoftBlueTokens.DarkCardBorder else SoftBlueTokens.CardBorder
    val primaryInk = if (isDark) Color.White else SoftBlueTokens.Navy
    val bodyInk = if (isDark) SoftBlueTokens.DarkMutedInk else SoftBlueTokens.BodyInk
    val mutedInk = if (isDark) SoftBlueTokens.DarkMutedInk else SoftBlueTokens.MutedInk
    val accentInk = if (isDark) SoftBlueTokens.DarkAccentLight else SoftBlueTokens.Accent

    val canSend = (draft.trim().isNotEmpty() || attachments.isNotEmpty()) && !isSending

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .imePadding()
    ) {
        SoftBlueBackgroundCurve(isDark = isDark)

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Soft Blue AI Assistant Identity Card + 4-pill Feature Tabs + Utility Row
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .align(Alignment.CenterHorizontally)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                AnimatedVisibility(
                    visible = !isFullScreen,
                    enter = fadeIn(tween(200)) + expandVertically(tween(240)),
                    exit = fadeOut(tween(150)) + shrinkVertically(tween(200))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder),
                            shadowElevation = if (isDark) 0.dp else 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_ai_identity_card")
                        ) {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                NamasteShimmerSweep(
                            burstId = namasteGlowId,
                            modifier = Modifier.matchParentSize()
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AiRobotAvatar(
                                celebrate = robotCelebrate,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { handleRobotTap() }
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (isHindi) "जमाबंदी AI सहायक" else "Jamabandi AI Assistant",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = primaryInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OnlineStatusPill(
                                        label = statusText,
                                        isOnline = isConnected,
                                        sonarBurstId = sonarBurstId,
                                        isDark = isDark,
                                        onClick = {
                                            sonarBurstId += 1
                                            showSetupPanel = !showSetupPanel
                                        }
                                    )
                                }
                                Text(
                                    text = if (isHindi) {
                                        "हिंदी, अंग्रेज़ी या हिंग्लिश में अपने भूमि रिकॉर्ड के बारे में कुछ भी पूछें"
                                    } else {
                                        "Ask anything about your land records in Hindi, English or Hinglish"
                                    },
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.sp,
                                    color = if (isDark) SoftBlueTokens.DarkMutedInk else SoftBlueTokens.BodyInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                // Compact 4-pill feature-tab row matching screenshot: Chat | Nakal | AI Tools | Recent Activity
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val primaryTabs = listOf(
                        Triple(AiSubTab.CHAT, Icons.Filled.ChatBubbleOutline, if (isHindi) "चैट" else "Chat"),
                        Triple(AiSubTab.NAKAL, Icons.Filled.Description, if (isHindi) "नकल" else "Nakal"),
                        Triple(AiSubTab.TOOLS, Icons.Filled.Build, if (isHindi) "AI टूल्स" else "AI Tools"),
                        Triple(AiSubTab.ACTIVITY, Icons.Filled.History, if (isHindi) "गतिविधि" else "Recent Activity")
                    )
                    primaryTabs.forEach { (tab, iconVec, tabLabel) ->
                        val selected = subTab == tab || (tab == AiSubTab.TOOLS && subTab == AiSubTab.MEMORY)
                        val tabInteraction = remember { MutableInteractionSource() }
                        val weightValue = when (tab) {
                            AiSubTab.ACTIVITY -> 1.28f
                            AiSubTab.TOOLS -> 1.02f
                            else -> 0.85f
                        }
                        Box(
                            modifier = Modifier
                                .weight(weightValue)
                                .pressScale(tabInteraction, 0.94f)
                                .shadow(
                                    elevation = if (selected && !isDark) 5.dp else if (!isDark) 2.dp else 0.dp,
                                    shape = CircleShape
                                )
                                .clip(CircleShape)
                                .background(
                                    if (selected) {
                                        Brush.linearGradient(
                                            listOf(Color(0xFF1895F6), Color(0xFF0068D8))
                                        )
                                    } else {
                                        Brush.linearGradient(
                                            if (isDark) listOf(Color(0xFF102747), Color(0xFF102747))
                                            else listOf(Color.White.copy(alpha = 0.96f), Color.White.copy(alpha = 0.96f))
                                        )
                                    }
                                )
                                .border(
                                    1.dp,
                                    if (selected) Color(0xFF1E90FF).copy(alpha = 0.45f)
                                    else if (isDark) Color(0xFF244670) else Color(0xFFD5E9F8),
                                    CircleShape
                                )
                                .clickable(
                                    interactionSource = tabInteraction,
                                    indication = null
                                ) { subTab = tab }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = iconVec,
                                    contentDescription = null,
                                    tint = if (selected) Color.White else accentInk,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = tabLabel,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (selected) Color.White else primaryInk,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Utility row on Chat tab: G Gemini v (left)  |  Chat History | Full Screen (far right)
                if (subTab == AiSubTab.CHAT) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            val shortModelLabel = if (selectedModel.label.contains("Pro", ignoreCase = true)) {
                                "Gemini Pro"
                            } else {
                                "Gemini"
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (isDark) Color(0xFF102747) else Color.White.copy(alpha = 0.96f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isDark) Color(0xFF244670) else Color(0xFFCDE6F8)
                                ),
                                shadowElevation = if (isDark) 0.dp else 2.dp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { showModelMenu = true }
                                    .testTag("gemini_model_selector")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    GoogleGMark(modifier = Modifier.size(15.dp))
                                    Text(
                                        text = shortModelLabel,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryInk
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.KeyboardArrowDown,
                                        contentDescription = "Choose model",
                                        tint = primaryInk,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showModelMenu,
                                onDismissRequest = { showModelMenu = false }
                            ) {
                                AiModelOption.values().forEach { modelOpt ->
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                GoogleGMark(modifier = Modifier.size(14.dp))
                                                Text(
                                                    text = modelOpt.label,
                                                    fontWeight = if (selectedModel == modelOpt) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (selectedModel == modelOpt) SoftBlueTokens.AccentDeep else primaryInk
                                                )
                                            }
                                        },
                                        onClick = {
                                            onSelectModel(modelOpt)
                                            showModelMenu = false
                                        }
                                    )
                                }
                                HorizontalDivider()
                                AiPersona.values().forEach { persona ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Mode: ${persona.label}",
                                                fontSize = 12.sp,
                                                fontWeight = if (selectedPersona == persona) FontWeight.Bold else FontWeight.Normal,
                                                color = if (selectedPersona == persona) SoftBlueTokens.AccentDeep else mutedInk
                                            )
                                        },
                                        onClick = {
                                            selectedPersona = persona
                                            showModelMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        persistCurrentSessionIfNeeded()
                                        showHistoryModal = true
                                    }
                                    .padding(horizontal = 6.dp, vertical = 5.dp)
                                    .testTag("chat_history_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = accentInk,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isHindi) "चैट इतिहास" else "Chat History",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryInk,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(18.dp)
                                    .background(
                                        if (isDark) Color(0xFF244670) else Color(0xFFB7DBF2)
                                    )
                            )

                            val fsInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .pressScale(fsInteraction, 0.92f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isFullScreen) {
                                            Color(0xFF0074E0)
                                        } else if (isDark) {
                                            Color(0xFF133157)
                                        } else {
                                            Color(0xFFE3F3FD)
                                        }
                                    )
                                    .border(
                                        1.dp,
                                        if (isFullScreen) Color(0xFF0070E0)
                                        else if (isDark) Color(0xFF244670)
                                        else Color(0xFFC8E5F4),
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable(
                                        interactionSource = fsInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClickLabel = if (isFullScreen) "Exit full screen" else "Full screen"
                                    ) {
                                        showModelMenu = false
                                        isFullScreen = !isFullScreen
                                    }
                                    .testTag("chat_fullscreen_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isFullScreen) {
                                        Icons.Filled.CloseFullscreen
                                    } else {
                                        Icons.Filled.OpenInFull
                                    },
                                    contentDescription = if (isFullScreen) {
                                        if (isHindi) "सामान्य दृश्य" else "Exit full screen"
                                    } else {
                                        if (isHindi) "पूर्ण स्क्रीन" else "Full screen"
                                    },
                                    tint = if (isFullScreen) Color.White else accentInk,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Tab Content with subtle animated transitions
            AnimatedContent(
                targetState = subTab,
                transitionSpec = {
                    (fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it / 16 })
                        .togetherWith(fadeOut(tween(120)))
                },
                label = "ai_subtab_transition",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { activeTab ->
                when (activeTab) {
                    AiSubTab.CHAT -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .widthIn(max = 680.dp)
                                    .align(Alignment.CenterHorizontally),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Collapsible API Setup panel
                                if (showSetupPanel) {
                                    item(key = "api_setup_panel") {
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = cardBg,
                                            border = BorderStroke(1.dp, if (isDark) Color(0xFF2B5889) else Color(0xFF9ED5F6)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Text(
                                                    text = "Connect Gemini AI",
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 14.sp,
                                                    color = primaryInk
                                                )
                                                Text(
                                                    text = "Paste your own Gemini API key to connect directly over HTTPS (stored encrypted on this device only).",
                                                    fontSize = 11.5.sp,
                                                    color = mutedInk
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
                                                            Text(if (hasSavedKey) "Saved: $maskedKey" else "Paste your key here")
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
                                                            colors = ButtonDefaults.buttonColors(containerColor = SoftBlueTokens.AccentDeep)
                                                        ) {
                                                            Text(if (isTestingKey) "Testing..." else "Save & Test", color = Color.White, fontSize = 12.sp)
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
                                                            colors = ButtonDefaults.buttonColors(containerColor = SoftBlueTokens.AccentDeep)
                                                        ) {
                                                            Text(if (isTestingKey) "Checking..." else "Save & Test", color = Color.White, fontSize = 12.sp)
                                                        }
                                                    }
                                                }
                                                setupStatusMessage?.let { statusMsg ->
                                                    Text(
                                                        text = statusMsg,
                                                        fontSize = 11.sp,
                                                        color = if (setupIsError) Color(0xFFDC2626) else SoftBlueTokens.OnlineInk
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Open airy greeting bubble when chat is empty (matches screenshot)
                                if (messages.isEmpty()) {
                                    item(key = "chat_greeting_bubble") {
                                        val greetingTime = remember { formatChatTime(System.currentTimeMillis()) }
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.Bottom,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                AiRobotAvatar(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .clickable(
                                                            interactionSource = remember { MutableInteractionSource() },
                                                            indication = null
                                                        ) { handleRobotTap() }
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .widthIn(max = 260.dp)
                                                        .clip(
                                                            RoundedCornerShape(
                                                                topStart = 18.dp,
                                                                topEnd = 18.dp,
                                                                bottomEnd = 18.dp,
                                                                bottomStart = 6.dp
                                                            )
                                                        )
                                                        .background(
                                                            if (isDark) SoftBlueTokens.DarkAssistantBubbleBg
                                                            else SoftBlueTokens.AssistantBubbleBg
                                                        )
                                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                                ) {
                                                    Text(
                                                        text = if (isHindi) {
                                                            "नमस्ते! 👋\nआज मैं आपकी क्या मदद कर सकता हूँ?"
                                                        } else {
                                                            "Hello! 👋\nHow can I help you today?"
                                                        },
                                                        fontSize = 14.sp,
                                                        lineHeight = 20.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = primaryInk
                                                    )
                                                }
                                                if (greetingTime.isNotBlank()) {
                                                    Text(
                                                        text = greetingTime,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        color = mutedInk,
                                                        modifier = Modifier.padding(bottom = 2.dp)
                                                    )
                                                }
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 48.dp)
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                listOf(
                                                    "Show me my latest Nakal record",
                                                    "Explain Khewat & Khasra",
                                                    "Stamp Duty ₹50L urban",
                                                    "Convert 2 kanal 5 marla"
                                                ).forEach { prompt ->
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = if (isDark) Color(0xFF102747) else Color.White.copy(alpha = 0.85f),
                                                        border = BorderStroke(
                                                            1.dp,
                                                            if (isDark) Color(0xFF244670) else Color(0xFFC0E2F8)
                                                        ),
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .clickable { sendPrompt(prompt) }
                                                    ) {
                                                        Text(
                                                            text = prompt,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = primaryInk,
                                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Chat messages stream (exact Soft Blue bubbles & cards)
                                itemsIndexed(messages, key = { idx, msg -> "${msg.id}_$idx" }) { _, msg ->
                                    if (msg.isUser) {
                                        UserChatBubble(
                                            msg = msg,
                                            isDark = isDark
                                        )
                                    } else {
                                        AssistantChatCard(
                                            msg = msg,
                                            isHindi = isHindi,
                                            isDark = isDark,
                                            isCopied = copiedMsgId == msg.id,
                                            onRobotTap = { handleRobotTap() },
                                            onCopy = {
                                                val clean = runCatching {
                                                    RichResponseParser.toPlainExportText(msg.text)
                                                }.getOrDefault(msg.text).ifBlank { msg.text }
                                                clipboard.setText(AnnotatedString(clean))
                                                copiedMsgId = msg.id
                                                onShowMessage(if (isHindi) "कॉपी किया गया" else "Copied to clipboard")
                                            },
                                            onDownloadPdf = {
                                                val rows = extractStructuredRows(msg)
                                                exportMessageToInformationalPdf(context, msg, rows) { status ->
                                                    onShowMessage(status)
                                                }
                                            },
                                            onDownloadDocx = {
                                                val rows = extractStructuredRows(msg)
                                                exportMessageAsDocument(context, msg, rows, "docx", shareImmediately = false) { status ->
                                                    onShowMessage(status)
                                                }
                                            },
                                            onDownloadXlsx = {
                                                val rows = extractStructuredRows(msg)
                                                exportMessageAsDocument(context, msg, rows, "xlsx", shareImmediately = false) { status ->
                                                    onShowMessage(status)
                                                }
                                            },
                                            onShare = {
                                                val rows = extractStructuredRows(msg)
                                                exportMessageAsDocument(context, msg, rows, "docx", shareImmediately = true) { status ->
                                                    onShowMessage(status)
                                                }
                                            },
                                            onViewDetails = { detailModalMsg = msg },
                                            onApproveTool = { approveToolCall(it) },
                                            onDenyTool = { onShowMessage("Denied ${it.title}") }
                                        )
                                    }
                                }

                                if (isSending) {
                                    item(key = "typing_indicator") {
                                        TypingDotsBubble(
                                            isDark = isDark,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }

                                item(key = "bottom_spacer") {
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }

                            // Consent bar if files are attached
                            if (attachments.isNotEmpty()) {
                                Surface(
                                    color = cardBg,
                                    border = BorderStroke(1.dp, cardBorder),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(checked = uploadConsent, onCheckedChange = { uploadConsent = it })
                                        Text(
                                            text = "Consent to send ${attachments.size} attached file(s) to AI.",
                                            fontSize = 11.sp,
                                            color = primaryInk
                                        )
                                    }
                                }
                            }

                            // Exact Soft Blue Bottom Composer matching Home reference
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 680.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val attachInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .pressScale(attachInteraction, 0.91f)
                                            .shadow(
                                                elevation = if (isDark) 0.dp else 4.dp,
                                                shape = CircleShape
                                            )
                                            .clip(CircleShape)
                                            .background(if (isDark) Color(0xFF102747) else Color.White.copy(alpha = 0.96f))
                                            .border(
                                                1.dp,
                                                if (isDark) Color(0xFF244670) else SoftBlueTokens.CardBorder,
                                                CircleShape
                                            )
                                            .clickable(
                                                interactionSource = attachInteraction,
                                                indication = null,
                                                role = Role.Button,
                                                onClick = { filePicker.launch(arrayOf("application/pdf", "image/*")) }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AttachFile,
                                            contentDescription = "Attach PDF or image",
                                            tint = accentInk,
                                            modifier = Modifier
                                                .size(21.dp)
                                                .rotate(-12f)
                                        )
                                    }

                                    Surface(
                                        shape = CircleShape,
                                        color = if (isDark) Color(0xFF102747) else Color.White.copy(alpha = 0.96f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isDark) Color(0xFF244670) else Color(0xFFBEE0F4)
                                        ),
                                        shadowElevation = if (isDark) 0.dp else 5.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(start = 16.dp, end = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier.weight(1f),
                                                contentAlignment = Alignment.CenterStart
                                            ) {
                                                if (draft.isEmpty()) {
                                                    Text(
                                                        text = if (isHindi) {
                                                            "खेवट, नकल, ज़मीन के बारे में पूछें..."
                                                        } else {
                                                            "Ask about Khewat, Nakal, Land..."
                                                        },
                                                        color = if (isDark) Color(0xFF89A8C7) else Color(0xFF6B8AA3),
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                BasicTextField(
                                                    value = draft,
                                                    onValueChange = { draft = it },
                                                    singleLine = true,
                                                    textStyle = TextStyle(
                                                        color = primaryInk,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.Medium
                                                    ),
                                                    cursorBrush = SolidColor(accentInk),
                                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                                    keyboardActions = KeyboardActions(onSend = { if (canSend) sendPrompt() }),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("ai_chat_composer_input")
                                                )
                                            }

                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .clickable(role = Role.Button) {
                                                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                            putExtra(
                                                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                                            )
                                                            putExtra(
                                                                RecognizerIntent.EXTRA_LANGUAGE,
                                                                if (isHindi) "hi-IN" else "en-IN"
                                                            )
                                                        }
                                                        runCatching { voiceLauncher.launch(intent) }
                                                            .onFailure { onShowMessage("Voice input unavailable on this device.") }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Mic,
                                                    contentDescription = "Voice input",
                                                    tint = mutedInk,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Separate circular royal-blue paper-plane Send button matching screenshot
                                    val sendInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .pressScale(sendInteraction, 0.9f)
                                            .shadow(
                                                elevation = if (isDark) 0.dp else 5.dp,
                                                shape = CircleShape
                                            )
                                            .alpha(if (canSend) 1f else 0.78f)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    colors = listOf(
                                                        Color(0xFF1895F6),
                                                        Color(0xFF0068D8)
                                                    )
                                                )
                                            )
                                            .clickable(
                                                enabled = canSend,
                                                interactionSource = sendInteraction,
                                                indication = null,
                                                role = Role.Button,
                                                onClick = { sendPrompt() }
                                            )
                                            .testTag("ai_chat_composer_send"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "Send",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .size(21.dp)
                                                .graphicsLayer {
                                                    translationX = sendGlide.value
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    AiSubTab.NAKAL -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                NakalActionCard(
                                    title = "Fetch Nakal",
                                    subtitle = "Open Smart Fetch & manual CAPTCHA",
                                    icon = Icons.Filled.Search,
                                    isDark = isDark,
                                    modifier = Modifier.weight(1f),
                                    highlight = true,
                                    onClick = onOpenSmartFetchNakal
                                )
                                NakalActionCard(
                                    title = "Read Nakal",
                                    subtitle = "Attach PDF/image in Chat",
                                    icon = Icons.Filled.Description,
                                    isDark = isDark,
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
                                    subtitle = "Review via Web Portal",
                                    icon = Icons.Filled.CompareArrows,
                                    isDark = isDark,
                                    modifier = Modifier.weight(1f),
                                    onClick = onOpenWebPortal
                                )
                                NakalActionCard(
                                    title = "Ask About Nakal",
                                    subtitle = "Grounded Q&A in Chat",
                                    icon = Icons.Filled.AutoAwesome,
                                    isDark = isDark,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        subTab = AiSubTab.CHAT
                                        draft = "Explain my Jamabandi Nakal owners, shares, and Khasra entries."
                                    }
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = cardBg,
                                border = BorderStroke(1.dp, cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Filled.Calculate, contentDescription = null, tint = accentInk)
                                        Text(
                                            "Share Fraction Calculator (Offline)",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.5.sp,
                                            color = primaryInk
                                        )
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
                                        Surface(
                                            color = if (isDark) SoftBlueTokens.DarkNoteBg else SoftBlueTokens.NoteBg,
                                            border = BorderStroke(
                                                1.dp,
                                                if (isDark) SoftBlueTokens.DarkNoteBorder else SoftBlueTokens.NoteBorder
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = if (res.valid) {
                                                    "${res.formula}\n${res.sharePercent}% • ${res.shareKanal} kanal • ${res.shareMarla} marla"
                                                } else {
                                                    res.error ?: "Invalid input"
                                                },
                                                color = if (res.valid) primaryInk else Color(0xFFB45309),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }

                    AiSubTab.TOOLS -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "tools_character_studio") {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = cardBg,
                                    border = BorderStroke(1.dp, cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(13.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Filled.Palette, contentDescription = null, tint = accentInk, modifier = Modifier.size(18.dp))
                                                Column {
                                                    Text(
                                                        text = if (isHindi) "जमाबंदी मित्र एवं क्रिएटिव स्टूडियो" else "Jamabandi Mitra & Creative Studio",
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 12.5.sp,
                                                        color = primaryInk
                                                    )
                                                    Text(
                                                        text = if (isHindi) "स्थिति: ${characterExpression.labelHi}" else "Status: ${characterExpression.label} • Persona & media studio",
                                                        fontSize = 10.5.sp,
                                                        color = mutedInk
                                                    )
                                                }
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(if (isHindi) "कम मोशन" else "Calm", fontSize = 10.sp, color = mutedInk)
                                                Switch(
                                                    checked = reducedMotion,
                                                    onCheckedChange = {
                                                        reducedMotion = it
                                                        characterPrefsStore.saveReducedMotion(it)
                                                    }
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            AiCharacterMode.values().forEach { mode ->
                                                FilterChip(
                                                    selected = characterMode == mode,
                                                    onClick = {
                                                        characterMode = mode
                                                        characterPrefsStore.saveMode(mode)
                                                    },
                                                    label = { Text(if (isHindi) mode.labelHi else mode.label, fontSize = 11.sp) }
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isDark) Color(0xFF33260F) else Color(0xFFFFFBEB),
                                            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Icon(Icons.Filled.Info, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(15.dp))
                                                Text(
                                                    text = if (isHindi) {
                                                        "इमेज/वीडियो जनरेशन के लिए बिलिंग-सक्षम प्रोवाइडर API कुंजी सर्वर पर आवश्यक है। कोई नकली मीडिया नहीं दिखाया जाता।"
                                                    } else {
                                                        "Image & video generation require a billing-enabled media provider configured on the backend. No simulated media is displayed."
                                                    },
                                                    fontSize = 10.5.sp,
                                                    lineHeight = 14.5.sp,
                                                    color = if (isDark) Color(0xFFFDE68A) else Color(0xFF78350F)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            item(key = "tools_ai_builder_studio") {
                                AiBuilderStudioCard(
                                    aiRepository = aiRepository,
                                    isHindi = isHindi,
                                    isDark = isDark,
                                    primaryInk = primaryInk,
                                    mutedInk = mutedInk,
                                    cardBg = cardBg,
                                    cardBorder = cardBorder,
                                    onNotice = { msg ->
                                        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                            item(key = "tools_memory_shortcut") {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = cardBg,
                                    border = BorderStroke(1.dp, cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 13.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.Security, contentDescription = null, tint = accentInk, modifier = Modifier.size(18.dp))
                                            Column {
                                                Text(
                                                    text = if (isHindi) "ऑप्ट-इन मेमोरी" else "Opt-in Memory",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.5.sp,
                                                    color = primaryInk
                                                )
                                                Text(
                                                    text = "${memoryNotes.size} saved • ${if (memoryEnabled) "On" else "Off"}",
                                                    fontSize = 10.5.sp,
                                                    color = mutedInk
                                                )
                                            }
                                        }
                                        OutlinedButton(onClick = { subTab = AiSubTab.MEMORY }) {
                                            Text(if (isHindi) "प्रबंधित करें" else "Manage", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                            item {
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
                            }
                            val filtered = JamabandiToolRegistry.allTools.filter {
                                toolCategoryFilter == null || it.category == toolCategoryFilter
                            }
                            items(filtered, key = { it.name }) { tool ->
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = cardBg,
                                    border = BorderStroke(1.dp, cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(13.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(tool.title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = primaryInk)
                                            Text(
                                                ToolApprovalPolicy.riskBadgeText(tool.riskTier),
                                                fontSize = 10.sp,
                                                color = accentInk,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(tool.description, fontSize = 11.5.sp, color = bodyInk)
                                        Text(tool.name, fontSize = 10.sp, color = mutedInk)
                                    }
                                }
                            }
                        }
                    }

                    AiSubTab.ACTIVITY -> {
                        val activeRecords = remember(recentRecords) {
                            recentRecords.filter { it.trashedAtMillis == null }
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (activeRecords.isEmpty()) {
                                item(key = "activity_empty") {
                                    Surface(
                                        shape = RoundedCornerShape(22.dp),
                                        color = cardBg,
                                        border = BorderStroke(1.dp, cardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.History,
                                                contentDescription = null,
                                                tint = accentInk,
                                                modifier = Modifier.size(28.dp)
                                            )
                                            Text(
                                                text = if (isHindi) "अभी कोई सहेजा गया रिकॉर्ड नहीं" else "No recent saved activity yet",
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 14.sp,
                                                color = primaryInk
                                            )
                                            Text(
                                                text = if (isHindi) {
                                                    "स्मार्ट फ़ेच से आधिकारिक नकल सहेजने के बाद वह यहाँ दिखाई देगी।"
                                                } else {
                                                    "Official Nakal PDFs you save from Smart Fetch will appear here."
                                                },
                                                fontSize = 11.5.sp,
                                                color = mutedInk
                                            )
                                            Button(
                                                onClick = onOpenSmartFetchNakal,
                                                colors = ButtonDefaults.buttonColors(containerColor = SoftBlueTokens.AccentDeep)
                                            ) {
                                                Text(if (isHindi) "स्मार्ट फ़ेच खोलें" else "Open Smart Fetch", color = Color.White, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            } else {
                                items(activeRecords.take(25), key = { it.id }) { rec ->
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = cardBg,
                                        border = BorderStroke(1.dp, cardBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable { onOpenRecord(rec) }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = SoftBlueTokens.SuccessCircle,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = rec.title.ifBlank { "${rec.recordType} Record" },
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = primaryInk,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val meta = listOfNotNull(
                                                    rec.village.takeIf { it.isNotBlank() }?.let { "Village: $it" },
                                                    formatActivityDate(rec.savedAtMillis).takeIf { it.isNotBlank() }
                                                ).joinToString(" • ")
                                                Text(
                                                    text = meta.ifBlank { rec.recordType },
                                                    fontSize = 11.sp,
                                                    color = mutedInk,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isDark) Color(0xFF14355E) else SoftBlueTokens.DocCircleBg
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Description,
                                                    contentDescription = "Open PDF",
                                                    tint = accentInk,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AiSubTab.MEMORY -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = cardBg,
                                border = BorderStroke(1.dp, cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Filled.Security, contentDescription = null, tint = accentInk)
                                            Column {
                                                Text("Opt-in Memory", fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, color = primaryInk)
                                                Text("Off by default for land-record privacy", fontSize = 11.sp, color = mutedInk)
                                            }
                                        }
                                        Switch(checked = memoryEnabled, onCheckedChange = { memoryEnabled = it })
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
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
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = SoftBlueTokens.AccentDeep)
                                        ) {
                                            Text("Add", color = Color.White)
                                        }
                                    }
                                    if (memoryNotes.isEmpty()) {
                                        Text("No saved memory notes.", fontSize = 12.sp, color = mutedInk)
                                    } else {
                                        memoryNotes.forEach { note ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("• ${note.text}", fontSize = 12.sp, color = primaryInk, modifier = Modifier.weight(1f))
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
                }
            }
        }

        // Easter egg floating pill toast ("Namaste!")
        FloatingPillToast(
            message = namasteToast,
            isDark = isDark,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp)
        )

        // Centered View Details Dialog
        detailModalMsg?.let { modalMsg ->
            val rows = remember(modalMsg.id) { extractStructuredRows(modalMsg) }
            Dialog(onDismissRequest = { detailModalMsg = null }) {
                var visible by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { visible = true }
                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.93f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = if (isDark) Color(0xFF0D2140) else Color.White,
                        border = BorderStroke(1.dp, cardBorder),
                        shadowElevation = 18.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 540.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    AiRobotAvatar(modifier = Modifier.size(30.dp))
                                    Text(
                                        text = if (isHindi) "विवरण देखें" else "Response Details",
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = primaryInk
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable { detailModalMsg = null },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Close",
                                        tint = mutedInk,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = if (isDark) SoftBlueTokens.DarkCardBorder else SoftBlueTokens.DividerIce
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = modalMsg.text,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = primaryInk
                                )
                                if (rows.isNotEmpty()) {
                                    HorizontalDivider(
                                        color = if (isDark) SoftBlueTokens.DarkCardBorder else SoftBlueTokens.DividerIce
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        rows.forEach { row ->
                                            StructuredDetailRow(row = row, isDark = isDark)
                                        }
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isDark) SoftBlueTokens.DarkNoteBg else SoftBlueTokens.NoteBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isDark) SoftBlueTokens.DarkNoteBorder else SoftBlueTokens.NoteBorder
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Info,
                                            contentDescription = null,
                                            tint = accentInk,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = modalMsg.provenanceNote
                                                ?: "Verify official Haryana land records on jamabandi.nic.in.",
                                            fontSize = 11.5.sp,
                                            color = bodyInk
                                        )
                                    }
                                }
                                Text(
                                    text = "Time: ${formatChatTime(modalMsg.createdAtMillis)}",
                                    fontSize = 11.sp,
                                    color = mutedInk
                                )
                            }
                        }
                    }
                }
            }
        }

        // Chat History Modal Dialog (saved AI conversations, distinct from Recent Activity)
        if (showHistoryModal) {
            Dialog(onDismissRequest = { showHistoryModal = false }) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (isDark) Color(0xFF0D2140) else Color.White,
                    border = BorderStroke(1.dp, cardBorder),
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = accentInk,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (isHindi) "चैट इतिहास" else "Chat History",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryInk
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(onClick = { startNewChatSession() }) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Text(if (isHindi) "नई चैट" else "New Chat", fontSize = 11.sp)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable { showHistoryModal = false },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = mutedInk, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        HorizontalDivider(color = if (isDark) SoftBlueTokens.DarkCardBorder else SoftBlueTokens.DividerIce)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (chatSessions.isEmpty()) {
                                Text(
                                    text = if (isHindi) {
                                        "अभी कोई सहेजी गई बातचीत नहीं है। चैट में प्रश्न पूछें।"
                                    } else {
                                        "No saved conversations yet. Send a message in Chat to start."
                                    },
                                    fontSize = 12.5.sp,
                                    color = mutedInk
                                )
                            } else {
                                chatSessions.forEach { sess ->
                                    val isCurrent = sess.id == activeSessionId
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isCurrent) {
                                            if (isDark) Color(0xFF173A64) else Color(0xFFE5F4FE)
                                        } else {
                                            if (isDark) Color(0xFF102747) else Color(0xFFF5FAFF)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (isCurrent) accentInk.copy(alpha = 0.55f) else cardBorder
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { resumeChatSession(sess) }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = sess.title,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = primaryInk,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${sess.messages.size} messages • ${formatChatTime(sess.updatedAtMillis)}",
                                                    fontSize = 10.5.sp,
                                                    color = mutedInk
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        chatSessions.remove(sess)
                                                        if (sess.id == activeSessionId) {
                                                            messages.clear()
                                                            activeSessionId = "sess_${System.currentTimeMillis()}"
                                                        }
                                                        flushSessionsToDisk()
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = "Delete conversation",
                                                    tint = mutedInk,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserChatBubble(
    msg: AiChatMessage,
    isDark: Boolean
) {
    var visible by remember(msg.id) { mutableStateOf(false) }
    LaunchedEffect(msg.id) { visible = true }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 5 }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_user_bubble"),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 265.dp)
                        .shadow(elevation = if (isDark) 0.dp else 4.dp, shape = CircleShape)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    SoftBlueTokens.UserPillStart,
                                    SoftBlueTokens.UserPillEnd
                                )
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = msg.text,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDark) Color(0xFF1A4B7A) else Color(0xFFE3F2FD)
                        )
                        .border(2.dp, Color.White.copy(alpha = if (isDark) 0.25f else 0.9f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF1895F6), Color(0xFF0068D8))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = "User",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.padding(end = 46.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = formatChatTime(msg.createdAtMillis),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isDark) Color(0xFFA9C9E8) else Color(0xFF476F8B)
                )
                Icon(
                    imageVector = Icons.Filled.DoneAll,
                    contentDescription = "Delivered",
                    tint = if (isDark) SoftBlueTokens.DarkAccentLight else SoftBlueTokens.UserPillStart,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun AssistantChatCard(
    msg: AiChatMessage,
    isHindi: Boolean,
    isDark: Boolean,
    isCopied: Boolean,
    onRobotTap: () -> Unit,
    onCopy: () -> Unit,
    onDownloadPdf: () -> Unit,
    onDownloadDocx: () -> Unit = {},
    onDownloadXlsx: () -> Unit = {},
    onShare: () -> Unit = {},
    onViewDetails: () -> Unit,
    onApproveTool: (PendingToolCall) -> Unit,
    onDenyTool: (PendingToolCall) -> Unit
) {
    val structuredRows = remember(msg.id, msg.toolResults) { extractStructuredRows(msg) }
    val parsedRich = remember(msg.id, msg.text) {
        runCatching { RichResponseParser.parse(msg.text) }.getOrElse {
            com.example.ai.RichParsedResponse(
                blocks = listOf(com.example.ai.RichBlock.FallbackText(msg.text))
            )
        }
    }
    val isRichCard = parsedRich.isRichLayout || structuredRows.isNotEmpty() || msg.pendingToolCalls.isNotEmpty() || msg.errorCode != null
    var visible by remember(msg.id) { mutableStateOf(false) }
    LaunchedEffect(msg.id) { visible = true }

    val primaryInk = if (isDark) Color.White else SoftBlueTokens.Navy
    val bodyInk = if (isDark) SoftBlueTokens.DarkMutedInk else Color(0xFF245778)
    val accentInk = if (isDark) SoftBlueTokens.DarkAccentLight else SoftBlueTokens.Accent

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 5 }
    ) {
        if (!isRichCard) {
            // Airy pale-blue pill bubble with timestamp beside bottom-right (matches screenshot)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chat_assistant_card"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiRobotAvatar(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onRobotTap
                            )
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .widthIn(max = 270.dp)
                            .clip(
                                RoundedCornerShape(
                                    topStart = 18.dp,
                                    topEnd = 18.dp,
                                    bottomEnd = 18.dp,
                                    bottomStart = 6.dp
                                )
                            )
                            .background(
                                if (isDark) SoftBlueTokens.DarkAssistantBubbleBg
                                else SoftBlueTokens.AssistantBubbleBg
                            )
                            .clickable(onClick = onViewDetails)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        RichMessageContent(
                            rawText = msg.text,
                            isDark = isDark,
                            isHindi = isHindi,
                            parsedOverride = parsedRich
                        )
                    }
                    Text(
                        text = formatChatTime(msg.createdAtMillis),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isDark) SoftBlueTokens.DarkMutedInk else SoftBlueTokens.SubtleInk,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                Row(
                    modifier = Modifier
                        .padding(start = 46.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CardActionPill(
                        icon = if (isCopied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                        label = if (isCopied) (if (isHindi) "कॉपी हुआ" else "Copied") else (if (isHindi) "कॉपी" else "Copy"),
                        isDark = isDark,
                        highlighted = isCopied,
                        onClick = onCopy
                    )
                    CardActionPill(
                        icon = Icons.Filled.Download,
                        label = "PDF",
                        isDark = isDark,
                        onClick = onDownloadPdf
                    )
                    CardActionPill(
                        icon = Icons.Filled.Description,
                        label = "DOCX",
                        isDark = isDark,
                        onClick = onDownloadDocx
                    )
                    CardActionPill(
                        icon = Icons.Filled.TableChart,
                        label = "Excel",
                        isDark = isDark,
                        onClick = onDownloadXlsx
                    )
                    CardActionPill(
                        icon = Icons.Filled.Share,
                        label = if (isHindi) "शेयर" else "Share",
                        isDark = isDark,
                        onClick = onShare
                    )
                    CardActionPill(
                        icon = Icons.Filled.Search,
                        label = if (isHindi) "विवरण" else "Details",
                        isDark = isDark,
                        onClick = onViewDetails
                    )
                }
            }
        } else {
            Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_assistant_card"),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiRobotAvatar(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onRobotTap
                    )
            )

            Surface(
                shape = RoundedCornerShape(
                    topStart = 8.dp,
                    topEnd = 22.dp,
                    bottomEnd = 22.dp,
                    bottomStart = 22.dp
                ),
                color = if (msg.errorCode != null) {
                    if (isDark) Color(0xFF2B1519) else Color(0xFFFFF5F5)
                } else {
                    if (isDark) SoftBlueTokens.DarkCardBg else SoftBlueTokens.CardBg
                },
                border = BorderStroke(
                    1.dp,
                    if (msg.errorCode != null) {
                        Color(0xFFEF4444).copy(alpha = 0.55f)
                    } else {
                        if (isDark) SoftBlueTokens.DarkCardBorder else SoftBlueTokens.NoteBorder
                    }
                ),
                shadowElevation = if (isDark) 0.dp else 4.dp,
                modifier = Modifier.weight(1f)
            ) {
                Column(
                    modifier = Modifier.padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RichMessageContent(
                        rawText = msg.text,
                        isDark = isDark,
                        isHindi = isHindi,
                        parsedOverride = parsedRich
                    )

                    if (structuredRows.isNotEmpty()) {
                        HorizontalDivider(
                            color = if (isDark) SoftBlueTokens.DarkCardBorder else SoftBlueTokens.DividerIce
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            structuredRows.forEach { row ->
                                StructuredDetailRow(row = row, isDark = isDark)
                            }
                        }
                    }

                    // Pending tool call approval cards preserved verbatim
                    msg.pendingToolCalls.forEach { call ->
                        Surface(
                            color = if (isDark) Color(0xFF3A2A10) else Color(0xFFFEF3C7),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = Color(0xFFB45309),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${call.title} (${ToolApprovalPolicy.riskBadgeText(call.riskTier)})",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = if (isDark) Color(0xFFFDE68A) else Color(0xFF78350F)
                                    )
                                }
                                Text(
                                    text = call.argumentsJson,
                                    fontSize = 10.sp,
                                    color = if (isDark) Color(0xFFFEF3C7) else Color(0xFF451A03)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onApproveTool(call) },
                                        colors = ButtonDefaults.buttonColors(containerColor = SoftBlueTokens.AccentDeep)
                                    ) {
                                        Text("Approve", color = Color.White, fontSize = 11.sp)
                                    }
                                    OutlinedButton(onClick = { onDenyTool(call) }) {
                                        Text("Deny", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    // Soft Blue Note Info Panel
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDark) SoftBlueTokens.DarkNoteBg else SoftBlueTokens.NoteBg,
                        border = BorderStroke(
                            1.dp,
                            if (isDark) SoftBlueTokens.DarkNoteBorder else SoftBlueTokens.NoteBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = accentInk,
                                modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(16.dp)
                            )
                            Text(
                                text = msg.provenanceNote ?: if (isHindi) {
                                    "Note: यह केवल सहायक जानकारी है। आधिकारिक पुष्टि jamabandi.nic.in पर करें।"
                                } else {
                                    "Note: Informational summary only. Verify official records on jamabandi.nic.in."
                                },
                                fontSize = 11.sp,
                                lineHeight = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = bodyInk
                            )
                        }
                    }

                    Text(
                        text = formatChatTime(msg.createdAtMillis),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isDark) SoftBlueTokens.DarkMutedInk else SoftBlueTokens.SubtleInk,
                        modifier = Modifier.align(Alignment.End)
                    )

                    // Single-row scrollable compact outlined pill action buttons (Copy | PDF | DOCX | Excel | Share | Details)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CardActionPill(
                            icon = if (isCopied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                            label = if (isCopied) {
                                if (isHindi) "कॉपी हुआ" else "Copied"
                            } else {
                                if (isHindi) "कॉपी" else "Copy"
                            },
                            isDark = isDark,
                            highlighted = isCopied,
                            onClick = onCopy
                        )
                        CardActionPill(
                            icon = Icons.Filled.Download,
                            label = "PDF",
                            isDark = isDark,
                            onClick = onDownloadPdf
                        )
                        CardActionPill(
                            icon = Icons.Filled.Description,
                            label = "DOCX",
                            isDark = isDark,
                            onClick = onDownloadDocx
                        )
                        CardActionPill(
                            icon = Icons.Filled.TableChart,
                            label = "Excel",
                            isDark = isDark,
                            onClick = onDownloadXlsx
                        )
                        CardActionPill(
                            icon = Icons.Filled.Share,
                            label = if (isHindi) "शेयर" else "Share",
                            isDark = isDark,
                            onClick = onShare
                        )
                        CardActionPill(
                            icon = Icons.Filled.Search,
                            label = if (isHindi) "विवरण" else "Details",
                            isDark = isDark,
                            onClick = onViewDetails
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun StructuredDetailRow(
    row: StructuredRow,
    isDark: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (isDark) Color(0xFF17355B) else Color(0xFFE6F4FE)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = pickFieldIcon(row.label),
                contentDescription = null,
                tint = if (isDark) SoftBlueTokens.DarkAccentLight else SoftBlueTokens.Accent,
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = row.label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isDark) SoftBlueTokens.DarkMutedInk else Color(0xFF245778),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(min = 84.dp, max = 120.dp)
        )
        Text(
            text = ":",
            fontSize = 12.sp,
            color = if (isDark) SoftBlueTokens.DarkMutedInk else SoftBlueTokens.SubtleInk
        )
        Text(
            text = row.value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (isDark) Color.White else SoftBlueTokens.Navy,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CardActionPill(
    icon: ImageVector,
    label: String,
    isDark: Boolean,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val borderColor = when {
        highlighted -> SoftBlueTokens.SuccessCircle.copy(alpha = 0.7f)
        isDark -> Color(0xFF2A5482)
        else -> Color(0xFFBEE0F4)
    }
    val bgColor = when {
        highlighted -> if (isDark) Color(0xFF0E3B2F) else Color(0xFFE6FAEF)
        isDark -> Color(0xFF122D4E)
        else -> Color.White
    }
    val ink = when {
        highlighted -> if (isDark) Color(0xFF6EF0B2) else SoftBlueTokens.OnlineInk
        isDark -> Color(0xFFDCEEFF)
        else -> SoftBlueTokens.Navy
    }

    Surface(
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .pressScale(interaction, 0.93f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlighted) ink else (if (isDark) SoftBlueTokens.DarkAccentLight else SoftBlueTokens.Accent),
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = ink,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun NakalActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val bg = when {
        highlight -> SoftBlueTokens.AccentDeep
        isDark -> SoftBlueTokens.DarkCardBg
        else -> SoftBlueTokens.CardBg
    }
    val border = when {
        highlight -> SoftBlueTokens.AccentBright.copy(alpha = 0.7f)
        isDark -> SoftBlueTokens.DarkCardBorder
        else -> SoftBlueTokens.CardBorder
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        shadowElevation = if (isDark) 0.dp else 3.dp,
        modifier = modifier
            .pressScale(interaction, 0.97f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (highlight) Color.White else (if (isDark) SoftBlueTokens.DarkAccentLight else SoftBlueTokens.Accent),
                modifier = Modifier.size(21.dp)
            )
            Text(
                text = title,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                color = if (highlight) Color.White else (if (isDark) Color.White else SoftBlueTokens.Navy)
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = if (highlight) Color(0xFFD9F1FE) else (if (isDark) SoftBlueTokens.DarkMutedInk else SoftBlueTokens.MutedInk)
            )
        }
    }
}
