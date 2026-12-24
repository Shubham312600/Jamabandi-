package com.example.data.portal

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebView
import androidx.core.content.FileProvider
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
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

    private const val MAX_DOWNLOAD_BYTES: Long = 50L * 1024L * 1024L
    private const val MAX_WEBVIEW_PDF_PAGES: Int = 20
    private const val MIN_FREE_SPACE_BYTES: Long = 2L * 1024L * 1024L
    const val PUBLIC_DOWNLOAD_SUBDIR: String = "Jamabandi"
    const val TARGET_PUBLIC_FOLDER_PATH: String = "/storage/emulated/0/Jamabandi"

    data class PublicExportResult(
        val displayPath: String,
        val usedTargetFolder: Boolean
    )

    data class WebViewPdfCaptureResult(
        val file: File,
        val sizeBytes: Long,
        val renderedPages: Int,
        val estimatedTotalPages: Int,
        val wasTruncated: Boolean,
        val truncationReason: String? = null
    )

    fun recordsDir(context: Context): File {
        val dir = File(context.filesDir, "records")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    /**
     * Resolves a record path only if it resides canonically inside [filesDir]/records/
     * to prevent path traversal or accidental exposure of private app files.
     */
    fun safeResolveRecordFile(context: Context, filePath: String): File? {
        if (filePath.isBlank()) return null
        val dir = recordsDir(context)
        val canonicalDir = runCatching { dir.canonicalPath }.getOrNull() ?: return null
        val file = File(filePath)
        val canonicalFile = runCatching { file.canonicalPath }.getOrNull() ?: return null
        return if (canonicalFile.startsWith(canonicalDir + File.separator)) file else null
    }

    fun sanitizeFileName(raw: String): String {
        val leaf = raw.replace('\\', '/').substringAfterLast('/')
        val cleaned = leaf.replace(Regex("\\.\\.+"), "_")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_', '.', '-')
            .take(48)
        return if (cleaned.isBlank()) "jamabandi_record" else cleaned
    }

    fun generateUniqueRecordFile(dir: File, baseName: String, ext: String): File {
        val safeBase = sanitizeFileName(baseName)
        val safeExt = ext.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "pdf" }
        val first = File(dir, "$safeBase.$safeExt")
        if (!first.exists()) return first
        for (i in 1..9999) {
            val candidate = File(dir, "${safeBase}_$i.$safeExt")
            if (!candidate.exists()) return candidate
        }
        return File(dir, "${safeBase}_${System.currentTimeMillis()}.$safeExt")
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
    ): Result<Pair<File, Long>> =
        captureWebViewToPdfDetailed(context, webView, titleHint).map { it.file to it.sizeBytes }

    suspend fun captureWebViewToPdfDetailed(
        context: Context,
        webView: WebView,
        titleHint: String
    ): Result<WebViewPdfCaptureResult> = runCatching {
        val dir = recordsDir(context)
        if (dir.usableSpace in 1L until MIN_FREE_SPACE_BYTES) {
            error("Insufficient storage space to save PDF.")
        }
        val pdfDocument = PdfDocument()
        try {
            val viewWidth = max(webView.width, 800)
            val rawTotalHeight = max(
                (webView.contentHeight * webView.scale).toInt(),
                max(webView.height, 1000)
            )
            val heightCapPx = viewWidth * 18
            val heightWasClamped = rawTotalHeight > heightCapPx
            val totalContentHeight = rawTotalHeight.coerceAtMost(heightCapPx)

            // Standard A4-like proportion scaled to match WebView width cleanly
            val pageWidth = 840
            val pageHeight = 1188
            val scaleFactor = pageWidth.toFloat() / viewWidth.toFloat()
            val sliceHeightInViewPx = (pageHeight / scaleFactor).toInt().coerceAtLeast(1)
            val rawPageCount = ceil(rawTotalHeight.toDouble() / sliceHeightInViewPx.toDouble())
                .toInt()
                .coerceAtLeast(1)
            val pageCount = ceil(totalContentHeight.toDouble() / sliceHeightInViewPx.toDouble())
                .toInt()
                .coerceIn(1, MAX_WEBVIEW_PDF_PAGES)
            val wasTruncated = heightWasClamped || rawPageCount > MAX_WEBVIEW_PDF_PAGES
            val truncationReason = if (wasTruncated) {
                "Captured $pageCount of $rawPageCount estimated pages (safety cap: $MAX_WEBVIEW_PDF_PAGES pages). Use Print or Official PDF Download for complete output."
            } else {
                null
            }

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

            val outputFile = generateUniqueRecordFile(
                dir = dir,
                baseName = "${sanitizeFileName(titleHint)}_${System.currentTimeMillis()}",
                ext = "pdf"
            )

            try {
                withContext(Dispatchers.IO) {
                    FileOutputStream(outputFile).use { out ->
                        pdfDocument.writeTo(out)
                    }
                }
            } catch (t: Throwable) {
                if (outputFile.exists()) outputFile.delete()
                throw t
            }
            WebViewPdfCaptureResult(
                file = outputFile,
                sizeBytes = outputFile.length(),
                renderedPages = pageCount,
                estimatedTotalPages = rawPageCount,
                wasTruncated = wasTruncated,
                truncationReason = truncationReason
            )
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Reads the live DOM HTML from a WebView on the Main thread with a short timeout.
     */
    private suspend fun extractWebViewHtml(webView: WebView): String {
        return withTimeoutOrNull(4_000L) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    webView.evaluateJavascript("document.documentElement.outerHTML") { raw ->
                        if (cont.isActive) {
                            cont.resume(NakalReportParser.decodeJsResultString(raw))
                        }
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume("")
                }
            }
        }.orEmpty()
    }

    /**
     * Extracts the live Jamabandi Nakal HTML from the WebView, parses every detail
     * (metadata, owners, khasra/area, irrigation, rent, share, demand, remarks),
     * and renders a crisp A4 Landscape structured PDF matching the official informational
     * copy layout. Falls back to [captureWebViewToPdf] if the page contains no parseable tables.
     */
    suspend fun captureStructuredNakalOrWebViewPdf(
        context: Context,
        webView: WebView,
        titleHint: String,
        sourceUrl: String,
        metadataHints: Map<String, String> = emptyMap()
    ): Result<Triple<File, Long, NakalReport?>> {
        val html = extractWebViewHtml(webView)
        val parsedReport = withContext(Dispatchers.Default) {
            NakalReportParser.parseHtml(
                html = html,
                sourceUrl = sourceUrl.ifBlank { "https://jamabandi.nic.in/" },
                fallbackTitle = titleHint,
                metadataHints = metadataHints
            )
        }
        if (parsedReport != null && parsedReport.isStructuredNakal && parsedReport.hasDetails) {
            val structuredResult = withContext(Dispatchers.IO) {
                runCatching {
                    val baseName = sanitizeFileName(
                        parsedReport.metadata.suggestedFileName().ifBlank { titleHint }
                    )
                    val outputFile = File(recordsDir(context), "${baseName}_${System.currentTimeMillis()}.pdf")
                    val sizeBytes = NakalPdfRenderer.renderToPdf(parsedReport, outputFile)
                    Triple(outputFile, sizeBytes, parsedReport)
                }
            }
            if (structuredResult.isSuccess) {
                return structuredResult
            }
        }
        return captureWebViewToPdf(context, webView, titleHint).map { (file, size) ->
            Triple(file, size, parsedReport)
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
                    val contentLength = resp.body?.contentLength() ?: -1L
                    if (contentLength > MAX_DOWNLOAD_BYTES) {
                        error("File exceeds the 50 MB download safety limit.")
                    }
                    val dir = recordsDir(context)
                    if (dir.usableSpace in 1L until max(MIN_FREE_SPACE_BYTES, contentLength.coerceAtLeast(0L))) {
                        error("Insufficient storage space to save downloaded file.")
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
                    val finalFile = generateUniqueRecordFile(
                        dir = dir,
                        baseName = "${baseName}_${System.currentTimeMillis()}",
                        ext = ext
                    )
                    try {
                        var totalWritten = 0L
                        body.byteStream().use { input ->
                            FileOutputStream(finalFile).use { output ->
                                val buf = ByteArray(16 * 1024)
                                while (true) {
                                    val read = input.read(buf)
                                    if (read == -1) break
                                    totalWritten += read
                                    if (totalWritten > MAX_DOWNLOAD_BYTES) {
                                        error("Downloaded file exceeds the 50 MB safety limit.")
                                    }
                                    output.write(buf, 0, read)
                                }
                            }
                        }
                    } catch (t: Throwable) {
                        if (finalFile.exists()) finalFile.delete()
                        throw t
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

    fun printSavedPdf(context: Context, filePath: String, jobName: String): Boolean {
        val file = safeResolveRecordFile(context, filePath) ?: return false
        if (!file.exists() || !file.isFile) return false
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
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
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                if (cancellationSignal?.isCanceled == true) {
                                    callback.onWriteCancelled()
                                    return
                                }
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                            }
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        return runCatching {
            printManager.print(jobName, adapter, PrintAttributes.Builder().build())
            true
        }.getOrDefault(false)
    }

    fun mimeTypeForFile(file: File): String = when {
        file.extension.equals("pdf", ignoreCase = true) -> "application/pdf"
        file.extension.equals("docx", ignoreCase = true) -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        file.extension.equals("xlsx", ignoreCase = true) -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        file.extension.equals("png", ignoreCase = true) -> "image/png"
        file.extension.equals("jpg", ignoreCase = true) ||
            file.extension.equals("jpeg", ignoreCase = true) -> "image/jpeg"
        file.extension.equals("html", ignoreCase = true) ||
            file.extension.equals("htm", ignoreCase = true) -> "text/html"
        file.extension.equals("csv", ignoreCase = true) -> "text/csv"
        file.extension.equals("txt", ignoreCase = true) -> "text/plain"
        else -> "application/octet-stream"
    }

    fun shareSavedFile(context: Context, filePath: String, title: String): Boolean {
        val file = safeResolveRecordFile(context, filePath) ?: return false
        if (!file.exists() || !file.isFile) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val mime = mimeTypeForFile(file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TITLE, title)
                clipData = android.content.ClipData.newRawUri(title, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, context.getString(R.string.share_record_chooser))
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun openSavedFileExternally(context: Context, filePath: String, title: String): Boolean {
        val file = safeResolveRecordFile(context, filePath) ?: return false
        if (!file.exists() || !file.isFile) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeTypeForFile(file))
                clipData = android.content.ClipData.newRawUri(title, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }

    suspend fun renderNativeTablesToPdf(
        context: Context,
        title: String,
        sourceUrl: String,
        tables: List<ParsedResultTable>,
        serverNotice: String?,
        metadataHints: Map<String, String> = emptyMap(),
        rawHtml: String = ""
    ): Result<Triple<File, Long, NakalReport>> = withContext(Dispatchers.IO) {
        runCatching {
            val parsedFromHtml = if (rawHtml.isNotBlank()) {
                NakalReportParser.parseHtml(
                    html = rawHtml,
                    sourceUrl = sourceUrl.ifBlank { "https://jamabandi.nic.in/" },
                    fallbackTitle = title,
                    metadataHints = metadataHints
                )
            } else {
                null
            }
            val report = if (
                parsedFromHtml != null &&
                parsedFromHtml.isStructuredNakal &&
                (parsedFromHtml.mainRows.isNotEmpty() || parsedFromHtml.landDetails.isNotEmpty() || parsedFromHtml.remarks.isNotEmpty())
            ) {
                parsedFromHtml
            } else {
                NakalReportParser.fromParsedTables(
                    title = title,
                    sourceUrl = sourceUrl,
                    tables = tables,
                    serverNotice = serverNotice,
                    metadataHints = metadataHints
                )
            }
            val baseName = sanitizeFileName(report.metadata.suggestedFileName().ifBlank { title })
            val outputFile = File(recordsDir(context), "${baseName}_${System.currentTimeMillis()}.pdf")
            val sizeBytes = NakalPdfRenderer.renderToPdf(report, outputFile)
            Triple(outputFile, sizeBytes, report)
        }
    }

    /**
     * Produces a safe, cross-platform Downloads filename preserving extension and removing
     * path separators or control characters.
     */
    fun normalizeDownloadFileName(rawName: String, fallbackExt: String = "pdf"): String {
        val cleanExt = fallbackExt.trim().lowercase().trimStart('.')
            .replace(Regex("[^a-z0-9]"), "")
            .ifBlank { "pdf" }
        val baseOnly = rawName.substringAfterLast('/').substringAfterLast('\\').trim()
        val rawDot = baseOnly.lastIndexOf('.')
        val stem: String
        val ext: String
        if (rawDot > 0 && rawDot < baseOnly.length - 1) {
            val candidateExt = baseOnly.substring(rawDot + 1).lowercase()
                .replace(Regex("[^a-z0-9]"), "")
            if (candidateExt.length in 1..6) {
                stem = baseOnly.substring(0, rawDot)
                ext = candidateExt
            } else {
                stem = baseOnly
                ext = cleanExt
            }
        } else {
            stem = baseOnly
            ext = cleanExt
        }
        val safeStem = sanitizeFileName(stem)
            .trim('_')
            .take(64)
            .ifBlank { "jamabandi_record" }
        return "$safeStem.$ext"
    }

    /**
     * Builds an initial URI hint pointing Android's folder picker directly at
     * `/storage/emulated/0/Jamabandi`.
     */
    fun buildInitialJamabandiTreeUri(): Uri =
        DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents",
            "primary:$PUBLIC_DOWNLOAD_SUBDIR"
        )

    /**
     * Converts a Storage Access Framework tree URI into a clear device path
     * (for example `/storage/emulated/0/Jamabandi`).
     */
    fun formatTreeUriDisplayPath(treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return treeUri.lastPathSegment ?: PUBLIC_DOWNLOAD_SUBDIR
        return when {
            docId.startsWith("primary:") -> {
                val rel = docId.removePrefix("primary:").trim('/')
                if (rel.isBlank()) "/storage/emulated/0" else "/storage/emulated/0/$rel"
            }
            docId.contains(':') -> {
                val vol = docId.substringBefore(':')
                val rel = docId.substringAfter(':').trim('/')
                if (rel.isBlank()) "/storage/$vol" else "/storage/$vol/$rel"
            }
            else -> docId
        }
    }

    fun hasPersistedTreeWritePermission(context: Context, treeUri: Uri): Boolean {
        return runCatching {
            context.contentResolver.persistedUriPermissions.any { perm ->
                perm.uri == treeUri && perm.isWritePermission
            }
        }.getOrDefault(false)
    }

    private fun copyFileAtomicallyToDir(
        context: Context,
        sourceFile: File,
        targetDir: File,
        safeName: String,
        resolvedMime: String
    ): File {
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            throw IllegalStateException("Unable to create target directory: ${targetDir.absolutePath}")
        }
        var targetFile = File(targetDir, safeName)
        if (targetFile.exists()) {
            val stem = safeName.substringBeforeLast('.')
            val ext = safeName.substringAfterLast('.', "pdf")
            var suffix = 1
            while (targetFile.exists() && suffix < 100) {
                targetFile = File(targetDir, "${stem}_$suffix.$ext")
                suffix++
            }
        }
        val tempFile = File(targetDir, ".${targetFile.name}.tmp")
        try {
            var copiedBytes = 0L
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(tempFile).use { out ->
                    copiedBytes = input.copyTo(out)
                    out.fd.sync()
                }
            }
            if (copiedBytes <= 0L) {
                throw IllegalStateException("No bytes written to ${targetDir.absolutePath}")
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
        } catch (e: Throwable) {
            runCatching { tempFile.delete() }
            throw e
        }
        runCatching {
            MediaScannerConnection.scanFile(
                context,
                arrayOf(targetFile.absolutePath),
                arrayOf(resolvedMime),
                null
            )
        }
        return targetFile
    }

    /**
     * Copies a Vault-saved PDF or downloaded portal file to user-visible device storage,
     * preferring `/storage/emulated/0/Jamabandi`:
     *
     * 1. If the user has granted a SAF folder URI (e.g. `/storage/emulated/0/Jamabandi`), writes
     *    directly into that folder via `DocumentsContract.createDocument` (Android 7–16, zero
     *    dangerous storage permissions).
     * 2. On Android 7–10 (API 24–29), attempts direct write to `/storage/emulated/0/Jamabandi`
     *    via `Environment.getExternalStorageDirectory()` + `MediaScannerConnection`.
     * 3. On Android 11+ (API 30+) before the user grants folder access, falls back to
     *    `MediaStore.Downloads` (`Download/Jamabandi/`) so no PDF is ever lost, and flags
     *    `usedTargetFolder = false` so the UI offers a 1-tap `Choose Folder` button.
     *
     * The app-private Vault copy is never modified or deleted if public export fails.
     */
    suspend fun exportFileToPublicStorage(
        context: Context,
        sourceFile: File,
        displayFileName: String,
        mimeType: String = mimeTypeForFile(sourceFile),
        customTreeUriString: String? = null
    ): Result<PublicExportResult> = withContext(Dispatchers.IO) {
        runCatching {
            if (!sourceFile.exists() || !sourceFile.isFile || sourceFile.length() <= 0L) {
                throw IllegalStateException("Source file is missing or empty")
            }
            val safeName = normalizeDownloadFileName(
                rawName = displayFileName,
                fallbackExt = sourceFile.extension.ifBlank { "pdf" }
            )
            val resolvedMime = mimeType.ifBlank { mimeTypeForFile(sourceFile) }

            // 1) User-granted SAF folder (works directly on /storage/emulated/0/Jamabandi on Android 11–16)
            val resolvedTreeUri: Uri? = run {
                if (!customTreeUriString.isNullOrBlank()) {
                    val explicit = runCatching { Uri.parse(customTreeUriString) }.getOrNull()
                    if (explicit != null && hasPersistedTreeWritePermission(context, explicit)) {
                        return@run explicit
                    }
                }
                // Cold-start fallback: reuse any previously granted writable Jamabandi tree URI
                runCatching {
                    context.contentResolver.persistedUriPermissions.firstOrNull { perm ->
                        perm.isWritePermission &&
                            formatTreeUriDisplayPath(perm.uri).contains(PUBLIC_DOWNLOAD_SUBDIR, ignoreCase = true)
                    }?.uri
                }.getOrNull()
            }
            if (resolvedTreeUri != null) {
                val treeUri = resolvedTreeUri
                if (hasPersistedTreeWritePermission(context, treeUri)) {
                    val resolver = context.contentResolver
                    val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
                    val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
                    val createdUri = DocumentsContract.createDocument(
                        resolver,
                        parentUri,
                        resolvedMime,
                        safeName
                    ) ?: throw IllegalStateException("Unable to create file in selected folder")
                    try {
                        var copiedBytes = 0L
                        resolver.openOutputStream(createdUri, "w")?.use { out ->
                            FileInputStream(sourceFile).use { input ->
                                copiedBytes = input.copyTo(out)
                            }
                            out.flush()
                        } ?: throw IllegalStateException("Unable to open output stream for selected folder")
                        if (copiedBytes <= 0L) {
                            throw IllegalStateException("No bytes written to selected folder")
                        }
                        val actualName = resolver.query(
                            createdUri,
                            arrayOf(OpenableColumns.DISPLAY_NAME),
                            null,
                            null,
                            null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        }?.takeIf { it.isNotBlank() } ?: safeName
                        val folderDisplayPath = formatTreeUriDisplayPath(treeUri).trimEnd('/')
                        return@runCatching PublicExportResult(
                            displayPath = "$folderDisplayPath/$actualName",
                            usedTargetFolder = true
                        )
                    } catch (e: Throwable) {
                        runCatching { DocumentsContract.deleteDocument(resolver, createdUri) }
                        throw e
                    }
                }
            }

            // 2) Direct /storage/emulated/0/Jamabandi on Android 7–10 (API 24–29)
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                val rootTargetDir = File(Environment.getExternalStorageDirectory(), PUBLIC_DOWNLOAD_SUBDIR)
                val directResult = runCatching {
                    copyFileAtomicallyToDir(context, sourceFile, rootTargetDir, safeName, resolvedMime)
                }.getOrNull()
                if (directResult != null) {
                    return@runCatching PublicExportResult(
                        displayPath = "$TARGET_PUBLIC_FOLDER_PATH/${directResult.name}",
                        usedTargetFolder = true
                    )
                }
            }

            // 3) Fallback to MediaStore.Downloads/Jamabandi (Android 10+) or Downloads/Jamabandi (API 24–28)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$PUBLIC_DOWNLOAD_SUBDIR"
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, resolvedMime)
                    put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("Unable to create entry in MediaStore Downloads")
                try {
                    var copiedBytes = 0L
                    resolver.openOutputStream(itemUri)?.use { out ->
                        FileInputStream(sourceFile).use { input ->
                            copiedBytes = input.copyTo(out)
                        }
                        out.flush()
                    } ?: throw IllegalStateException("Unable to open output stream for Downloads entry")
                    if (copiedBytes <= 0L) {
                        throw IllegalStateException("No bytes written to Downloads")
                    }
                    val actualName = resolver.query(
                        itemUri,
                        arrayOf(MediaStore.Downloads.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }?.takeIf { it.isNotBlank() } ?: safeName
                    val finalizeValues = ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                    }
                    resolver.update(itemUri, finalizeValues, null, null)
                    PublicExportResult(
                        displayPath = "$relativePath/$actualName",
                        usedTargetFolder = false
                    )
                } catch (e: Throwable) {
                    runCatching { resolver.delete(itemUri, null, null) }
                    throw e
                }
            } else {
                @Suppress("DEPRECATION")
                val downloadsRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val targetDir = File(downloadsRoot, PUBLIC_DOWNLOAD_SUBDIR)
                val savedFile = copyFileAtomicallyToDir(context, sourceFile, targetDir, safeName, resolvedMime)
                PublicExportResult(
                    displayPath = "${Environment.DIRECTORY_DOWNLOADS}/$PUBLIC_DOWNLOAD_SUBDIR/${savedFile.name}",
                    usedTargetFolder = false
                )
            }
        }
    }

    suspend fun exportFileToPublicDownloads(
        context: Context,
        sourceFile: File,
        displayFileName: String,
        mimeType: String = mimeTypeForFile(sourceFile),
        customTreeUriString: String? = null
    ): Result<String> = exportFileToPublicStorage(
        context = context,
        sourceFile = sourceFile,
        displayFileName = displayFileName,
        mimeType = mimeType,
        customTreeUriString = customTreeUriString
    ).map { it.displayPath }
}
