package com.example.ai

import org.json.JSONArray
import org.json.JSONObject

/**
 * Typed Rich Response block contract (schemaVersion = 1) for ChatGPT-style rendering.
 * The AI outputs data only—never arbitrary HTML, JS, CSS, or Compose code.
 */
data class RichTextSpan(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val strike: Boolean = false,
    val code: Boolean = false,
    val href: String? = null
)

data class RichCardField(
    val label: String,
    val value: String,
    val sourceId: String? = null
)

data class RichChartPoint(
    val label: String,
    val value: Double,
    val unit: String = ""
)

data class RichSourceRef(
    val id: String,
    val label: String,
    val page: Int? = null,
    val kind: String = "reference"
)

sealed class RichBlock {
    data class Heading(val level: Int, val text: String) : RichBlock()
    data class Paragraph(val spans: List<RichTextSpan>) : RichBlock()
    data class BulletList(val items: List<List<RichTextSpan>>) : RichBlock()
    data class NumberedList(val items: List<List<RichTextSpan>>) : RichBlock()
    data class Quote(val text: String) : RichBlock()
    data class Callout(val variant: String, val title: String, val body: String) : RichBlock()
    data object Divider : RichBlock()
    data class Table(
        val title: String?,
        val columns: List<String>,
        val rows: List<List<String>>,
        val sourceIds: List<String> = emptyList()
    ) : RichBlock()
    data class InfoCard(
        val title: String,
        val subtitle: String? = null,
        val fields: List<RichCardField>
    ) : RichBlock()
    data class MetricCard(
        val label: String,
        val value: String,
        val unit: String? = null,
        val caption: String? = null
    ) : RichBlock()
    data class Chart(
        val title: String,
        val chartType: String,
        val unit: String,
        val points: List<RichChartPoint>,
        val summary: String? = null
    ) : RichBlock()
    data class Workflow(
        val title: String?,
        val steps: List<String>
    ) : RichBlock()
    data class Timeline(
        val title: String?,
        val events: List<Pair<String, String>>
    ) : RichBlock()
    data class CodeBlock(
        val language: String?,
        val code: String
    ) : RichBlock()
    data class SourceBadge(
        val sourceId: String,
        val label: String,
        val page: Int? = null
    ) : RichBlock()
    data class Disclaimer(val text: String) : RichBlock()
    data class FallbackText(val text: String) : RichBlock()
}

data class RichParsedResponse(
    val blocks: List<RichBlock>,
    val sources: List<RichSourceRef> = emptyList(),
    val isRichLayout: Boolean = false
)

/**
 * Parses either validated structured Rich Response JSON (schemaVersion = 1) or
 * standard Markdown into safe native RichBlocks with zero raw syntax leakage.
 */
object RichResponseParser {
    private const val MAX_BLOCKS = 48
    private const val MAX_TABLE_ROWS = 40
    private const val MAX_TABLE_COLS = 8
    private const val MAX_CHART_POINTS = 16
    private const val MAX_WORKFLOW_STEPS = 12
    private const val MAX_TEXT_LENGTH = 2400

    private val SAFE_URL_REGEX = Regex("^https://[A-Za-z0-9.-]+(:[0-9]+)?(/.*)?$")
    private val HEADING_REGEX = Regex("^(#{1,4})\\s+(.+)$")
    private val BULLET_REGEX = Regex("^\\s*[-*•]\\s+(.+)$")
    private val NUMBERED_REGEX = Regex("^\\s*\\d+[.)]\\s+(.+)$")
    private val TABLE_SEP_REGEX = Regex("^\\|?\\s*:?-{2,}:?(\\s*\\|\\s*:?-{2,}:?)+\\s*\\|?$")
    private val DIVIDER_REGEX = Regex("^\\s*(-{3,}|\\*{3,}|_{3,})\\s*$")
    private val INLINE_TOKEN_REGEX = Regex(
        "(\\[([^\\]]+)\\]\\((https://[^\\s)]+)\\)|\\*\\*([^*]+)\\*\\*|__([^_]+)__|~~([^~]+)~~|`([^`]+)`|\\*([^*\\n]+)\\*)"
    )

