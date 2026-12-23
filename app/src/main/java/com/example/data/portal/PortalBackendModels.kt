package com.example.data.portal

data class DiscoveredMenuLink(
    val title: String,
    val url: String,
    val groupHint: String = ""
)

data class SelectOption(
    val value: String,
    val label: String,
    val selected: Boolean
)

data class FormSelectField(
    val name: String,
    val id: String,
    val label: String,
    val options: List<SelectOption>,
    val selectedValue: String,
    val triggersPostBack: Boolean,
    val postBackTarget: String = "",
    val postBackArgument: String = ""
)

data class FormRadioOption(
    val value: String,
    val label: String,
    val checked: Boolean,
    val triggersPostBack: Boolean,
    val postBackTarget: String = "",
    val postBackArgument: String = ""
)

data class FormRadioGroup(
    val name: String,
    val label: String,
    val options: List<FormRadioOption>,
    val selectedValue: String
)

data class FormTextField(
    val name: String,
    val id: String,
    val label: String,
    val value: String,
    val placeholder: String,
    val isCaptchaField: Boolean
)

data class FormSubmitButton(
    val name: String,
    val value: String,
    val label: String,
    val isPostBackLink: Boolean = false,
    val postBackTarget: String = "",
    val postBackArgument: String = ""
)

data class ParsedActionLink(
    val label: String,
    val url: String,
    val isPostBack: Boolean = false,
    val postBackTarget: String = "",
    val postBackArgument: String = "",
    val isSubmitInput: Boolean = false,
    val submitValue: String = ""
)

data class ParsedResultTable(
    val title: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val rowLinks: List<ParsedActionLink> = emptyList()
)

data class NativePortalPage(
    val currentUrl: String,
    val formActionUrl: String,
    val pageTitle: String,
    val hiddenFields: Map<String, String>,
    val selectFields: List<FormSelectField>,
    val radioGroups: List<FormRadioGroup>,
    val textFields: List<FormTextField>,
    val submitButtons: List<FormSubmitButton>,
    val captchaImageBytes: ByteArray?,
    val captchaImageUrl: String?,
    val captchaTextPrompt: String? = null,
    val captchaRefreshTarget: String? = null,
    val captchaRefreshArgument: String = "",
    val captchaRefreshToken: String = "",
    val fetchDurationMs: Long = 0L,
    val cachedDropdownCount: Int = 0,
    val oldestCachedAtMillis: Long? = null,
    val tables: List<ParsedResultTable>,
    val actionLinks: List<ParsedActionLink>,
    val serverNotice: String?,
    val rawHtml: String = ""
)

enum class CaptchaState {
    NOT_REQUESTED,
    CHALLENGE_AVAILABLE,
    USER_INPUT_REQUIRED,
    SUBMITTED,
    ACCEPTED,
    REJECTED,
    EXPIRED,
    UNKNOWN
}

enum class ModuleCapabilityStatus {
    VERIFIED_LIVE,
    OFFLINE_CALCULATOR,
    BROWSER_ONLY,
    AUTHENTICATION_REQUIRED,
    CAPTCHA_REQUIRED,
    PERMISSION_REQUIRED,
    TEMPORARILY_UNAVAILABLE,
    UNSUPPORTED,
    NOT_TESTED
}

data class CaptchaTokenState(
    val captchaState: CaptchaState = CaptchaState.NOT_REQUESTED,
    val challengePresent: Boolean = false,
    val refreshCount: Int = 0,
    val lastRefreshedAtMillis: Long = 0L,
    val hasActiveSessionCookie: Boolean = false
)

enum class PortalErrorCode {
    DNS_FAILURE,
    TCP_CONNECTION_FAILED,
    TLS_HANDSHAKE_FAILED,
    CONNECTION_RESET,
    REQUEST_TIMEOUT,
    HTTP_ACCESS_DENIED,
    HTTP_RATE_LIMITED,
    HTTP_SERVER_ERROR,
    REDIRECT_REJECTED,
    UNSAFE_DESTINATION,
    SUBMISSION_UNCERTAIN,
    SESSION_EXPIRED,
    CAPTCHA_REQUIRED,
    CAPTCHA_REJECTED,
    INVALID_PORTAL_RESPONSE,
    UNSUPPORTED_PORTAL_RESPONSE,
    PORTAL_MAINTENANCE,
    UNKNOWN_NETWORK_ERROR
}

enum class FetchMode {
    OFFICIAL_PORTAL,
    BROWSER_ASSISTED,
    BACKEND_INTEGRATION
}

enum class SessionStatus {
    NONE,
    ACTIVE,
    EXPIRED,
    CAPTCHA_REQUIRED,
    UNREACHABLE
}

enum class DiagnosticStageName {
    DNS,
    TCP,
    TLS,
    HTTPS,
    REDIRECT,
    CONTENT
}

data class DiagnosticStageResult(
    val stage: DiagnosticStageName,
    val ok: Boolean,
    val durationMs: Long,
    val detail: String,
    val errorCode: PortalErrorCode? = null
)

data class PortalDiagnosticsReport(
    val targetUrl: String,
    val host: String,
    val checkedAtMillis: Long,
    val overallOk: Boolean,
    val totalDurationMs: Long,
    val finalUrl: String? = null,
    val httpStatus: Int? = null,
    val contentType: String? = null,
    val redirectCount: Int = 0,
    val resolvedIps: List<String> = emptyList(),
    val primaryErrorCode: PortalErrorCode? = null,
    val failingStage: DiagnosticStageName? = null,
    val summary: String,
    val stages: List<DiagnosticStageResult>
)

data class ImportedDocumentResult(
    val fileName: String,
    val fileType: String,
    val fileSizeBytes: Long,
    val title: String,
    val tables: List<ParsedResultTable>,
    val textPreview: String,
    val warnings: List<String>
)

