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
 * HTTPS-only client calling the companion backend AI API endpoints.
 * NEVER embeds GEMINI_API_KEY in the Android APK.
 */
class AiRepository(
    private val baseUrlProvider: () -> String,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(95, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun resolveEndpoint(path: String): String? {
        val rawBase = baseUrlProvider().trim().trimEnd('/')
        if (rawBase.isBlank()) return null
        if (!rawBase.startsWith("https://")) return null
        return "$rawBase$path"
    }

    suspend fun fetchStatus(): Result<AiStatusInfo> = withContext(Dispatchers.IO) {
        val url = resolveEndpoint("/api/ai/status")
            ?: return@withContext Result.failure(IllegalStateException("Configure an HTTPS companion backend URL to enable server-side AI."))
        runCatching {
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                AiStatusInfo(
                    available = json.optBoolean("available", false),
                    keyConfigured = json.optBoolean("keyConfigured", false),
                    authRequired = json.optBoolean("authRequired", false),
                    model = json.optString("model", "gemini-helium"),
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
        model: AiModelOption = AiModelOption.HELIUM
    ): AiChatReply {
        val url = resolveEndpoint("/api/ai/chat")
            ?: return AiChatReply(
                ok = false,
                errorCode = "AI_BACKEND_UNCONFIGURED",
                errorMessage = "Server AI endpoint is not configured for this build. Use offline Calculators, Glossary, and Smart Fetch directly."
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
                    parseChatReply(resp.body?.string().orEmpty(), resp.code)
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
        model: AiModelOption = AiModelOption.HELIUM
    ): AiChatReply {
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
                    parseChatReply(resp.body?.string().orEmpty(), resp.code)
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

    private fun parseChatReply(body: String, httpCode: Int = 200): AiChatReply {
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
            model = json.optString("model", "gemini-helium"),
            reply = json.optString("reply", ""),
            pendingToolCalls = pendingList,
            turnStateToken = json.optString("turnStateToken").takeIf { it.isNotBlank() }
        )
    }
}
