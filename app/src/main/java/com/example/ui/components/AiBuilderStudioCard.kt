package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AiRepository
import com.example.ai.BuiltDocumentResult
import com.example.ai.GeneratedVisualResult
import com.example.auth.GoogleDriveManager
import com.example.data.portal.NakalDocumentExporter
import com.example.data.portal.ParsedResultTable
import com.example.data.portal.PortalPdfEngine
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

@Composable
fun AiBuilderStudioCard(
    aiRepository: AiRepository,
    isHindi: Boolean,
    isDark: Boolean,
    primaryInk: Color,
    mutedInk: Color,
    cardBg: Color,
    cardBorder: Color,
    onNotice: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableStateOf("visual") }

    // Visual (SVG) Designer state
    var visualPrompt by remember { mutableStateOf("") }
    var aspectRatio by remember { mutableStateOf("4:3") }
    var visualBusy by remember { mutableStateOf(false) }
    var visualError by remember { mutableStateOf<String?>(null) }
    var visualResult by remember { mutableStateOf<GeneratedVisualResult?>(null) }

    // Document Builder state
    var docPrompt by remember { mutableStateOf("") }
    var docType by remember { mutableStateOf("report") }
    var docBusy by remember { mutableStateOf(false) }
    var docError by remember { mutableStateOf<String?>(null) }
    var docResult by remember { mutableStateOf<BuiltDocumentResult?>(null) }

    var driveBusy by remember { mutableStateOf(false) }

    fun saveDocBytes(doc: BuiltDocumentResult, ext: String, shareNow: Boolean, uploadDrive: Boolean) {
        scope.launch {
            val res = runCatching {
                val body = buildString {
                    if (doc.subtitle.isNotBlank()) appendLine(doc.subtitle)
                    doc.sections.forEach { sec ->
                        if (sec.heading.isNotBlank()) appendLine("\n${sec.heading}")
                        sec.paragraphs.forEach { appendLine(it) }
                        sec.bullets.forEach { appendLine("• $it") }
                    }
                    if (doc.footerNote.isNotBlank()) appendLine("\n${doc.footerNote}")
                }.trim()
                val tables = doc.tables.map { t ->
                    ParsedResultTable(title = t.title.ifBlank { "Data Table" }, headers = t.headers, rows = t.rows)
                }
                val bytes = if (ext == "xlsx") {
                    NakalDocumentExporter.buildXlsxBytes(
                        title = doc.title,
                        sourceUrl = "",
                        metadataLine = doc.metadataLine,
                        serverNotice = null,
                        bodyText = body,
                        tables = tables
                    )
                } else {
                    NakalDocumentExporter.buildDocxBytes(
                        title = doc.title,
                        sourceUrl = "",
                        metadataLine = doc.metadataLine,
                        serverNotice = null,
                        bodyText = body,
                        tables = tables
                    )
                }
                val safeName = "${PortalPdfEngine.sanitizeFileName(doc.title)}.$ext"
                val mime = if (ext == "xlsx") NakalDocumentExporter.XLSX_MIME else NakalDocumentExporter.DOCX_MIME
                if (uploadDrive) {
                    driveBusy = true
                    val item = GoogleDriveManager.uploadBytes(bytes, safeName, mime).getOrThrow()
                    driveBusy = false
                    "Saved \"${item.name}\" to Google Drive!"
                } else {
                    val outDir = File(context.filesDir, "records").apply { mkdirs() }
                    val outFile = File(outDir, safeName)
                    FileOutputStream(outFile).use { it.write(bytes) }
                    if (shareNow) {
                        NakalDocumentExporter.shareDocumentFile(context, outFile, mime, doc.title)
                    }
                    "Saved ${outFile.name}"
                }
            }
            driveBusy = false
            res.onSuccess { onNotice(it) }.onFailure { err ->
                onNotice(err.message ?: "Action failed.")
            }
        }
    }

    fun exportVisualSvg(visual: GeneratedVisualResult, uploadDrive: Boolean) {
        scope.launch {
            val res = runCatching {
                val bytes = visual.svg.toByteArray(Charsets.UTF_8)
                val safeName = "${PortalPdfEngine.sanitizeFileName(visual.title)}.svg"
                if (uploadDrive) {
                    driveBusy = true
                    val item = GoogleDriveManager.uploadBytes(bytes, safeName, "image/svg+xml").getOrThrow()
                    driveBusy = false
                    "Saved \"${item.name}\" to Google Drive!"
                } else {
                    val outDir = File(context.filesDir, "records").apply { mkdirs() }
                    val outFile = File(outDir, safeName)
                    FileOutputStream(outFile).use { it.write(bytes) }
                    NakalDocumentExporter.shareDocumentFile(context, outFile, "image/svg+xml", visual.title)
                    "SVG ready to share or save: ${outFile.name}"
                }
            }
            driveBusy = false
            res.onSuccess { onNotice(it) }.onFailure { err ->
                onNotice(err.message ?: "SVG action failed.")
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isHindi) "AI बिल्डर स्टूडियो (SVG + DOCX + Excel)" else "AI Builder Studio (SVG + DOCX + Excel)",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                color = primaryInk
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = activeTab == "visual",
                    onClick = { activeTab = "visual" },
                    label = { Text(if (isHindi) "ग्राफ़िक (SVG)" else "Visual (SVG)", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = activeTab == "document",
                    onClick = { activeTab = "document" },
                    label = { Text(if (isHindi) "डॉक्यूमेंट बिल्डर" else "Doc Builder", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = activeTab == "media",
                    onClick = { activeTab = "media" },
                    label = { Text(if (isHindi) "फ़ोटो/वीडियो" else "Photo/Video", fontSize = 11.sp) }
                )
            }

            when (activeTab) {
                "visual" -> {
                    Text(
                        text = if (isHindi) {
                            "डायग्राम, प्लॉट लेआउट, चार्ट या पोस्टर SVG बनाएं — शेयर करें या Google Drive में सेव करें।"
                        } else {
                            "Design crisp SVG diagrams, plot layouts, charts, or posters — share directly or save to Google Drive."
                        },
                        fontSize = 11.sp,
                        color = mutedInk
                    )
                    OutlinedTextField(
                        value = visualPrompt,
                        onValueChange = { visualPrompt = it },
                        placeholder = { Text(if (isHindi) "उदाहरण: 4 खसरा वाला खेत लेआउट डायग्राम" else "e.g., Clean farm layout diagram with 4 khasra blocks", fontSize = 11.5.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("1:1", "4:3", "16:9", "3:4").forEach { ratio ->
                            FilterChip(
                                selected = aspectRatio == ratio,
                                onClick = { aspectRatio = ratio },
                                label = { Text(ratio, fontSize = 10.5.sp) }
                            )
                        }
                    }
                    Button(
                        enabled = !visualBusy,
                        onClick = {
                            visualBusy = true
                            visualError = null
                            scope.launch {
                                val res = aiRepository.generateVisualSvg(visualPrompt, aspectRatio)
                                visualBusy = false
                                res.onSuccess {
                                    visualResult = it
                                    onNotice("Vector SVG generated!")
                                }.onFailure { err ->
                                    visualError = err.message ?: "Unable to generate SVG."
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (visualBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.size(8.dp))
                        } else {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                        }
                        Text(if (visualBusy) "Generating..." else if (isHindi) "SVG ग्राफ़िक बनाएं" else "Generate SVG Graphic")
                    }
                    visualError?.let {
                        Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                    }
                    visualResult?.let { vis ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDark) Color(0xFF0E2238) else Color(0xFFF2F9FF),
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(vis.title, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = primaryInk)
                                Text("SVG ready (${vis.width}×${vis.height}, ${vis.svg.length} bytes)", fontSize = 10.5.sp, color = mutedInk)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { exportVisualSvg(vis, false) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("Share SVG", fontSize = 10.5.sp)
                                    }
                                    OutlinedButton(
                                        enabled = !driveBusy,
                                        onClick = { exportVisualSvg(vis, true) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("Drive", fontSize = 10.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                "document" -> {
                    Text(
                        text = if (isHindi) {
                            "कोई भी रिपोर्ट, आवेदन, प्रोजेक्ट प्लान या तालिका बनाएं — सीधे DOCX / Excel में शेयर या Drive में सेव करें।"
                        } else {
                            "Build any report, application, letter, checklist, or spreadsheet — export directly to DOCX / Excel, share, or save to Drive."
                        },
                        fontSize = 11.sp,
                        color = mutedInk
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("report", "application", "table", "checklist", "letter", "summary").forEach { dt ->
                            FilterChip(
                                selected = docType == dt,
                                onClick = { docType = dt },
                                label = { Text(dt.replaceFirstChar { it.uppercase() }, fontSize = 10.5.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = docPrompt,
                        onValueChange = { docPrompt = it },
                        placeholder = { Text(if (isHindi) "उदाहरण: फसल बजट और खर्च तालिका बनाएं" else "e.g., Seasonal farm budget report with expense table", fontSize = 11.5.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 4
                    )
                    Button(
                        enabled = !docBusy,
                        onClick = {
                            docBusy = true
                            docError = null
                            scope.launch {
                                val res = aiRepository.buildStructuredDocument(docPrompt, docType, if (isHindi) "hi" else "en")
                                docBusy = false
                                res.onSuccess {
                                    docResult = it
                                    onNotice("Document built! Export as DOCX, Excel, or Save to Drive.")
                                }.onFailure { err ->
                                    docError = err.message ?: "Unable to build document."
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (docBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            Spacer(Modifier.size(8.dp))
                        } else {
                            Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                        }
                        Text(if (docBusy) "Building..." else if (isHindi) "दस्तावेज़ बनाएं" else "Build Document")
                    }
                    docError?.let {
                        Text(it, fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
                    }
                    docResult?.let { doc ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDark) Color(0xFF0E2238) else Color(0xFFF2F9FF),
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(doc.title, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = primaryInk)
                                if (doc.subtitle.isNotBlank()) {
                                    Text(doc.subtitle, fontSize = 10.5.sp, color = mutedInk)
                                }
                                Text("${doc.sections.size} section(s) • ${doc.tables.size} table(s)", fontSize = 10.sp, color = mutedInk)
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { saveDocBytes(doc, "docx", true, false) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("DOCX", fontSize = 10.5.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { saveDocBytes(doc, "xlsx", true, false) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("Excel", fontSize = 10.5.sp)
                                    }
                                    OutlinedButton(
                                        enabled = !driveBusy,
                                        onClick = { saveDocBytes(doc, "docx", false, true) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("DOCX → Drive", fontSize = 10.5.sp)
                                    }
                                    OutlinedButton(
                                        enabled = !driveBusy,
                                        onClick = { saveDocBytes(doc, "xlsx", false, true) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text("Excel → Drive", fontSize = 10.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDark) Color(0xFF33260F) else Color(0xFFFFFBEB),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(15.dp))
                            Text(
                                text = if (isHindi) {
                                    "फ़ोटोरियलिस्टिक इमेज/वीडियो के लिए पेड मीडिया API कुंजी आवश्यक है (जो सक्रिय नहीं है)। SVG ग्राफ़िक डिज़ाइनर और DOCX/Excel बिल्डर पूरी तरह सक्रिय हैं!"
                                } else {
                                    "Photorealistic raster image/video generation requires a paid media API key (not enabled). Free SVG Visual Designer and DOCX/Excel Document Builder are active!"
                                },
                                fontSize = 10.5.sp,
                                lineHeight = 14.5.sp,
                                color = if (isDark) Color(0xFFFDE68A) else Color(0xFF78350F)
                            )
                        }
                    }
                }
            }
        }
    }
}