    fun isSafeHttpsUrl(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        return trimmed.isNotEmpty() && runCatching { SAFE_URL_REGEX.matches(trimmed) }.getOrDefault(false)
    }

    fun parse(rawText: String): RichParsedResponse {
        val cleaned = rawText.replace("\r\n", "\n").trim()
        if (cleaned.isEmpty()) {
            return RichParsedResponse(emptyList())
        }

        return runCatching {
            // 1. Try structured JSON response contract (raw or fenced ```json)
            val jsonCandidate = extractJsonCandidate(cleaned)
            if (jsonCandidate != null) {
                val parsedJson = parseStructuredJson(jsonCandidate)
                if (parsedJson != null && parsedJson.blocks.isNotEmpty()) {
                    return@runCatching parsedJson
                }
            }

            // 2. Otherwise parse standard Markdown cleanly into typed native blocks
            parseMarkdown(cleaned)
        }.getOrElse {
            RichParsedResponse(
                blocks = listOf(RichBlock.FallbackText(cleaned.take(MAX_TEXT_LENGTH))),
                isRichLayout = false
            )
        }
    }

    private fun extractJsonCandidate(text: String): String? {
        if (text.startsWith("{") && text.endsWith("}")) {
            return text
        }
        // Safe substring extraction (avoids ICU regex issues with unescaped braces)
        if (text.startsWith("```") && text.endsWith("```") && text.length > 6) {
            val inner = text.removePrefix("```").removeSuffix("```").trim()
            val withoutLang = if (inner.startsWith("json", ignoreCase = true)) {
                inner.substring(4).trim()
            } else {
                inner
            }
            if (withoutLang.startsWith("{") && withoutLang.endsWith("}")) {
                return withoutLang
            }
        }
        return null
    }

