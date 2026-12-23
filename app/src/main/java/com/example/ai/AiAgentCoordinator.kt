package com.example.ai

import org.json.JSONObject

/**
 * Coordinates safe Android tool execution with allowlist validation,
 * single-use callId deduplication, stale-page revision checks, and approval queueing.
 */
class AiAgentCoordinator(
    private val currentPageRevisionProvider: () -> Long,
    private val executor: (toolName: String, args: JSONObject, callId: String) -> ToolExecutionResult
) {
    private val executedCallIds = mutableSetOf<String>()

    fun executeApprovedCall(call: PendingToolCall): ToolExecutionResult {
        if (!executedCallIds.add(call.callId)) {
            return ToolExecutionResult(
                callId = call.callId,
                ok = false,
                tool = call.name,
                summary = "Skipped duplicate tool call (${call.callId}).",
                errorCode = "REPLAYED_CALL_ID"
            )
        }
        val (def, validationError) = JamabandiToolRegistry.validate(call.name, call.argumentsJson)
        if (def == null || validationError != null) {
            return ToolExecutionResult(
                callId = call.callId,
                ok = false,
                tool = call.name,
                summary = validationError ?: "Tool rejected by allowlist.",
                errorCode = "TOOL_NOT_ALLOWED"
            )
        }
        val liveRevision = currentPageRevisionProvider()
        if (call.name == "select_portal_option" && call.pageRevision > 0L && call.pageRevision != liveRevision) {
            return ToolExecutionResult(
                callId = call.callId,
                ok = false,
                tool = call.name,
                summary = "Smart Fetch form changed since this suggestion was created. Please refresh and retry.",
                errorCode = "STALE_PAGE_REVISION"
            )
        }
        val args = runCatching { JSONObject(call.argumentsJson.ifBlank { "{}" }) }.getOrDefault(JSONObject())
        return runCatching {
            executor(def.name, args, call.callId)
        }.getOrElse { err ->
            ToolExecutionResult(
                callId = call.callId,
                ok = false,
                tool = def.name,
                summary = err.message ?: "Tool execution failed.",
                errorCode = "TOOL_ERROR"
            )
        }
    }

    fun resetSession() {
        executedCallIds.clear()
    }
}
