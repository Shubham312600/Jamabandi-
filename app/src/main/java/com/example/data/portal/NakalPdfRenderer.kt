package com.example.data.portal

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.max

/**
 * Renders a [NakalReport] into a crisp A4 Landscape (842 × 595 pt) vector PDF modeled after
 * the official informational Jamabandi Nakal layout with repeating steel-blue table headers,
 * nested owner/share/survey/area rows, Land Area Details, Remarks Details, subtle DRAFT
 * watermark, and exact "Page X of Y" footers.
 *
 * Uses Android's StaticLayout (HarfBuzz) so Devanagari conjuncts and matras shape accurately.
 */
object NakalPdfRenderer {

    private const val PAGE_WIDTH = 842
    private const val PAGE_HEIGHT = 595
    private const val MARGIN_X = 22f
    private const val MARGIN_TOP = 18f
    private const val FOOTER_HEIGHT = 34f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_X * 2f // 798f
    private const val CONTENT_BOTTOM = PAGE_HEIGHT - FOOTER_HEIGHT // 561f

    // Steel-blue government informational report palette
    private val COLOR_TITLE = Color.rgb(22, 36, 53)
    private val COLOR_TITLE_RULE = Color.rgb(42, 65, 88)
    private val COLOR_META_BG = Color.rgb(238, 243, 247)
    private val COLOR_META_BORDER = Color.rgb(194, 210, 224)
    private val COLOR_HEADER_BANNER = Color.rgb(92, 128, 158)
    private val COLOR_HEADER_COLS = Color.rgb(109, 143, 170)
    private val COLOR_SUMMARY_BG = Color.rgb(214, 227, 238)
    private val COLOR_ALT_ROW_BG = Color.rgb(248, 250, 252)
    private val COLOR_BORDER_OUTER = Color.rgb(122, 150, 174)
    private val COLOR_BORDER_INNER = Color.rgb(178, 196, 211)
    private val COLOR_TEXT_DARK = Color.rgb(24, 38, 52)
    private val COLOR_TEXT_MUTED = Color.rgb(108, 124, 140)
    private val COLOR_FOOTER_TEXT = Color.rgb(58, 75, 92)
    private val COLOR_DISCLAIMER_RED = Color.rgb(198, 40, 40)
    private val COLOR_WATERMARK = Color.argb(30, 88, 126, 158)

    fun renderToPdf(report: NakalReport, outputFile: File): Long {
        val totalPages = runLayoutPass(report, pdfDocument = null, knownTotalPages = 1)
        val pdfDocument = PdfDocument()
        try {
            runLayoutPass(report, pdfDocument = pdfDocument, knownTotalPages = max(1, totalPages))
            FileOutputStream(outputFile).use { out ->
                pdfDocument.writeTo(out)
            }
            return outputFile.length()
        } finally {
            pdfDocument.close()
        }
    }

