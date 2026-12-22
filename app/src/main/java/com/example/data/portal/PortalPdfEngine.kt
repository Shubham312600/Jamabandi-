package com.example.data.portal

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebView
import androidx.core.content.FileProvider
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlin.math.max

object PortalPdfEngine {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .dns(
                object : Dns {
                    override fun lookup(hostname: String): List<InetAddress> {
                        return Dns.SYSTEM.lookup(hostname).sortedBy { addr ->
                            if (addr is Inet4Address) 0 else 1
                        }
                    }
                }
            )
            .protocols(listOf(Protocol.HTTP_1_1))
            .retryOnConnectionFailure(false)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    private fun recordsDir(context: Context): File {
        val dir = File(context.filesDir, "records")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
            .take(48)
        return if (cleaned.isBlank()) "jamabandi_record" else cleaned
    }

    /**
     * Renders the live WebView content into a multi-page A4 PDF inside app-private storage.
     * Must be invoked on the Main thread because WebView.draw() requires UI thread access;
     * file writing is offloaded after rendering.
     */
    suspend fun captureWebViewToPdf(
        context: Context,
        webView: WebView,
        titleHint: String
    ): Result<Pair<File, Long>> = runCatching {
        val pdfDocument = PdfDocument()
        try {
            val viewWidth = max(webView.width, 800)
            val totalContentHeight = max(
                (webView.contentHeight * webView.scale).toInt(),
                max(webView.height, 1000)
            ).coerceAtMost(viewWidth * 18) // Cap extreme infinite-scroll heights safely

            // Standard A4-like proportion scaled to match WebView width cleanly
            val pageWidth = 840
            val pageHeight = 1188
            val scaleFactor = pageWidth.toFloat() / viewWidth.toFloat()
            val sliceHeightInViewPx = (pageHeight / scaleFactor).toInt().coerceAtLeast(1)
            val pageCount = ceil(totalContentHeight.toDouble() / sliceHeightInViewPx.toDouble())
                .toInt()
                .coerceIn(1, 20)

            val savedScrollX = webView.scrollX
            val savedScrollY = webView.scrollY

            for (pageIndex in 0 until pageCount) {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas: Canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                canvas.save()
                canvas.scale(scaleFactor, scaleFactor)
                val offsetY = pageIndex * sliceHeightInViewPx
                canvas.translate(0f, -offsetY.toFloat())
                webView.draw(canvas)
                canvas.restore()
                pdfDocument.finishPage(page)
            }

            webView.scrollTo(savedScrollX, savedScrollY)

            val fileName = "${sanitizeFileName(titleHint)}_${System.currentTimeMillis()}.pdf"
            val outputFile = File(recordsDir(context), fileName)

            withContext(Dispatchers.IO) {
                FileOutputStream(outputFile).use { out ->
                    pdfDocument.writeTo(out)
                }
            }
            outputFile to outputFile.length()
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Downloads a file triggered by WebView's DownloadListener using active CookieManager
     * session cookies so ASP.NET authenticated downloads from jamabandi.nic.in succeed.
     */
    suspend fun downloadPortalFile(
        context: Context,
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?
    ): Result<Triple<File, String, Long>> = withContext(Dispatchers.IO) {
        runCatching<Triple<File, String, Long>> {
            val validatedStart = PortalUrlPolicy.validatePortalUrl(url)
                ?: error("Blocked unapproved or non-HTTPS download URL")

            var hopUrl: String = validatedStart
            val visited = hashSetOf<String>()
            var redirects = 0
            var downloaded: Triple<File, String, Long>? = null
            while (downloaded == null) {
                if (!visited.add(hopUrl)) {
                    error("Blocked download redirect loop")
                }
                val parsedHop = hopUrl.toHttpUrlOrNull()
                    ?: error("Unsupported download URL")
                val cookies = CookieManager.getInstance().getCookie(hopUrl).orEmpty()
                val requestBuilder = Request.Builder()
                    .url(parsedHop)
                    .header("User-Agent", userAgent)
                if (cookies.isNotBlank()) {
                    requestBuilder.header("Cookie", cookies)
                }

                val response = httpClient.newCall(requestBuilder.build()).execute()
                response.use { resp ->
                    if (resp.code in 300..399) {
                        val location = resp.header("Location")
                            ?: error("Empty redirect location on download")
                        if (redirects >= 5) {
                            error("Too many download redirects")
                        }
                        val nextRaw = PortalUrlPolicy.resolveRelativeUrl(hopUrl, location)
                        val nextSafe = PortalUrlPolicy.validatePortalUrl(nextRaw)
                            ?: error("Blocked download redirect to unapproved or insecure host")
                        redirects++
                        hopUrl = nextSafe
                        return@use
                    }
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code}")
                    }
                    val body = resp.body ?: error("Empty response body")
                    val guessedName = URLUtil.guessFileName(hopUrl, contentDisposition, mimeType)
                    val baseName = sanitizeFileName(guessedName.substringBeforeLast('.'))
                    val rawExt = guessedName.substringAfterLast('.', "").lowercase()
                    val ext = when {
                        rawExt in setOf("pdf", "html", "htm", "png", "jpg", "jpeg") -> rawExt
                        mimeType?.contains("png", ignoreCase = true) == true -> "png"
                        mimeType?.contains("jpeg", ignoreCase = true) == true || mimeType?.contains("jpg", ignoreCase = true) == true -> "jpg"
                        else -> "pdf"
                    }
                    val cleanDisplayName = if (rawExt == ext) guessedName else "$baseName.$ext"
                    val finalFile = File(recordsDir(context), "${baseName}_${System.currentTimeMillis()}.$ext")
                    body.byteStream().use { input ->
                        FileOutputStream(finalFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                    downloaded = Triple(finalFile, cleanDisplayName, finalFile.length())
                }
            }
            downloaded ?: error("Unexpected download termination")
        }
    }

    fun printLiveWebView(context: Context, webView: WebView, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = webView.createPrintDocumentAdapter(jobName)
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    fun printSavedPdf(context: Context, filePath: String, jobName: String) {
        val file = File(filePath)
        if (!file.exists()) return
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }

    fun shareSavedFile(context: Context, filePath: String, title: String) {
        val file = File(filePath)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val mime = when {
            file.extension.equals("pdf", ignoreCase = true) -> "application/pdf"
            file.extension.equals("png", ignoreCase = true) -> "image/png"
            file.extension.equals("jpg", ignoreCase = true) ||
                file.extension.equals("jpeg", ignoreCase = true) -> "image/jpeg"
            else -> "application/octet-stream"
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, context.getString(R.string.share_record_chooser))
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    suspend fun renderNativeTablesToPdf(
        context: Context,
        title: String,
        sourceUrl: String,
        tables: List<ParsedResultTable>,
        serverNotice: String?
    ): Result<Pair<File, Long>> = withContext(Dispatchers.IO) {
        runCatching {
            val pdfDocument = PdfDocument()
            try {
                val pageWidth = 595
                val pageHeight = 842
                val margin = 36f
                val maxWidth = pageWidth - margin * 2

                val titlePaint = android.graphics.Paint().apply {
                    color = Color.rgb(20, 90, 50)
                    textSize = 16f
                    isFakeBoldText = true
                }
                val metaPaint = android.graphics.Paint().apply {
                    color = Color.DKGRAY
                    textSize = 9.5f
                }
                val headerPaint = android.graphics.Paint().apply {
                    color = Color.BLACK
                    textSize = 11f
                    isFakeBoldText = true
                }
                val bodyPaint = android.graphics.Paint().apply {
                    color = Color.BLACK
                    textSize = 9.5f
                }
                val linePaint = android.graphics.Paint().apply {
                    color = Color.LTGRAY
                    strokeWidth = 0.8f
                }

                var pageNumber = 1
                var page = pdfDocument.startPage(
                    PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                )
                var canvas = page.canvas
                canvas.drawColor(Color.WHITE)
                var y = margin + 12f

                fun ensureSpace(needed: Float) {
                    if (y + needed > pageHeight - margin) {
                        pdfDocument.finishPage(page)
                        pageNumber++
                        page = pdfDocument.startPage(
                            PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                        )
                        canvas = page.canvas
                        canvas.drawColor(Color.WHITE)
                        y = margin + 12f
                    }
                }

                fun wrapTextToWidth(text: String, paint: android.graphics.Paint, width: Float): List<String> {
                    if (text.isBlank()) return emptyList()
                    val words = text.split(Regex("\\s+"))
                    val lines = mutableListOf<String>()
                    val current = StringBuilder()
                    for (word in words) {
                        val candidate = if (current.isEmpty()) word else "$current $word"
                        if (paint.measureText(candidate) <= width) {
                            current.clear()
                            current.append(candidate)
                        } else {
                            if (current.isNotEmpty()) {
                                lines.add(current.toString())
                                current.clear()
                            }
                            if (paint.measureText(word) <= width) {
                                current.append(word)
                            } else {
                                var start = 0
                                while (start < word.length) {
                                    val count = paint.breakText(word, start, word.length, true, width, null)
                                        .coerceAtLeast(1)
                                    lines.add(word.substring(start, (start + count).coerceAtMost(word.length)))
                                    start += count
                                }
                            }
                        }
                    }
                    if (current.isNotEmpty()) lines.add(current.toString())
                    return lines
                }

                wrapTextToWidth(title, titlePaint, maxWidth).forEach { line ->
                    ensureSpace(18f)
                    canvas.drawText(line, margin, y, titlePaint)
                    y += 18f
                }
                wrapTextToWidth("Source: $sourceUrl", metaPaint, maxWidth).forEach { line ->
                    ensureSpace(13f)
                    canvas.drawText(line, margin, y, metaPaint)
                    y += 13f
                }
                if (!serverNotice.isNullOrBlank()) {
                    wrapTextToWidth(serverNotice, metaPaint, maxWidth).forEach { line ->
                        ensureSpace(13f)
                        canvas.drawText(line, margin, y, metaPaint)
                        y += 13f
                    }
                }
                canvas.drawLine(margin, y, margin + maxWidth, y, linePaint)
                y += 16f

                tables.forEachIndexed { tIdx, table ->
                    ensureSpace(40f)
                    val heading = table.title.ifBlank { "Portal Record Table ${tIdx + 1}" }
                    wrapTextToWidth(heading, headerPaint, maxWidth).forEach { line ->
                        ensureSpace(15f)
                        canvas.drawText(line, margin, y, headerPaint)
                        y += 14f
                    }

                    if (table.headers.isNotEmpty()) {
                        val headerText = table.headers.joinToString(" | ")
                        wrapTextToWidth(headerText, headerPaint, maxWidth).forEach { line ->
                            ensureSpace(14f)
                            canvas.drawText(line, margin, y, headerPaint)
                            y += 13f
                        }
                        canvas.drawLine(margin, y, margin + maxWidth, y, linePaint)
                        y += 12f
                    }

                    table.rows.forEach { row ->
                        val rowText = row.joinToString(" | ")
                        wrapTextToWidth(rowText, bodyPaint, maxWidth).forEach { line ->
                            ensureSpace(15f)
                            canvas.drawText(line, margin, y, bodyPaint)
                            y += 13f
                        }
                        y += 3f
                    }
                    y += 12f
                }

                pdfDocument.finishPage(page)
                val fileName = "${sanitizeFileName(title)}_${System.currentTimeMillis()}.pdf"
                val outputFile = File(recordsDir(context), fileName)
                FileOutputStream(outputFile).use { out ->
                    pdfDocument.writeTo(out)
                }
                outputFile to outputFile.length()
            } finally {
                pdfDocument.close()
            }
        }
    }
}