    private fun parseStructuredJson(jsonText: String): RichParsedResponse? {
        return runCatching {
            val root = JSONObject(jsonText)
            if (root.optInt("schemaVersion", 0) != 1) return null
            val rawBlocks = root.optJSONArray("blocks") ?: return null
            val sourcesArr = root.optJSONArray("sources") ?: JSONArray()
            val sources = mutableListOf<RichSourceRef>()
            val sourceMap = mutableMapOf<String, RichSourceRef>()
            for (i in 0 until sourcesArr.length()) {
                val s = sourcesArr.optJSONObject(i) ?: continue
                val id = s.optString("id").trim()
                val label = s.optString("displayName").ifBlank { s.optString("label") }.trim()
                if (id.isNotEmpty() && label.isNotEmpty()) {
                    val ref = RichSourceRef(
                        id = id,
                        label = label.take(120),
                        page = if (s.has("page")) s.optInt("page") else null,
                        kind = s.optString("kind", "reference")
                    )
                    sources.add(ref)
                    sourceMap[id] = ref
                }
            }

            val blocks = mutableListOf<RichBlock>()
            for (i in 0 until minOf(rawBlocks.length(), MAX_BLOCKS)) {
                val b = rawBlocks.optJSONObject(i) ?: continue
                val type = b.optString("type").lowercase().trim()
                when (type) {
                    "heading" -> {
                        val txt = b.optString("text").trim().take(240)
                        if (txt.isNotEmpty()) {
                            blocks.add(RichBlock.Heading(b.optInt("level", 2).coerceIn(1, 3), txt))
                        }
                    }
                    "paragraph" -> {
                        val spansArr = b.optJSONArray("spans")
                        if (spansArr != null) {
                            val spans = mutableListOf<RichTextSpan>()
                            for (j in 0 until spansArr.length()) {
                                val sp = spansArr.optJSONObject(j) ?: continue
                                val st = sp.optString("text")
                                if (st.isNotEmpty()) {
                                    val href = sp.optString("href").takeIf { isSafeHttpsUrl(it) }
                                    spans.add(
                                        RichTextSpan(
                                            text = st.take(MAX_TEXT_LENGTH),
                                            bold = sp.optBoolean("bold", false),
                                            italic = sp.optBoolean("italic", false),
                                            strike = sp.optBoolean("strike", false),
                                            code = sp.optBoolean("code", false),
                                            href = href
                                        )
                                    )
                                }
                            }
                            if (spans.isNotEmpty()) blocks.add(RichBlock.Paragraph(spans))
                        } else {
                            val txt = b.optString("text").trim()
                            if (txt.isNotEmpty()) blocks.add(RichBlock.Paragraph(parseInlineSpans(txt)))
                        }
                    }
                    "bullet_list" -> {
                        val items = parseJsonListItems(b.optJSONArray("items"))
                        if (items.isNotEmpty()) blocks.add(RichBlock.BulletList(items))
                    }
                    "numbered_list" -> {
                        val items = parseJsonListItems(b.optJSONArray("items"))
                        if (items.isNotEmpty()) blocks.add(RichBlock.NumberedList(items))
                    }
                    "quote" -> {
                        val txt = b.optString("text").trim().take(MAX_TEXT_LENGTH)
                        if (txt.isNotEmpty()) blocks.add(RichBlock.Quote(txt))
                    }
                    "callout" -> {
                        val variant = b.optString("variant", "info").lowercase()
                            .takeIf { it in setOf("info", "warning", "success", "danger") } ?: "info"
                        val title = b.optString("title", "Note").trim().take(120)
                        val body = b.optString("body").ifBlank { b.optString("text") }.trim().take(MAX_TEXT_LENGTH)
                        if (body.isNotEmpty()) blocks.add(RichBlock.Callout(variant, title, body))
                    }
                    "divider" -> blocks.add(RichBlock.Divider)
                    "table" -> {
                        val colsArr = b.optJSONArray("columns") ?: continue
                        val rowsArr = b.optJSONArray("rows") ?: continue
                        val cols = (0 until minOf(colsArr.length(), MAX_TABLE_COLS))
                            .map { colsArr.optString(it).trim().take(80) }
                        val rows = mutableListOf<List<String>>()
                        for (r in 0 until minOf(rowsArr.length(), MAX_TABLE_ROWS)) {
                            val rArr = rowsArr.optJSONArray(r) ?: continue
                            val row = cols.indices.map { cIdx ->
                                rArr.optString(cIdx).ifBlank { "Not available" }.trim().take(200)
                            }
                            rows.add(row)
                        }
                        if (cols.isNotEmpty() && rows.isNotEmpty()) {
                            val sIds = mutableListOf<String>()
                            b.optJSONArray("sourceIds")?.let { arr ->
                                for (k in 0 until arr.length()) {
                                    val sid = arr.optString(k)
                                    if (sid in sourceMap) sIds.add(sid)
                                }
                            }
                            blocks.add(
                                RichBlock.Table(
                                    title = b.optString("title").takeIf { it.isNotBlank() }?.take(120),
                                    columns = cols,
                                    rows = rows,
                                    sourceIds = sIds
                                )
                            )
                        }
                    }
                    "info_card" -> {
                        val title = b.optString("title").trim().take(120)
                        val fieldsArr = b.optJSONArray("fields") ?: continue
                        val fields = mutableListOf<RichCardField>()
                        for (j in 0 until minOf(fieldsArr.length(), 16)) {
                            val f = fieldsArr.optJSONObject(j) ?: continue
                            val label = f.optString("label").trim()
                            val value = f.optString("value").trim()
                            val sid = f.optString("sourceId").takeIf { it in sourceMap }
                            if (label.isNotEmpty() && value.isNotEmpty()) {
                                fields.add(RichCardField(label.take(80), value.take(240), sid))
                            }
                        }
                        if (title.isNotEmpty() && fields.isNotEmpty()) {
                            blocks.add(
                                RichBlock.InfoCard(
                                    title = title,
                                    subtitle = b.optString("subtitle").takeIf { it.isNotBlank() }?.take(160),
                                    fields = fields
                                )
                            )
                        }
                    }
                    "metric_card" -> {
                        val label = b.optString("label").trim().take(80)
                        val value = b.optString("value").trim().take(60)
                        if (label.isNotEmpty() && value.isNotEmpty()) {
                            blocks.add(
                                RichBlock.MetricCard(
                                    label = label,
                                    value = value,
                                    unit = b.optString("unit").takeIf { it.isNotBlank() }?.take(32),
                                    caption = b.optString("caption").takeIf { it.isNotBlank() }?.take(160)
                                )
                            )
                        }
                    }
                    "chart" -> {
                        val ptsArr = b.optJSONArray("data") ?: b.optJSONArray("points") ?: continue
                        val pts = mutableListOf<RichChartPoint>()
                        val defaultUnit = b.optString("unit").trim().take(24)
                        for (j in 0 until minOf(ptsArr.length(), MAX_CHART_POINTS)) {
                            val p = ptsArr.optJSONObject(j) ?: continue
                            val lbl = p.optString("label").trim().take(40)
                            val num = p.optDouble("value", Double.NaN)
                            if (lbl.isNotEmpty() && num.isFinite()) {
                                pts.add(RichChartPoint(lbl, num, p.optString("unit", defaultUnit).take(20)))
                            }
                        }
                        if (pts.size >= 2) {
                            blocks.add(
                                RichBlock.Chart(
                                    title = b.optString("title", "Data Summary").trim().take(120),
                                    chartType = b.optString("chartType", "bar").lowercase(),
                                    unit = defaultUnit,
                                    points = pts,
                                    summary = b.optString("summary").takeIf { it.isNotBlank() }?.take(240)
                                )
                            )
                        }
                    }
                    "workflow" -> {
                        val arr = b.optJSONArray("steps") ?: continue
                        val steps = (0 until minOf(arr.length(), MAX_WORKFLOW_STEPS))
                            .map { arr.optString(it).trim().take(180) }
                            .filter { it.isNotEmpty() }
                        if (steps.isNotEmpty()) {
                            blocks.add(
                                RichBlock.Workflow(
                                    title = b.optString("title").takeIf { it.isNotBlank() }?.take(120),
                                    steps = steps
                                )
                            )
                        }
                    }
                    "timeline" -> {
                        val arr = b.optJSONArray("events") ?: continue
                        val events = mutableListOf<Pair<String, String>>()
                        for (j in 0 until minOf(arr.length(), MAX_WORKFLOW_STEPS)) {
                            val ev = arr.optJSONObject(j) ?: continue
                            val time = ev.optString("time").ifBlank { ev.optString("label") }.trim()
                            val desc = ev.optString("description").ifBlank { ev.optString("text") }.trim()
                            if (time.isNotEmpty() && desc.isNotEmpty()) {
                                events.add(time.take(40) to desc.take(200))
                            }
                        }
                        if (events.isNotEmpty()) {
                            blocks.add(
                                RichBlock.Timeline(
                                    title = b.optString("title").takeIf { it.isNotBlank() }?.take(120),
                                    events = events
                                )
                            )
                        }
                    }
                    "code" -> {
                        val code = b.optString("code").ifBlank { b.optString("text") }
                        if (code.isNotBlank()) {
                            blocks.add(
                                RichBlock.CodeBlock(
                                    language = b.optString("language").takeIf { it.isNotBlank() }?.take(24),
                                    code = code.take(MAX_TEXT_LENGTH)
                                )
                            )
                        }
                    }
                    "source" -> {
                        val sid = b.optString("sourceId").trim()
                        val known = sourceMap[sid]
                        if (known != null) {
                            val page = if (b.has("page")) b.optInt("page") else known.page
                            blocks.add(RichBlock.SourceBadge(sid, b.optString("label").ifBlank { known.label }, page))
                        }
                    }
                    "disclaimer" -> {
                        val txt = b.optString("text").trim().take(400)
                        if (txt.isNotEmpty()) blocks.add(RichBlock.Disclaimer(txt))
                    }
                    else -> {
                        // Safe text fallback for unknown block types
                        val fallback = b.optString("text").ifBlank { b.optString("body") }.ifBlank { b.optString("title") }.trim()
                        if (fallback.isNotEmpty()) {
                            blocks.add(RichBlock.FallbackText(fallback.take(MAX_TEXT_LENGTH)))
                        }
                    }
                }
            }

            RichParsedResponse(
                blocks = blocks,
                sources = sources,
                isRichLayout = blocks.any {
                    it !is RichBlock.Paragraph && it !is RichBlock.FallbackText
                } || blocks.size > 1
            )
        }.getOrNull()
    }