    private fun runLayoutPass(
        report: NakalReport,
        pdfDocument: PdfDocument?,
        knownTotalPages: Int
    ): Int {
        val titlePaint = textPaint(COLOR_TITLE, 14f, bold = true)
        val subtitlePaint = textPaint(COLOR_TEXT_MUTED, 8.2f, bold = false)
        val metaLabelPaint = textPaint(COLOR_TEXT_DARK, 7.6f, bold = true)
        val metaValuePaint = textPaint(COLOR_TEXT_DARK, 7.6f, bold = false)
        val bannerPaint = textPaint(Color.WHITE, 8.6f, bold = true)
        val colHeaderPaint = textPaint(Color.WHITE, 7.3f, bold = true)
        val bodyPaint = textPaint(COLOR_TEXT_DARK, 7.1f, bold = false)
        val bodyBoldPaint = textPaint(COLOR_TEXT_DARK, 7.1f, bold = true)
        val mutedPaint = textPaint(COLOR_TEXT_MUTED, 7.0f, bold = false).apply { textSkewX = -0.15f }
        val smallPaint = textPaint(COLOR_TEXT_DARK, 6.6f, bold = false)
        val footerPaint = textPaint(COLOR_FOOTER_TEXT, 6.8f, bold = false)
        val disclaimerPaint = textPaint(COLOR_DISCLAIMER_RED, 6.4f, bold = false)
        val endMarkerPaint = textPaint(COLOR_TEXT_DARK, 9.0f, bold = true)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val outerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_BORDER_OUTER
            strokeWidth = 0.75f
        }
        val innerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_BORDER_INNER
            strokeWidth = 0.5f
        }
        val titleRulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_TITLE_RULE
            strokeWidth = 1.6f
        }
        val dashedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = COLOR_TEXT_DARK
            strokeWidth = 0.9f
            pathEffect = DashPathEffect(floatArrayOf(3f, 2.5f), 0f)
        }
        val watermarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_WATERMARK
            textSize = 98f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }

        var pageNumber = 0
        var activePage: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = MARGIN_TOP

        fun drawFooter(c: Canvas, pageNo: Int) {
            val fy = CONTENT_BOTTOM + 6f
            innerStroke.color = COLOR_BORDER_OUTER
            c.drawLine(MARGIN_X, fy, MARGIN_X + CONTENT_WIDTH, fy, innerStroke)
            innerStroke.color = COLOR_BORDER_INNER

            val genText = "Generated On: ${report.metadata.generatedOn.ifBlank { NakalReportParser.currentTimestamp() }}"
            c.drawText(genText, MARGIN_X, fy + 10.5f, footerPaint)

            val centerText = "Generated By: Jamabandi Utility (Informational)"
            val centerW = footerPaint.measureText(centerText)
            c.drawText(centerText, MARGIN_X + (CONTENT_WIDTH - centerW) / 2f, fy + 10.5f, footerPaint)

            val siteText = "Website: ${report.metadata.sourceWebsiteLabel.ifBlank { "jamabandi.nic.in" }}"
            val pageText = "Page $pageNo of $knownTotalPages"
            val pageW = footerPaint.measureText(pageText)
            c.drawText(pageText, MARGIN_X + CONTENT_WIDTH - pageW, fy + 10.5f, footerPaint)
            val siteW = footerPaint.measureText(siteText)
            c.drawText(siteText, MARGIN_X + CONTENT_WIDTH - pageW - siteW - 56f, fy + 10.5f, footerPaint)

            c.drawText(report.metadata.disclaimer, MARGIN_X, fy + 21.5f, disclaimerPaint)
        }

        fun drawWatermark(c: Canvas) {
            c.save()
            c.translate(PAGE_WIDTH / 2f, PAGE_HEIGHT / 2f + 16f)
            c.rotate(-26f)
            c.drawText("DRAFT", 0f, 0f, watermarkPaint)
            c.restore()
        }

        fun finishCurrentPage() {
            val c = canvas
            if (c != null) {
                drawWatermark(c)
                drawFooter(c, pageNumber)
            }
            if (pdfDocument != null && activePage != null) {
                pdfDocument.finishPage(activePage)
            }
            activePage = null
            canvas = null
        }

        fun startNewPage() {
            if (pageNumber > 0) finishCurrentPage()
            pageNumber++
            if (pdfDocument != null) {
                val p = pdfDocument.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                )
                activePage = p
                canvas = p.canvas
                canvas?.drawColor(Color.WHITE)
            }
            y = MARGIN_TOP
        }

        // First page header: title + rule + metadata band
        startNewPage()
        run {
            val titleLayout = makeLayout(report.metadata.title, titlePaint, CONTENT_WIDTH.toInt(), Layout.Alignment.ALIGN_CENTER)
            canvas?.let { c -> drawLayout(c, titleLayout, MARGIN_X, y) }
            y += titleLayout.height + 2f
            if (report.metadata.subtitle.isNotBlank()) {
                val subLayout = makeLayout(report.metadata.subtitle, subtitlePaint, CONTENT_WIDTH.toInt(), Layout.Alignment.ALIGN_CENTER)
                canvas?.let { c -> drawLayout(c, subLayout, MARGIN_X, y) }
                y += subLayout.height + 2f
            }
            y += 3f
            canvas?.drawLine(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y, titleRulePaint)
            y += 8f

            val meta = report.metadata
            val hasMetaFields = listOf(
                meta.district, meta.tehsil, meta.village, meta.lgdCode, meta.hadbastNo,
                meta.year, meta.khewatNo, meta.tarafOrPatti, meta.totalAreaLabel
            ).any { it.isNotBlank() }

            if (hasMetaFields || meta.digitalRorNote.isNotBlank()) {
                val boxTop = y
                val row1Pairs = listOf(
                    "जिला:" to meta.district.ifBlank { "NA" },
                    "तहसील:" to meta.tehsil.ifBlank { "NA" },
                    "गाँव:" to meta.village.ifBlank { "NA" },
                    "एल.जी.डी. कोड:" to meta.lgdCode.ifBlank { "NA" },
                    "हदबस्त न.:" to meta.hadbastNo.ifBlank { "NA" },
                    "जमाबंदी वर्ष:" to meta.year.ifBlank { "NA" }
                )
                val row2Pairs = buildList {
                    add("खेवट:" to meta.khewatNo.ifBlank { "NA" })
                    add("नाम तरफ़ / पट्टी:" to meta.tarafOrPatti.ifBlank { "NA" })
                    add("क्षेत्रफल / रकबा:" to meta.totalAreaLabel.ifBlank { "NA" })
                    if (meta.totalAreaSqM.isNotBlank()) {
                        add("क्षेत्रफल (वर्ग मीटर):" to meta.totalAreaSqM)
                    } else if (meta.digitalRorNote.isNotBlank()) {
                        add("डिजिटल ROR:" to meta.digitalRorNote)
                    }
                }
                val r1H = measureMetaRow(row1Pairs, CONTENT_WIDTH - 12f, metaLabelPaint, metaValuePaint)
                val r2H = measureMetaRow(row2Pairs, CONTENT_WIDTH - 12f, metaLabelPaint, metaValuePaint)
                val boxH = r1H + r2H + 12f
                fillPaint.color = COLOR_META_BG
                canvas?.drawRect(MARGIN_X, boxTop, MARGIN_X + CONTENT_WIDTH, boxTop + boxH, fillPaint)
                outerStroke.color = COLOR_META_BORDER
                canvas?.drawRect(MARGIN_X, boxTop, MARGIN_X + CONTENT_WIDTH, boxTop + boxH, outerStroke)
                outerStroke.color = COLOR_BORDER_OUTER
                canvas?.let { c ->
                    drawMetaRow(c, row1Pairs, MARGIN_X + 6f, boxTop + 5f, CONTENT_WIDTH - 12f, metaLabelPaint, metaValuePaint)
                    drawMetaRow(c, row2Pairs, MARGIN_X + 6f, boxTop + 7f + r1H, CONTENT_WIDTH - 12f, metaLabelPaint, metaValuePaint)
                }
                y = boxTop + boxH + 8f
            }
        }

        // Main Jamabandi 5-column table with nested owner sub-table (matches attached PDF pages 1-4)
        if (report.mainRows.isNotEmpty()) {
            val col1W = 60f   // खेवट न.
            val col2W = 54f   // खतौनी न.
            val col3W = 86f   // मुरब्बा//खसरा-किला
            val col4W = 492f  // खेवटवार मालिकों का विवरण (nested 3-column table)
            val col5W = CONTENT_WIDTH - (col1W + col2W + col3W + col4W) // 106f विवरण सहित काश्तकार

            val subCol1W = col4W * 0.42f // स्वामी का नाम + हिस्सा
            val subCol2W = col4W * 0.30f // सर्वे नंबर / खसरा-किला / यू एल पिन
            val subCol3W = col4W - subCol1W - subCol2W // रकबा व किस्म

            fun drawMainHeader(showBanner: Boolean) {
                if (showBanner) {
                    val bannerH = 18f
                    fillPaint.color = COLOR_HEADER_BANNER
                    canvas?.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + bannerH, fillPaint)
                    canvas?.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + bannerH, outerStroke)
                    canvas?.let { c ->
                        val l = makeLayout("जमाबंदी", bannerPaint, CONTENT_WIDTH.toInt(), Layout.Alignment.ALIGN_CENTER)
                        drawLayout(c, l, MARGIN_X, y + (bannerH - l.height) / 2f)
                    }
                    y += bannerH
                }
                val hdrH = 30f
                val xs = floatArrayOf(MARGIN_X, MARGIN_X + col1W, MARGIN_X + col1W + col2W, MARGIN_X + col1W + col2W + col3W, MARGIN_X + col1W + col2W + col3W + col4W, MARGIN_X + CONTENT_WIDTH)
                val labels = arrayOf("1\nखेवट न.", "2\nखतौनी न.", "3\nमुरब्बा//\nखसरा-किला", "4\nखेवटवार मालिकों का विवरण", "5\nविवरण सहित काश्तकार")
                fillPaint.color = COLOR_HEADER_COLS
                canvas?.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + hdrH, fillPaint)
                canvas?.let { c ->
                    for (i in 0 until 5) {
                        val cw = xs[i + 1] - xs[i]
                        val l = makeLayout(labels[i], colHeaderPaint, (cw - 6f).toInt().coerceAtLeast(10), Layout.Alignment.ALIGN_CENTER)
                        drawLayout(c, l, xs[i] + 3f, y + (hdrH - l.height) / 2f)
                        if (i > 0) {
                            innerStroke.color = Color.WHITE
                            c.drawLine(xs[i], y, xs[i], y + hdrH, innerStroke)
                            innerStroke.color = COLOR_BORDER_INNER
                        }
                    }
                    c.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + hdrH, outerStroke)
                }
                y += hdrH
            }

            fun drawNestedSubHeader() {
                val subX = MARGIN_X + col1W + col2W + col3W + 4f
                val subW = col4W - 8f
                val h = 16f
                fillPaint.color = COLOR_HEADER_COLS
                canvas?.let { c ->
                    c.drawRect(subX, y, subX + subW, y + h, fillPaint)
                    val s1 = makeLayout("स्वामी का नाम", colHeaderPaint, (subCol1W - 8f).toInt(), Layout.Alignment.ALIGN_CENTER)
                    val s2 = makeLayout("सर्वे नंबर / खसरा-किला / यू एल पिन", colHeaderPaint, (subCol2W - 8f).toInt(), Layout.Alignment.ALIGN_CENTER)
                    val s3 = makeLayout("रकबा", colHeaderPaint, (subCol3W - 12f).toInt(), Layout.Alignment.ALIGN_CENTER)
                    drawLayout(c, s1, subX + 2f, y + (h - s1.height) / 2f)
                    drawLayout(c, s2, subX + subCol1W + 2f, y + (h - s2.height) / 2f)
                    drawLayout(c, s3, subX + subCol1W + subCol2W + 2f, y + (h - s3.height) / 2f)
                    innerStroke.color = Color.WHITE
                    c.drawLine(subX + subCol1W, y, subX + subCol1W, y + h, innerStroke)
                    c.drawLine(subX + subCol1W + subCol2W, y, subX + subCol1W + subCol2W, y + h, innerStroke)
                    innerStroke.color = COLOR_BORDER_INNER
                }
                y += h
            }

            fun ensureMainRowSpace(needed: Float, showSubHeaderOnBreak: Boolean) {
                if (y + needed > CONTENT_BOTTOM) {
                    startNewPage()
                    drawMainHeader(showBanner = false)
                    if (showSubHeaderOnBreak) drawNestedSubHeader()
                }
            }

            if (y + 85f > CONTENT_BOTTOM) startNewPage()
            drawMainHeader(showBanner = true)

            val outerXs = floatArrayOf(
                MARGIN_X,
                MARGIN_X + col1W,
                MARGIN_X + col1W + col2W,
                MARGIN_X + col1W + col2W + col3W,
                MARGIN_X + col1W + col2W + col3W + col4W,
                MARGIN_X + CONTENT_WIDTH
            )

            for (row in report.mainRows) {
                val owners = if (row.owners.isNotEmpty()) row.owners else listOf(NakalOwnerEntry("NA"))
                var firstChunkForRow = true

                // Pre-split very tall single owner entry safely if needed
                ensureMainRowSpace(44f, showSubHeaderOnBreak = false)
                var rowBandTop = y
                drawNestedSubHeader()

                val subX = MARGIN_X + col1W + col2W + col3W + 4f
                val subW = col4W - 8f

                fun closeBandBorders(topY: Float, bottomY: Float, showLeftMeta: Boolean) {
                    canvas?.let { c ->
                        if (showLeftMeta) {
                            val k1 = makeLayout(row.khewatNo.ifBlank { "NA" }, bodyPaint, (col1W - 6f).toInt(), Layout.Alignment.ALIGN_CENTER)
                            val k2 = makeLayout(row.khatauniNo.ifBlank { "NA" }, if (row.khatauniNo == "NA") mutedPaint else bodyPaint, (col2W - 6f).toInt(), Layout.Alignment.ALIGN_CENTER)
                            val k3 = makeLayout(row.murabbaKhasra.ifBlank { "NA" }, bodyPaint, (col3W - 6f).toInt(), Layout.Alignment.ALIGN_CENTER)
                            val k5 = makeLayout(row.cultivator.ifBlank { "NA" }, if (row.cultivator == "NA") mutedPaint else bodyPaint, (col5W - 6f).toInt(), Layout.Alignment.ALIGN_CENTER)
                            drawLayout(c, k1, outerXs[0] + 3f, topY + 6f)
                            drawLayout(c, k2, outerXs[1] + 3f, topY + 6f)
                            drawLayout(c, k3, outerXs[2] + 3f, topY + 6f)
                            drawLayout(c, k5, outerXs[4] + 3f, topY + 6f)
                        }
                        for (x in outerXs) {
                            c.drawLine(x, topY, x, bottomY, outerStroke)
                        }
                        c.drawLine(MARGIN_X, bottomY, MARGIN_X + CONTENT_WIDTH, bottomY, outerStroke)
                    }
                }

                for (owner in owners) {
                    val ownerFullText = buildString {
                        append(owner.ownerName.ifBlank { "NA" })
                        if (owner.shareText.isNotBlank()) {
                            append("\n")
                            append(owner.shareText)
                        }
                    }
                    val o1 = makeLayout(ownerFullText, bodyBoldPaint, (subCol1W - 10f).toInt().coerceAtLeast(24), Layout.Alignment.ALIGN_NORMAL)
                    val o2 = makeLayout(owner.surveyOrUlpin.ifBlank { "—" }, bodyPaint, (subCol2W - 10f).toInt().coerceAtLeast(24), Layout.Alignment.ALIGN_CENTER)
                    val o3 = makeLayout(owner.areaText.ifBlank { "—" }, bodyPaint, (subCol3W - 14f).toInt().coerceAtLeast(24), Layout.Alignment.ALIGN_CENTER)
                    val bodyH = maxOf(o1.height, o2.height, o3.height).toFloat() + 10f
                    val hasSummary = owner.kittaCount.isNotBlank() || owner.totalAreaText.isNotBlank()
                    val summaryH = if (hasSummary) 15f else 0f
                    val entryTotalH = (bodyH + summaryH).coerceAtMost(CONTENT_BOTTOM - MARGIN_TOP - 60f)

                    if (y + entryTotalH > CONTENT_BOTTOM) {
                        closeBandBorders(rowBandTop, y + 4f, showLeftMeta = firstChunkForRow)
                        firstChunkForRow = false
                        startNewPage()
                        drawMainHeader(showBanner = false)
                        rowBandTop = y
                        drawNestedSubHeader()
                    }

                    val eTop = y
                    canvas?.let { c ->
                        drawLayout(c, o1, subX + 4f, eTop + 5f)
                        drawLayout(c, o2, subX + subCol1W + 4f, eTop + 5f)
                        drawLayout(c, o3, subX + subCol1W + subCol2W + 4f, eTop + 5f)
                        c.drawLine(subX + subCol1W, eTop, subX + subCol1W, eTop + bodyH, innerStroke)
                        c.drawLine(subX + subCol1W + subCol2W, eTop, subX + subCol1W + subCol2W, eTop + bodyH, innerStroke)
                        c.drawRect(subX, eTop, subX + subW, eTop + bodyH, innerStroke)
                    }
                    y += bodyH

                    if (hasSummary) {
                        fillPaint.color = COLOR_SUMMARY_BG
                        canvas?.let { c ->
                            c.drawRect(subX + subCol1W, y, subX + subW, y + summaryH, fillPaint)
                            c.drawRect(subX + subCol1W, y, subX + subW, y + summaryH, innerStroke)
                            val kittaText = if (owner.kittaCount.isNotBlank()) "कुल कित्ते : ${owner.kittaCount}" else ""
                            val totAreaText = if (owner.totalAreaText.isNotBlank()) "कुल रकबा : ${owner.totalAreaText}" else ""
                            if (kittaText.isNotBlank()) {
                                val kl = makeLayout(kittaText, bodyBoldPaint, (subCol2W - 8f).toInt(), Layout.Alignment.ALIGN_CENTER)
                                drawLayout(c, kl, subX + subCol1W + 4f, y + (summaryH - kl.height) / 2f)
                            }
                            if (totAreaText.isNotBlank()) {
                                val tl = makeLayout(totAreaText, bodyBoldPaint, (subCol3W - 12f).toInt(), Layout.Alignment.ALIGN_CENTER)
                                drawLayout(c, tl, subX + subCol1W + subCol2W + 2f, y + (summaryH - tl.height) / 2f)
                            }
                            c.drawLine(subX + subCol1W + subCol2W, y, subX + subCol1W + subCol2W, y + summaryH, innerStroke)
                        }
                        y += summaryH
                    }
                    y += 1.5f
                }

                // Ensure minimum height for left meta columns (khewat/khatauni/khasra/cultivator)
                val metaMinH = maxOf(
                    makeLayout(row.khewatNo.ifBlank { "NA" }, bodyPaint, (col1W - 6f).toInt(), Layout.Alignment.ALIGN_CENTER).height,
                    makeLayout(row.murabbaKhasra.ifBlank { "NA" }, bodyPaint, (col3W - 6f).toInt(), Layout.Alignment.ALIGN_CENTER).height,
                    makeLayout(row.cultivator.ifBlank { "NA" }, bodyPaint, (col5W - 6f).toInt(), Layout.Alignment.ALIGN_CENTER).height
                ) + 12f
                if (y - rowBandTop < metaMinH) {
                    y = rowBandTop + metaMinH
                }
                closeBandBorders(rowBandTop, y + 4f, showLeftMeta = firstChunkForRow)
                y += 10f
            }
        }

        // Section 2: LAND AREA DETAILS (रकबा, सिंचाई व लगान विवरण) — preserves Form 10 cols 6,8,9,10,11!
        if (report.landDetails.isNotEmpty() || report.mainRows.isNotEmpty()) {
            val cols = listOf(
                "क्र. सं." to 34f,
                "खसरा संख्या / सर्वे संख्या" to 92f,
                "रकबा" to 90f,
                "किस्म जमीन / भूमि प्रकार" to 108f,
                "कुआँ / सिंचाई साधन" to 96f,
                "लगान / दर" to 90f,
                "हिस्सा / पैमाना" to 132f,
                "माल व सवई मांग / विवरण" to (CONTENT_WIDTH - (34f + 92f + 90f + 108f + 96f + 90f + 132f))
            )

            fun drawLandHeader() {
                drawSectionBanner(canvas, "LAND AREA DETAILS (रकबा, सिंचाई व लगान विवरण)", MARGIN_X, y, CONTENT_WIDTH, bannerPaint, fillPaint, outerStroke)
                y += 17f
                drawColumnHeaderBar(canvas, cols, MARGIN_X, y, 22f, colHeaderPaint, fillPaint, outerStroke, innerStroke)
                y += 22f
            }

            if (y + 58f > CONTENT_BOTTOM) startNewPage()
            drawLandHeader()

            if (report.landDetails.isEmpty()) {
                val emptyH = 22f
                canvas?.let { c ->
                    c.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + emptyH, outerStroke)
                    val l = makeLayout("NA — No separate plot details available", mutedPaint, CONTENT_WIDTH.toInt() - 12, Layout.Alignment.ALIGN_CENTER)
                    drawLayout(c, l, MARGIN_X + 6f, y + (emptyH - l.height) / 2f)
                }
                y += emptyH + 10f
            } else {
                report.landDetails.forEachIndexed { idx, item ->
                    val values = listOf(
                        item.serialNo.ifBlank { (idx + 1).toString() },
                        item.khasraNo.ifBlank { "—" },
                        listOf(item.areaPrimary, item.areaSecondary).filter { it.isNotBlank() }.joinToString("\n").ifBlank { "—" },
                        listOf(item.landType, item.landSubType).filter { it.isNotBlank() }.joinToString(" / ").ifBlank { "—" },
                        item.irrigation.ifBlank { "NA" },
                        item.rentOrRate.ifBlank { "NA" },
                        item.shareMethod.ifBlank { "NA" },
                        listOf(item.demandMalSawai, item.unitOrFlags, item.locationNote).filter { it.isNotBlank() }.joinToString("\n").ifBlank { "NA" }
                    )
                    val layouts = values.mapIndexed { cIdx, txt ->
                        val p = if (txt == "NA" || txt == "—") mutedPaint else smallPaint
                        val align = if (cIdx <= 1) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL
                        makeLayout(txt, p, (cols[cIdx].second - 8f).toInt().coerceAtLeast(16), align)
                    }
                    val rowH = (layouts.maxOfOrNull { it.height } ?: 12) + 8f
                    if (y + rowH > CONTENT_BOTTOM) {
                        startNewPage()
                        drawLandHeader()
                    }
                    if (idx % 2 == 1) {
                        fillPaint.color = COLOR_ALT_ROW_BG
                        canvas?.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + rowH, fillPaint)
                    }
                    canvas?.let { c ->
                        var cx = MARGIN_X
                        layouts.forEachIndexed { cIdx, layout ->
                            drawLayout(c, layout, cx + 4f, y + (rowH - layout.height) / 2f)
                            cx += cols[cIdx].second
                            if (cIdx < cols.lastIndex) {
                                c.drawLine(cx, y, cx, y + rowH, innerStroke)
                            }
                        }
                        c.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + rowH, outerStroke)
                    }
                    y += rowH
                }
                y += 10f
            }
        }

        // Section 3: REMARKS DETAILS (रिमार्क्स / अभियुक्ति विवरण) — chunks tall remark blocks cleanly across pages!
        if (report.remarks.isNotEmpty() || report.mainRows.isNotEmpty()) {
            val rCols = listOf(
                "क्र. सं." to 34f,
                "ब्लॉक / तकसीम विवरण" to 116f,
                "विलेख / रजिस्ट्रेशन विवरण" to 256f,
                "म्यूटेशन / इंतकाल विवरण" to 124f,
                "ऋण संबंधी विवरण" to 104f,
                "अन्य अभियुक्ति विवरण" to (CONTENT_WIDTH - (34f + 116f + 256f + 124f + 104f))
            )

            fun drawRemarksHeader() {
                drawSectionBanner(canvas, "REMARKS DETAILS (रिमार्क्स / अभियुक्ति विवरण)", MARGIN_X, y, CONTENT_WIDTH, bannerPaint, fillPaint, outerStroke)
                y += 17f
                drawColumnHeaderBar(canvas, rCols, MARGIN_X, y, 22f, colHeaderPaint, fillPaint, outerStroke, innerStroke)
                y += 22f
            }

            if (y + 58f > CONTENT_BOTTOM) startNewPage()
            drawRemarksHeader()

            if (report.remarks.isEmpty()) {
                val emptyH = 22f
                canvas?.let { c ->
                    c.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + emptyH, outerStroke)
                    val l = makeLayout("NA — No records found", mutedPaint, CONTENT_WIDTH.toInt() - 12, Layout.Alignment.ALIGN_CENTER)
                    drawLayout(c, l, MARGIN_X + 6f, y + (emptyH - l.height) / 2f)
                }
                y += emptyH + 10f
            } else {
                // Split multi-line remark entries across pages so zero lines ever clip
                for (rRow in report.remarks) {
                    val colQueues = arrayOf(
                        ArrayDeque(rRow.blockDetail.lines().filter { it.isNotBlank() }),
                        ArrayDeque(rRow.deedRegistration.lines().filter { it.isNotBlank() }),
                        ArrayDeque(rRow.mutationDetail.lines().filter { it.isNotBlank() }),
                        ArrayDeque(rRow.loanDetail.lines().filter { it.isNotBlank() }),
                        ArrayDeque(rRow.otherRemarks.lines().filter { it.isNotBlank() })
                    )
                    var chunkIdx = 0
                    while (colQueues.any { it.isNotEmpty() } || chunkIdx == 0) {
                        if (y + 42f > CONTENT_BOTTOM) {
                            startNewPage()
                            drawRemarksHeader()
                        }
                        val usableH = (CONTENT_BOTTOM - y - 10f).coerceAtLeast(32f)
                        val chunkTexts = Array(5) { "" }
                        for (qIdx in 0 until 5) {
                            val queue = colQueues[qIdx]
                            if (queue.isEmpty()) continue
                            val colW = (rCols[qIdx + 1].second - 8f).toInt().coerceAtLeast(24)
                            val picked = StringBuilder()
                            while (queue.isNotEmpty()) {
                                val candidate = if (picked.isEmpty()) queue.first() else "$picked\n${queue.first()}"
                                val testH = makeLayout(candidate, smallPaint, colW, Layout.Alignment.ALIGN_NORMAL).height
                                if (testH <= usableH || picked.isEmpty()) {
                                    if (picked.isNotEmpty()) picked.append('\n')
                                    picked.append(queue.removeFirst())
                                    if (testH > usableH) break
                                } else {
                                    break
                                }
                            }
                            chunkTexts[qIdx] = picked.toString()
                        }

                        val serialText = if (chunkIdx == 0) rRow.serialNo else "${rRow.serialNo} (cont.)"
                        val allValues = listOf(serialText) + chunkTexts.toList()
                        val layouts = allValues.mapIndexed { i, txt ->
                            val isEmpty = txt.isBlank()
                            val display = if (isEmpty && chunkIdx == 0) "NA" else txt
                            val p = if (display == "NA") mutedPaint else smallPaint
                            val align = if (i == 0) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL
                            makeLayout(display, p, (rCols[i].second - 8f).toInt().coerceAtLeast(16), align)
                        }
                        val rowH = ((layouts.maxOfOrNull { it.height } ?: 12) + 8f).coerceAtLeast(20f)
                        canvas?.let { c ->
                            var cx = MARGIN_X
                            layouts.forEachIndexed { i, l ->
                                drawLayout(c, l, cx + 4f, y + 4f)
                                cx += rCols[i].second
                                if (i < rCols.lastIndex) {
                                    c.drawLine(cx, y, cx, y + rowH, innerStroke)
                                }
                            }
                            c.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + rowH, outerStroke)
                        }
                        y += rowH
                        chunkIdx++
                        if (colQueues.any { it.isNotEmpty() }) {
                            startNewPage()
                            drawRemarksHeader()
                        }
                    }
                }
                y += 10f
            }
        }

        // Section 4: Generic fallback tables (e.g. Mutation / Girdawari / Court Cases) in the exact same steel-blue theme
        for ((tIdx, tbl) in report.fallbackTables.withIndex()) {
            val colCount = max(tbl.headers.size, tbl.rows.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
            val colW = CONTENT_WIDTH / colCount
            val cols = (0 until colCount).map { i ->
                (tbl.headers.getOrElse(i) { "Col ${i + 1}" }.ifBlank { "Col ${i + 1}" }) to colW
            }

            fun drawGenericHeader() {
                drawSectionBanner(
                    canvas,
                    tbl.title.ifBlank { "Record Table ${tIdx + 1}" },
                    MARGIN_X, y, CONTENT_WIDTH, bannerPaint, fillPaint, outerStroke
                )
                y += 17f
                drawColumnHeaderBar(canvas, cols, MARGIN_X, y, 22f, colHeaderPaint, fillPaint, outerStroke, innerStroke)
                y += 22f
            }

            if (y + 60f > CONTENT_BOTTOM) startNewPage()
            drawGenericHeader()

            tbl.rows.forEachIndexed { rIdx, row ->
                val layouts = (0 until colCount).map { cIdx ->
                    val txt = row.getOrElse(cIdx) { "" }.ifBlank { "—" }
                    makeLayout(txt, smallPaint, (colW - 6f).toInt().coerceAtLeast(16), Layout.Alignment.ALIGN_NORMAL)
                }
                val rowH = ((layouts.maxOfOrNull { it.height } ?: 12) + 7f).coerceAtLeast(18f)
                if (y + rowH > CONTENT_BOTTOM) {
                    startNewPage()
                    drawGenericHeader()
                }
                if (rIdx % 2 == 1) {
                    fillPaint.color = COLOR_ALT_ROW_BG
                    canvas?.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + rowH, fillPaint)
                }
                canvas?.let { c ->
                    var cx = MARGIN_X
                    layouts.forEachIndexed { cIdx, l ->
                        drawLayout(c, l, cx + 3f, y + 3.5f)
                        cx += colW
                        if (cIdx < colCount - 1) c.drawLine(cx, y, cx, y + rowH, innerStroke)
                    }
                    c.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + rowH, outerStroke)
                }
                y += rowH
            }
            y += 10f
        }

        // Ending marker "।। जमाबंदी समाप्त ।।" matching Page 4 of reference PDF
        if (y + 42f > CONTENT_BOTTOM) startNewPage()
        y += 8f
        val markerW = 148f
        val markerStartX = MARGIN_X + (CONTENT_WIDTH - markerW) / 2f
        canvas?.drawLine(markerStartX, y, markerStartX + markerW, y, dashedPaint)
        y += 5f
        val endLayout = makeLayout(report.endingMarker, endMarkerPaint, CONTENT_WIDTH.toInt(), Layout.Alignment.ALIGN_CENTER)
        canvas?.let { c -> drawLayout(c, endLayout, MARGIN_X, y) }
        y += endLayout.height + 5f
        canvas?.drawLine(markerStartX, y, markerStartX + markerW, y, dashedPaint)
        y += 10f

        if (report.portalNote.isNotBlank()) {
            val noteLayout = makeLayout(report.portalNote, smallPaint, CONTENT_WIDTH.toInt() - 12, Layout.Alignment.ALIGN_NORMAL)
            if (y + noteLayout.height + 6f > CONTENT_BOTTOM) startNewPage()
            canvas?.let { c -> drawLayout(c, noteLayout, MARGIN_X + 6f, y) }
        }

        finishCurrentPage()
        return max(1, pageNumber)
    }

    private fun drawSectionBanner(
        canvas: Canvas?,
        title: String,
        x: Float,
        y: Float,
        width: Float,
        textPaint: TextPaint,
        fillPaint: Paint,
        borderPaint: Paint
    ) {
        val h = 17f
        fillPaint.color = COLOR_HEADER_BANNER
        canvas?.let { c ->
            c.drawRect(x, y, x + width, y + h, fillPaint)
            c.drawRect(x, y, x + width, y + h, borderPaint)
            val l = makeLayout(title, textPaint, width.toInt() - 12, Layout.Alignment.ALIGN_CENTER)
            drawLayout(c, l, x + 6f, y + (h - l.height) / 2f)
        }
    }

    private fun drawColumnHeaderBar(
        canvas: Canvas?,
        cols: List<Pair<String, Float>>,
        startX: Float,
        y: Float,
        height: Float,
        textPaint: TextPaint,
        fillPaint: Paint,
        outerBorder: Paint,
        innerBorder: Paint
    ) {
        val totalW = cols.sumOf { it.second.toDouble() }.toFloat()
        fillPaint.color = COLOR_HEADER_COLS
        canvas?.let { c ->
            c.drawRect(startX, y, startX + totalW, y + height, fillPaint)
            var cx = startX
            cols.forEachIndexed { idx, (label, w) ->
                val l = makeLayout(label, textPaint, (w - 6f).toInt().coerceAtLeast(12), Layout.Alignment.ALIGN_CENTER)
                drawLayout(c, l, cx + 3f, y + (height - l.height) / 2f)
                cx += w
                if (idx < cols.lastIndex) {
                    innerBorder.color = Color.WHITE
                    c.drawLine(cx, y, cx, y + height, innerBorder)
                    innerBorder.color = COLOR_BORDER_INNER
                }
            }
            c.drawRect(startX, y, startX + totalW, y + height, outerBorder)
        }
    }

    private fun measureMetaRow(
        pairs: List<Pair<String, String>>,
        totalWidth: Float,
        labelPaint: TextPaint,
        valuePaint: TextPaint
    ): Float {
        if (pairs.isEmpty()) return 0f
        val cellW = totalWidth / pairs.size
        return pairs.maxOf { (k, v) ->
            val combined = "$k $v"
            val h = makeLayout(combined, valuePaint, (cellW - 8f).toInt().coerceAtLeast(24), Layout.Alignment.ALIGN_NORMAL).height
            max(h.toFloat(), ceil(labelPaint.textSize * 1.45f))
        }
    }

    private fun drawMetaRow(
        canvas: Canvas,
        pairs: List<Pair<String, String>>,
        startX: Float,
        y: Float,
        totalWidth: Float,
        labelPaint: TextPaint,
        valuePaint: TextPaint
    ) {
        if (pairs.isEmpty()) return
        val cellW = totalWidth / pairs.size
        pairs.forEachIndexed { idx, (label, value) ->
            val cx = startX + idx * cellW
            val labelW = labelPaint.measureText("$label ")
            canvas.drawText(label, cx + 2f, y + labelPaint.textSize + 1f, labelPaint)
            val valWidth = (cellW - labelW - 8f).toInt().coerceAtLeast(20)
            val valLayout = makeLayout(
                value,
                if (value == "NA") valuePaint.apply { color = COLOR_TEXT_MUTED } else valuePaint.apply { color = COLOR_TEXT_DARK },
                valWidth,
                Layout.Alignment.ALIGN_NORMAL
            )
            drawLayout(canvas, valLayout, cx + labelW + 3f, y + 1f)
            valuePaint.color = COLOR_TEXT_DARK
        }
    }

    private fun makeLayout(
        text: String,
        paint: TextPaint,
        widthPx: Int,
        alignment: Layout.Alignment
    ): StaticLayout {
        val safeWidth = widthPx.coerceAtLeast(16)
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, safeWidth)
            .setAlignment(alignment)
            .setLineSpacing(1.2f, 1.0f)
            .setIncludePad(false)
            .build()
    }

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun textPaint(color: Int, sizePt: Float, bold: Boolean): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = sizePt
            this.isFakeBoldText = bold
        }
    }
}
