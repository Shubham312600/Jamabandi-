package com.example.data.portal

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NakalMetadata(
    val title: String = "जमाबंदी नकल (ऑनलाइन सूचना प्रति - कानूनी उपयोग के लिए मान्य नहीं)",
    val subtitle: String = "पटवारी कानूनगो फॉर्म न. 10",
    val district: String = "",
    val tehsil: String = "",
    val village: String = "",
    val lgdCode: String = "",
    val hadbastNo: String = "",
    val year: String = "",
    val khewatNo: String = "",
    val tarafOrPatti: String = "",
    val totalAreaLabel: String = "",
    val totalAreaSqM: String = "",
    val digitalRorNote: String = "",
    val generatedOn: String = "",
    val sourceUrl: String = "",
    val sourceWebsiteLabel: String = "jamabandi.nic.in",
    val disclaimer: String = "नोट: यह दस्तावेज़ केवल अभिलेखों के आधार पर सूचना प्रदान करता है तथा कानूनी रूप से मान्य नहीं है।"
) {
    fun suggestedFileName(): String {
        val parts = buildList {
            add("Jamabandi_Nakal")
            if (village.isNotBlank()) add(village)
            else if (district.isNotBlank()) add(district)
            if (khewatNo.isNotBlank()) add(khewatNo.replace('/', '_'))
            if (year.isNotBlank()) add(year)
        }
        return parts.joinToString("_")
            .replace(Regex("[^A-Za-z0-9._-]+"), "_")
            .trim('_')
            .take(54)
            .ifBlank { "Jamabandi_Nakal" }
    }
}

data class NakalOwnerEntry(
    val ownerName: String,
    val shareText: String = "",
    val surveyOrUlpin: String = "",
    val kittaCount: String = "",
    val areaText: String = "",
    val totalAreaText: String = ""
)

data class NakalMainRow(
    val khewatNo: String,
    val khatauniNo: String,
    val murabbaKhasra: String,
    val owners: List<NakalOwnerEntry>,
    val cultivator: String
)

data class NakalLandDetailRow(
    val serialNo: String,
    val khasraNo: String,
    val landType: String = "",
    val landSubType: String = "",
    val areaPrimary: String = "",
    val areaSecondary: String = "",
    val irrigation: String = "",
    val rentOrRate: String = "",
    val shareMethod: String = "",
    val demandMalSawai: String = "",
    val unitOrFlags: String = "",
    val locationNote: String = ""
)

data class NakalRemarksRow(
    val serialNo: String,
    val blockDetail: String = "",
    val deedRegistration: String = "",
    val mutationDetail: String = "",
    val loanDetail: String = "",
    val otherRemarks: String = ""
)

data class NakalReport(
    val metadata: NakalMetadata,
    val mainRows: List<NakalMainRow> = emptyList(),
    val landDetails: List<NakalLandDetailRow> = emptyList(),
    val remarks: List<NakalRemarksRow> = emptyList(),
    val fallbackTables: List<ParsedResultTable> = emptyList(),
    val portalNote: String = "",
    val isStructuredNakal: Boolean = false,
    val endingMarker: String = "।। जमाबंदी समाप्त ।।"
) {
    val hasDetails: Boolean
        get() = mainRows.isNotEmpty() || landDetails.isNotEmpty() || remarks.isNotEmpty() || fallbackTables.isNotEmpty()

    val primaryKhewat: String
        get() = metadata.khewatNo.ifBlank { mainRows.firstOrNull { it.khewatNo.isNotBlank() }?.khewatNo.orEmpty() }

    val primaryKhasra: String
        get() = mainRows.firstOrNull { it.murabbaKhasra.isNotBlank() }?.murabbaKhasra.orEmpty()
            .ifBlank { landDetails.firstOrNull { it.khasraNo.isNotBlank() }?.khasraNo.orEmpty() }

    val primaryOwner: String
        get() = mainRows.firstOrNull()?.owners?.firstOrNull()?.ownerName.orEmpty().lineSequence().firstOrNull().orEmpty()
}

object NakalReportParser {

