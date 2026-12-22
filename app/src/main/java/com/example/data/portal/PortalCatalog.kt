package com.example.data.portal

import com.example.data.local.RecordType

enum class ServiceCategory {
    LAND_RECORDS,
    MUTATION_COURTS,
    REGISTRATION_VALUATION,
    MAPS_TEMPLATES
}

enum class PortalSection(
    val id: String,
    val defaultUrl: String,
    val recordType: RecordType,
    val category: ServiceCategory,
    val supportsNativeFetcher: Boolean,
    val capabilityStatus: ModuleCapabilityStatus,
    val requiresCaptcha: Boolean,
    val requiresAuth: Boolean,
    val lastVerifiedAt: String?,
    val statusNote: String,
    val menuKeywords: List<String>,
    val navigationHintEn: String,
    val navigationHintHi: String
) {
    HOME(
        id = "home",
        defaultUrl = "https://jamabandi.nic.in/",
        recordType = RecordType.OTHER,
        category = ServiceCategory.LAND_RECORDS,
        supportsNativeFetcher = false,
        capabilityStatus = ModuleCapabilityStatus.BROWSER_ONLY,
        requiresCaptcha = false,
        requiresAuth = false,
        lastVerifiedAt = null,
        statusNote = "Official Haryana Land Records home portal; open in browser or WebView.",
        menuKeywords = listOf("home"),
        navigationHintEn = "Official Haryana Land Records Portal (WEB-HALRIS)",
        navigationHintHi = "आधिकारिक हरियाणा भूमि अभिलेख पोर्टल (WEB-HALRIS)"
    ),
    NAKAL(
        id = "nakal",
        defaultUrl = "https://jamabandi.nic.in/land%20records/NakalRecord.aspx",
        recordType = RecordType.NAKAL,
        category = ServiceCategory.LAND_RECORDS,
        supportsNativeFetcher = true,
        capabilityStatus = ModuleCapabilityStatus.CAPTCHA_REQUIRED,
        requiresCaptcha = true,
        requiresAuth = false,
        lastVerifiedAt = null,
        statusNote = "ASP.NET WebForms with manual CAPTCHA. Backend TCP :443 blocked from Cloud Run; use Official Web Portal or Local Import.",
        menuKeywords = listOf("nakal", "jamabandi nakal"),
        navigationHintEn = "Select District, Tehsil, Village, Year & search by Owner, Khewat or Khasra",
        navigationHintHi = "ज़िला, तहसील, गाँव, वर्ष चुनें और नाम, खेवट या खसरा से खोजें"
    ),
    NAKAL_VERIFY(
        id = "nakal_verify",
        defaultUrl = "https://jamabandi.nic.in/land%20records/NakalVerification",
        recordType = RecordType.NAKAL,
        category = ServiceCategory.LAND_RECORDS,
        supportsNativeFetcher = true,
        capabilityStatus = ModuleCapabilityStatus.CAPTCHA_REQUIRED,
        requiresCaptcha = true,
        requiresAuth = false,
        lastVerifiedAt = null,
        statusNote = "Requires manual CAPTCHA verification; not verified live from cloud backend.",
        menuKeywords = listOf("verify", "nakal verification", "check nakal"),
        navigationHintEn = "Verify issued Jamabandi Nakal authenticity using Nakal / Reference details",
        navigationHintHi = "जारी जमाबंदी नकल की प्रामाणिकता और संदर्भ संख्या जांचें"
    ),
    GIRDAWARI(
        id = "girdawari",
        defaultUrl = "https://jamabandi.nic.in/land%20records/KhasraGirdawari",
        recordType = RecordType.NAKAL,
        category = ServiceCategory.LAND_RECORDS,
        supportsNativeFetcher = true,
        capabilityStatus = ModuleCapabilityStatus.CAPTCHA_REQUIRED,
        requiresCaptcha = true,
        requiresAuth = false,
        lastVerifiedAt = null,
        statusNote = "Requires active ASP.NET session and manual CAPTCHA; not verified live from cloud backend.",
        menuKeywords = listOf("girdawari", "khasra girdawari"),
        navigationHintEn = "Inspect seasonal crop cultivation & Khasra Girdawari records",
        navigationHintHi = "फसल बुआई और खसरा गिरदावरी विवरण देखें"
    ),
    MUTATION(
        id = "mutation",
        defaultUrl = "https://jamabandi.nic.in/land%20records/MutationStatus",
        recordType = RecordType.MUTATION,
        category = ServiceCategory.MUTATION_COURTS,
        supportsNativeFetcher = true,
        capabilityStatus = ModuleCapabilityStatus.CAPTCHA_REQUIRED,
        requiresCaptcha = true,
        requiresAuth = false,
        lastVerifiedAt = null,
        statusNote = "Requires manual CAPTCHA; not verified live from cloud backend.",
        menuKeywords = listOf("mutation", "intkal"),
        navigationHintEn = "Track Mutation (Intkal) status and sanctioned revenue orders",
        navigationHintHi = "इंतकाल स्थिति और स्वीकृत राजस्व आदेश जांचें"
    ),
    COURT_CASES(
        id = "court_cases",
        defaultUrl = "https://jamabandi.nic.in/CourtCases/CourtCases",
        recordType = RecordType.OTHER,
        category = ServiceCategory.MUTATION_COURTS,
        supportsNativeFetcher = true,
        capabilityStatus = ModuleCapabilityStatus.CAPTCHA_REQUIRED,
        requiresCaptcha = true,
        requiresAuth = false,
        lastVerifiedAt = null,
        statusNote = "Requires manual CAPTCHA; not verified live from cloud backend.",
        menuKeywords = listOf("court", "revenue court", "civil court"),
        navigationHintEn = "Search Revenue Court & Civil Court land dispute case status",
        navigationHintHi = "राजस्व और सिविल कोर्ट के भूमि मामलों की स्थिति देखें"
    ),
    DEED(
        id = "deed",
        defaultUrl = "https://jamabandi.nic.in/DSNakal/ShowDeedFileNew",
        recordType = RecordType.DEED,
        category = ServiceCategory.REGISTRATION_VALUATION,
        supportsNativeFetcher = true,
        capabilityStatus = ModuleCapabilityStatus.CAPTCHA_REQUIRED,
        requiresCaptcha = true,
        requiresAuth = false,
        lastVerifiedAt = null,
        statusNote = "Requires manual CAPTCHA; not verified live from cloud backend.",
        menuKeywords = listOf("registered deed", "deed file", "view registered"),
        navigationHintEn = "Look up registered deeds by Registry No., Date, Seller/Buyer or Khasra",
        navigationHintHi = "रजिस्ट्री नंबर, तारीख, नाम या खसरा से रजिस्टर्ड डीड खोजें"
    ),
    APPOINTMENT_SLOTS(
        id = "appointment_slots",
        defaultUrl = "https://jamabandi.nic.in/HARIS/AMSAptSlotsNew",
        recordType = RecordType.DEED,
        category = ServiceCategory.REGISTRATION_VALUATION,
        supportsNativeFetcher = true,
        capabilityStatus = ModuleCapabilityStatus.CAPTCHA_REQUIRED,
        requiresCaptcha = true,
        requiresAuth = false,
        lastVerifiedAt = null,
        statusNote = "Requires active portal session; not verified live from cloud backend.",
        menuKeywords = listOf("appointment", "slot", "amsaptslots"),
        navigationHintEn = "Check real-time Deed Registration appointment slots at Sub-Tehsils",
        navigationHintHi = "तहसील में रजिस्ट्री अपॉइंटमेंट स्लॉट की उपलब्धता जांचें"
    ),
    COLLECTOR_RATES(
        id = "collector_rates",
        defaultUrl = "https://jamabandi.nic.in/land%20records/CollectorRate",
        recordType = RecordType.OTHER,
        category = ServiceCategory.REGISTRATION_VALUATION,
        supportsNativeFetcher = true,
        capabilityStatus = ModuleCapabilityStatus.NOT_TESTED,
        requiresCaptcha = false,
        requiresAuth = false,
        lastVerifiedAt = null,
        statusNote = "Not verified live from cloud backend (TCP :443 timeout).",
        menuKeywords = listOf("collector rate", "circle rate"),
        navigationHintEn = "Look up district & village minimum land Collector Rates",
        navigationHintHi = "ज़िला और गाँव के अनुसार न्यूनतम कलेक्टर रेट देखें"
    ),
    STAMP_DUTY(
        id = "stamp_duty",
        defaultUrl = "https://jamabandi.nic.in/",
        recordType = RecordType.OTHER,
        category = ServiceCategory.REGISTRATION_VALUATION,
        supportsNativeFetcher = false,
        capabilityStatus = ModuleCapabilityStatus.OFFLINE_CALCULATOR,
        requiresCaptcha = false,
        requiresAuth = false,
        lastVerifiedAt = null,
        statusNote = "Offline local calculator — estimates computed on-device using statutory Haryana slabs; not fetched from jamabandi.nic.in.",
        menuKeywords = listOf("stamp duty", "registration fee"),
        navigationHintEn = "Compute Haryana Stamp Duty & Registration Fees using Collector Rates",
        navigationHintHi = "हरियाणा स्टाम्प ड्यूटी और पंजीकरण शुल्क की गणना करें"
    ),
    MAP(
        id = "map",
        defaultUrl = "https://jamabandi.nic.in/CadastralMaps/CadastralMaps",
        recordType = RecordType.MAP,
        category = ServiceCategory.MAPS_TEMPLATES,
        supportsNativeFetcher = false,
        capabilityStatus = ModuleCapabilityStatus.BROWSER_ONLY,
        requiresCaptcha = false,
        requiresAuth = false,
        lastVerifiedAt = null,
        statusNote = "Interactive cadastral map viewer requires a full browser session.",
        menuKeywords = listOf("cadastral", "map", "naksha", "bhunaksha"),
        navigationHintEn = "Select District, Tehsil & Village to view Cadastral Map (Shajra/Naksha)",
        navigationHintHi = "गाँव का भू-नक्शा (शजरा) देखने के लिए ज़िला, तहसील और गाँव चुनें"
    ),
    DEED_TEMPLATES(
        id = "deed_templates",
        defaultUrl = "https://jamabandi.nic.in/DefaultPages/DeedTemplates",
        recordType = RecordType.DEED,
        category = ServiceCategory.MAPS_TEMPLATES,
        supportsNativeFetcher = true,
        capabilityStatus = ModuleCapabilityStatus.NOT_TESTED,
        requiresCaptcha = false,
        requiresAuth = false,
        lastVerifiedAt = null,
        statusNote = "Not verified live from cloud backend (TCP :443 timeout).",
        menuKeywords = listOf("template", "sop", "model deed", "guideline"),
        navigationHintEn = "Access Haryana deed registration templates and procedural SOPs",
        navigationHintHi = "डीड टेम्पलेट और संपत्ति पंजीकरण प्रक्रिया गाइड देखें"
    );

    val isHighestPriority: Boolean
        get() = this == NAKAL

    fun resolveUrl(discoveredMenu: List<DiscoveredMenuLink>): String {
        val scored = discoveredMenu.mapNotNull { link ->
            val titleLower = link.title.lowercase()
            val urlLower = link.url.lowercase()
            if (isErrorPageUrl(link.url) || !PortalUrlPolicy.isAllowedPortalUrl(link.url)) {
                return@mapNotNull null
            }
            if (this == NAKAL && (titleLower.contains("verif") || urlLower.contains("verif"))) {
                return@mapNotNull null
            }
            val bestKw = menuKeywords.filter { kw ->
                titleLower.contains(kw) || urlLower.contains(kw.replace(" ", ""))
            }.maxByOrNull { it.length } ?: return@mapNotNull null
            link.url to bestKw.length
        }
        return scored.maxByOrNull { it.second }?.first ?: defaultUrl
    }

    companion object {
        const val PORTAL_HOST = "jamabandi.nic.in"
        const val PORTAL_HOME_URL = "https://jamabandi.nic.in/"

        /**
         * Parses a wire/API capability status string safely.
         * Unknown or future values NEVER map to VERIFIED_LIVE.
         */
        fun parseCapabilityStatus(raw: String?): ModuleCapabilityStatus {
            return when (raw?.trim()?.lowercase()) {
                "verified_live" -> ModuleCapabilityStatus.VERIFIED_LIVE
                "offline_calculator" -> ModuleCapabilityStatus.OFFLINE_CALCULATOR
                "browser_only" -> ModuleCapabilityStatus.BROWSER_ONLY
                "authentication_required" -> ModuleCapabilityStatus.AUTHENTICATION_REQUIRED
                "captcha_required" -> ModuleCapabilityStatus.CAPTCHA_REQUIRED
                "permission_required" -> ModuleCapabilityStatus.PERMISSION_REQUIRED
                "temporarily_unavailable" -> ModuleCapabilityStatus.TEMPORARILY_UNAVAILABLE
                "unsupported" -> ModuleCapabilityStatus.UNSUPPORTED
                "not_tested" -> ModuleCapabilityStatus.NOT_TESTED
                else -> ModuleCapabilityStatus.NOT_TESTED
            }
        }

        fun isErrorPageUrl(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            val lower = url.lowercase()
            return lower.contains("/errorpage") ||
                lower.contains("/error.aspx") ||
                lower.contains("/customerror") ||
                lower.contains("aspxerrorpath=")
        }

        val catalogModules: List<PortalSection> = listOf(
            NAKAL,
            NAKAL_VERIFY,
            GIRDAWARI,
            MUTATION,
            COURT_CASES,
            DEED,
            APPOINTMENT_SLOTS,
            COLLECTOR_RATES,
            STAMP_DUTY,
            MAP,
            DEED_TEMPLATES
        )
    }
}
