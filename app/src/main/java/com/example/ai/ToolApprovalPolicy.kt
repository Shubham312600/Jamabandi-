package com.example.ai

/**
 * Enforces Tier 0-3 approval policy on Android mirroring the Web/server policy.
 * CAPTCHA entry and official submission always require explicit manual user action.
 */
object ToolApprovalPolicy {
    fun requiresApproval(tool: AiToolDefinition): Boolean =
        tool.requiresConfirmation || tool.riskTier.level >= ToolRiskTier.CONFIRM_ACTION.level

    fun canAutoExecute(tool: AiToolDefinition): Boolean =
        !requiresApproval(tool) && !tool.requiresUserAction && tool.riskTier.level <= ToolRiskTier.REVERSIBLE.level

    fun isCaptchaTool(toolName: String): Boolean =
        toolName == "request_captcha_from_user" ||
            toolName == "submit_portal_lookup" ||
            toolName == "fetch_jamabandi_nakal"

    fun riskBadgeText(tier: ToolRiskTier): String = "T${tier.level} • ${tier.label}"
}
