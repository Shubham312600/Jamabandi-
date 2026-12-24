package com.example.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Dual-mode HTTPS AI client for Android:
 * 1. Direct Gemini API mode (calls generativelanguage.googleapis.com with the user's own API key stored in Android Keystore).
 * 2. Optional Custom Companion HTTPS Backend mode (calls a public companion server without browser cookie gates).
 * NEVER embeds any API key in the APK.
 */
data class GeneratedVisualResult(
    val title: String,
    val svg: String,
    val width: Int,
    val height: Int,
    val model: String
)

data class BuiltDocSection(
    val heading: String,
    val paragraphs: List<String>,
    val bullets: List<String>
)

data class BuiltDocTable(
    val title: String,
    val headers: List<String>,
    val rows: List<List<String>>
)

data class BuiltDocumentResult(
    val title: String,
    val subtitle: String,
    val docType: String,
    val metadataLine: String,
    val sections: List<BuiltDocSection>,
    val tables: List<BuiltDocTable>,
    val footerNote: String,
    val model: String
)
class AiRepository(
    private val baseUrlProvider: () -> String,
    private val connectionModeProvider: () -> AiConnectionMode = { AiConnectionMode.DIRECT_GEMINI },
    private val apiKeyProvider: () -> String? = { null },
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(95, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val geminiApiBase = "https://generativelanguage.googleapis.com/v1beta"

    // Keeps short-lived direct Gemini conversation turns so functionResponse continuation works cleanly.
    private val pendingDirectTurns = mutableMapOf<String, JSONArray>()

    private fun resolveEndpoint(path: String): String? {
        val rawBase = baseUrlProvider().trim().trimEnd('/')
        if (rawBase.isBlank()) return null
        if (!rawBase.startsWith("https://")) return null
        return "$rawBase$path"
    }

    private fun shouldUseDirectGemini(): Boolean {
        return connectionModeProvider() == AiConnectionMode.DIRECT_GEMINI
    }

    suspend fun fetchStatus(): Result<AiStatusInfo> = withContext(Dispatchers.IO) {
        if (shouldUseDirectGemini()) {
            val apiKey = apiKeyProvider()?.trim().orEmpty()
            if (apiKey.isBlank()) {
                return@withContext Result.success(
                    AiStatusInfo(
                        available = false,
                        keyConfigured = false,
                        authRequired = false,
                        model = "gemini-2.5-flash",
                        toolCount = JamabandiToolRegistry.allTools.size,
                        note = "Enter your Gemini API key above to connect directly to Gemini."
                    )
                )
            }
            return@withContext runCatching {
                val req = Request.Builder()
                    .url("$geminiApiBase/models")
                    .header("x-goog-api-key", apiKey)
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val errMsg = extractGeminiErrorMessage(body, resp.code)
                        error("Gemini key check failed: $errMsg")
                    }
                    val json = JSONObject(body)
                    val arr = json.optJSONArray("models") ?: JSONArray()
                    var generateCount = 0
                    for (i in 0 until arr.length()) {
                        val m = arr.optJSONObject(i) ?: continue
                        val methods = m.optJSONArray("supportedGenerationMethods")
                        val supportsGen = if (methods == null) false else {
                            (0 until methods.length()).any { methods.optString(it) == "generateContent" }
                        }
                        if (supportsGen) generateCount++
                    }
                    AiStatusInfo(
                        available = true,
                        keyConfigured = true,
                        authRequired = false,
                        model = "gemini-2.5-flash",
                        toolCount = DIRECT_TOOLS.size,
                        note = "Connected directly to Gemini API ($generateCount models available)."
                    )
                }
            }
        }

        val url = resolveEndpoint("/api/ai/status")
            ?: return@withContext Result.failure(
                IllegalStateException("Enter an HTTPS companion server URL or switch to Direct Gemini API mode.")
            )
        runCatching {
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                val finalUrl = resp.request.url.toString()
                val contentType = resp.header("Content-Type").orEmpty()
                val body = resp.body?.string().orEmpty()
                if (looksLikeHtmlGate(finalUrl, contentType, body)) {
                    error("This URL returned a web/sign-in page instead of JSON (AI Studio preview URLs cannot be called from mobile apps). Switch to Direct Gemini API mode and paste your Gemini key.")
                }
                val json = JSONObject(body)
                AiStatusInfo(
                    available = json.optBoolean("available", false),
                    keyConfigured = json.optBoolean("keyConfigured", false),
                    authRequired = json.optBoolean("authRequired", false),
                    model = json.optString("model", "gemini-2.5-flash"),
                    toolCount = json.optInt("toolCount", JamabandiToolRegistry.allTools.size),
                    note = json.optString("note", "")
                )
            }
        }
    }

    suspend fun sendChat(
        message: String,
        persona: AiPersona,
        history: List<AiChatMessage>,
        appContext: JSONObject,
        attachments: List<AiAttachmentMeta>,
        memoryNotes: List<AiMemoryNote>,
        model: AiModelOption = AiModelOption.FLASH_25
    ): AiChatReply {
        if (shouldUseDirectGemini()) {
            return sendDirectGeminiChat(
                message = message,
                persona = persona,
                history = history,
                appContext = appContext,
                attachments = attachments,
                memoryNotes = memoryNotes,
                model = model
            )
        }
        val url = resolveEndpoint("/api/ai/chat")
            ?: return AiChatReply(
                ok = false,
                errorCode = "AI_BACKEND_UNCONFIGURED",
                errorMessage = "Custom Server URL is blank. Switch to Direct Gemini API mode above and enter your Gemini API key."
            )
        return withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("message", message)
                    put("persona", persona.id)
                    put("model", model.id)
                    put("appContext", appContext)
                    put("history", JSONArray().apply {
                        history.takeLast(8).forEach { msg ->
                            put(JSONObject().apply {
                                put("role", if (msg.isUser) "user" else "assistant")
                                put("text", msg.text.take(1200))
                            })
                        }
                    })
                    if (attachments.isNotEmpty()) {
                        put("attachments", JSONArray().apply {
                            attachments.take(4).forEach { att ->
                                put(JSONObject().apply {
                                    put("id", att.id)
                                    put("name", att.name)
                                    put("mimeType", att.mimeType)
                                    put("sizeBytes", att.sizeBytes)
                                    put("base64Data", att.base64Data)
                                })
                            }
                        })
                    }
                    if (memoryNotes.isNotEmpty()) {
                        put("memoryNotes", JSONArray().apply {
                            memoryNotes.take(12).forEach { note ->
                                put(JSONObject().apply {
                                    put("id", note.id)
                                    put("category", note.category)
                                    put("text", note.text)
                                    put("createdAtMillis", note.createdAtMillis)
                                })
                            }
                        })
                    }
                }
                val req = Request.Builder()
                    .url(url)
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { resp ->
                    val finalUrl = resp.request.url.toString()
                    val contentType = resp.header("Content-Type").orEmpty()
                    val body = resp.body?.string().orEmpty()
                    parseChatReply(body, resp.code, finalUrl, contentType)
                }
            }.getOrElse { err ->
                AiChatReply(
                    ok = false,
                    errorCode = "NETWORK_ERROR",
                    errorMessage = err.message ?: "Unable to reach AI backend."
                )
            }
        }
    }

    suspend fun continueTurn(
        turnStateToken: String,
        results: List<ToolExecutionResult>,
        persona: AiPersona,
        appContext: JSONObject,
        model: AiModelOption = AiModelOption.FLASH_25
    ): AiChatReply {
        if (shouldUseDirectGemini() && turnStateToken.startsWith("direct_")) {
            return continueDirectGeminiTurn(
                turnStateToken = turnStateToken,
                results = results,
                persona = persona,
                appContext = appContext,
                model = model
            )
        }
        val url = resolveEndpoint("/api/ai/continue")
            ?: return AiChatReply(
                ok = false,
                errorCode = "AI_BACKEND_UNCONFIGURED",
                errorMessage = "Server AI endpoint is not configured."
            )
        return withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().apply {
                    put("turnStateToken", turnStateToken)
                    put("persona", persona.id)
                    put("model", model.id)
                    put("appContext", appContext)
                    put("toolResults", JSONArray().apply {
                        results.forEach { put(it.toJsonObject()) }
                    })
                }
                val req = Request.Builder()
                    .url(url)
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { resp ->
                    val finalUrl = resp.request.url.toString()
                    val contentType = resp.header("Content-Type").orEmpty()
                    val body = resp.body?.string().orEmpty()
                    parseChatReply(body, resp.code, finalUrl, contentType)
                }
            }.getOrElse { err ->
                AiChatReply(
                    ok = false,
                    errorCode = "NETWORK_ERROR",
                    errorMessage = err.message ?: "Network error continuing tool turn."
                )
            }
        }
    }

    private suspend fun sendDirectGeminiChat(
        message: String,
        persona: AiPersona,
        history: List<AiChatMessage>,
        appContext: JSONObject,
        attachments: List<AiAttachmentMeta>,
        memoryNotes: List<AiMemoryNote>,
        model: AiModelOption
    ): AiChatReply = withContext(Dispatchers.IO) {
        val apiKey = apiKeyProvider()?.trim().orEmpty()
        if (apiKey.isBlank()) {
            return@withContext AiChatReply(
                ok = false,
                errorCode = "GEMINI_KEY_MISSING",
                errorMessage = "No Gemini API key saved yet. Paste your key in the Gemini Setup card above (or in Settings) and tap Save & Test."
            )
        }

        val contents = JSONArray()
        // Include recent conversation excluding the message we are about to send (avoid duplicating if caller already appended it).
        val priorHistory = history.filter { it.errorCode == null }.let { clean ->
            if (clean.lastOrNull()?.isUser == true && clean.lastOrNull()?.text == message) {
                clean.dropLast(1)
            } else clean
        }
        priorHistory.takeLast(10).forEach { msg ->
            contents.put(JSONObject().apply {
                put("role", if (msg.isUser) "user" else "model")
                put("parts", JSONArray().put(JSONObject().put("text", msg.text.take(2000))))
            })
        }

        val userParts = JSONArray()
        val promptText = message.trim().ifBlank { "Please inspect and explain the attached document clearly." }
        userParts.put(JSONObject().put("text", promptText))
        attachments.take(4).forEach { att ->
            if (att.base64Data.isNotBlank() && att.mimeType.isNotBlank()) {
                userParts.put(JSONObject().apply {
                    put("inlineData", JSONObject().apply {
                        put("mimeType", att.mimeType)
                        put("data", att.base64Data)
                    })
                })
            }
        }
        contents.put(JSONObject().apply {
            put("role", "user")
            put("parts", userParts)
        })

        executeDirectGeminiWithFallback(
            apiKey = apiKey,
            requestedModelId = model.id,
            contents = contents,
            systemPrompt = buildSystemInstruction(persona, appContext, memoryNotes)
        )
    }

    private suspend fun continueDirectGeminiTurn(
        turnStateToken: String,
        results: List<ToolExecutionResult>,
        persona: AiPersona,
        appContext: JSONObject,
        model: AiModelOption
    ): AiChatReply = withContext(Dispatchers.IO) {
        val apiKey = apiKeyProvider()?.trim().orEmpty()
        if (apiKey.isBlank()) {
            return@withContext AiChatReply(
                ok = false,
                errorCode = "GEMINI_KEY_MISSING",
                errorMessage = "Gemini API key is missing."
            )
        }
        val contents = pendingDirectTurns.remove(turnStateToken)
            ?: return@withContext AiChatReply(
                ok = false,
                errorCode = "TURN_EXPIRED",
                errorMessage = "Tool conversation expired. Please ask again."
            )
        val fnParts = JSONArray()
        results.forEach { res ->
            fnParts.put(JSONObject().apply {
                put("functionResponse", JSONObject().apply {
                    put("name", res.tool)
                    put("response", JSONObject().apply {
                        put("ok", res.ok)
                        put("summary", res.summary)
                        if (!res.dataJson.isNullOrBlank()) {
                            put("data", runCatching { JSONObject(res.dataJson) }.getOrNull() ?: JSONObject.NULL)
                        }
                    })
                })
            })
        }
        contents.put(JSONObject().apply {
            put("role", "user")
            put("parts", fnParts)
        })
        executeDirectGeminiWithFallback(
            apiKey = apiKey,
            requestedModelId = model.id,
            contents = contents,
            systemPrompt = buildSystemInstruction(persona, appContext, emptyList())
        )
    }

    private fun executeDirectGeminiWithFallback(
        apiKey: String,
        requestedModelId: String,
        contents: JSONArray,
        systemPrompt: String
    ): AiChatReply {
        val candidateModels = linkedSetOf(
            requestedModelId,
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite",
            "gemini-2.0-flash"
        ).toList()

        var lastErrorMsg = "Unable to reach Gemini API."
        var lastErrorCode = "GEMINI_ERROR"

        for (modelId in candidateModels) {
            val payload = JSONObject().apply {
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
                })
                put("contents", contents)
                put("tools", JSONArray().put(JSONObject().put("functionDeclarations", buildDirectFunctionDeclarations())))
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.35)
                })
            }

            val req = Request.Builder()
                .url("$geminiApiBase/models/$modelId:generateContent")
                .header("x-goog-api-key", apiKey)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            val outcome = runCatching {
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    Triple(resp.isSuccessful, resp.code, body)
                }
            }.getOrElse { err ->
                lastErrorCode = "NETWORK_ERROR"
                lastErrorMsg = err.message ?: "Network error contacting Gemini."
                break
            }

            val (isSuccessful, httpCode, body) = outcome
            if (isSuccessful) {
                return parseDirectGeminiResponse(
                    body = body,
                    modelId = modelId,
                    requestedModelId = requestedModelId,
                    previousContents = contents
                )
            }

            lastErrorCode = "HTTP_$httpCode"
            lastErrorMsg = extractGeminiErrorMessage(body, httpCode)

            // Retry with fallback model only if the requested model alias isn't available on this API key (HTTP 404).
            if (httpCode != 404) {
                break
            }
        }

        return AiChatReply(
            ok = false,
            errorCode = lastErrorCode,
            errorMessage = lastErrorMsg
        )
    }

    private fun parseDirectGeminiResponse(
        body: String,
        modelId: String,
        requestedModelId: String,
        previousContents: JSONArray
    ): AiChatReply {
        val json = runCatching { JSONObject(body) }.getOrNull()
            ?: return AiChatReply(
                ok = false,
                errorCode = "PARSE_ERROR",
                errorMessage = "Gemini returned an unreadable response."
            )
        val candidates = json.optJSONArray("candidates")
        val firstCandidate = candidates?.optJSONObject(0)
        val contentObj = firstCandidate?.optJSONObject("content")
        val parts = contentObj?.optJSONArray("parts") ?: JSONArray()

        val textParts = mutableListOf<String>()
        val pendingCalls = mutableListOf<PendingToolCall>()

        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val text = part.optString("text", "")
            if (text.isNotBlank()) {
                textParts.add(text)
            }
            val fnCall = part.optJSONObject("functionCall")
            if (fnCall != null) {
                val fnName = fnCall.optString("name").trim()
                if (fnName.isNotBlank()) {
                    val argsObj = fnCall.optJSONObject("args") ?: JSONObject()
                    val regDef = JamabandiToolRegistry.find(fnName)
                    val tier = regDef?.riskTier ?: ToolRiskTier.CONFIRM_ACTION
                    pendingCalls.add(
                        PendingToolCall(
                            callId = "dc_${System.currentTimeMillis()}_$i",
                            name = fnName,
                            argumentsJson = argsObj.toString(),
                            riskTier = tier,
                            requiresConfirmation = regDef?.requiresConfirmation ?: true,
                            requiresUserAction = regDef?.requiresUserAction ?: false,
                            title = regDef?.title ?: fnName
                        )
                    )
                }
            }
        }

        var token: String? = null
        if (pendingCalls.isNotEmpty() && contentObj != null) {
            if (pendingDirectTurns.size > 20) pendingDirectTurns.clear()
            val updatedContents = JSONArray(previousContents.toString())
            updatedContents.put(contentObj)
            token = "direct_${System.currentTimeMillis()}"
            pendingDirectTurns[token] = updatedContents
        }

        val fallbackNote = if (modelId != requestedModelId) {
            "\n\n(Answered via $modelId because $requestedModelId is not enabled on this API key.)"
        } else ""
        val combinedReply = buildString {
            if (textParts.isNotEmpty()) append(textParts.joinToString("\n\n"))
            else if (pendingCalls.isNotEmpty()) append("I prepared an action below. Review and tap Approve to run it.")
            else append("I received an empty response from Gemini. Please rephrase your question.")
            append(fallbackNote)
        }

        return AiChatReply(
            ok = true,
            model = modelId,
            reply = combinedReply,
            pendingToolCalls = pendingCalls,
            turnStateToken = token
        )
    }

    private fun buildSystemInstruction(
        persona: AiPersona,
        appContext: JSONObject,
        memoryNotes: List<AiMemoryNote>
    ): String {
        val personaGuide = when (persona) {
            AiPersona.SIMPLE_CITIZEN ->
                "Explain every Haryana land record concept in short, plain, everyday language for a citizen with no legal background."
            AiPersona.LAND_GUIDE ->
                "Act as a careful Haryana revenue records guide covering Jamabandi Nakal, Khewat, Khatauni, Khasra, Mutation (Intkal), and Girdawari steps."
            AiPersona.REGISTRY_ASSISTANT ->
                "Focus on Stamp Duty, registration fee reference slabs, Collector Rate checklists, and document preparation reminders. Always clarify estimates are reference calculations."
            AiPersona.DOC_EXPLAINER ->
                "Help read and explain uploaded or selected Nakal/PDF rows accurately while marking unclear text as uncertain for manual review."
            AiPersona.DEEP_ANALYSIS ->
                "Give structured, row-by-row comparisons, discrepancies, area-total formulas, and verification checklists with explicit uncertainty warnings."
            AiPersona.HINGLISH_BILINGUAL ->
                "Reply naturally in clear Hinglish (mix of simple Hindi and English terms) preserving exact numbers, Khewat/Khasra IDs, and quoted field names."
        }
        val lang = appContext.optString("language", "en")
        val memBlock = if (memoryNotes.isNotEmpty()) {
            "\nUser notes:\n" + memoryNotes.take(10).joinToString("\n") { "- [${it.category}] ${it.text.take(200)}" }
        } else ""
        return """
You are a general-purpose AI Assistant & Builder inside the Jamabandi Haryana Land Record Companion Android app.
You can help with ANY legitimate topic: coding, writing, essays, math, research, business documents, spreadsheets, diagrams/SVG graphics, planning, AND Haryana Jamabandi land records.
$personaGuide
Rules:
- Language preference: $lang (match Hindi/English/Hinglish with the user's message).
- Official Jamabandi Nakal records always come from jamabandi.nic.in with manual user CAPTCHA entry — never claim to fetch or bypass CAPTCHA automatically.
- Never fabricate owner names, Khewat/Khasra numbers, government seals/signatures, or official Collector Rates.
- When the user asks to navigate or open Jamabandi Nakal Smart Fetch, call the appropriate function tool so the app can prompt approval.
- Keep answers crisp, well-structured, and easy to read on a phone screen (users can export any answer as PDF, DOCX, or Excel).$memBlock
        """.trimIndent()
    }

    private fun buildDirectFunctionDeclarations(): JSONArray = JSONArray().apply {
        put(JSONObject().apply {
            put("name", "navigate_to_screen")
            put("description", "Navigate the app to portal, lookup (Smart Fetch), ai, or settings.")
            put("parameters", JSONObject().apply {
                put("type", "OBJECT")
                put("properties", JSONObject().apply {
                    put("screen", JSONObject().apply {
                        put("type", "STRING")
                        put("enum", JSONArray(listOf("portal", "lookup", "ai", "settings")))
                    })
                })
                put("required", JSONArray(listOf("screen")))
            })
        })
        put(JSONObject().apply {
            put("name", "fetch_jamabandi_nakal")
            put("description", "Open Jamabandi Nakal Smart Fetch screen so the user can select district/tehsil/village and enter CAPTCHA manually.")
            put("parameters", JSONObject().apply {
                put("type", "OBJECT")
                put("properties", JSONObject())
            })
        })
    }

    private fun extractGeminiErrorMessage(body: String, httpCode: Int): String {
        val parsed = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        if (parsed.isNotBlank()) return "$parsed (HTTP $httpCode)"
        return when (httpCode) {
            400 -> "Invalid Gemini API request or key format (HTTP 400)."
            401, 403 -> "Invalid or restricted Gemini API key. Check your key in Google AI Studio (HTTP $httpCode)."
            404 -> "Selected Gemini model was not found for this API key (HTTP 404)."
            429 -> "Gemini API quota/rate limit reached. Wait briefly and retry (HTTP 429)."
            else -> "Gemini API error (HTTP $httpCode)."
        }
    }

    private fun looksLikeHtmlGate(finalUrl: String, contentType: String, body: String): Boolean {
        val trimmed = body.trimStart().lowercase()
        return finalUrl.contains("__cookie_check.html", ignoreCase = true) ||
            contentType.contains("text/html", ignoreCase = true) ||
            trimmed.startsWith("<!doctype html") ||
            trimmed.startsWith("<html")
    }

    private fun parseChatReply(
        body: String,
        httpCode: Int = 200,
        finalUrl: String = "",
        contentType: String = ""
    ): AiChatReply {
        if (looksLikeHtmlGate(finalUrl, contentType, body)) {
            return AiChatReply(
                ok = false,
                errorCode = "HTML_AUTH_GATE",
                errorMessage = "This server URL returned an HTML sign-in/cookie page instead of JSON (HTTP $httpCode). AI Studio preview links cannot be called from mobile apps — switch to Direct Gemini API mode and paste your Gemini API key."
            )
        }
        val json = runCatching { JSONObject(body) }.getOrNull()
            ?: return AiChatReply(
                ok = false,
                errorCode = "PARSE_ERROR",
                errorMessage = "Invalid response from AI server (HTTP $httpCode)."
            )
        val ok = json.optBoolean("ok", false)
        if (!ok) {
            return AiChatReply(
                ok = false,
                errorCode = json.optString("errorCode", "AI_ERROR"),
                errorMessage = json.optString("errorMessage", "AI service unavailable.")
            )
        }
        val pendingList = mutableListOf<PendingToolCall>()
        val pendingArr = json.optJSONArray("pendingToolCalls")
        if (pendingArr != null) {
            for (i in 0 until pendingArr.length()) {
                val item = pendingArr.optJSONObject(i) ?: continue
                val tierNum = item.optInt("riskTier", 2)
                val tier = ToolRiskTier.values().firstOrNull { it.level == tierNum } ?: ToolRiskTier.CONFIRM_ACTION
                pendingList.add(
                    PendingToolCall(
                        callId = item.optString("callId", "call_$i"),
                        name = item.optString("name"),
                        argumentsJson = item.optJSONObject("arguments")?.toString() ?: "{}",
                        riskTier = tier,
                        requiresConfirmation = item.optBoolean("requiresConfirmation", tierNum >= 2),
                        requiresUserAction = item.optBoolean("requiresUserAction", false),
                        title = item.optString("title", item.optString("name")),
                        pageRevision = item.optLong("pageRevision", 0L)
                    )
                )
            }
        }
        return AiChatReply(
            ok = true,
            model = json.optString("model", "gemini-2.5-flash"),
            reply = json.optString("reply", ""),
            pendingToolCalls = pendingList,
            turnStateToken = json.optString("turnStateToken").takeIf { it.isNotBlank() }
        )
    }

    suspend fun generateVisualSvg(
        prompt: String,
        aspectRatio: String = "4:3",
        style: String = "Modern flat infographic"
    ): Result<GeneratedVisualResult> = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim().take(1500)
        if (cleanPrompt.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Describe the diagram, poster, or graphic to generate."))
        }
        val (w, h) = when (aspectRatio) {
            "16:9" -> 1280 to 720
            "3:4" -> 720 to 960
            "1:1" -> 800 to 800
            else -> 960 to 720
        }
        if (shouldUseDirectGemini()) {
            val apiKey = apiKeyProvider()?.trim().orEmpty()
            if (apiKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Save your Gemini API key in AI Setup first."))
            }
            return@withContext runCatching {
                val payload = JSONObject().apply {
                    put("systemInstruction", JSONObject().apply {
                        put("parts", JSONArray().put(JSONObject().put("text",
                            "Output ONLY clean standalone <svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 $w $h\" width=\"$w\" height=\"$h\">...</svg> markup. Never include script, foreignObject, iframe, event handlers, external URLs, or fake government seals/signatures."
                        )))
                    })
                    put("contents", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", "Design SVG visual: $cleanPrompt. Style: $style. Size: ${w}x${h}.")))
                    }))
                }
                val req = Request.Builder()
                    .url("$geminiApiBase/models/gemini-2.5-flash:generateContent")
                    .header("x-goog-api-key", apiKey)
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(extractGeminiErrorMessage(body, resp.code))
                    val rawText = extractFirstCandidateText(body)
                    val safeSvg = sanitizeSvgForAndroid(rawText, w, h)
                        ?: error("Model did not return a valid SVG graphic. Try refining your prompt.")
                    GeneratedVisualResult(
                        title = cleanPrompt.take(80),
                        svg = safeSvg,
                        width = w,
                        height = h,
                        model = "gemini-2.5-flash"
                    )
                }
            }
        }
        val url = resolveEndpoint("/api/ai/generate-visual")
            ?: return@withContext Result.failure(IllegalStateException("Configure an HTTPS server URL or switch to Direct Gemini API mode."))
        runCatching {
            val payload = JSONObject().apply {
                put("prompt", cleanPrompt)
                put("aspectRatio", aspectRatio)
                put("style", style)
            }
            val req = Request.Builder().url(url).post(payload.toString().toRequestBody(jsonMediaType)).build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    error(json.optString("errorMessage", "Unable to generate visual (HTTP ${resp.code})."))
                }
                val v = json.getJSONObject("visual")
                val safeSvg = sanitizeSvgForAndroid(v.optString("svg"), v.optInt("width", w), v.optInt("height", h))
                    ?: error("Returned SVG could not be validated.")
                GeneratedVisualResult(
                    title = v.optString("title", cleanPrompt.take(80)),
                    svg = safeSvg,
                    width = v.optInt("width", w),
                    height = v.optInt("height", h),
                    model = v.optString("model", "gemini-helium")
                )
            }
        }
    }

    suspend fun buildStructuredDocument(
        prompt: String,
        docType: String = "report",
        language: String = "en"
    ): Result<BuiltDocumentResult> = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim().take(3500)
        if (cleanPrompt.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Describe the document, report, letter, or table to build."))
        }
        if (shouldUseDirectGemini()) {
            val apiKey = apiKeyProvider()?.trim().orEmpty()
            if (apiKey.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Save your Gemini API key in AI Setup first."))
            }
            return@withContext runCatching {
                val payload = JSONObject().apply {
                    put("systemInstruction", JSONObject().apply {
                        put("parts", JSONArray().put(JSONObject().put("text",
                            "Return ONLY valid JSON with keys: title (string), subtitle (string), metadataLine (string), sections (array of {heading, paragraphs[], bullets[]}), tables (array of {title, headers[], rows[][]}), footerNote (string). Never fabricate personal or official government land record numbers; use placeholders like [Name]."
                        )))
                    })
                    put("contents", JSONArray().put(JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", "Build a $docType in $language for: $cleanPrompt")))
                    }))
                    put("generationConfig", JSONObject().apply {
                        put("responseMimeType", "application/json")
                    })
                }
                val req = Request.Builder()
                    .url("$geminiApiBase/models/gemini-2.5-flash:generateContent")
                    .header("x-goog-api-key", apiKey)
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()
                client.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error(extractGeminiErrorMessage(body, resp.code))
                    val rawText = extractFirstCandidateText(body)
                    val docJson = JSONObject(rawText)
                    parseBuiltDocumentJson(docJson, cleanPrompt.take(80), docType, "gemini-2.5-flash")
                }
            }
        }
        val url = resolveEndpoint("/api/ai/build-document")
            ?: return@withContext Result.failure(IllegalStateException("Configure an HTTPS server URL or switch to Direct Gemini API mode."))
        runCatching {
            val payload = JSONObject().apply {
                put("prompt", cleanPrompt)
                put("docType", docType)
                put("language", language)
            }
            val req = Request.Builder().url(url).post(payload.toString().toRequestBody(jsonMediaType)).build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    error(json.optString("errorMessage", "Unable to build document (HTTP ${resp.code})."))
                }
                val d = json.getJSONObject("document")
                parseBuiltDocumentJson(d, cleanPrompt.take(80), docType, d.optString("model", "gemini-helium"))
            }
        }
    }

    private fun extractFirstCandidateText(body: String): String {
        val parts = JSONObject(body)
            .optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?: return ""
        return buildString {
            for (i in 0 until parts.length()) {
                val t = parts.optJSONObject(i)?.optString("text").orEmpty()
                if (t.isNotBlank()) append(t)
            }
        }.trim()
    }

    private fun sanitizeSvgForAndroid(raw: String, w: Int, h: Int): String? {
        val lower = raw.lowercase()
        val start = lower.indexOf("<svg")
        val end = lower.lastIndexOf("</svg>")
        if (start < 0 || end <= start) return null
        var svg = raw.substring(start, end + 6)
        // Remove dangerous tags/attributes without complex regex
        svg = svg.replace(Regex("(?is)<script\\b.*?</script\\s*>"), "")
        svg = svg.replace(Regex("(?is)<foreignObject\\b.*?</foreignObject\\s*>"), "")
        svg = svg.replace(Regex("(?i)\\s+on[a-z]+\\s*=\\s*\"[^\"]*\""), "")
        svg = svg.replace(Regex("(?i)\\s+on[a-z]+\\s*=\\s*'[^']*'"), "")
        if (!svg.contains("xmlns=", ignoreCase = true)) {
            svg = svg.replaceFirst("<svg", "<svg xmlns=\"http://www.w3.org/2000/svg\"")
        }
        if (!svg.contains("viewBox=", ignoreCase = true)) {
            svg = svg.replaceFirst("<svg", "<svg viewBox=\"0 0 $w $h\"")
        }
        return svg
    }

    private fun parseBuiltDocumentJson(
        obj: JSONObject,
        fallbackTitle: String,
        docType: String,
        model: String
    ): BuiltDocumentResult {
        val sections = mutableListOf<BuiltDocSection>()
        val sArr = obj.optJSONArray("sections") ?: JSONArray()
        for (i in 0 until sArr.length()) {
            val s = sArr.optJSONObject(i) ?: continue
            val pArr = s.optJSONArray("paragraphs") ?: JSONArray()
            val paragraphs = (0 until pArr.length()).mapNotNull { idx -> pArr.optString(idx).trim().takeIf { it.isNotEmpty() } }
            val bArr = s.optJSONArray("bullets") ?: JSONArray()
            val bullets = (0 until bArr.length()).mapNotNull { idx -> bArr.optString(idx).trim().takeIf { it.isNotEmpty() } }
            sections.add(
                BuiltDocSection(
                    heading = s.optString("heading").trim(),
                    paragraphs = paragraphs,
                    bullets = bullets
                )
            )
        }
        val tables = mutableListOf<BuiltDocTable>()
        val tArr = obj.optJSONArray("tables") ?: JSONArray()
        for (i in 0 until tArr.length()) {
            val t = tArr.optJSONObject(i) ?: continue
            val hArr = t.optJSONArray("headers") ?: JSONArray()
            val headers = (0 until hArr.length()).map { idx -> hArr.optString(idx).trim() }
            val rArr = t.optJSONArray("rows") ?: JSONArray()
            val rows = mutableListOf<List<String>>()
            for (r in 0 until rArr.length()) {
                val rowArr = rArr.optJSONArray(r) ?: continue
                rows.add((0 until rowArr.length()).map { c -> rowArr.optString(c).trim() })
            }
            if (headers.isNotEmpty() || rows.isNotEmpty()) {
                tables.add(BuiltDocTable(title = t.optString("title").trim(), headers = headers, rows = rows))
            }
        }
        return BuiltDocumentResult(
            title = obj.optString("title").trim().ifBlank { fallbackTitle },
            subtitle = obj.optString("subtitle").trim(),
            docType = docType,
            metadataLine = obj.optString("metadataLine").trim(),
            sections = sections,
            tables = tables,
            footerNote = obj.optString("footerNote").trim(),
            model = model
        )
    }

    companion object {
        private val DIRECT_TOOLS = listOf("navigate_to_screen", "fetch_jamabandi_nakal")
    }
}
