package com.example.ai

import org.json.JSONObject

enum class AiPersona(val id: String, val label: String, val subtitle: String) {
    LAND_GUIDE("land_guide", "Land Guide", "Jamabandi, Nakal, Mutation & Girdawari steps"),
    SIMPLE_CITIZEN("simple_citizen", "Simple Citizen", "Plain everyday Hindi/English answers"),
    REGISTRY_ASSISTANT("registry_assistant", "Registry Assistant", "Stamp Duty & Collector Rate checklist"),
    DOC_EXPLAINER("doc_explainer", "Document Explainer", "Read & explain uploaded Nakal rows"),
    DEEP_ANALYSIS("deep_analysis", "Deep Analysis", "Detailed comparisons & formula audits"),
    HINGLISH_BILINGUAL("hinglish_bilingual", "Hinglish", "Simple mixed Hindi + English guidance")
}

enum class AiModelOption(val id: String, val label: String, val subtitle: String) {
    HELIUM("gemini-helium", "Gemini Helium", "Balanced reasoning & tool calling"),
    FLASH_LITE("gemini-3.5-flash-lite", "3.5 Flash Lite", "Fastest lightweight responses")
}

enum class ToolRiskTier(val level: Int, val label: String) {
    READ_ONLY(0, "Read-only"),
    REVERSIBLE(1, "Reversible"),
    CONFIRM_ACTION(2, "Confirm action"),
    HIGH_RISK(3, "High risk • Explicit confirm")
}

enum class AiToolCategory(val id: String, val label: String) {
    NAVIGATION("navigation", "Navigation"),
    PORTAL("portal", "Portal"),
    NAKAL("nakal", "Nakal"),
    VAULT("vault", "Vault"),
    CALCULATOR("calculator", "Calculator"),
    GUIDE("guide", "Guide"),
    PREFERENCES("preferences", "Preferences")
}

data class AiToolDefinition(
    val name: String,
    val title: String,
    val description: String,
    val category: AiToolCategory,
    val riskTier: ToolRiskTier,
    val requiresConfirmation: Boolean,
    val requiresUserAction: Boolean = false,
    val requiredArgs: List<String> = emptyList(),
    val allowedArgs: Set<String> = emptySet()
)

data class PendingToolCall(
    val callId: String,
    val name: String,
    val argumentsJson: String,
    val riskTier: ToolRiskTier,
    val requiresConfirmation: Boolean,
    val requiresUserAction: Boolean,
    val title: String,
    val pageRevision: Long = 0L
)

data class ToolExecutionResult(
    val callId: String,
    val ok: Boolean,
    val tool: String,
    val summary: String,
    val dataJson: String? = null,
    val requiresUserAction: Boolean = false,
    val errorCode: String? = null
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("callId", callId)
        put("ok", ok)
        put("tool", tool)
        put("summary", summary)
        if (!dataJson.isNullOrBlank()) {
            put("data", runCatching { JSONObject(dataJson) }.getOrNull() ?: JSONObject.NULL)
        }
        put("requiresUserAction", requiresUserAction)
        put("errorCode", errorCode ?: JSONObject.NULL)
    }
}

data class AiAttachmentMeta(
    val id: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Int,
    val base64Data: String
)

data class AiMemoryNote(
    val id: String,
    val category: String,
    val text: String,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val toolResults: List<ToolExecutionResult> = emptyList(),
    val pendingToolCalls: List<PendingToolCall> = emptyList(),
    val errorCode: String? = null,
    val provenanceNote: String? = null
)

data class AiChatSession(
    val id: String,
    val title: String,
    val persona: AiPersona,
    val messages: List<AiChatMessage> = emptyList()
)

data class AiStatusInfo(
    val available: Boolean,
    val keyConfigured: Boolean,
    val authRequired: Boolean,
    val model: String,
    val toolCount: Int,
    val note: String
)

data class AiChatReply(
    val ok: Boolean,
    val model: String? = null,
    val reply: String? = null,
    val pendingToolCalls: List<PendingToolCall> = emptyList(),
    val turnStateToken: String? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null
)

data class NakalShareResult(
    val valid: Boolean,
    val error: String? = null,
    val shareFractionText: String = "",
    val sharePercent: Double = 0.0,
    val shareAreaValue: Double = 0.0,
    val areaUnit: String = "",
    val shareSqMeters: Double = 0.0,
    val shareSqYards: Double = 0.0,
    val shareKanal: Double = 0.0,
    val shareMarla: Double = 0.0,
    val formula: String = "",
    val warnings: List<String> = emptyList()
)
