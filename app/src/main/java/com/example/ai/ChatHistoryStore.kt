package com.example.ai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class PersistedChatSession(
    val id: String,
    val title: String,
    val updatedAtMillis: Long,
    val messages: List<AiChatMessage>
)

/**
 * Persistent on-device chat history store backed by private SharedPreferences.
 * Ensures Jamabandi AI conversations survive tab switches, app restarts, and updates.
 */
class ChatHistoryStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSessions(): List<PersistedChatSession> {
        val raw = prefs.getString(KEY_SESSIONS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            val result = mutableListOf<PersistedChatSession>()
            val seenSessionIds = mutableSetOf<String>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                var id = obj.optString("id").trim()
                if (id.isEmpty()) continue
                if (!seenSessionIds.add(id)) {
                    id = "${id}_$i"
                    seenSessionIds.add(id)
                }
                val title = obj.optString("title").ifBlank { "Land Record Chat" }
                val updatedAt = obj.optLong("updatedAtMillis", System.currentTimeMillis())
                val msgArr = obj.optJSONArray("messages") ?: JSONArray()
                val msgs = mutableListOf<AiChatMessage>()
                val seenMsgIds = mutableSetOf<String>()
                for (j in 0 until msgArr.length()) {
                    val m = msgArr.optJSONObject(j) ?: continue
                    var msgId = m.optString("id").ifBlank { "m_${i}_$j" }
                    if (!seenMsgIds.add(msgId)) {
                        msgId = "${msgId}_$j"
                        seenMsgIds.add(msgId)
                    }
                    val isUser = m.optBoolean("isUser", false)
                    val text = m.optString("text")
                    val createdAt = m.optLong("createdAtMillis", updatedAt)
                    val errorCode = m.optString("errorCode").takeIf { it.isNotBlank() && it != "null" }
                    val provenanceNote = m.optString("provenanceNote").takeIf { it.isNotBlank() && it != "null" }
                    val toolResults = decodeToolResults(m.optJSONArray("toolResults"))
                    val pendingCalls = decodePendingCalls(m.optJSONArray("pendingToolCalls"))
                    msgs.add(
                        AiChatMessage(
                            id = msgId,
                            isUser = isUser,
                            text = text,
                            createdAtMillis = createdAt,
                            toolResults = toolResults,
                            pendingToolCalls = pendingCalls,
                            errorCode = errorCode,
                            provenanceNote = provenanceNote
                        )
                    )
                }
                if (msgs.isNotEmpty()) {
                    result.add(
                        PersistedChatSession(
                            id = id,
                            title = title,
                            updatedAtMillis = updatedAt,
                            messages = msgs
                        )
                    )
                }
            }
            result.sortedByDescending { it.updatedAtMillis }.take(MAX_SESSIONS)
        }.getOrDefault(emptyList())
    }

    fun saveSessions(sessions: List<PersistedChatSession>) {
        runCatching {
            val trimmed = sessions
                .filter { it.messages.isNotEmpty() }
                .sortedByDescending { it.updatedAtMillis }
                .take(MAX_SESSIONS)
            val root = JSONArray()
            trimmed.forEach { sess ->
                val msgArr = JSONArray()
                sess.messages.takeLast(MAX_MESSAGES_PER_SESSION).forEach { msg ->
                    msgArr.put(
                        JSONObject().apply {
                            put("id", msg.id)
                            put("isUser", msg.isUser)
                            put("text", msg.text)
                            put("createdAtMillis", msg.createdAtMillis)
                            if (msg.errorCode != null) put("errorCode", msg.errorCode)
                            if (msg.provenanceNote != null) put("provenanceNote", msg.provenanceNote)
                            if (msg.toolResults.isNotEmpty()) {
                                val trArr = JSONArray()
                                msg.toolResults.forEach { tr ->
                                    trArr.put(
                                        JSONObject().apply {
                                            put("callId", tr.callId)
                                            put("ok", tr.ok)
                                            put("tool", tr.tool)
                                            put("summary", tr.summary)
                                            if (!tr.dataJson.isNullOrBlank()) put("dataJson", tr.dataJson)
                                            put("requiresUserAction", tr.requiresUserAction)
                                            if (tr.errorCode != null) put("errorCode", tr.errorCode)
                                        }
                                    )
                                }
                                put("toolResults", trArr)
                            }
                            if (msg.pendingToolCalls.isNotEmpty()) {
                                val pcArr = JSONArray()
                                msg.pendingToolCalls.forEach { call ->
                                    pcArr.put(
                                        JSONObject().apply {
                                            put("callId", call.callId)
                                            put("name", call.name)
                                            put("argumentsJson", call.argumentsJson)
                                            put("riskTier", call.riskTier.name)
                                            put("requiresConfirmation", call.requiresConfirmation)
                                            put("requiresUserAction", call.requiresUserAction)
                                            put("title", call.title)
                                            put("pageRevision", call.pageRevision)
                                        }
                                    )
                                }
                                put("pendingToolCalls", pcArr)
                            }
                        }
                    )
                }
                root.put(
                    JSONObject().apply {
                        put("id", sess.id)
                        put("title", sess.title.take(80))
                        put("updatedAtMillis", sess.updatedAtMillis)
                        put("messages", msgArr)
                    }
                )
            }
            prefs.edit().putString(KEY_SESSIONS, root.toString()).apply()
        }
    }

    fun clearAll() {
        runCatching { prefs.edit().remove(KEY_SESSIONS).apply() }
    }

    private fun decodeToolResults(arr: JSONArray?): List<ToolExecutionResult> {
        if (arr == null) return emptyList()
        val list = mutableListOf<ToolExecutionResult>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                ToolExecutionResult(
                    callId = o.optString("callId"),
                    ok = o.optBoolean("ok", false),
                    tool = o.optString("tool"),
                    summary = o.optString("summary"),
                    dataJson = o.optString("dataJson").takeIf { it.isNotBlank() && it != "null" },
                    requiresUserAction = o.optBoolean("requiresUserAction", false),
                    errorCode = o.optString("errorCode").takeIf { it.isNotBlank() && it != "null" }
                )
            )
        }
        return list
    }

    private fun decodePendingCalls(arr: JSONArray?): List<PendingToolCall> {
        if (arr == null) return emptyList()
        val list = mutableListOf<PendingToolCall>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val tierName = o.optString("riskTier")
            val tier = ToolRiskTier.values().firstOrNull { it.name == tierName } ?: ToolRiskTier.CONFIRM_ACTION
            list.add(
                PendingToolCall(
                    callId = o.optString("callId"),
                    name = o.optString("name"),
                    argumentsJson = o.optString("argumentsJson", "{}"),
                    riskTier = tier,
                    requiresConfirmation = o.optBoolean("requiresConfirmation", true),
                    requiresUserAction = o.optBoolean("requiresUserAction", false),
                    title = o.optString("title"),
                    pageRevision = o.optLong("pageRevision", 0L)
                )
            )
        }
        return list
    }

    companion object {
        private const val PREFS_NAME = "jamabandi_chat_history_v1"
        private const val KEY_SESSIONS = "sessions_json"
        private const val MAX_SESSIONS = 30
        private const val MAX_MESSAGES_PER_SESSION = 80
    }
}
