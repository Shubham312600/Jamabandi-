package com.example.data.portal

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure Kotlin OOXML (.docx and .xlsx) exporter and FileProvider direct-share helper.
 * Produces real standards-compliant Word/Excel files using java.util.zip (zero extra deps)
 * and supports direct sharing to WhatsApp, Bluetooth, Quick Share, Gmail, and Office apps.
 */
object NakalDocumentExporter {

    const val DOCX_MIME =
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    const val XLSX_MIME =
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    private const val DISCLAIMER_TEXT =
        "Informational Copy Only - Not a certified government Nakal. Verify official land records at jamabandi.nic.in."

    fun escapeXml(raw: String): String {
        val sb = StringBuilder(raw.length + 16)
        for (ch in raw) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> {
                    val code = ch.code
                    if (code == 0x9 || code == 0xA || code == 0xD || code >= 0x20) {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    /** Neutralizes spreadsheet formula injection (CWE-1236). */
    fun sanitizeSpreadsheetCell(raw: String): String {
        val cleaned = raw.filter { ch ->
            val code = ch.code
            code == 0x9 || code == 0xA || code == 0xD || code >= 0x20
        }
        return if (cleaned.isNotEmpty() && cleaned[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$cleaned"
        } else {
            cleaned
        }
    }

    private fun columnRef(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A' + (n % 26)))
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun writeZipEntries(entries: List<Pair<String, String>>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, content) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun wParagraph(
        text: String,
        bold: Boolean = false,
        sizeHalfPt: Int = 21,
        color: String = "0F2F4C",
        spaceAfter: Int = 90
    ): String {
        val b = if (bold) "<w:b/>" else ""
        return "<w:p><w:pPr><w:spacing w:after=\"$spaceAfter\"/></w:pPr>" +
            "<w:r><w:rPr><w:rFonts w:ascii=\"Calibri\" w:hAnsi=\"Calibri\" w:cs=\"Nirmala UI\"/>" +
            "$b<w:color w:val=\"$color\"/><w:sz w:val=\"$sizeHalfPt\"/><w:szCs w:val=\"$sizeHalfPt\"/></w:rPr>" +
            "<w:t xml:space=\"preserve\">${escapeXml(text)}</w:t></w:r></w:p>"
    }

    fun buildDocxBytes(
        title: String,
        sourceUrl: String = "https://jamabandi.nic.in/",
        metadataLine: String? = null,
        serverNotice: String? = null,
        bodyText: String? = null,
        tables: List<ParsedResultTable> = emptyList()
    ): ByteArray {
        val parts = mutableListOf<String>()
        parts += wParagraph(title.ifBlank { "Jamabandi Land Record" }, bold = true, sizeHalfPt = 30, color = "063B83", spaceAfter = 80)
        parts += wParagraph(DISCLAIMER_TEXT, bold = true, sizeHalfPt = 18, color = "92400E", spaceAfter = 90)
        if (!metadataLine.isNullOrBlank()) {
            parts += wParagraph(metadataLine, sizeHalfPt = 18, color = "376385", spaceAfter = 70)
        }
        if (sourceUrl.isNotBlank()) {
            parts += wParagraph("Source: $sourceUrl", sizeHalfPt = 17, color = "4E7394", spaceAfter = 70)
        }
        if (!serverNotice.isNullOrBlank()) {
            parts += wParagraph("Portal Notice: $serverNotice", sizeHalfPt = 18, color = "1F4F75", spaceAfter = 90)
        }
        if (!bodyText.isNullOrBlank()) {
            bodyText.lines().forEach { line ->
                val trimmed = line.trim()
                if (trimmed.isNotEmpty()) {
                    parts += wParagraph(trimmed, sizeHalfPt = 21, color = "0F2F4C", spaceAfter = 60)
                }
            }
        }

        tables.forEach { table ->
            if (table.headers.isEmpty() && table.rows.isEmpty()) return@forEach
            if (table.title.isNotBlank()) {
                parts += wParagraph(table.title, bold = true, sizeHalfPt = 24, color = "063B83", spaceAfter = 60)
            }
            val tbl = StringBuilder()
            tbl.append(
                "<w:tbl><w:tblPr><w:tblW w:w=\"0\" w:type=\"auto\"/><w:tblBorders>" +
                    "<w:top w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"9FC5E8\"/>" +
                    "<w:left w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"9FC5E8\"/>" +
                    "<w:bottom w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"9FC5E8\"/>" +
                    "<w:right w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"9FC5E8\"/>" +
                    "<w:insideH w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"CFE2F3\"/>" +
                    "<w:insideV w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"CFE2F3\"/>" +
                    "</w:tblBorders></w:tblPr>"
            )
            if (table.headers.isNotEmpty()) {
                tbl.append("<w:tr>")
                table.headers.forEach { h ->
                    tbl.append(
                        "<w:tc><w:tcPr><w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"E3F3FD\"/></w:tcPr>" +
                            wParagraph(h, bold = true, sizeHalfPt = 19, color = "063B83", spaceAfter = 20) +
                            "</w:tc>"
                    )
                }
                tbl.append("</w:tr>")
            }
            table.rows.forEach { row ->
                tbl.append("<w:tr>")
                val colCount = maxOf(table.headers.size, row.size)
                for (c in 0 until colCount) {
                    tbl.append(
                        "<w:tc>" +
                            wParagraph(row.getOrElse(c) { "" }, sizeHalfPt = 19, color = "0F2F4C", spaceAfter = 20) +
                            "</w:tc>"
                    )
                }
                tbl.append("</w:tr>")
            }
            tbl.append("</w:tbl>")
            parts += tbl.toString()
            parts += wParagraph("", sizeHalfPt = 12, spaceAfter = 80)
        }

        val stamped = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH).format(Date())
        parts += wParagraph("Generated: $stamped  •  $DISCLAIMER_TEXT", sizeHalfPt = 16, color = "64748B", spaceAfter = 40)

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    ${parts.joinToString("\n")}
    <w:sectPr>
      <w:pgSz w:w="16838" w:h="11906" w:orient="landscape"/>
      <w:pgMar w:top="720" w:right="720" w:bottom="720" w:left="720"/>
    </w:sectPr>
  </w:body>
</w:document>"""

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val docRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"/>"""

        return writeZipEntries(
            listOf(
                "[Content_Types].xml" to contentTypes,
                "_rels/.rels" to rootRels,
                "word/document.xml" to documentXml,
                "word/_rels/document.xml.rels" to docRels
            )
        )
    }

    fun buildXlsxBytes(
        title: String,
        sourceUrl: String = "https://jamabandi.nic.in/",
        metadataLine: String? = null,
        serverNotice: String? = null,
        bodyText: String? = null,
        tables: List<ParsedResultTable> = emptyList()
    ): ByteArray {
        val rows = mutableListOf<Pair<List<String>, Int>>()
        rows += listOf(title.ifBlank { "Jamabandi Land Record" }) to 1
        rows += listOf(DISCLAIMER_TEXT) to 3
        if (!metadataLine.isNullOrBlank()) rows += listOf(metadataLine) to 0
        if (sourceUrl.isNotBlank()) rows += listOf("Source: $sourceUrl") to 0
        if (!serverNotice.isNullOrBlank()) rows += listOf("Notice: $serverNotice") to 0
        if (!bodyText.isNullOrBlank()) {
            rows += listOf("") to 0
            bodyText.lines().forEach { line ->
                val trimmed = line.trim()
                if (trimmed.isNotEmpty()) rows += listOf(trimmed) to 0
            }
        }
        tables.forEach { table ->
            rows += listOf("") to 0
            if (table.title.isNotBlank()) rows += listOf(table.title) to 1
            if (table.headers.isNotEmpty()) rows += table.headers to 2
            table.rows.forEach { row -> rows += row to 0 }
        }

        val rowsXml = rows.mapIndexed { rIdx, (cells, styleIdx) ->
            val rNum = rIdx + 1
            val cellsXml = cells.mapIndexed { cIdx, cell ->
                val ref = "${columnRef(cIdx)}$rNum"
                val safe = escapeXml(sanitizeSpreadsheetCell(cell))
                "<c r=\"$ref\" t=\"inlineStr\" s=\"$styleIdx\"><is><t xml:space=\"preserve\">$safe</t></is></c>"
            }.joinToString("")
            "<row r=\"$rNum\">$cellsXml</row>"
        }.joinToString("\n")

        val sheetXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>
    $rowsXml
  </sheetData>
</worksheet>"""

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="3">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="12"/><color rgb="FF063B83"/><name val="Calibri"/></font>
    <font><b/><sz val="10"/><color rgb="FF92400E"/><name val="Calibri"/></font>
  </fonts>
  <fills count="4">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE3F3FD"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFEF3C7"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="4">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="0" fontId="2" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Jamabandi Nakal" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        return writeZipEntries(
            listOf(
                "[Content_Types].xml" to contentTypes,
                "_rels/.rels" to rootRels,
                "xl/workbook.xml" to workbookXml,
                "xl/_rels/workbook.xml.rels" to workbookRels,
                "xl/worksheets/sheet1.xml" to sheetXml,
                "xl/styles.xml" to stylesXml
            )
        )
    }

    suspend fun saveExportFile(
        context: Context,
        bytes: ByteArray,
        titleHint: String,
        ext: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = PortalPdfEngine.recordsDir(context)
            val safeBase = PortalPdfEngine.sanitizeFileName(titleHint)
            val file = PortalPdfEngine.generateUniqueRecordFile(
                dir = dir,
                baseName = "${safeBase}_${System.currentTimeMillis()}",
                ext = ext
            )
            FileOutputStream(file).use { out -> out.write(bytes) }
            file
        }
    }

    /**
     * Opens the Android system share sheet (Bluetooth, WhatsApp, Quick Share, Gmail, Drive, etc.)
     * using FileProvider with read permission grant.
     */
    fun shareDocumentFile(
        context: Context,
        file: File,
        mimeType: String,
        title: String
    ): Boolean {
        if (!file.exists() || !file.isFile) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TITLE, title)
                clipData = ClipData.newRawUri(title, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, context.getString(R.string.share_record_chooser))
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
