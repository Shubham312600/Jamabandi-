package com.example.ai

import org.json.JSONObject

/**
 * Finite allowlisted registry of all 35 Jamabandi AI tools matching src/server/aiTools.ts.
 * Never permits arbitrary SQL, shell, reflection, URL fetches, or CAPTCHA bypass.
 */
object JamabandiToolRegistry {
    val allTools: List<AiToolDefinition> = listOf(
        // Tier 0: Read-only
        AiToolDefinition("get_app_state", "Read App State", "Read current screen, language, theme, and safe session status.", AiToolCategory.NAVIGATION, ToolRiskTier.READ_ONLY, false),
        AiToolDefinition("get_service_capabilities", "Check Service Capability", "Return live/CAPTCHA/offline capability for a Jamabandi module.", AiToolCategory.PORTAL, ToolRiskTier.READ_ONLY, false, requiredArgs = listOf("moduleId"), allowedArgs = setOf("moduleId")),
        AiToolDefinition("get_current_portal_form", "Read Current Form", "Read sanitized dropdown fields and options (no cookies/CAPTCHA).", AiToolCategory.PORTAL, ToolRiskTier.READ_ONLY, false),
        AiToolDefinition("get_nakal_fetch_status", "Check Nakal Fetch Status", "Report live/cached/CAPTCHA/unavailable status for Nakal retrieval.", AiToolCategory.NAKAL, ToolRiskTier.READ_ONLY, false),
        AiToolDefinition("get_vault_records", "Search Vault Metadata", "Search saved local Vault metadata.", AiToolCategory.VAULT, ToolRiskTier.READ_ONLY, false, allowedArgs = setOf("query", "includeTrashed")),
        AiToolDefinition("calculate_land_area", "Calculate Plot Area", "Compute rectangular plot area into Haryana units.", AiToolCategory.CALCULATOR, ToolRiskTier.READ_ONLY, false, requiredArgs = listOf("length", "width", "linearUnit"), allowedArgs = setOf("length", "width", "linearUnit", "bighaBasis")),
        AiToolDefinition("estimate_stamp_duty", "Estimate Stamp Duty", "Run deterministic Haryana reference Stamp Duty estimate.", AiToolCategory.CALCULATOR, ToolRiskTier.READ_ONLY, false, requiredArgs = listOf("locality", "category"), allowedArgs = setOf("propertyValue", "areaSqYd", "collectorRate", "locality", "category", "customDutyRate")),
        AiToolDefinition("convert_land_units", "Convert Land Units", "Convert area across Acre, Kanal, Marla, Sq Yd, Sq Ft, Sq M, Hectare, Bigha.", AiToolCategory.CALCULATOR, ToolRiskTier.READ_ONLY, false, requiredArgs = listOf("value", "fromUnit"), allowedArgs = setOf("value", "fromUnit", "bighaBasis")),
        AiToolDefinition("calculate_recorded_share", "Calculate Share Area", "Compute area for a recorded share fraction (e.g. 3/1581).", AiToolCategory.NAKAL, ToolRiskTier.READ_ONLY, false, requiredArgs = listOf("totalArea", "areaUnit", "shareFraction"), allowedArgs = setOf("totalArea", "areaUnit", "shareFraction", "bighaBasis")),
        AiToolDefinition("calculate_nakal_area_totals", "Sum Nakal Area Rows", "Sum compatible Nakal area rows and flag skipped rows.", AiToolCategory.NAKAL, ToolRiskTier.READ_ONLY, false, requiredArgs = listOf("rows"), allowedArgs = setOf("rows", "targetUnit")),
        AiToolDefinition("explain_current_screen", "Explain Current Screen", "Explain the currently open Jamabandi screen.", AiToolCategory.GUIDE, ToolRiskTier.READ_ONLY, false),
        AiToolDefinition("get_guide_topic", "Look Up Revenue Glossary", "Look up Khewat, Khatauni, Khasra, Mutation, Girdawari, Jamabandi.", AiToolCategory.GUIDE, ToolRiskTier.READ_ONLY, false, requiredArgs = listOf("topic"), allowedArgs = setOf("topic")),
        AiToolDefinition("get_ai_preferences", "Read AI Preferences", "Read active persona, memory count, and language.", AiToolCategory.PREFERENCES, ToolRiskTier.READ_ONLY, false),
        AiToolDefinition("analyze_girdawari", "Explain Girdawari Entry", "Explain a quoted Girdawari/cultivation entry.", AiToolCategory.NAKAL, ToolRiskTier.READ_ONLY, false, requiredArgs = listOf("entryText"), allowedArgs = setOf("entryText")),
        AiToolDefinition("explain_mutation_entry", "Explain Mutation Entry", "Explain a quoted mutation/intkal remark.", AiToolCategory.NAKAL, ToolRiskTier.READ_ONLY, false, requiredArgs = listOf("entryText"), allowedArgs = setOf("entryText")),
        AiToolDefinition("answer_nakal_question", "Answer About Selected Nakal", "Ground an answer in the selected Nakal record.", AiToolCategory.NAKAL, ToolRiskTier.READ_ONLY, false, requiredArgs = listOf("question"), allowedArgs = setOf("question")),

        // Tier 1: Reversible UI actions
        AiToolDefinition("navigate_to_screen", "Navigate App Screen", "Switch to a known Jamabandi screen.", AiToolCategory.NAVIGATION, ToolRiskTier.REVERSIBLE, false, requiredArgs = listOf("screen"), allowedArgs = setOf("screen")),
        AiToolDefinition("open_land_record_service", "Open Portal Service", "Open an allowlisted Jamabandi service module.", AiToolCategory.NAVIGATION, ToolRiskTier.REVERSIBLE, false, requiredArgs = listOf("moduleId"), allowedArgs = setOf("moduleId", "destination")),
        AiToolDefinition("open_vault_record", "Open Saved Record", "Select a saved Vault record by ID.", AiToolCategory.VAULT, ToolRiskTier.REVERSIBLE, false, requiredArgs = listOf("recordId"), allowedArgs = setOf("recordId")),
        AiToolDefinition("open_retrieved_nakal", "Open Retrieved Nakal", "Open the retrieved Nakal result view.", AiToolCategory.NAKAL, ToolRiskTier.REVERSIBLE, false),
        AiToolDefinition("prepare_portal_lookup", "Prepare Lookup Form", "Open target module without submitting.", AiToolCategory.PORTAL, ToolRiskTier.REVERSIBLE, false, requiredArgs = listOf("moduleId"), allowedArgs = setOf("moduleId")),
        AiToolDefinition("prepare_nakal_search", "Prepare Nakal Search", "Validate and preview Nakal criteria without submitting.", AiToolCategory.NAKAL, ToolRiskTier.REVERSIBLE, false, allowedArgs = setOf("district", "tehsil", "village", "jamabandiYear", "searchBy", "searchValue")),
        AiToolDefinition("select_portal_option", "Select Dropdown Option", "Select an existing dropdown option on the current form.", AiToolCategory.PORTAL, ToolRiskTier.REVERSIBLE, false, requiredArgs = listOf("fieldName", "optionValue"), allowedArgs = setOf("fieldName", "optionValue")),
        AiToolDefinition("request_captcha_from_user", "Request User CAPTCHA", "Ask the user to enter live CAPTCHA manually.", AiToolCategory.PORTAL, ToolRiskTier.REVERSIBLE, false, requiresUserAction = true, allowedArgs = setOf("reason")),
        AiToolDefinition("set_app_language", "Change App Language", "Switch between English (en) and Hindi (hi).", AiToolCategory.PREFERENCES, ToolRiskTier.REVERSIBLE, false, requiredArgs = listOf("language"), allowedArgs = setOf("language")),
        AiToolDefinition("set_theme", "Change App Theme", "Switch between light and dark theme.", AiToolCategory.PREFERENCES, ToolRiskTier.REVERSIBLE, false, requiredArgs = listOf("theme"), allowedArgs = setOf("theme")),

        // Tier 2: Confirm action
        AiToolDefinition("run_portal_diagnostics", "Run Portal Diagnostics", "Run reachability diagnostics against an allowlisted module.", AiToolCategory.PORTAL, ToolRiskTier.CONFIRM_ACTION, true, requiredArgs = listOf("moduleId"), allowedArgs = setOf("moduleId")),
        AiToolDefinition("refresh_portal_page", "Refresh Portal Page", "Reload active Smart Fetch module from jamabandi.nic.in.", AiToolCategory.PORTAL, ToolRiskTier.CONFIRM_ACTION, true, allowedArgs = setOf("moduleId")),
        AiToolDefinition("save_current_result_to_vault", "Save Result PDF to Vault", "Export current result table as PDF into Jamabandi folder/Vault.", AiToolCategory.VAULT, ToolRiskTier.CONFIRM_ACTION, true, allowedArgs = setOf("title")),
        AiToolDefinition("update_vault_record", "Update Vault Record", "Rename, favorite, or move an existing Vault record.", AiToolCategory.VAULT, ToolRiskTier.CONFIRM_ACTION, true, requiredArgs = listOf("recordId"), allowedArgs = setOf("recordId", "newTitle", "folder", "toggleFavorite")),
        AiToolDefinition("compare_jamabandi_records", "Compare Two Records", "Compare two selected Vault records and flag differences.", AiToolCategory.NAKAL, ToolRiskTier.CONFIRM_ACTION, true, requiredArgs = listOf("recordAId", "recordBId"), allowedArgs = setOf("recordAId", "recordBId")),
        AiToolDefinition("update_ai_preferences", "Update AI Preferences", "Change assistant persona.", AiToolCategory.PREFERENCES, ToolRiskTier.CONFIRM_ACTION, true, allowedArgs = setOf("persona")),

        // Tier 3: High risk explicit confirmation
        AiToolDefinition("resync_portal_session", "Reset & Resync Session", "Clear isolated portal cookies/tokens and start fresh.", AiToolCategory.PORTAL, ToolRiskTier.HIGH_RISK, true, requiresUserAction = true),
        AiToolDefinition("submit_portal_lookup", "Submit Portal Lookup", "Hand off prepared lookup for final confirmation and CAPTCHA.", AiToolCategory.PORTAL, ToolRiskTier.HIGH_RISK, true, requiresUserAction = true, allowedArgs = setOf("summary")),
        AiToolDefinition("fetch_jamabandi_nakal", "Fetch Official Nakal", "Open official Nakal lookup for explicit confirmation and CAPTCHA.", AiToolCategory.NAKAL, ToolRiskTier.HIGH_RISK, true, requiresUserAction = true, allowedArgs = setOf("district", "tehsil", "village", "jamabandiYear", "searchKey")),
        AiToolDefinition("trash_vault_record", "Move Record to Trash", "Move a Vault record to Trash (recoverable).", AiToolCategory.VAULT, ToolRiskTier.HIGH_RISK, true, requiredArgs = listOf("recordId"), allowedArgs = setOf("recordId")),
        AiToolDefinition("restore_vault_record", "Restore Trashed Record", "Restore a trashed Vault record.", AiToolCategory.VAULT, ToolRiskTier.HIGH_RISK, true, requiredArgs = listOf("recordId"), allowedArgs = setOf("recordId"))
    )

    private val toolMap = allTools.associateBy { it.name }

    fun find(name: String): AiToolDefinition? = toolMap[name]

    fun validate(name: String, argumentsJson: String): Pair<AiToolDefinition?, String?> {
        val def = toolMap[name] ?: return null to "Tool \"$name\" is not allowlisted."
        val json = runCatching { JSONObject(argumentsJson.ifBlank { "{}" }) }.getOrNull()
            ?: return def to "Malformed arguments JSON for $name."
        for (req in def.requiredArgs) {
            if (!json.has(req) || json.optString(req).isBlank()) {
                return def to "Missing required argument \"$req\" for $name."
            }
        }
        return def to null
    }
}
