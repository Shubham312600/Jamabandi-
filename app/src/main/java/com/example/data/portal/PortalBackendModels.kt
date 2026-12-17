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
    val triggersPostBack: Boolean
)

data class FormRadioOption(
    val value: String,
    val label: String,
    val checked: Boolean,
    val triggersPostBack: Boolean,
    val postBackTarget: String = ""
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
    val url: String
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
    val tables: List<ParsedResultTable>,
    val actionLinks: List<ParsedActionLink>,
    val serverNotice: String?
)

data class CaptchaTokenState(
    val token: String = "",
    val refreshCount: Int = 0,
    val lastRefreshedAtMillis: Long = 0L,
    val hasActiveSessionCookie: Boolean = false
)