    private fun parseJsonListItems(arr: JSONArray?): List<List<RichTextSpan>> {
        if (arr == null) return emptyList()
        val items = mutableListOf<List<RichTextSpan>>()
        for (i in 0 until minOf(arr.length(), 25)) {
            val txt = arr.optString(i).trim()
            if (txt.isNotEmpty()) items.add(parseInlineSpans(txt.take(400)))
        }
        return items
    }

    private fun parseMarkdown(text: String): RichParsedResponse {
        val lines = text.lines()
        val blocks = mutableListOf<RichBlock>()
        var i = 0

        while (i < lines.size && blocks.size < MAX_BLOCKS) {
            val line = lines[i]
            val trimmed = line.trim()

            if (trimmed.isEmpty()) {
                i += 1
                continue
            }

            // Fenced code block
            if (trimmed.startsWith("```")) {
                val lang = trimmed.removePrefix("```").trim().takeIf { it.isNotEmpty() }
                val codeLines = mutableListOf<String>()
                i += 1
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i += 1
                }
                if (i < lines.size) i += 1
                if (codeLines.isNotEmpty()) {
                    blocks.add(RichBlock.CodeBlock(lang, codeLines.joinToString("\n").take(MAX_TEXT_LENGTH)))
                }
                continue
            }

            // Horizontal divider
            if (DIVIDER_REGEX.matches(line)) {
                blocks.add(RichBlock.Divider)
                i += 1
                continue
            }

            // Heading (# / ## / ###)
            val headingMatch = HEADING_REGEX.matchEntire(trimmed)
            if (headingMatch != null) {
                val level = headingMatch.groupValues[1].length.coerceIn(1, 3)
                val title = stripInlineMarkers(headingMatch.groupValues[2].trim())
                if (title.isNotEmpty()) blocks.add(RichBlock.Heading(level, title))
                i += 1
                continue
            }

            // Markdown table
            if (line.contains("|") && i + 1 < lines.size && TABLE_SEP_REGEX.matches(lines[i + 1].trim())) {
                val headerCols = splitTableRow(line)
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size && lines[i].contains("|") && lines[i].trim().isNotEmpty() && rows.size < MAX_TABLE_ROWS) {
                    val cells = splitTableRow(lines[i])
                    if (cells.isNotEmpty()) {
                        rows.add(headerCols.indices.map { cIdx ->
                            stripInlineMarkers(cells.getOrElse(cIdx) { "Not available" })
                        })
                    }
                    i += 1
                }
                if (headerCols.isNotEmpty() && rows.isNotEmpty()) {
                    blocks.add(
                        RichBlock.Table(
                            title = null,
                            columns = headerCols.take(MAX_TABLE_COLS).map { stripInlineMarkers(it) },
                            rows = rows.map { it.take(MAX_TABLE_COLS) }
                        )
                    )
                }
                continue
            }