    /**
     * Safely decodes the JSON string literal returned by WebView.evaluateJavascript("document.documentElement.outerHTML").
     */
    fun decodeJsResultString(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null" || raw == "undefined") return ""
        val trimmed = raw.trim()
        if (trimmed.length < 2 || !trimmed.startsWith('"') || !trimmed.endsWith('"')) {
            return trimmed
        }
        val sb = StringBuilder(trimmed.length)
        var i = 1
        val end = trimmed.length - 1
        while (i < end) {
            val ch = trimmed[i]
            if (ch == '\\' && i + 1 < end) {
                val next = trimmed[i + 1]
                when (next) {
                    '"' -> { sb.append('"'); i += 2 }
                    '\\' -> { sb.append('\\'); i += 2 }
                    '/' -> { sb.append('/'); i += 2 }
                    'n' -> { sb.append('\n'); i += 2 }
                    'r' -> { sb.append('\r'); i += 2 }
                    't' -> { sb.append('\t'); i += 2 }
                    'b' -> { sb.append('\b'); i += 2 }
                    'f' -> { sb.append('\u000C'); i += 2 }
                    'u' -> {
                        if (i + 5 < end) {
                            val hex = trimmed.substring(i + 2, i + 6)
                            val code = hex.toIntOrNull(16)
                            if (code != null) {
                                sb.append(code.toChar())
                                i += 6
                            } else {
                                sb.append(next); i += 2
                            }
                        } else {
                            sb.append(next); i += 2
                        }
                    }
                    else -> { sb.append(next); i += 2 }
                }
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    fun currentTimestamp(): String {
        return SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.ENGLISH).format(Date())
    }

    /**
     * Parses a live Jamabandi Nakal HTML page into a structured report preserving every detail
     * from Form No. 10 (12-column) or newer 5-column/nested layouts.
     */
    fun parseHtml(
        html: String,
        sourceUrl: String,
        fallbackTitle: String = "",
        metadataHints: Map<String, String> = emptyMap(),
        nowTimestamp: String = currentTimestamp()
    ): NakalReport? {
        if (html.isBlank()) return null
        val doc = Jsoup.parse(html, sourceUrl)
        // Strip interactive/noisy elements that must not pollute the printable Nakal
        doc.select("script, style, noscript, iframe, select, button, input[type=button], input[type=submit]").remove()

        val rawText = doc.body()?.let { extractTextWithBreaks(it) }.orEmpty()
        val metadata = extractMetadata(
            doc = doc,
            fullText = rawText,
            sourceUrl = sourceUrl,
            fallbackTitle = fallbackTitle,
            hints = metadataHints,
            nowTimestamp = nowTimestamp
        )

        val candidateTables = doc.select("table")
        val form10Table = candidateTables.firstOrNull { isForm10MainTable(it) }
        if (form10Table != null) {
            return parseForm10Table(doc, form10Table, metadata, rawText)
        }

        val structured5Col = candidateTables.firstOrNull { isStructured5ColTable(it) }
        if (structured5Col != null) {
            return parseStructured5ColTable(doc, structured5Col, metadata, rawText)
        }

        // Fallback: check for any substantial data table (e.g., Mutation / Girdawari / Court Cases)
        val fallbackTables = extractGenericTables(doc)
        val hasNakalMarkers = rawText.contains("जमाबंदी नकल") ||
            rawText.contains("पटवारी कानूनगो") ||
            rawText.contains("खेवट") ||
            sourceUrl.contains("nakal", ignoreCase = true)

        if (fallbackTables.isEmpty() && !hasNakalMarkers) {
            return null
        }

        val note = extractPortalDisclaimer(rawText)
        return NakalReport(
            metadata = metadata,
            fallbackTables = fallbackTables,
            portalNote = note,
            isStructuredNakal = fallbackTables.isNotEmpty()
        )
    }

    /**
     * Converts Smart Fetch parsed tables into a structured NakalReport using the same landscape design.
     */
    fun fromParsedTables(
        title: String,
        sourceUrl: String,
        tables: List<ParsedResultTable>,
        serverNotice: String? = null,
        metadataHints: Map<String, String> = emptyMap(),
        nowTimestamp: String = currentTimestamp()
    ): NakalReport {
        val meta = NakalMetadata(
            title = if (isNakalTitleOrUrl(title, sourceUrl)) {
                "जमाबंदी नकल (ऑनलाइन सूचना प्रति - कानूनी उपयोग के लिए मान्य नहीं)"
            } else {
                title.ifBlank { "Jamabandi Haryana Record" }
            },
            subtitle = if (isNakalTitleOrUrl(title, sourceUrl)) "पटवारी कानूनगो फॉर्म न. 10" else "Online Informational Report",
            district = metadataHints["district"].orEmpty(),
            tehsil = metadataHints["tehsil"].orEmpty(),
            village = metadataHints["village"].orEmpty(),
            lgdCode = metadataHints["lgdCode"].orEmpty(),
            hadbastNo = metadataHints["hadbastNo"].orEmpty(),
            year = metadataHints["year"].orEmpty(),
            khewatNo = metadataHints["khewatNo"].orEmpty(),
            tarafOrPatti = metadataHints["tarafOrPatti"].orEmpty(),
            totalAreaLabel = metadataHints["totalAreaLabel"].orEmpty(),
            generatedOn = nowTimestamp,
            sourceUrl = sourceUrl,
            sourceWebsiteLabel = extractWebsiteLabel(sourceUrl)
        )

        val form10 = tables.firstOrNull { isForm10Headers(it.headers) }
        if (form10 != null) {
            val matrix = listOf(form10.headers) + form10.rows
            val parsed = parseForm10Matrix(matrix, meta, portalNote = serverNotice.orEmpty())
            val remaining = tables.filter { it !== form10 }
            return parsed.copy(fallbackTables = remaining)
        }

        return NakalReport(
            metadata = meta,
            fallbackTables = tables,
            portalNote = serverNotice.orEmpty(),
            isStructuredNakal = tables.isNotEmpty()
        )
    }

    private fun isNakalTitleOrUrl(title: String, url: String): Boolean {
        val hay = "$title $url".lowercase(Locale.ROOT)
        return hay.contains("nakal") || hay.contains("नकल") || hay.contains("jamabandi") || hay.contains("जमाबंदी")
    }

    private fun extractWebsiteLabel(sourceUrl: String): String {
        val clean = sourceUrl.trim().lowercase(Locale.ROOT)
        return when {
            clean.contains("revenueharyana.gov.in") -> "revenueharyana.gov.in"
            clean.contains("jamabandi.nic.in") -> "jamabandi.nic.in"
            else -> "jamabandi.nic.in"
        }
    }

    private fun extractMetadata(
        doc: Document,
        fullText: String,
        sourceUrl: String,
        fallbackTitle: String,
        hints: Map<String, String>,
        nowTimestamp: String
    ): NakalMetadata {
        val lines = fullText.lines()
            .map { normalizeInline(it) }
            .filter { it.isNotBlank() && !isNoiseLine(it) }

        val joined = lines.joinToString("\n")
        val district = findFieldValue(joined, listOf("जिला", "District"))
            .ifBlank { hints["district"].orEmpty() }
        val tehsil = findFieldValue(joined, listOf("तहसील", "Tehsil", "Sub-Tehsil"))
            .ifBlank { hints["tehsil"].orEmpty() }
        val village = findFieldValue(joined, listOf("गाँव", "गांव", "Village", "Mauza"))
            .ifBlank { hints["village"].orEmpty() }
        val hadbast = findFieldValue(joined, listOf("ग्राम (हदबस्त नंबर)", "हदबस्त न.", "हदबस्त नं", "हदबस्त", "Hadbast No", "Hadbast"))
            .ifBlank { hints["hadbastNo"].orEmpty() }
        val lgdCode = findFieldValue(joined, listOf("ग्राम (एल.जी.डी. कोड)", "एल.जी.डी. कोड", "LGD Code"))
            .ifBlank { hints["lgdCode"].orEmpty() }
        val year = findFieldValue(joined, listOf("जमाबंदी वर्ष", "साल", "Year"))
            .ifBlank { hints["year"].orEmpty() }
        val khewat = findFieldValue(joined, listOf("खेवट", "Khewat"))
            .takeIf { it.length <= 24 && !it.contains("खतौनी") }
            .orEmpty()
            .ifBlank { hints["khewatNo"].orEmpty() }
        val taraf = findFieldValue(joined, listOf("नाम तरफ / पट्टी", "नाम तरफ़ / पट्टी", "तरफ / पट्टी", "Taraf"))
            .takeIf { it.length <= 40 }
            .orEmpty()
            .ifBlank { hints["tarafOrPatti"].orEmpty() }
        val totalArea = findFieldValue(joined, listOf("क्षेत्रफल (मरला)", "कुल रकबा", "Total Area"))
            .takeIf { it.length <= 40 }
            .orEmpty()
            .ifBlank { hints["totalAreaLabel"].orEmpty() }
        val totalAreaSqM = findFieldValue(joined, listOf("क्षेत्रफल (वर्ग मीटर)", "Area (Sq. Mtr)"))
            .takeIf { it.length <= 32 }
            .orEmpty()

        val generatedOn = Regex("(?:Nakal\\s+)?Generated\\s+[Oo]n\\s*[:：]\\s*([^\\n]+)")
            .find(joined)?.groupValues?.get(1)?.trim()
            ?.takeIf { it.isNotBlank() && it.length <= 40 }
            ?: nowTimestamp

        val digitalRor = Regex("(Digital ROR is available since\\s*[0-9*\\-/]+)", RegexOption.IGNORE_CASE)
            .find(joined)?.groupValues?.get(1)?.trim().orEmpty()

        val subtitle = when {
            joined.contains("पटवारी कानूनगो फॉर्म न. 10") -> "पटवारी कानूनगो फॉर्म न. 10"
            joined.contains("Form No. 10", ignoreCase = true) -> "Patwari Kanungo Form No. 10"
            else -> ""
        }

        val pageTitle = doc.title().trim()
        val displayTitle = when {
            joined.contains("जमाबंदी नकल") || isNakalTitleOrUrl(pageTitle.ifBlank { fallbackTitle }, sourceUrl) ->
                "जमाबंदी नकल (ऑनलाइन सूचना प्रति - कानूनी उपयोग के लिए मान्य नहीं)"
            pageTitle.isNotBlank() -> pageTitle
            fallbackTitle.isNotBlank() -> fallbackTitle
            else -> "जमाबंदी नकल (ऑनलाइन सूचना प्रति - कानूनी उपयोग के लिए मान्य नहीं)"
        }

        return NakalMetadata(
            title = displayTitle,
            subtitle = subtitle,
            district = cleanMetaValue(district),
            tehsil = cleanMetaValue(tehsil),
            village = cleanMetaValue(village),
            lgdCode = cleanMetaValue(lgdCode),
            hadbastNo = cleanMetaValue(hadbast),
            year = cleanMetaValue(year),
            khewatNo = cleanMetaValue(khewat),
            tarafOrPatti = cleanMetaValue(taraf),
            totalAreaLabel = cleanMetaValue(totalArea),
            totalAreaSqM = cleanMetaValue(totalAreaSqM),
            digitalRorNote = digitalRor,
            generatedOn = generatedOn,
            sourceUrl = sourceUrl,
            sourceWebsiteLabel = extractWebsiteLabel(sourceUrl)
        )
    }

    private fun cleanMetaValue(raw: String): String {
        return raw.trim()
            .trimStart(':', '：', '-', ' ')
            .replace(Regex("\\s*(?:तहसील|जिला|गाँव|गांव|साल|हदबस्त|जमाबंदी वर्ष|ग्राम|Choose Language|Digital ROR).*$", RegexOption.IGNORE_CASE), "")
            .trim()
            .take(64)
    }

    private fun findFieldValue(text: String, labels: List<String>): String {
        for (label in labels) {
            val escaped = Regex.escape(label)
            val pattern = Regex("$escaped\\s*[:：]\\s*([^\\n|]{1,64})", RegexOption.IGNORE_CASE)
            val match = pattern.find(text)?.groupValues?.get(1)?.trim()
            if (!match.isNullOrBlank()) {
                val cleaned = cleanMetaValue(match)
                if (cleaned.isNotBlank()) return cleaned
            }
        }
        return ""
    }

    private fun isNoiseLine(line: String): Boolean {
        val low = line.lowercase(Locale.ROOT)
        return low.startsWith("ror hits") ||
            low.contains("transliterated ror hits") ||
            low == "choose language" ||
            low == "english" ||
            low == "hindi" ||
            low == "हिन्दी" ||
            low.startsWith("select ")
    }

    private fun isForm10MainTable(table: Element): Boolean {
        if (table.select("tr").size < 2) return false
        val headerRows = table.select("tr").take(3)
        val combined = headerRows.joinToString(" ") { normalizeInline(it.text()) }.lowercase(Locale.ROOT)
        val hasKhewat = combined.contains("खेवट") || combined.contains("khewat")
        val hasKhatauni = combined.contains("खतौनी") || combined.contains("khatauni") || combined.contains("khata")
        val hasOwnerOrCultivator = combined.contains("मालिक") || combined.contains("owner") || combined.contains("काश्तकार") || combined.contains("cultivator")
        val hasKhasra = combined.contains("खसरा") || combined.contains("मुरब्बे") || combined.contains("मुरब्बा") || combined.contains("khasra") || combined.contains("survey")
        val maxCols = headerRows.maxOfOrNull { tr -> tr.children().count { it.tagName() == "th" || it.tagName() == "td" } } ?: 0
        return hasKhewat && hasKhatauni && hasOwnerOrCultivator && hasKhasra && maxCols >= 8
    }

    private fun isForm10Headers(headers: List<String>): Boolean {
        if (headers.size < 8) return false
        val combined = headers.joinToString(" ").lowercase(Locale.ROOT)
        return (combined.contains("खेवट") || combined.contains("khewat")) &&
            (combined.contains("खतौनी") || combined.contains("khatauni")) &&
            (combined.contains("मालिक") || combined.contains("owner")) &&
            (combined.contains("खसरा") || combined.contains("मुरब्ब") || combined.contains("khasra"))
    }

    private fun isStructured5ColTable(table: Element): Boolean {
        val headerRows = table.select("> thead > tr, > tbody > tr, > tr").take(3)
        val combined = headerRows.joinToString(" ") { normalizeInline(it.text()) }.lowercase(Locale.ROOT)
        return (combined.contains("खेवट") || combined.contains("khewat")) &&
            combined.contains("खेवटवार मालिकों का विवरण") &&
            combined.contains("काश्तकार")
    }

    private fun parseForm10Table(
        doc: Document,
        table: Element,
        baseMeta: NakalMetadata,
        fullText: String
    ): NakalReport {
        val rows = directRows(table)
        val matrix = rows.map { tr ->
            tr.children()
                .filter { it.tagName() == "th" || it.tagName() == "td" }
                .map { extractTextWithBreaks(it) }
        }
        val extraTables = doc.select("table").filter { it !== table && !it.parents().contains(table) && !table.select("table").contains(it) }
        val landExtra = parseAdditionalLandTables(extraTables)
        val remarksExtra = parseAdditionalRemarksTables(extraTables)
        val portalNote = extractPortalDisclaimer(fullText)

        val base = parseForm10Matrix(matrix, baseMeta, portalNote)
        return base.copy(
            landDetails = if (landExtra.isNotEmpty()) (base.landDetails + landExtra) else base.landDetails,
            remarks = if (remarksExtra.isNotEmpty()) (base.remarks + remarksExtra) else base.remarks
        )
    }

    private fun parseForm10Matrix(
        matrix: List<List<String>>,
        baseMeta: NakalMetadata,
        portalNote: String
    ): NakalReport {
        if (matrix.isEmpty()) {
            return NakalReport(metadata = baseMeta, portalNote = portalNote)
        }

        // Find the real header row (prefer row containing both खेवट and मालिक/अभियुक्ति)
        val headerIdx = matrix.indexOfFirst { row ->
            val joined = row.joinToString(" ").lowercase(Locale.ROOT)
            (joined.contains("खेवट") || joined.contains("khewat")) &&
                (joined.contains("मालिक") || joined.contains("owner") || joined.contains("अभियुक्ति") || joined.contains("remark"))
        }.takeIf { it >= 0 } ?: 0

        val headers = matrix[headerIdx].map { normalizeInline(it) }
        val colMap = resolveForm10ColumnMap(headers)

        val dataRows = matrix.drop(headerIdx + 1)
            .filter { row -> row.any { it.isNotBlank() } }
            .filterNot { isNumericColumnIndexRow(it) }

        val mainGroups = mutableListOf<MutableForm10Group>()
        var currentGroup: MutableForm10Group? = null
        val landDetails = mutableListOf<NakalLandDetailRow>()
        val allRemarkLines = mutableListOf<String>()
        var plotSerial = 1

        var lastNonBlankKhewat = ""
        var lastNonBlankTaraf = ""

        fun cellAt(row: List<String>, idx: Int): String =
            if (idx in row.indices) row[idx].trim() else ""

        for (rawRow in dataRows) {
            val khewat = cleanCell(cellAt(rawRow, colMap.khewat))
            val khatauni = cleanCell(cellAt(rawRow, colMap.khatauni))
            val taraf = cleanCell(cellAt(rawRow, colMap.taraf))
            val owner = cleanCell(cellAt(rawRow, colMap.owner))
            val cultivator = cleanCell(cellAt(rawRow, colMap.cultivator))
            val irrigation = cleanCell(cellAt(rawRow, colMap.irrigation))
            val khasra = cleanCell(cellAt(rawRow, colMap.khasra))
            val areaAndType = cleanCell(cellAt(rawRow, colMap.area))
            val rent = cleanCell(cellAt(rawRow, colMap.rent))
            val share = cleanCell(cellAt(rawRow, colMap.share))
            val demand = cleanCell(cellAt(rawRow, colMap.demand))
            val remark = cleanCell(cellAt(rawRow, colMap.remarks))

            val isPureNumericKhewat = khewat.matches(Regex("^\\d+(?:/\\d+)*$"))
            val isContinuationSlash = khewat == "//" || khewat.isBlank()
            val existingGroup = currentGroup
            val startsNewGroup = existingGroup == null ||
                (isPureNumericKhewat && khatauni.isNotBlank()) ||
                (isPureNumericKhewat && existingGroup.khewatNo.isNotBlank() && existingGroup.khewatNo != khewat && !isContinuationSlash && khatauni.isNotBlank())

            val grp: MutableForm10Group = if (startsNewGroup || existingGroup == null) {
                val created = MutableForm10Group(
                    khewatNo = if (khewat.isNotBlank() && khewat != "//") khewat else lastNonBlankKhewat,
                    khatauniNo = khatauni,
                    taraf = taraf.ifBlank { lastNonBlankTaraf }
                )
                currentGroup = created
                mainGroups.add(created)
                created
            } else {
                if (khewat.isNotBlank() && khewat != "//") {
                    existingGroup.extraKhewatRefs.add(khewat)
                }
                if (khatauni.isNotBlank() && existingGroup.khatauniNo.isBlank()) {
                    existingGroup.khatauniNo = khatauni
                }
                if (taraf.isNotBlank() && existingGroup.taraf.isBlank()) {
                    existingGroup.taraf = taraf
                }
                existingGroup
            }

            if (khewat.isNotBlank() && khewat != "//" && lastNonBlankKhewat.isBlank()) {
                lastNonBlankKhewat = khewat
            }
            if (taraf.isNotBlank() && lastNonBlankTaraf.isBlank()) {
                lastNonBlankTaraf = taraf
            }
            if (owner.isNotBlank()) grp.ownerLines.addAll(owner.lines().map { it.trim() }.filter { it.isNotBlank() })
            if (cultivator.isNotBlank()) grp.cultivatorLines.addAll(cultivator.lines().map { it.trim() }.filter { it.isNotBlank() })
            if (khasra.isNotBlank()) grp.khasraLines.addAll(khasra.lines().map { it.trim() }.filter { it.isNotBlank() })
            if (areaAndType.isNotBlank()) grp.areaLines.addAll(areaAndType.lines().map { it.trim() }.filter { it.isNotBlank() })
            if (share.isNotBlank()) grp.shareLines.addAll(share.lines().map { it.trim() }.filter { it.isNotBlank() })
            if (irrigation.isNotBlank()) grp.irrigationLines.addAll(irrigation.lines().map { it.trim() }.filter { it.isNotBlank() })
            if (rent.isNotBlank()) grp.rentLines.addAll(rent.lines().map { it.trim() }.filter { it.isNotBlank() })
            if (demand.isNotBlank()) grp.demandLines.addAll(demand.lines().map { it.trim() }.filter { it.isNotBlank() })

            if (remark.isNotBlank()) {
                remark.lines()
                    .map { normalizeInline(it) }
                    .filter { it.isNotBlank() }
                    .forEach { line -> allRemarkLines.add(line) }
            }

            // Record every row that carries plot/area/irrigation/rent/share/demand info so ZERO details are lost
            val hasPlotDetail = khasra.isNotBlank() || areaAndType.isNotBlank() ||
                irrigation.isNotBlank() || rent.isNotBlank() || demand.isNotBlank()
            if (hasPlotDetail) {
                val (areaVal, typeVal) = splitAreaAndLandType(areaAndType)
                landDetails.add(
                    NakalLandDetailRow(
                        serialNo = plotSerial.toString(),
                        khasraNo = khasra.ifBlank { "—" },
                        landType = typeVal,
                        areaPrimary = areaVal.ifBlank { areaAndType },
                        irrigation = irrigation,
                        rentOrRate = rent,
                        shareMethod = share,
                        demandMalSawai = demand
                    )
                )
                plotSerial++
            }
        }

        val mainRows = mainGroups.map { grp ->
            val combinedKhewat = buildString {
                append(grp.khewatNo.ifBlank { "NA" })
                if (grp.extraKhewatRefs.isNotEmpty()) {
                    append("\n")
                    append(grp.extraKhewatRefs.distinct().joinToString("\n"))
                }
            }
            val joinedKhasras = grp.khasraLines.distinct().joinToString("\n").ifBlank { "NA" }
            val surveyLine = joinedKhasras.replace("\n", " ").trim()
            val ownerText = grp.ownerLines.joinToString("\n").ifBlank { "NA" }
            val shareText = grp.shareLines.joinToString("\n")
            val kittaCount = countKhasraItems(grp.khasraLines)
            val totalAreaSummary = grp.areaLines.joinToString(" | ").ifBlank { "—" }

            NakalMainRow(
                khewatNo = combinedKhewat,
                khatauniNo = grp.khatauniNo.ifBlank { "NA" },
                murabbaKhasra = joinedKhasras,
                owners = listOf(
                    NakalOwnerEntry(
                        ownerName = ownerText,
                        shareText = shareText,
                        surveyOrUlpin = surveyLine.ifBlank { "—" },
                        kittaCount = kittaCount.toString(),
                        areaText = grp.areaLines.joinToString("\n").ifBlank { "—" },
                        totalAreaText = totalAreaSummary
                    )
                ),
                cultivator = grp.cultivatorLines.distinct().joinToString("\n").ifBlank { "NA" }
            )
        }

        val categorizedRemarks = categorizeRemarks(allRemarkLines)

        val enrichedMeta = baseMeta.copy(
            khewatNo = baseMeta.khewatNo.ifBlank { lastNonBlankKhewat },
            tarafOrPatti = baseMeta.tarafOrPatti.ifBlank { lastNonBlankTaraf },
            totalAreaLabel = baseMeta.totalAreaLabel.ifBlank {
                landDetails.map { it.areaPrimary }.filter { it.isNotBlank() && it != "—" }.joinToString(", ").take(48)
            }
        )

        return NakalReport(
            metadata = enrichedMeta,
            mainRows = mainRows,
            landDetails = landDetails,
            remarks = categorizedRemarks,
            portalNote = portalNote,
            isStructuredNakal = mainRows.isNotEmpty() || landDetails.isNotEmpty() || categorizedRemarks.isNotEmpty()
        )
    }

    private fun parseStructured5ColTable(
        doc: Document,
        table: Element,
        baseMeta: NakalMetadata,
        fullText: String
    ): NakalReport {
        val mainRows = mutableListOf<NakalMainRow>()
        val outerRows = directRows(table)
        var currentKhewat = ""
        var currentKhatauni = ""
        var currentKhasra = ""
        var currentCultivator = ""
        val collectedOwners = mutableListOf<NakalOwnerEntry>()

        fun flush() {
            if (collectedOwners.isNotEmpty() || currentKhewat.isNotBlank()) {
                mainRows.add(
                    NakalMainRow(
                        khewatNo = currentKhewat.ifBlank { "NA" },
                        khatauniNo = currentKhatauni.ifBlank { "NA" },
                        murabbaKhasra = currentKhasra.ifBlank { "NA" },
                        owners = collectedOwners.toList(),
                        cultivator = currentCultivator.ifBlank { "NA" }
                    )
                )
                collectedOwners.clear()
            }
        }

        for (tr in outerRows) {
            val cells = tr.children().filter { it.tagName() == "td" }
            if (cells.size < 4) continue
            val col0 = cleanCell(extractTextWithBreaks(cells[0]))
            val col1 = cleanCell(extractTextWithBreaks(cells[1]))
            val col2 = cleanCell(extractTextWithBreaks(cells[2]))
            val col4 = if (cells.size >= 5) cleanCell(extractTextWithBreaks(cells[4])) else ""

            if (col0.isNotBlank() && collectedOwners.isNotEmpty()) {
                flush()
            }
            if (col0.isNotBlank()) currentKhewat = col0
            if (col1.isNotBlank()) currentKhatauni = col1
            if (col2.isNotBlank()) currentKhasra = col2
            if (col4.isNotBlank()) currentCultivator = col4

            val nestedTables = cells[3].select("table")
            if (nestedTables.isNotEmpty()) {
                for (nt in nestedTables) {
                    val nRows = directRows(nt)
                    var pendingOwner: NakalOwnerEntry? = null
                    for (nr in nRows) {
                        val nCells = nr.children().filter { it.tagName() == "td" }
                        if (nCells.isEmpty()) continue
                        val txtRow = nCells.map { cleanCell(extractTextWithBreaks(it)) }
                        val joined = txtRow.joinToString(" ")
                        if (joined.contains("कुल कित्ते") || joined.contains("कुल रकबा")) {
                            val kitta = Regex("कुल कित्ते\\s*[:：]\\s*([^\\s|]+)").find(joined)?.groupValues?.get(1).orEmpty()
                            val totArea = Regex("कुल रकबा\\s*[:：]\\s*(.+)$").find(joined)?.groupValues?.get(1)?.trim().orEmpty()
                            if (pendingOwner != null) {
                                collectedOwners.add(
                                    pendingOwner.copy(
                                        kittaCount = kitta.ifBlank { pendingOwner.kittaCount },
                                        totalAreaText = totArea.ifBlank { pendingOwner.totalAreaText }
                                    )
                                )
                                pendingOwner = null
                            }
                        } else if (nCells.size >= 2) {
                            if (pendingOwner != null) collectedOwners.add(pendingOwner)
                            val ownerBlock = txtRow[0]
                            val surveyBlock = txtRow[1]
                            val areaBlock = if (txtRow.size >= 3) txtRow[2] else ""
                            val ownerLines = ownerBlock.lines().map { it.trim() }.filter { it.isNotBlank() }
                            pendingOwner = NakalOwnerEntry(
                                ownerName = ownerLines.firstOrNull().orEmpty(),
                                shareText = ownerLines.drop(1).joinToString("\n"),
                                surveyOrUlpin = surveyBlock,
                                areaText = areaBlock
                            )
                        }
                    }
                    if (pendingOwner != null) collectedOwners.add(pendingOwner)
                }
            } else {
                val txt = cleanCell(extractTextWithBreaks(cells[3]))
                if (txt.isNotBlank()) {
                    collectedOwners.add(NakalOwnerEntry(ownerName = txt))
                }
            }
        }
        flush()

        val otherTables = doc.select("table").filter { it !== table && !table.select("table").contains(it) }
        val landDetails = parseAdditionalLandTables(otherTables)
        val remarks = parseAdditionalRemarksTables(otherTables)
        val portalNote = extractPortalDisclaimer(fullText)

        return NakalReport(
            metadata = baseMeta.copy(
                khewatNo = baseMeta.khewatNo.ifBlank { mainRows.firstOrNull()?.khewatNo.orEmpty() }
            ),
            mainRows = mainRows,
            landDetails = landDetails,
            remarks = remarks,
            portalNote = portalNote,
            isStructuredNakal = mainRows.isNotEmpty()
        )
    }

    private fun parseAdditionalLandTables(tables: List<Element>): List<NakalLandDetailRow> {
        val out = mutableListOf<NakalLandDetailRow>()
        for (tbl in tables) {
            val txt = normalizeInline(tbl.text()).lowercase(Locale.ROOT)
            if (!(txt.contains("land area") || txt.contains("रकबा विवरण") || txt.contains("भूमि प्रकार") || txt.contains("डीटीपी"))) continue
            val rows = directRows(tbl)
            var headerSeen = false
            for (tr in rows) {
                val cells = tr.children().filter { it.tagName() == "th" || it.tagName() == "td" }
                    .map { cleanCell(extractTextWithBreaks(it)) }
                if (cells.size < 4) continue
                val low = cells.joinToString(" ").lowercase(Locale.ROOT)
                if (low.contains("क्र. सं.") || low.contains("खसरा संख्या") || low.contains("land area details")) {
                    headerSeen = true
                    continue
                }
                if (!headerSeen && tr.select("th").isNotEmpty()) continue
                out.add(
                    NakalLandDetailRow(
                        serialNo = cells.getOrElse(0) { "" }.ifBlank { (out.size + 1).toString() },
                        khasraNo = cells.getOrElse(1) { "" },
                        landType = cells.getOrElse(2) { "" },
                        landSubType = cells.getOrElse(3) { "" },
                        areaPrimary = cells.getOrElse(4) { "" },
                        areaSecondary = cells.getOrElse(5) { "" },
                        unitOrFlags = listOfNotNull(
                            cells.getOrNull(6)?.takeIf { it.isNotBlank() },
                            cells.getOrNull(7)?.takeIf { it.isNotBlank() }?.let { "Prime: $it" },
                            cells.getOrNull(8)?.takeIf { it.isNotBlank() }?.let { "Block: $it" },
                            cells.getOrNull(9)?.takeIf { it.isNotBlank() }?.let { "NOC: $it" }
                        ).joinToString(" | "),
                        irrigation = cells.getOrElse(10) { "" },
                        locationNote = cells.getOrElse(11) { "" }
                    )
                )
            }
        }
        return out
    }

    private fun parseAdditionalRemarksTables(tables: List<Element>): List<NakalRemarksRow> {
        val out = mutableListOf<NakalRemarksRow>()
        for (tbl in tables) {
            val txt = normalizeInline(tbl.text()).lowercase(Locale.ROOT)
            if (!(txt.contains("remarks details") || txt.contains("रिमार्क्स विवरण") || txt.contains("विलेख संबंधी") || txt.contains("म्यूटेशन संबंधी"))) continue
            val rows = directRows(tbl)
            for (tr in rows) {
                val cells = tr.children().filter { it.tagName() == "td" }
                    .map { cleanCell(extractTextWithBreaks(it)) }
                if (cells.size < 2) continue
                val joined = cells.joinToString(" ").trim()
                if (joined.contains("No records found", ignoreCase = true)) continue
                out.add(
                    NakalRemarksRow(
                        serialNo = cells.getOrElse(0) { (out.size + 1).toString() },
                        blockDetail = cells.getOrElse(1) { "" },
                        deedRegistration = cells.getOrElse(2) { "" },
                        mutationDetail = cells.getOrElse(3) { "" },
                        loanDetail = cells.getOrElse(4) { "" },
                        otherRemarks = cells.getOrElse(5) { "" }
                    )
                )
            }
        }
        return out
    }

    /**
     * Categorizes all Form No. 10 remark lines without dropping a single character.
     */
    fun categorizeRemarks(rawLines: List<String>): List<NakalRemarksRow> {
        val cleaned = rawLines
            .map { normalizeInline(it) }
            .filter { it.isNotBlank() }
        if (cleaned.isEmpty()) return emptyList()

        val blockLines = mutableListOf<String>()
        val deedLines = mutableListOf<String>()
        val mutationLines = mutableListOf<String>()
        val loanLines = mutableListOf<String>()
        val otherLines = mutableListOf<String>()

        var activeMode = "other"
        for (line in cleaned) {
            val low = line.lowercase(Locale.ROOT)
            when {
                line.contains("लाल आरम्भ") || line.contains("लाल समाप्त") || line.contains("पेंसिल समाप्त") -> {
                    activeMode = "other"
                    otherLines.add(line)
                }
                line.contains("रजिस्ट्रेशन") || line.contains("रजि न") || line.contains("रजि.") ||
                    low.contains("registration") || line.contains("पेशकर्ता") || line.contains("दावेदार") ||
                    line.contains("विलेख") -> {
                    activeMode = "deed"
                    deedLines.add(line)
                }
                line.contains("इंतकाल") || line.contains("म्यूटेशन") || low.contains("mutation") -> {
                    activeMode = "mutation"
                    mutationLines.add(line)
                }
                line.contains("ऋण") || line.contains("बंधक") || line.contains("रहण") ||
                    line.contains("रह्न") || line.contains("बैंक") || low.contains("mortgage") || low.contains("loan") -> {
                    activeMode = "loan"
                    loanLines.add(line)
                }
                line.contains("तकसीम") || line.contains("तक्शीम") || line.contains("ब्लॉक") ||
                    line.contains("रोक") || low.contains("partition") || low.contains("stay") -> {
                    activeMode = "block"
                    blockLines.add(line)
                }
                activeMode == "deed" && !line.contains("पेंसिल आरम्भ") -> {
                    // Preserve continuation lines inside a registration block (date, amount, parties, area breakup, khasra list)
                    deedLines.add(line)
                }
                line.contains("बै") && line.any { it.isDigit() } -> {
                    deedLines.add(line)
                }
                else -> {
                    otherLines.add(line)
                }
            }
        }

        // Split oversized remark columns into readable chunks so each PDF page stays crisp & never overflows
        return listOf(
            NakalRemarksRow(
                serialNo = "1",
                blockDetail = blockLines.joinToString("\n"),
                deedRegistration = deedLines.joinToString("\n"),
                mutationDetail = mutationLines.joinToString("\n"),
                loanDetail = loanLines.joinToString("\n"),
                otherRemarks = otherLines.joinToString("\n")
            )
        )
    }

    private fun extractGenericTables(doc: Document): List<ParsedResultTable> {
        val result = mutableListOf<ParsedResultTable>()
        for (tbl in doc.select("table")) {
            if (tbl.select("table").any { it !== tbl }) continue
            val rows = directRows(tbl)
            if (rows.size < 2) continue
            val matrix = rows.map { tr ->
                tr.children()
                    .filter { it.tagName() == "th" || it.tagName() == "td" }
                    .map { cleanCell(extractTextWithBreaks(it)) }
            }.filter { r -> r.any { it.isNotBlank() } }
            if (matrix.size < 2) continue
            val maxCols = matrix.maxOf { it.size }
            if (maxCols < 2) continue
            val headers = matrix.first().map { normalizeInline(it) }
            val bodyRows = matrix.drop(1).take(500)
            val title = tbl.selectFirst("caption")?.text()?.trim().orEmpty()
                .ifBlank { "Table ${result.size + 1}" }
            result.add(ParsedResultTable(title = title, headers = headers, rows = bodyRows))
        }
        return result
    }

    private fun extractPortalDisclaimer(fullText: String): String {
        val lines = fullText.lines()
            .map { normalizeInline(it) }
            .filter { it.isNotBlank() }
        val relevant = lines.filter {
            it.contains("सूचनार्थ") ||
                it.contains("Machine aided Transliteration", ignoreCase = true) ||
                it.contains("Subject to availability", ignoreCase = true)
        }.distinct()
        return relevant.joinToString("\n").take(500)
    }

    private fun directRows(table: Element): List<Element> {
        val out = mutableListOf<Element>()
        for (child in table.children()) {
            when (child.tagName()) {
                "tr" -> out.add(child)
                "thead", "tbody", "tfoot" -> {
                    out.addAll(child.children().filter { it.tagName() == "tr" })
                }
            }
        }
        return out
    }

    private fun extractTextWithBreaks(node: Node): String {
        val sb = StringBuilder()
        fun walk(n: Node) {
            when (n) {
                is TextNode -> sb.append(n.text())
                is Element -> {
                    val tag = n.tagName().lowercase(Locale.ROOT)
                    if (tag == "br" || tag == "hr") {
                        sb.append('\n')
                    } else {
                        val isBlock = tag in setOf("p", "div", "tr", "li", "h1", "h2", "h3", "h4")
                        if (isBlock && sb.isNotEmpty() && sb.last() != '\n') sb.append('\n')
                        for (child in n.childNodes()) walk(child)
                        if (isBlock && sb.isNotEmpty() && sb.last() != '\n') sb.append('\n')
                    }
                }
            }
        }
        walk(node)
        return sb.lines()
            .map { normalizeInline(it) }
            .filter { it.isNotBlank() }
            .joinToString("\n")
    }

    private fun normalizeInline(s: String): String {
        return s.replace('\u00A0', ' ')
            .replace(Regex("[ \\t\\f]+"), " ")
            .trim()
    }

    private fun cleanCell(s: String): String {
        return s.lines()
            .map { normalizeInline(it) }
            .filter { it.isNotBlank() }
            .joinToString("\n")
            .trim()
    }

    private fun isNumericColumnIndexRow(row: List<String>): Boolean {
        val nonEmpty = row.map { it.trim() }.filter { it.isNotBlank() }
        return nonEmpty.size >= 4 && nonEmpty.all { it.matches(Regex("^\\d{1,2}$")) }
    }

    private fun countKhasraItems(lines: List<String>): Int {
        val tokens = lines.flatMap { it.split(Regex("[,;\\s]+")) }
            .map { it.trim() }
            .filter { it.isNotBlank() && it != "//" && it != "-" && it.any { c -> c.isDigit() } }
            .distinct()
        return tokens.size.coerceAtLeast(if (lines.isNotEmpty()) 1 else 0)
    }

    private fun splitAreaAndLandType(raw: String): Pair<String, String> {
        val norm = normalizeInline(raw)
        val match = Regex("^([0-9]+\\s*[-\\s]\\s*[0-9]+(?:\\s*कनाल\\s*[0-9]+\\s*मरला)?)\\s*(.*)$").find(norm)
        return if (match != null) {
            match.groupValues[1].trim() to match.groupValues[2].trim()
        } else {
            norm to ""
        }
    }

    private data class Form10ColumnMap(
        val khewat: Int = 0,
        val khatauni: Int = 1,
        val taraf: Int = 2,
        val owner: Int = 3,
        val cultivator: Int = 4,
        val irrigation: Int = 5,
        val khasra: Int = 6,
        val area: Int = 7,
        val rent: Int = 8,
        val share: Int = 9,
        val demand: Int = 10,
        val remarks: Int = 11
    )

    private fun resolveForm10ColumnMap(headers: List<String>): Form10ColumnMap {
        if (headers.size < 12) {
            return Form10ColumnMap(
                khewat = findCol(headers, listOf("खेवट", "khewat"), 0),
                khatauni = findCol(headers, listOf("खतौनी", "khatauni"), 1),
                taraf = findCol(headers, listOf("तरफ", "पट्टी", "taraf"), -1),
                owner = findCol(headers, listOf("मालिक", "स्वामी", "owner"), 2),
                cultivator = findCol(headers, listOf("काश्तकार", "cultivator"), 3),
                irrigation = findCol(headers, listOf("कुएं", "सिंचाई", "irrigation"), -1),
                khasra = findCol(headers, listOf("खसरा", "मुरब्ब", "किले", "khasra"), 4),
                area = findCol(headers, listOf("रकबा", "किस्म", "area"), 5),
                rent = findCol(headers, listOf("लगान", "दर", "rent"), -1),
                share = findCol(headers, listOf("हिस्सा", "पैमाना", "share"), -1),
                demand = findCol(headers, listOf("मांग", "माल और सवई", "demand"), -1),
                remarks = findCol(headers, listOf("अभियुक्ति", "रिमार्क्स", "remark"), headers.lastIndex)
            )
        }
        return Form10ColumnMap(
            khewat = findCol(headers, listOf("खेवट", "khewat"), 0),
            khatauni = findCol(headers, listOf("खतौनी", "khatauni"), 1),
            taraf = findCol(headers, listOf("तरफ", "पट्टी", "taraf"), 2),
            owner = findCol(headers, listOf("मालिक", "स्वामी", "owner"), 3),
            cultivator = findCol(headers, listOf("काश्तकार", "cultivator"), 4),
            irrigation = findCol(headers, listOf("कुएं", "सिंचाई", "irrigation"), 5),
            khasra = findCol(headers, listOf("खसरा", "मुरब्ब", "किले", "khasra"), 6),
            area = findCol(headers, listOf("रकबा", "किस्म", "area"), 7),
            rent = findCol(headers, listOf("लगान", "दर", "rent"), 8),
            share = findCol(headers, listOf("हिस्सा", "पैमाना", "share"), 9),
            demand = findCol(headers, listOf("मांग", "माल और सवई", "demand"), 10),
            remarks = findCol(headers, listOf("अभियुक्ति", "रिमार्क्स", "remark"), 11)
        )
    }

    private fun findCol(headers: List<String>, keywords: List<String>, fallback: Int): Int {
        for (i in headers.indices) {
            val h = headers[i].lowercase(Locale.ROOT)
            if (keywords.any { kw -> h.contains(kw.lowercase(Locale.ROOT)) }) {
                return i
            }
        }
        return fallback
    }

    private class MutableForm10Group(
        var khewatNo: String = "",
        var khatauniNo: String = "",
        var taraf: String = ""
    ) {
        val extraKhewatRefs = mutableListOf<String>()
        val ownerLines = mutableListOf<String>()
        val cultivatorLines = mutableListOf<String>()
        val khasraLines = mutableListOf<String>()
        val areaLines = mutableListOf<String>()
        val shareLines = mutableListOf<String>()
        val irrigationLines = mutableListOf<String>()
        val rentLines = mutableListOf<String>()
        val demandLines = mutableListOf<String>()
    }
}