            // Blockquote
            if (trimmed.startsWith(">")) {
                val quoteLines = mutableListOf<String>()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    quoteLines.add(stripInlineMarkers(lines[i].trim().removePrefix(">").trim()))
                    i += 1
                }
                val qText = quoteLines.joinToString("\n").trim()
                if (qText.isNotEmpty()) blocks.add(RichBlock.Quote(qText))
                continue
            }

            // Bullet list
            if (BULLET_REGEX.matches(line)) {
                val items = mutableListOf<List<RichTextSpan>>()
                while (i < lines.size && BULLET_REGEX.matches(lines[i])) {
                    val content = BULLET_REGEX.matchEntire(lines[i])?.groupValues?.getOrNull(1)?.trim().orEmpty()
                    if (content.isNotEmpty()) items.add(parseInlineSpans(content))
                    i += 1
                }
                if (items.isNotEmpty()) blocks.add(RichBlock.BulletList(items))
                continue
            }

            // Numbered list
            if (NUMBERED_REGEX.matches(line)) {
                val items = mutableListOf<List<RichTextSpan>>()
                while (i < lines.size && NUMBERED_REGEX.matches(lines[i])) {
                    val content = NUMBERED_REGEX.matchEntire(lines[i])?.groupValues?.getOrNull(1)?.trim().orEmpty()
                    if (content.isNotEmpty()) items.add(parseInlineSpans(content))
                    i += 1
                }
                if (items.isNotEmpty()) blocks.add(RichBlock.NumberedList(items))
                continue
            }

            // Callout prefixes (Note:, Warning:, Tip:, Important:)
            val lower = trimmed.lowercase()
            if (lower.startsWith("note:") || lower.startsWith("warning:") || lower.startsWith("important:") || lower.startsWith("tip:") || lower.startsWith("caution:")) {
                val colonIdx = trimmed.indexOf(':')
                val label = stripInlineMarkers(trimmed.substring(0, colonIdx)).trim()
                val body = stripInlineMarkers(trimmed.substring(colonIdx + 1)).trim()
                val variant = when {
                    lower.startsWith("warning") || lower.startsWith("caution") -> "warning"
                    lower.startsWith("important") -> "danger"
                    lower.startsWith("tip") -> "success"
                    else -> "info"
                }
                if (body.isNotEmpty()) {
                    blocks.add(RichBlock.Callout(variant, label, body))
                    i += 1
                    continue
                }
            }

            // Sequential workflow line (Step 1 → Step 2 → Step 3)
            if ((trimmed.contains("→") || trimmed.contains("->")) && trimmed.split(Regex("→|->")).size >= 3) {
                val steps = trimmed.split(Regex("→|->")).map { stripInlineMarkers(it).trim() }.filter { it.isNotEmpty() }
                if (steps.size >= 3) {
                    blocks.add(RichBlock.Workflow(null, steps.take(MAX_WORKFLOW_STEPS)))
                    i += 1
                    continue
                }
            }

            // Standard paragraph (collect consecutive normal lines)
            val paraLines = mutableListOf<String>()
            while (i < lines.size) {
                val l = lines[i]
                val lt = l.trim()
                if (lt.isEmpty() ||
                    lt.startsWith("```") ||
                    lt.startsWith(">") ||
                    DIVIDER_REGEX.matches(l) ||
                    HEADING_REGEX.matches(lt) ||
                    BULLET_REGEX.matches(l) ||
                    NUMBERED_REGEX.matches(l) ||
                    (l.contains("|") && i + 1 < lines.size && TABLE_SEP_REGEX.matches(lines[i + 1].trim()))
                ) {
                    break
                }
                paraLines.add(l.trim())
                i += 1
            }
            val paraText = paraLines.joinToString("\n").trim()
            if (paraText.isNotEmpty()) {
                blocks.add(RichBlock.Paragraph(parseInlineSpans(paraText)))
            }
        }

        val isRich = blocks.any { it !is RichBlock.Paragraph } || blocks.size > 1
        return RichParsedResponse(blocks = blocks, isRichLayout = isRich)
    }

    fun parseInlineSpans(text: String): List<RichTextSpan> {
        return runCatching {
            val spans = mutableListOf<RichTextSpan>()
            var cursor = 0
            for (match in INLINE_TOKEN_REGEX.findAll(text)) {
                if (match.range.first > cursor) {
                    spans.add(RichTextSpan(text.substring(cursor, match.range.first)))
                }
                val g = match.groupValues
                when {
                    g.getOrNull(2).orEmpty().isNotEmpty() && g.getOrNull(3).orEmpty().isNotEmpty() -> {
                        val url = g[3].takeIf { isSafeHttpsUrl(it) }
                        spans.add(RichTextSpan(g[2], href = url))
                    }
                    g.getOrNull(4).orEmpty().isNotEmpty() -> spans.add(RichTextSpan(g[4], bold = true))
                    g.getOrNull(5).orEmpty().isNotEmpty() -> spans.add(RichTextSpan(g[5], bold = true))
                    g.getOrNull(6).orEmpty().isNotEmpty() -> spans.add(RichTextSpan(g[6], strike = true))
                    g.getOrNull(7).orEmpty().isNotEmpty() -> spans.add(RichTextSpan(g[7], code = true))
                    g.getOrNull(8).orEmpty().isNotEmpty() -> spans.add(RichTextSpan(g[8], italic = true))
                    else -> spans.add(RichTextSpan(match.value))
                }
                cursor = match.range.last + 1
            }
            if (cursor < text.length) {
                spans.add(RichTextSpan(text.substring(cursor)))
            }
            if (spans.isEmpty()) listOf(RichTextSpan(stripInlineMarkers(text))) else spans
        }.getOrElse {
            listOf(RichTextSpan(text))
        }
    }

    fun stripInlineMarkers(text: String): String {
        return runCatching {
            text
                .replace(Regex("\\[([^\\]]+)\\]\\(([^)]+)\\)"), "$1")
                .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
                .replace(Regex("__([^_]+)__"), "$1")
                .replace(Regex("~~([^~]+)~~"), "$1")
                .replace(Regex("`([^`]+)`"), "$1")
                .replace(Regex("(?<!\\*)\\*([^*\\n]+)\\*(?!\\*)"), "$1")
                .replace(Regex("^#{1,4}\\s+"), "")
                .trim()
        }.getOrDefault(text.trim())
    }

    fun toPlainExportText(rawText: String): String {
        return runCatching {
            val parsed = parse(rawText)
        val out = mutableListOf<String>()
        parsed.blocks.forEach { block ->
            when (block) {
                is RichBlock.Heading -> out.add(block.text)
                is RichBlock.Paragraph -> out.add(block.spans.joinToString("") { it.text })
                is RichBlock.BulletList -> block.items.forEach { out.add("• " + it.joinToString("") { s -> s.text }) }
                is RichBlock.NumberedList -> block.items.forEachIndexed { idx, it -> out.add("${idx + 1}. " + it.joinToString("") { s -> s.text }) }
                is RichBlock.Quote -> out.add("\"${block.text}\"")
                is RichBlock.Callout -> out.add("${block.title}: ${block.body}")
                is RichBlock.Divider -> out.add("────────────────────────")
                is RichBlock.Table -> {
                    if (!block.title.isNullOrBlank()) out.add(block.title)
                    out.add(block.columns.joinToString(" | "))
                    block.rows.forEach { row -> out.add(row.joinToString(" | ")) }
                }
                is RichBlock.InfoCard -> {
                    out.add(block.title)
                    block.fields.forEach { out.add("  ${it.label}: ${it.value}") }
                }
                is RichBlock.MetricCard -> out.add("${block.label}: ${block.value}${block.unit?.let { " $it" }.orEmpty()}")
                is RichBlock.Chart -> {
                    out.add(block.title)
                    block.points.forEach { out.add("  ${it.label}: ${it.value} ${it.unit}".trimEnd()) }
                }
                is RichBlock.Workflow -> {
                    if (!block.title.isNullOrBlank()) out.add(block.title)
                    out.add(block.steps.joinToString(" -> "))
                }
                is RichBlock.Timeline -> {
                    if (!block.title.isNullOrBlank()) out.add(block.title)
                    block.events.forEach { (t, d) -> out.add("  $t — $d") }
                }
                is RichBlock.CodeBlock -> out.add(block.code)
                is RichBlock.SourceBadge -> out.add("Source: ${block.label}${block.page?.let { " (p.$it)" }.orEmpty()}")
                is RichBlock.Disclaimer -> out.add("Note: ${block.text}")
                is RichBlock.FallbackText -> out.add(block.text)
            }
        }
            out.joinToString("\n")
        }.getOrDefault(rawText)
    }

    private fun splitTableRow(line: String): List<String> {
        return line.trim()
            .removePrefix("|")
            .removeSuffix("|")
            .split("|")
            .map { it.trim() }
    }
}
