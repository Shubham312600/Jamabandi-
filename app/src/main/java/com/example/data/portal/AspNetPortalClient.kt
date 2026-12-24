package com.example.data.portal

import android.graphics.BitmapFactory
import android.util.Base64
import android.webkit.CookieManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.ConnectionSpec
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Dns
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ProxySelector
import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.random.Random

internal data class RawPortalHttpResponse(
    val code: Int,
    val location: String?,
    val body: String,
    val finalUrl: String,
    val setCookies: List<String> = emptyList()
)

internal interface PortalHttpTransport {
    suspend fun execute(
        method: String,
        url: String,
        headers: Map<String, String>,
        formPairs: List<Pair<String, String>>?
    ): RawPortalHttpResponse
}

internal data class PrivacySafeDiagnosticEvent(
    val stage: String,
    val redactedUrl: String,
    val hostPolicyAllowed: Boolean,
    val httpStatus: Int? = null,
    val errorCategory: String? = null,
    val postOutcomeCertainty: String? = null,
    val parserResult: String? = null
)

object AspNetPortalClient {

    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private const val WARM_NAKAL_TTL_MS = 45_000L
    private val DO_POST_BACK_REGEX =
        Regex("__doPostBack\\(\\s*\\\\?['\"]([^'\"\\\\]*)\\\\?['\"]\\s*(?:,\\s*\\\\?['\"]([^'\"\\\\]*)\\\\?['\"])?\\s*\\)", RegexOption.IGNORE_CASE)
    private val WEBFORM_POSTBACK_REGEX =
        Regex("WebForm_DoPostBackWithOptions\\(\\s*new\\s+WebForm_PostBackOptions\\(\\s*\\\\?['\"]([^'\"\\\\]*)\\\\?['\"]\\s*(?:,\\s*\\\\?['\"]([^'\"\\\\]*)\\\\?['\"])?", RegexOption.IGNORE_CASE)

    private fun parsePostBackSnippet(snippet: String): Triple<Boolean, String, String> {
        val raw = snippet.trim()
        if (raw.isEmpty()) return Triple(false, "", "")
        DO_POST_BACK_REGEX.find(raw)?.let { m ->
            return Triple(
                true,
                m.groupValues.getOrNull(1).orEmpty(),
                m.groupValues.getOrNull(2).orEmpty()
            )
        }
        WEBFORM_POSTBACK_REGEX.find(raw)?.let { m ->
            return Triple(
                true,
                m.groupValues.getOrNull(1).orEmpty(),
                m.groupValues.getOrNull(2).orEmpty()
            )
        }
        val triggers = raw.contains("__doPostBack", ignoreCase = true) ||
            raw.contains("WebForm_DoPostBackWithOptions", ignoreCase = true)
        return Triple(triggers, "", "")
    }

    private fun isKhasraOrRecordSelect(label: String, id: String, name: String): Boolean {
        val hay = "$label $id $name".lowercase()
        return listOf(
            "khasra", "khatra", "khesra", "murabba", "mustatil", "killa",
            "survey", "khewat", "khatoni", "khatauni",
            "खसरा", "मुरब्बा", "मुस्ततील", "खेवट", "खतौनी"
        ).any { hay.contains(it) }
    }
    const val UNCERTAIN_POST_MESSAGE =
        "The portal connection was interrupted. We cannot confirm whether the request was processed. Return to the portal page and check its current state before submitting again."

    internal var cookieJar = PortalCookieJar()
    internal var transportOverrideForTesting: PortalHttpTransport? = null
    internal var lastDiagnosticEvent: PrivacySafeDiagnosticEvent? = null
        private set

    private val sessionMutex = Mutex()
    private val menuMutex = Mutex()
    private val captchaRefreshCount = AtomicInteger(0)

    @Volatile
    private var preferredHost: String? = null

    @Volatile
    private var warmNakalCache: Pair<Long, NativePortalPage>? = null

    @Volatile
    private var inFlightNakalUrl: String? = null

    @Volatile
    private var inFlightNakalDeferred: CompletableDeferred<Result<NativePortalPage>>? = null

    @Volatile
    var lastLiveSuccessAtMillis: Long? = null
        private set

    @Volatile
    var lastErrorCode: PortalErrorCode? = null
        private set

    @Volatile
    var lastErrorStage: DiagnosticStageName? = null
        private set

    @Volatile
    var sessionStatus: SessionStatus = SessionStatus.NONE
        private set

    class PortalErrorPageException(message: String) : IllegalStateException(message)

    class UnsafePortalDestinationException(message: String) : IllegalStateException(message)

    class UncertainPostOutcomeException(message: String, cause: Throwable? = null) :
        IllegalStateException(message, cause)

    class NonRetryableHttpException(val code: Int) : IllegalStateException("HTTP $code")

    private fun recordDiagnostic(
        stage: String,
        rawUrl: String?,
        hostPolicyAllowed: Boolean,
        httpStatus: Int? = null,
        errorCategory: String? = null,
        postOutcomeCertainty: String? = null,
        parserResult: String? = null
    ) {
        lastDiagnosticEvent = PrivacySafeDiagnosticEvent(
            stage = stage,
            redactedUrl = PortalUrlPolicy.redactUrlForLog(rawUrl),
            hostPolicyAllowed = hostPolicyAllowed,
            httpStatus = httpStatus,
            errorCategory = errorCategory,
            postOutcomeCertainty = postOutcomeCertainty,
            parserResult = parserResult
        )
    }

    fun isAllowedGovernmentHost(host: String): Boolean =
        PortalUrlPolicy.isAllowedGovernmentHost(host)

    fun isPrivateOrReservedIp(ip: String): Boolean {
        val clean = ip.trim().lowercase()
        if (clean == "::1" || clean == "::" || clean.startsWith("fe80:") || clean.startsWith("fc") || clean.startsWith("fd")) {
            return true
        }
        val v4 = clean.removePrefix("::ffff:")
        val parts = v4.split(".")
        if (parts.size != 4) return false
        val a = parts[0].toIntOrNull() ?: return false
        val b = parts[1].toIntOrNull() ?: return false
        if (a == 0 || a == 10 || a == 127) return true
        if (a == 169 && b == 254) return true
        if (a == 172 && b in 16..31) return true
        if (a == 192 && b == 168) return true
        if (a == 100 && b in 64..127) return true
        return a >= 224
    }

    fun classifyPortalError(
        err: Throwable,
        stage: DiagnosticStageName? = null,
        httpCode: Int? = null
    ): Pair<PortalErrorCode, DiagnosticStageName> {
        val raw = err.message.orEmpty().lowercase()
        val parsedHttp = httpCode ?: Regex("\\bhttp\\s+(\\d{3})\\b")
            .find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: (err as? NonRetryableHttpException)?.code

        return when {
            err is UncertainPostOutcomeException ->
                PortalErrorCode.SUBMISSION_UNCERTAIN to (stage ?: DiagnosticStageName.HTTPS)
            err is UnsafePortalDestinationException ->
                PortalErrorCode.UNSAFE_DESTINATION to DiagnosticStageName.REDIRECT
            err is UnknownHostException || raw.contains("unable to resolve host") || raw.contains("enotfound") ->
                PortalErrorCode.DNS_FAILURE to DiagnosticStageName.DNS
            err is SSLHandshakeException || err is SSLException || raw.contains("tls") || raw.contains("ssl") || raw.contains("certificate") ->
                PortalErrorCode.TLS_HANDSHAKE_FAILED to DiagnosticStageName.TLS
            err is ConnectException || raw.contains("failed to connect") || raw.contains("connection refused") || raw.contains("econnrefused") ->
                PortalErrorCode.TCP_CONNECTION_FAILED to DiagnosticStageName.TCP
            parsedHttp == 429 ->
                PortalErrorCode.HTTP_RATE_LIMITED to DiagnosticStageName.HTTPS
            parsedHttp == 401 || parsedHttp == 403 ->
                PortalErrorCode.HTTP_ACCESS_DENIED to DiagnosticStageName.HTTPS
            parsedHttp != null && parsedHttp in 500..599 ->
                PortalErrorCode.HTTP_SERVER_ERROR to DiagnosticStageName.HTTPS
            parsedHttp == 408 || err is SocketTimeoutException || raw.contains("timeout") || raw.contains("timed out") ->
                PortalErrorCode.REQUEST_TIMEOUT to (stage ?: DiagnosticStageName.HTTPS)
            err is SocketException && (raw.contains("reset") || raw.contains("broken pipe") || raw.contains("aborted")) ||
                raw.contains("connection reset") || raw.contains("econnreset") || raw.contains("unexpected end of stream") ->
                PortalErrorCode.CONNECTION_RESET to (stage ?: DiagnosticStageName.HTTPS)
            err is PortalErrorPageException || raw.contains("session expired") || raw.contains("error page") ->
                PortalErrorCode.SESSION_EXPIRED to DiagnosticStageName.CONTENT
            raw.contains("invalid captcha") || raw.contains("wrong captcha") || raw.contains("incorrect captcha") ->
                PortalErrorCode.CAPTCHA_REJECTED to DiagnosticStageName.CONTENT
            raw.contains("captcha") ->
                PortalErrorCode.CAPTCHA_REQUIRED to DiagnosticStageName.CONTENT
            raw.contains("maintenance") ->
                PortalErrorCode.PORTAL_MAINTENANCE to DiagnosticStageName.CONTENT
            raw.contains("redirect") || raw.contains("blocked host") || raw.contains("allowlist") || raw.contains("downgrade") ->
                PortalErrorCode.REDIRECT_REJECTED to DiagnosticStageName.REDIRECT
            raw.contains("unsupported") || raw.contains("not allowed") ->
                PortalErrorCode.UNSUPPORTED_PORTAL_RESPONSE to (stage ?: DiagnosticStageName.CONTENT)
            err is java.io.IOException ->
                PortalErrorCode.UNKNOWN_NETWORK_ERROR to (stage ?: DiagnosticStageName.HTTPS)
            else ->
                PortalErrorCode.INVALID_PORTAL_RESPONSE to (stage ?: DiagnosticStageName.CONTENT)
        }
    }

    private fun deriveSessionStatus(page: NativePortalPage): SessionStatus {
        val hasCaptchaInput = page.textFields.any { it.isCaptchaField }
        val hasCaptcha = hasCaptchaInput || page.captchaImageUrl != null || !page.captchaTextPrompt.isNullOrBlank()
        if (hasCaptcha && isCaptchaRejectedNotice(page.serverNotice)) {
            return SessionStatus.CAPTCHA_REQUIRED
        }
        if (hasActiveSessionForPortal()) {
            return if (hasCaptcha) SessionStatus.CAPTCHA_REQUIRED else SessionStatus.ACTIVE
        }
        return if (hasCaptcha) SessionStatus.CAPTCHA_REQUIRED else SessionStatus.ACTIVE
    }

    suspend fun runPortalDiagnostics(targetUrl: String): PortalDiagnosticsReport = withContext(Dispatchers.IO) {
        val startedAll = System.currentTimeMillis()
        val stages = mutableListOf<DiagnosticStageResult>()
        val safeTargetRaw = PortalUrlPolicy.validatePortalUrl(targetUrl)
        val parsedRaw = safeTargetRaw?.toHttpUrlOrNull()
        val host = PortalUrlPolicy.normalizeHost(parsedRaw?.host)
        val port = parsedRaw?.port?.takeIf { it > 0 } ?: 443

        if (safeTargetRaw == null || parsedRaw == null) {
            recordDiagnostic(
                stage = "diagnostics_init",
                rawUrl = targetUrl,
                hostPolicyAllowed = false,
                errorCategory = PortalErrorCode.UNSAFE_DESTINATION.name
            )
            return@withContext PortalDiagnosticsReport(
                targetUrl = PortalUrlPolicy.redactUrlForLog(targetUrl),
                host = host,
                checkedAtMillis = System.currentTimeMillis(),
                overallOk = false,
                totalDurationMs = (System.currentTimeMillis() - startedAll).coerceAtLeast(1L),
                primaryErrorCode = PortalErrorCode.UNSAFE_DESTINATION,
                failingStage = DiagnosticStageName.REDIRECT,
                summary = "Only approved official HTTPS Haryana Jamabandi hosts are allowed.",
                stages = listOf(
                    DiagnosticStageResult(
                        stage = DiagnosticStageName.REDIRECT,
                        ok = false,
                        durationMs = 1L,
                        detail = "Target URL failed the strict HTTPS and exact host allowlist policy.",
                        errorCode = PortalErrorCode.UNSAFE_DESTINATION
                    )
                )
            )
        }
        val safeTarget: String = safeTargetRaw
        val parsed = parsedRaw

        // Stage 1: DNS
        val dnsStart = System.currentTimeMillis()
        val resolvedAddrs = try {
            ipv4FirstDns.lookup(host)
        } catch (err: Throwable) {
            val dur = (System.currentTimeMillis() - dnsStart).coerceAtLeast(1L)
            val (code, _) = classifyPortalError(err, DiagnosticStageName.DNS)
            stages.add(
                DiagnosticStageResult(
                    stage = DiagnosticStageName.DNS,
                    ok = false,
                    durationMs = dur,
                    detail = err.message ?: "DNS lookup failed for $host",
                    errorCode = code
                )
            )
            return@withContext PortalDiagnosticsReport(
                targetUrl = targetUrl,
                host = host,
                checkedAtMillis = System.currentTimeMillis(),
                overallOk = false,
                totalDurationMs = (System.currentTimeMillis() - startedAll).coerceAtLeast(1L),
                primaryErrorCode = code,
                failingStage = DiagnosticStageName.DNS,
                summary = "DNS resolution failed for $host.",
                stages = stages
            )
        }
        val resolvedIps = resolvedAddrs.mapNotNull { it.hostAddress }
        val publicAddrs = resolvedAddrs.filter { addr ->
            val ip = addr.hostAddress.orEmpty()
            ip.isNotBlank() && !isPrivateOrReservedIp(ip)
        }
        val dnsDur = (System.currentTimeMillis() - dnsStart).coerceAtLeast(1L)
        if (publicAddrs.isEmpty()) {
            stages.add(
                DiagnosticStageResult(
                    stage = DiagnosticStageName.DNS,
                    ok = false,
                    durationMs = dnsDur,
                    detail = "Resolved address is private or reserved.",
                    errorCode = PortalErrorCode.UNSUPPORTED_PORTAL_RESPONSE
                )
            )
            return@withContext PortalDiagnosticsReport(
                targetUrl = targetUrl,
                host = host,
                checkedAtMillis = System.currentTimeMillis(),
                overallOk = false,
                totalDurationMs = (System.currentTimeMillis() - startedAll).coerceAtLeast(1L),
                resolvedIps = resolvedIps,
                primaryErrorCode = PortalErrorCode.UNSUPPORTED_PORTAL_RESPONSE,
                failingStage = DiagnosticStageName.DNS,
                summary = "Target resolved to a non-public IP address and was blocked.",
                stages = stages
            )
        }
        stages.add(
            DiagnosticStageResult(
                stage = DiagnosticStageName.DNS,
                ok = true,
                durationMs = dnsDur,
                detail = "Resolved $host to ${resolvedIps.joinToString(", ")}"
            )
        )

        // Stage 2: TCP connectivity
        val targetAddr = publicAddrs.first()
        val tcpStart = System.currentTimeMillis()
        val tcpOk = try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(targetAddr, port), 5_000)
            }
            true
        } catch (err: Throwable) {
            val dur = (System.currentTimeMillis() - tcpStart).coerceAtLeast(1L)
            val (code, _) = classifyPortalError(err, DiagnosticStageName.TCP)
            stages.add(
                DiagnosticStageResult(
                    stage = DiagnosticStageName.TCP,
                    ok = false,
                    durationMs = dur,
                    detail = "TCP port $port unreachable on ${targetAddr.hostAddress}: ${err.message ?: code.name}",
                    errorCode = code
                )
            )
            return@withContext PortalDiagnosticsReport(
                targetUrl = targetUrl,
                host = host,
                checkedAtMillis = System.currentTimeMillis(),
                overallOk = false,
                totalDurationMs = (System.currentTimeMillis() - startedAll).coerceAtLeast(1L),
                resolvedIps = resolvedIps,
                primaryErrorCode = code,
                failingStage = DiagnosticStageName.TCP,
                summary = "TCP connection to ${targetAddr.hostAddress}:$port failed (${code.name}).",
                stages = stages
            )
        }
        if (tcpOk) {
            stages.add(
                DiagnosticStageResult(
                    stage = DiagnosticStageName.TCP,
                    ok = true,
                    durationMs = (System.currentTimeMillis() - tcpStart).coerceAtLeast(1L),
                    detail = "Connected to ${targetAddr.hostAddress}:$port"
                )
            )
        }

        // Stage 3: Strict TLS handshake (default system trust + HTTPS hostname verification)
        if (parsed.scheme == "https") {
            val tlsStart = System.currentTimeMillis()
            try {
                Socket().use { rawSocket ->
                    rawSocket.connect(InetSocketAddress(targetAddr, port), 5_000)
                    rawSocket.soTimeout = 6_000
                    val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
                    (factory.createSocket(rawSocket, host, port, true) as SSLSocket).use { ssl ->
                        val params = ssl.sslParameters
                        params.endpointIdentificationAlgorithm = "HTTPS"
                        ssl.sslParameters = params
                        ssl.startHandshake()
                        val protocol = ssl.session.protocol
                        stages.add(
                            DiagnosticStageResult(
                                stage = DiagnosticStageName.TLS,
                                ok = true,
                                durationMs = (System.currentTimeMillis() - tlsStart).coerceAtLeast(1L),
                                detail = "TLS handshake verified ($protocol)"
                            )
                        )
                    }
                }
            } catch (err: Throwable) {
                val dur = (System.currentTimeMillis() - tlsStart).coerceAtLeast(1L)
                val (code, _) = classifyPortalError(err, DiagnosticStageName.TLS)
                stages.add(
                    DiagnosticStageResult(
                        stage = DiagnosticStageName.TLS,
                        ok = false,
                        durationMs = dur,
                        detail = err.message ?: "TLS handshake failed",
                        errorCode = code
                    )
                )
                return@withContext PortalDiagnosticsReport(
                    targetUrl = targetUrl,
                    host = host,
                    checkedAtMillis = System.currentTimeMillis(),
                    overallOk = false,
                    totalDurationMs = (System.currentTimeMillis() - startedAll).coerceAtLeast(1L),
                    resolvedIps = resolvedIps,
                    primaryErrorCode = code,
                    failingStage = DiagnosticStageName.TLS,
                    summary = "TLS handshake failed for $host (${code.name}).",
                    stages = stages
                )
            }
        }

        // Stage 4 & 5: HTTPS GET with manual allowlisted redirects (max 5 hops)
        val diagClient = OkHttpClient.Builder()
            .dns(ipv4FirstDns)
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(14, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        var hopUrl: String = safeTarget
        val visitedDiagHops = hashSetOf<String>()
        var redirects = 0
        var finalStatus: Int? = null
        var contentType: String? = null
        var htmlPreview = ""
        val httpStart = System.currentTimeMillis()

        try {
            while (true) {
                if (!visitedDiagHops.add(hopUrl)) {
                    throw IllegalStateException("Redirect loop detected")
                }
                val req = Request.Builder()
                    .url(hopUrl)
                    .header("User-Agent", DESKTOP_USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .build()
                val (code, location, cType, bodyText) = diagClient.newCall(req).awaitResponse().use { resp ->
                    val status = resp.code
                    val loc = resp.header("Location")
                    val type = resp.header("Content-Type")
                    val body = if (status in 200..299) {
                        resp.body?.string()?.take(24_000).orEmpty()
                    } else {
                        ""
                    }
                    Quad(status, loc, type, body)
                }
                finalStatus = code
                contentType = cType
                if (code in 300..399 && !location.isNullOrBlank()) {
                    if (redirects >= 5) {
                        throw IllegalStateException("Too many redirects ($redirects)")
                    }
                    val nextRaw = PortalUrlPolicy.resolveRelativeUrl(hopUrl, location)
                    val nextSafe = PortalUrlPolicy.validatePortalUrl(nextRaw)
                        ?: throw IllegalStateException("Redirect rejected: unapproved host or HTTP downgrade")
                    redirects++
                    hopUrl = nextSafe
                    continue
                }
                htmlPreview = bodyText
                break
            }
        } catch (err: Throwable) {
            val dur = (System.currentTimeMillis() - httpStart).coerceAtLeast(1L)
            val (code, failStage) = classifyPortalError(err, DiagnosticStageName.HTTPS)
            stages.add(
                DiagnosticStageResult(
                    stage = failStage,
                    ok = false,
                    durationMs = dur,
                    detail = err.message ?: "HTTPS request failed",
                    errorCode = code
                )
            )
            return@withContext PortalDiagnosticsReport(
                targetUrl = targetUrl,
                host = host,
                checkedAtMillis = System.currentTimeMillis(),
                overallOk = false,
                totalDurationMs = (System.currentTimeMillis() - startedAll).coerceAtLeast(1L),
                finalUrl = hopUrl,
                httpStatus = finalStatus,
                contentType = contentType,
                redirectCount = redirects,
                resolvedIps = resolvedIps,
                primaryErrorCode = code,
                failingStage = failStage,
                summary = "HTTPS request failed (${code.name}).",
                stages = stages
            )
        }

        val httpDur = (System.currentTimeMillis() - httpStart).coerceAtLeast(1L)
        val statusCode = finalStatus ?: 0
        val httpError = when {
            statusCode == 401 || statusCode == 403 -> PortalErrorCode.HTTP_ACCESS_DENIED
            statusCode == 408 -> PortalErrorCode.REQUEST_TIMEOUT
            statusCode in 500..599 -> PortalErrorCode.HTTP_SERVER_ERROR
            statusCode !in 200..299 -> PortalErrorCode.INVALID_PORTAL_RESPONSE
            else -> null
        }
        stages.add(
            DiagnosticStageResult(
                stage = DiagnosticStageName.HTTPS,
                ok = httpError == null,
                durationMs = httpDur,
                detail = "HTTP $statusCode (${contentType ?: "unknown content-type"})",
                errorCode = httpError
            )
        )
        stages.add(
            DiagnosticStageResult(
                stage = DiagnosticStageName.REDIRECT,
                ok = true,
                durationMs = 1L,
                detail = if (redirects == 0) "No redirects" else "Followed $redirects allowlisted redirect(s)"
            )
        )

        val contentErr = when {
            httpError != null -> httpError
            !(contentType.orEmpty().lowercase().contains("html") || contentType.orEmpty().lowercase().contains("xml")) ->
                PortalErrorCode.UNSUPPORTED_PORTAL_RESPONSE
            htmlPreview.lowercase().contains("session has expired") || PortalSection.isErrorPageUrl(hopUrl) ->
                PortalErrorCode.SESSION_EXPIRED
            else -> null
        }
        val contentDetail = when (contentErr) {
            null -> "HTML portal response received (${htmlPreview.length} bytes inspected)."
            PortalErrorCode.UNSUPPORTED_PORTAL_RESPONSE -> "Unexpected content-type: ${contentType ?: "empty"}."
            PortalErrorCode.SESSION_EXPIRED -> "Portal returned an error or session-expired page."
            else -> "HTTP $statusCode prevented content validation."
        }
        stages.add(
            DiagnosticStageResult(
                stage = DiagnosticStageName.CONTENT,
                ok = contentErr == null,
                durationMs = 1L,
                detail = contentDetail,
                errorCode = contentErr
            )
        )

        val overallOk = contentErr == null
        PortalDiagnosticsReport(
            targetUrl = targetUrl,
            host = host,
            checkedAtMillis = System.currentTimeMillis(),
            overallOk = overallOk,
            totalDurationMs = (System.currentTimeMillis() - startedAll).coerceAtLeast(1L),
            finalUrl = hopUrl,
            httpStatus = statusCode,
            contentType = contentType,
            redirectCount = redirects,
            resolvedIps = resolvedIps,
            primaryErrorCode = contentErr,
            failingStage = if (overallOk) null else if (httpError != null) DiagnosticStageName.HTTPS else DiagnosticStageName.CONTENT,
            summary = if (overallOk) "All network and portal response checks passed." else "Portal check failed (${contentErr?.name}).",
            stages = stages
        )
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    fun isNakalPriorityUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        return lower.contains("nakalrecord") ||
            (lower.contains("nakal") && !lower.contains("verif"))
    }

    fun isPortalErrorPage(doc: Document, currentUrl: String): Boolean {
        if (PortalSection.isErrorPageUrl(currentUrl)) return true
        val title = doc.title().replace(Regex("\\s+"), " ").trim().lowercase()
        if (title == "error page" ||
            title.contains("error page") ||
            title.contains("runtime error") ||
            title.contains("server error") ||
            title.contains("session expired") ||
            title.contains("service unavailable") ||
            title.contains("404 - file")
        ) {
            return true
        }
        val bodyText = doc.body()?.text()?.replace(Regex("\\s+"), " ")?.trim()?.lowercase().orEmpty()
        val hasErrorCue = bodyText.contains("server error in '/' application") ||
            bodyText.contains("an error has occurred") ||
            bodyText.contains("unexpected error occurred") ||
            bodyText.contains("session has expired") ||
            bodyText.contains("customerror")
        if (!hasErrorCue && !title.contains("error")) return false

        val hasInteractiveControls = doc.select("select, input[type=submit], button[type=submit]").isNotEmpty()
        val hasDataTable = doc.select("table").any { t ->
            t.select("table, select").isEmpty() && t.select("tr").size >= 2
        }
        return !hasInteractiveControls && !hasDataTable
    }

    fun hasActiveSessionForPortal(): Boolean {
        return cookieJar.hasCookiesForHost("jamabandi.nic.in")
    }

    fun currentCaptchaTokenState(
        captchaState: CaptchaState = CaptchaState.NOT_REQUESTED,
        challengePresent: Boolean = false
    ): CaptchaTokenState {
        return CaptchaTokenState(
            captchaState = captchaState,
            challengePresent = challengePresent,
            refreshCount = captchaRefreshCount.get(),
            lastRefreshedAtMillis = System.currentTimeMillis(),
            hasActiveSessionCookie = hasActiveSessionForPortal()
        )
    }

    fun recordTokenRefresh(
        captchaState: CaptchaState = CaptchaState.UNKNOWN,
        challengePresent: Boolean = false
    ): CaptchaTokenState {
        val count = captchaRefreshCount.incrementAndGet()
        return CaptchaTokenState(
            captchaState = captchaState,
            challengePresent = challengePresent,
            refreshCount = count,
            lastRefreshedAtMillis = System.currentTimeMillis(),
            hasActiveSessionCookie = hasActiveSessionForPortal()
        )
    }

    fun resetAllSessionAndCaptchaTokens(onCookiesCleared: (() -> Unit)? = null): CaptchaTokenState {
        warmNakalCache = null
        preferredHost = null
        lastErrorCode = null
        lastErrorStage = null
        sessionStatus = SessionStatus.NONE
        cookieJar.clearAll()
        val callbackInvoked = runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies {
                runCatching { cm.flush() }
                onCookiesCleared?.invoke()
            }
            true
        }.getOrDefault(false)
        if (!callbackInvoked) {
            onCookiesCleared?.invoke()
        }
        val count = captchaRefreshCount.incrementAndGet()
        return CaptchaTokenState(
            captchaState = CaptchaState.NOT_REQUESTED,
            challengePresent = false,
            refreshCount = count,
            lastRefreshedAtMillis = System.currentTimeMillis(),
            hasActiveSessionCookie = false
        )
    }

    fun cancelLowerPriorityRequests() {
        runCatching { menuClient.dispatcher.cancelAll() }
    }

    fun forceHardResync(onCookiesCleared: (() -> Unit)? = null): CaptchaTokenState {
        warmNakalCache = null
        inFlightNakalDeferred?.cancel()
        inFlightNakalDeferred = null
        inFlightNakalUrl = null
        runCatching { nakalPriorityClient.dispatcher.cancelAll() }
        runCatching { client.dispatcher.cancelAll() }
        runCatching { imageClient.dispatcher.cancelAll() }
        runCatching { menuClient.dispatcher.cancelAll() }
        runCatching { nakalPriorityClient.connectionPool.evictAll() }
        runCatching { client.connectionPool.evictAll() }
        runCatching { imageClient.connectionPool.evictAll() }
        runCatching { menuClient.connectionPool.evictAll() }
        return resetAllSessionAndCaptchaTokens(onCookiesCleared)
    }

    fun isCaptchaRejectedNotice(notice: String?): Boolean {
        if (notice.isNullOrBlank()) return false
        val lower = notice.lowercase()
        val mentionsCaptcha = lower.contains("captcha") ||
            lower.contains("verification code") ||
            lower.contains("security code")
        if (!mentionsCaptcha) return false
        val rejectionCues = listOf(
            "invalid",
            "incorrect",
            "wrong",
            "mismatch",
            "not match",
            "expired",
            "failed",
            "please enter",
            "re-enter",
            "retry",
            "again"
        )
        return rejectionCues.any { lower.contains(it) }
    }

    // Prefer IPv4 addresses first to avoid IPv6 blackholes on mobile/emulator networks
    private val ipv4FirstDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            return Dns.SYSTEM.lookup(hostname).sortedBy { addr ->
                if (addr is Inet4Address) 0 else 1
            }
        }
    }

    // Dedicated HTTP/1.1 client exclusively for highest-priority Jamabandi Nakal & cascading calls.
    // retryOnConnectionFailure is disabled so OkHttp can never silently replay state-changing POSTs.
    private val nakalPriorityClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .dns(ipv4FirstDns)
            .proxySelector(ProxySelector.getDefault())
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
            .connectionPool(ConnectionPool(4, 30, TimeUnit.SECONDS))
            .retryOnConnectionFailure(false)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .dns(ipv4FirstDns)
            .proxySelector(ProxySelector.getDefault())
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
            .connectionPool(ConnectionPool(4, 30, TimeUnit.SECONDS))
            .retryOnConnectionFailure(false)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .callTimeout(22, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    private val menuClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .dns(ipv4FirstDns)
            .proxySelector(ProxySelector.getDefault())
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
            .connectionPool(ConnectionPool(2, 15, TimeUnit.SECONDS))
            .retryOnConnectionFailure(false)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(18, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    private val imageClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .dns(ipv4FirstDns)
            .proxySelector(ProxySelector.getDefault())
            .protocols(listOf(Protocol.HTTP_1_1))
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
            .connectionPool(ConnectionPool(2, 15, TimeUnit.SECONDS))
            .retryOnConnectionFailure(false)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(18, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    /**
     * Copies matching RFC 6265 cookies (with full attributes) from the native jar to WebView
     * ONLY for validated HTTPS official portal URLs. Never logs cookie values.
     */
    fun syncCookiesToWebView(url: String) {
        val safeUrl = PortalUrlPolicy.validatePortalUrl(url) ?: return
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            var wrote = false
            cookieJar.getMatchingCookiesForWebView(safeUrl).forEach { cookie ->
                cm.setCookie(safeUrl, cookieJar.formatSetCookieHeader(cookie))
                wrote = true
            }
            if (wrote) cm.flush()
        }
    }

    /**
     * WebView's CookieManager.getCookie() omits Domain, Path, Secure, HttpOnly, and SameSite
     * attributes. To avoid inventing permissive cookie defaults, WebView and native sessions
     * are intentionally kept isolated in the reverse direction.
     */
    fun syncCookiesFromWebView(@Suppress("UNUSED_PARAMETER") url: String = PortalSection.PORTAL_HOME_URL): Boolean {
        return false
    }

    private fun pinUrlToPreferredHost(rawUrl: String): String {
        val preferred = preferredHost ?: return rawUrl
        val parsed = runCatching { rawUrl.toHttpUrlOrNull() }.getOrNull() ?: return rawUrl
        val current = parsed.host.lowercase()
        val apexPair = setOf("jamabandi.nic.in", "www.jamabandi.nic.in")
        return if (current in apexPair && preferred in apexPair && current != preferred) {
            parsed.newBuilder().host(preferred).build().toString()
        } else {
            rawUrl
        }
    }

    private fun encodeUrlSpaces(raw: String): String = PortalUrlPolicy.encodeUrlSpaces(raw)

    private suspend fun Call.awaitResponse(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!cont.isCancelled) {
                    cont.resumeWithException(e)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                if (cont.isCancelled) {
                    response.close()
                } else {
                    cont.resume(response)
                }
            }
        })
    }

    private fun alternatePortalUrl(url: String): String? {
        val parsed = runCatching { url.toHttpUrlOrNull() }.getOrNull() ?: return null
        val altHost = when (parsed.host.lowercase()) {
            "jamabandi.nic.in" -> "www.jamabandi.nic.in"
            "www.jamabandi.nic.in" -> "jamabandi.nic.in"
            else -> return null
        }
        return parsed.newBuilder().host(altHost).build().toString()
    }

    private fun isTransientGetResetError(err: Throwable): Boolean {
        val raw = err.message.orEmpty().lowercase()
        return err is SocketException ||
            err is java.io.EOFException ||
            err is java.net.ProtocolException ||
            raw.contains("connection reset") ||
            raw.contains("broken pipe") ||
            raw.contains("unexpected end of stream") ||
            raw.contains("stream was reset") ||
            raw.contains("eof")
    }

    private suspend fun executeGetWithFallback(
        url: String,
        httpClient: OkHttpClient = client,
        refererUrl: String? = null
    ): Pair<String, String> {
        val validatedStart = PortalUrlPolicy.validatePortalUrl(url)
            ?: throw UnsafePortalDestinationException("Blocked unapproved or non-HTTPS portal URL.")
        val pinned = pinUrlToPreferredHost(validatedStart)
        val safePinned = PortalUrlPolicy.validatePortalUrl(pinned) ?: validatedStart
        val candidateUrls = buildList {
            add(safePinned)
            alternatePortalUrl(safePinned)?.let { alt ->
                PortalUrlPolicy.validatePortalUrl(alt)?.let { add(it) }
            }
        }

        var lastError: Exception? = null
        for (attempt in candidateUrls.indices) {
            val startUrl = candidateUrls[attempt]
            val maxSocketRetries = if (transportOverrideForTesting == null) 1 else 0
            for (socketRetry in 0..maxSocketRetries) {
                val forceFreshSocket = socketRetry > 0 || attempt > 0
                try {
                    var hopUrl = startUrl
                    var currentReferer = refererUrl?.let { PortalUrlPolicy.validatePortalUrl(it) }
                    val visited = hashSetOf<String>()
                    var redirects = 0
                    while (true) {
                        if (!visited.add(hopUrl)) {
                            throw IllegalStateException("Redirect loop detected.")
                        }
                        val headers = linkedMapOf(
                            "User-Agent" to DESKTOP_USER_AGENT,
                            "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                            "Accept-Language" to "en-IN,en;q=0.9,hi;q=0.8",
                            "Upgrade-Insecure-Requests" to "1",
                            "Cache-Control" to "no-cache",
                            "Sec-Fetch-Dest" to "document",
                            "Sec-Fetch-Mode" to "navigate",
                            "Sec-Fetch-Site" to if (!currentReferer.isNullOrBlank() && PortalUrlPolicy.isSameOrigin(hopUrl, currentReferer)) "same-origin" else "none"
                        )
                        if (forceFreshSocket) {
                            headers["Connection"] = "close"
                        }
                        if (!currentReferer.isNullOrBlank()) {
                            headers["Referer"] = currentReferer
                        }
                        val transport = transportOverrideForTesting
                        val (code, location, bodyText, respUrl) = if (transport != null) {
                            val raw = transport.execute("GET", hopUrl, headers, null)
                            if (raw.setCookies.isNotEmpty()) {
                                cookieJar.saveRawSetCookies(raw.finalUrl, raw.setCookies)
                            }
                            Quad(raw.code, raw.location, raw.body, raw.finalUrl)
                        } else {
                            val reqBuilder = Request.Builder().url(hopUrl)
                            headers.forEach { (k, v) -> reqBuilder.header(k, v) }
                            httpClient.newCall(reqBuilder.build()).awaitResponse().use { response ->
                                val status = response.code
                                val loc = response.header("Location")
                                val resolvedRespUrl = response.request.url.toString()
                                val body = if (status in 200..299) {
                                    response.body?.string() ?: error("Empty response from portal")
                                } else {
                                    ""
                                }
                                Quad(status, loc, body, resolvedRespUrl)
                            }
                        }
                        if (code in 300..399 && !location.isNullOrBlank()) {
                            if (redirects >= 5) {
                                throw IllegalStateException("Too many redirects ($redirects)")
                            }
                            val nextRaw = PortalUrlPolicy.resolveRelativeUrl(respUrl, location)
                            val nextSafe = PortalUrlPolicy.validatePortalUrl(nextRaw)
                                ?: run {
                                    recordDiagnostic(
                                        stage = "get_redirect",
                                        rawUrl = nextRaw,
                                        hostPolicyAllowed = false,
                                        httpStatus = code,
                                        errorCategory = PortalErrorCode.REDIRECT_REJECTED.name
                                    )
                                    throw IllegalStateException("Redirect rejected: unapproved host or HTTP downgrade.")
                                }
                            // Strip Referer header when crossing origins
                            if (!PortalUrlPolicy.isSameOrigin(hopUrl, nextSafe)) {
                                currentReferer = null
                            }
                            redirects++
                            hopUrl = nextSafe
                            continue
                        }
                        if (code !in 200..299) {
                            if (code in 400..499 && code != 408 && code != 429) {
                                throw NonRetryableHttpException(code)
                            }
                            error("HTTP $code")
                        }
                        recordDiagnostic(
                            stage = "get_complete",
                            rawUrl = respUrl,
                            hostPolicyAllowed = true,
                            httpStatus = code
                        )
                        runCatching {
                            val finalHost = PortalUrlPolicy.normalizeHost(respUrl.toHttpUrlOrNull()?.host)
                            if (finalHost in PortalUrlPolicy.APEX_PORTAL_PAIR) {
                                preferredHost = finalHost
                            }
                        }
                        return bodyText to respUrl
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: NonRetryableHttpException) {
                    throw e
                } catch (e: UnsafePortalDestinationException) {
                    throw e
                } catch (e: Exception) {
                    if (e.message?.contains("Redirect", ignoreCase = true) == true) {
                        throw e
                    }
                    lastError = e
                    httpClient.connectionPool.evictAll()
                    if (socketRetry < maxSocketRetries && isTransientGetResetError(e)) {
                        delay(250)
                        continue
                    }
                    if (attempt < candidateUrls.lastIndex) {
                        delay(250)
                    }
                    break
                }
            }
        }
        throw (lastError ?: IllegalStateException("Network error"))
    }

    /**
     * Executes a state-changing ASP.NET POST strictly once — NEVER automatically replays
     * the POST after a timeout, connection reset, read error, or uncertain server failure.
     */
    private suspend fun executePostWithFallback(
        postUrl: String,
        refererUrl: String,
        formPairs: List<Pair<String, String>>,
        httpClient: OkHttpClient = client,
        allowSafeLookupRetry: Boolean = false
    ): Pair<String, String> {
        val validatedPost = PortalUrlPolicy.validatePortalUrl(postUrl)
            ?: run {
                recordDiagnostic(
                    stage = "post_validate",
                    rawUrl = postUrl,
                    hostPolicyAllowed = false,
                    errorCategory = PortalErrorCode.UNSAFE_DESTINATION.name,
                    postOutcomeCertainty = "NOT_SENT"
                )
                throw UnsafePortalDestinationException("Blocked unsafe or non-HTTPS form action destination.")
            }
        val validatedReferer = PortalUrlPolicy.validatePortalUrl(refererUrl) ?: validatedPost
        val pinnedPost = PortalUrlPolicy.validatePortalUrl(pinUrlToPreferredHost(validatedPost)) ?: validatedPost
        val pinnedReferer = PortalUrlPolicy.validatePortalUrl(pinUrlToPreferredHost(validatedReferer)) ?: validatedReferer
        val originHeader = PortalUrlPolicy.extractOrigin(pinnedReferer)

        val formBuilder = FormBody.Builder()
        formPairs.forEach { (k, v) -> formBuilder.add(k, v) }
        val body = formBuilder.build()

        val maxAttempts = if (allowSafeLookupRetry) 2 else 1
        var lastError: Exception? = null

        for (attempt in 0 until maxAttempts) {
            if (attempt > 0) {
                runCatching { httpClient.connectionPool.evictAll() }
                delay(250)
            }
            var hopUrl = pinnedPost
            var method = "POST"
            var includeOriginHeaders = true
            val visited = hashSetOf<String>()
            var redirects = 0
            var postTransmitted = false

            try {
                while (true) {
                    if (!visited.add("$method|$hopUrl")) {
                        throw IllegalStateException("Redirect loop detected.")
                    }
                    val headers = linkedMapOf(
                        "User-Agent" to DESKTOP_USER_AGENT,
                        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                        "Accept-Language" to "en-IN,en;q=0.9,hi;q=0.8",
                        "Cache-Control" to "no-cache",
                        // Prevent IIS from returning a half-closed pooled keep-alive socket between cascading taps
                        "Connection" to "close"
                    )
                    if (includeOriginHeaders) {
                        headers["Referer"] = pinnedReferer
                        if (method == "POST") {
                            headers["Origin"] = originHeader
                        }
                    }
                    if (method == "GET") {
                        headers["Upgrade-Insecure-Requests"] = "1"
                    }

                    if (method == "POST") {
                        postTransmitted = true
                    }
                    val transport = transportOverrideForTesting
                    val (code, location, bodyText, respUrl) = if (transport != null) {
                        val outgoingPairs = if (method == "POST") formPairs else null
                        val raw = transport.execute(method, hopUrl, headers, outgoingPairs)
                        if (raw.setCookies.isNotEmpty()) {
                            cookieJar.saveRawSetCookies(raw.finalUrl, raw.setCookies)
                        }
                        Quad(raw.code, raw.location, raw.body, raw.finalUrl)
                    } else {
                        val reqBuilder = Request.Builder().url(hopUrl)
                        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
                        if (method == "POST") {
                            reqBuilder.post(body)
                        } else {
                            reqBuilder.get()
                        }
                        httpClient.newCall(reqBuilder.build()).awaitResponse().use { response ->
                            val status = response.code
                            val loc = response.header("Location")
                            val resolvedRespUrl = response.request.url.toString()
                            val text = if (status in 200..299) {
                                response.body?.string() ?: error("Empty response from server")
                            } else {
                                ""
                            }
                            Quad(status, loc, text, resolvedRespUrl)
                        }
                    }

                    if (code in 300..399 && !location.isNullOrBlank()) {
                        if (redirects >= 5) {
                            throw IllegalStateException("Too many redirects ($redirects)")
                        }
                        val nextRaw = PortalUrlPolicy.resolveRelativeUrl(respUrl, location)
                        val nextSafe = PortalUrlPolicy.validatePortalUrl(nextRaw)
                            ?: run {
                                recordDiagnostic(
                                    stage = "post_redirect",
                                    rawUrl = nextRaw,
                                    hostPolicyAllowed = false,
                                    httpStatus = code,
                                    errorCategory = PortalErrorCode.REDIRECT_REJECTED.name,
                                    postOutcomeCertainty = if (postTransmitted) "UNCERTAIN" else "NOT_SENT"
                                )
                                throw IllegalStateException("Redirect rejected: unapproved host or HTTP downgrade.")
                            }
                        val sameOrigin = PortalUrlPolicy.isSameOrigin(hopUrl, nextSafe)
                        if (code == 307 || code == 308) {
                            // Never replay a POST body across origin changes
                            if (!sameOrigin && method == "POST") {
                                throw IllegalStateException("Redirect rejected: cross-origin POST replay blocked.")
                            }
                        } else if (code == 301 || code == 302 || code == 303) {
                            method = "GET"
                            if (!sameOrigin) {
                                includeOriginHeaders = false
                            }
                        }
                        redirects++
                        hopUrl = nextSafe
                        continue
                    }
                    if (code !in 200..299) {
                        if (code in 400..499) throw NonRetryableHttpException(code)
                        if (allowSafeLookupRetry && attempt + 1 < maxAttempts && redirects == 0 && (code == 502 || code == 503 || code == 504)) {
                            lastError = IllegalStateException("HTTP $code")
                            break
                        }
                        if (allowSafeLookupRetry) {
                            throw NonRetryableHttpException(code)
                        }
                        throw UncertainPostOutcomeException(UNCERTAIN_POST_MESSAGE, IllegalStateException("HTTP $code"))
                    }
                    recordDiagnostic(
                        stage = "post_complete",
                        rawUrl = respUrl,
                        hostPolicyAllowed = true,
                        httpStatus = code,
                        postOutcomeCertainty = "CONFIRMED_OK"
                    )
                    return bodyText to respUrl
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: UnsafePortalDestinationException) {
                throw e
            } catch (e: NonRetryableHttpException) {
                throw e
            } catch (e: UncertainPostOutcomeException) {
                recordDiagnostic(
                    stage = "post_uncertain",
                    rawUrl = hopUrl,
                    hostPolicyAllowed = true,
                    errorCategory = PortalErrorCode.SUBMISSION_UNCERTAIN.name,
                    postOutcomeCertainty = "UNCERTAIN"
                )
                throw e
            } catch (e: Exception) {
                if (e.message?.contains("Redirect", ignoreCase = true) == true) {
                    throw e
                }
                val canRetryLookup = allowSafeLookupRetry &&
                    attempt + 1 < maxAttempts &&
                    redirects == 0 &&
                    (isTransientGetResetError(e) || e is SocketTimeoutException || e is IOException)
                if (canRetryLookup) {
                    lastError = e
                    continue
                }
                if (postTransmitted && !allowSafeLookupRetry) {
                    recordDiagnostic(
                        stage = "post_uncertain",
                        rawUrl = hopUrl,
                        hostPolicyAllowed = true,
                        errorCategory = PortalErrorCode.SUBMISSION_UNCERTAIN.name,
                        postOutcomeCertainty = "UNCERTAIN"
                    )
                    throw UncertainPostOutcomeException(UNCERTAIN_POST_MESSAGE, e)
                }
                throw e
            }
        }
        throw (lastError ?: IllegalStateException("Network error"))
    }

    private inline fun <T> runPortalCatching(block: () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun fetchLivePortalMenu(
        homeUrl: String = PortalSection.PORTAL_HOME_URL
    ): Result<List<DiscoveredMenuLink>> = withContext(Dispatchers.IO) {
        menuMutex.withLock {
            runPortalCatching {
                val (html, finalUrl) = executeGetWithFallback(homeUrl, httpClient = menuClient)
                val doc = Jsoup.parse(html, finalUrl)
                if (isPortalErrorPage(doc, finalUrl)) {
                    throw PortalErrorPageException("Portal home returned Error Page")
                }

                val seenUrls = linkedSetOf<String>()
                val links = mutableListOf<DiscoveredMenuLink>()

                val anchors = doc.select("nav a[href], .navbar a[href], #menu a[href], .menu a[href], ul.nav a[href], header a[href], a[href]")
                anchors.forEach { anchor ->
                    val rawHref = anchor.attr("href").trim()
                    val absUrl = anchor.absUrl("href").trim()
                    val title = anchor.text().replace(Regex("\\s+"), " ").trim()
                    if (title.length < 3 || title.length > 75) return@forEach
                    if (rawHref.isBlank() ||
                        rawHref == "#" ||
                        rawHref.startsWith("javascript:", ignoreCase = true) ||
                        rawHref.startsWith("mailto:", ignoreCase = true) ||
                        rawHref.startsWith("tel:", ignoreCase = true) ||
                        PortalSection.isErrorPageUrl(absUrl)
                    ) {
                        return@forEach
                    }
                    val safeMenuUrl = PortalUrlPolicy.validatePortalUrl(absUrl) ?: return@forEach
                    if (seenUrls.add(safeMenuUrl)) {
                        val parentGroup = anchor.closest("li.dropdown, li.nav-item, div.dropdown")
                            ?.children()
                            ?.firstOrNull { it.tagName() == "a" || it.tagName() == "button" }
                            ?.text()
                            ?.trim()
                            .orEmpty()
                        links.add(
                            DiscoveredMenuLink(
                                title = title,
                                url = absUrl,
                                groupHint = if (parentGroup.equals(title, ignoreCase = true)) "" else parentGroup
                            )
                        )
                    }
                }
                links
            }
        }
    }

    private suspend fun fetchCleanDocument(
        targetUrl: String,
        httpClient: OkHttpClient
    ): Pair<Document, String> {
        val (html, finalUrl) = try {
            executeGetWithFallback(targetUrl, httpClient = httpClient)
        } catch (err: Exception) {
            if (!targetUrl.endsWith(".aspx", ignoreCase = true) && err.message?.contains("HTTP 404") == true) {
                executeGetWithFallback("$targetUrl.aspx", httpClient = httpClient)
            } else {
                throw err
            }
        }
        val doc = Jsoup.parse(html, finalUrl)
        if (!isPortalErrorPage(doc, finalUrl)) {
            return doc to finalUrl
        }

        // Auto-recover once: clear stale cookies, warm session at portal home, then load targetUrl
        val firstReason = doc.title().trim().ifBlank { finalUrl }
        cookieJar.clearAll()
        preferredHost = null
        httpClient.connectionPool.evictAll()
        delay(120)
        runCatching {
            executeGetWithFallback(PortalSection.PORTAL_HOME_URL, httpClient = httpClient)
        }
        val (retryHtml, retryUrl) = executeGetWithFallback(
            targetUrl,
            httpClient = httpClient,
            refererUrl = PortalSection.PORTAL_HOME_URL
        )
        val retryDoc = Jsoup.parse(retryHtml, retryUrl)
        if (isPortalErrorPage(retryDoc, retryUrl)) {
            throw PortalErrorPageException(
                "jamabandi.nic.in returned an ASP.NET Error Page ($firstReason). Tap Open Official Portal to continue on the site directly."
            )
        }
        return retryDoc to retryUrl
    }

    suspend fun warmupNakalPage(
        url: String = PortalSection.NAKAL.defaultUrl
    ): Result<NativePortalPage> = withContext(Dispatchers.IO) {
        val target = if (PortalSection.isErrorPageUrl(url)) PortalSection.NAKAL.defaultUrl else url
        warmNakalCache?.let { (cachedAt, cachedPage) ->
            if (System.currentTimeMillis() - cachedAt <= WARM_NAKAL_TTL_MS && hasActiveSessionForPortal()) {
                return@withContext Result.success(cachedPage)
            }
        }
        val existingDeferred = inFlightNakalDeferred
        if (existingDeferred != null && existingDeferred.isActive && inFlightNakalUrl == target) {
            return@withContext existingDeferred.await()
        }

        val deferred = CompletableDeferred<Result<NativePortalPage>>()
        inFlightNakalUrl = target
        inFlightNakalDeferred = deferred

        val result = sessionMutex.withLock {
            runPortalCatching {
                val startMs = System.currentTimeMillis()
                val (doc, finalUrl) = fetchCleanDocument(target, nakalPriorityClient)
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                val parsed = parseDocumentToPage(
                    doc = doc,
                    currentUrl = finalUrl,
                    fetchCaptchaImage = true,
                    fetchDurationMs = elapsed
                )
                if (parsed.selectFields.isNotEmpty() || parsed.textFields.isNotEmpty() || parsed.submitButtons.isNotEmpty()) {
                    warmNakalCache = System.currentTimeMillis() to parsed
                }
                parsed
            }
        }
        deferred.complete(result)
        result
    }

    suspend fun loadFormPage(
        url: String,
        fetchCaptchaImage: Boolean = true,
        forceFresh: Boolean = false
    ): Result<NativePortalPage> = withContext(Dispatchers.IO) {
        val cleanTarget = if (PortalSection.isErrorPageUrl(url)) PortalSection.NAKAL.defaultUrl else url
        val priorityNakal = isNakalPriorityUrl(cleanTarget)

        if (priorityNakal) {
            cancelLowerPriorityRequests()
            if (!forceFresh) {
                warmNakalCache?.let { (cachedAt, cachedPage) ->
                    if (System.currentTimeMillis() - cachedAt <= WARM_NAKAL_TTL_MS && hasActiveSessionForPortal()) {
                        warmNakalCache = null
                        return@withContext Result.success(cachedPage)
                    }
                }
                val existingDeferred = inFlightNakalDeferred
                if (existingDeferred != null && existingDeferred.isActive && inFlightNakalUrl == cleanTarget) {
                    val awaited = existingDeferred.await()
                    if (awaited.isSuccess) {
                        warmNakalCache = null
                        return@withContext awaited
                    }
                }
            } else {
                warmNakalCache = null
            }
        }

        val httpClient = if (priorityNakal) nakalPriorityClient else client
        sessionMutex.withLock {
            runPortalCatching {
                val startMs = System.currentTimeMillis()
                val (doc, finalUrl) = fetchCleanDocument(cleanTarget, httpClient)
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                val parsed = parseDocumentToPage(
                    doc = doc,
                    currentUrl = finalUrl,
                    fetchCaptchaImage = fetchCaptchaImage,
                    fetchDurationMs = elapsed
                )
                lastLiveSuccessAtMillis = System.currentTimeMillis()
                lastErrorCode = null
                lastErrorStage = null
                sessionStatus = deriveSessionStatus(parsed)
                parsed
            }.onFailure { err ->
                val (code, failStage) = classifyPortalError(err)
                lastErrorCode = code
                lastErrorStage = failStage
                sessionStatus = if (code == PortalErrorCode.SESSION_EXPIRED) SessionStatus.EXPIRED else SessionStatus.UNREACHABLE
            }
        }
    }

    private fun buildPostBackFormPairs(
        page: NativePortalPage,
        eventTarget: String,
        eventArgument: String,
        selectValues: Map<String, String>,
        radioValues: Map<String, String>,
        textValues: Map<String, String>,
        submitButton: FormSubmitButton?
    ): List<Pair<String, String>> {
        val formPairs = mutableListOf<Pair<String, String>>()
        page.hiddenFields.forEach { (k, v) ->
            when (k) {
                "__EVENTTARGET" -> formPairs.add(k to eventTarget)
                "__EVENTARGUMENT" -> formPairs.add(k to eventArgument)
                else -> formPairs.add(k to v)
            }
        }
        if (!page.hiddenFields.containsKey("__EVENTTARGET")) {
            formPairs.add("__EVENTTARGET" to eventTarget)
        }
        if (!page.hiddenFields.containsKey("__EVENTARGUMENT")) {
            formPairs.add("__EVENTARGUMENT" to eventArgument)
        }
        page.selectFields.forEach { select ->
            val value = selectValues[select.name] ?: select.selectedValue
            formPairs.add(select.name to value)
        }
        page.radioGroups.forEach { group ->
            val value = radioValues[group.name] ?: group.selectedValue
            if (value.isNotBlank()) {
                formPairs.add(group.name to value)
            }
        }
        page.textFields.forEach { field ->
            val value = textValues[field.name] ?: field.value
            formPairs.add(field.name to value)
        }
        if (submitButton != null && !submitButton.isPostBackLink && submitButton.name.isNotBlank()) {
            formPairs.add(submitButton.name to submitButton.value)
        }
        return formPairs
    }

    suspend fun submitPostBack(
        page: NativePortalPage,
        eventTarget: String,
        eventArgument: String,
        selectValues: Map<String, String>,
        radioValues: Map<String, String>,
        textValues: Map<String, String>,
        submitButton: FormSubmitButton? = null,
        fetchCaptchaImage: Boolean = false,
        sourceModuleUrl: String = page.currentUrl,
        allowSafeLookupRetry: Boolean = false
    ): Result<NativePortalPage> = withContext(Dispatchers.IO) {
        val canonicalUrl = if (PortalSection.isErrorPageUrl(sourceModuleUrl)) {
            PortalSection.NAKAL.defaultUrl
        } else {
            sourceModuleUrl.ifBlank { PortalSection.NAKAL.defaultUrl }
        }
        val priorityNakal = isNakalPriorityUrl(canonicalUrl) || isNakalPriorityUrl(page.currentUrl)
        if (priorityNakal) {
            cancelLowerPriorityRequests()
        }
        val httpClient = if (priorityNakal) nakalPriorityClient else client

        sessionMutex.withLock {
            runPortalCatching {
                val startMs = System.currentTimeMillis()
                val formPairs = buildPostBackFormPairs(
                    page = page,
                    eventTarget = eventTarget,
                    eventArgument = eventArgument,
                    selectValues = selectValues,
                    radioValues = radioValues,
                    textValues = textValues,
                    submitButton = submitButton
                )

                val rawAction = page.formActionUrl.trim()
                if (rawAction == PortalUrlPolicy.INVALID_ACTION_SENTINEL) {
                    recordDiagnostic(
                        stage = "post_action_blocked",
                        rawUrl = rawAction,
                        hostPolicyAllowed = false,
                        errorCategory = PortalErrorCode.UNSAFE_DESTINATION.name,
                        postOutcomeCertainty = "NOT_SENT"
                    )
                    throw UnsafePortalDestinationException(
                        "Blocked form submission: the portal form action targeted an unapproved or insecure host."
                    )
                }
                val candidatePostUrl = if (rawAction.isBlank()) {
                    canonicalUrl
                } else if (PortalSection.isErrorPageUrl(rawAction)) {
                    canonicalUrl
                } else {
                    rawAction
                }
                val postUrl = PortalUrlPolicy.validatePortalUrl(candidatePostUrl)
                    ?: run {
                        recordDiagnostic(
                            stage = "post_action_blocked",
                            rawUrl = candidatePostUrl,
                            hostPolicyAllowed = false,
                            errorCategory = PortalErrorCode.UNSAFE_DESTINATION.name,
                            postOutcomeCertainty = "NOT_SENT"
                        )
                        throw UnsafePortalDestinationException(
                            "Blocked form submission: destination must be an approved HTTPS Haryana Jamabandi host."
                        )
                    }
                val refererUrl = if (PortalSection.isErrorPageUrl(page.currentUrl)) canonicalUrl else page.currentUrl

                // Default path executes POST strictly once; read-only cascading dropdown/radio lookups may opt into 1 fresh-socket retry.
                val (initialHtml, initialFinalUrl) = executePostWithFallback(
                    postUrl = postUrl,
                    refererUrl = refererUrl,
                    formPairs = formPairs,
                    httpClient = httpClient,
                    allowSafeLookupRetry = allowSafeLookupRetry
                )
                var html = initialHtml
                var finalUrl = initialFinalUrl
                var doc = Jsoup.parse(html, finalUrl)

                // Follow client-side JS/meta redirect when returned HTML has no wide data table yet
                // (e.g. Nakal popup/report handoff after clicking row link from a compact Khewat/Khatoni summary table)
                val initialHasWideDataTable = doc.select("table").any { tbl ->
                    val rows = tbl.select("tr")
                    rows.size >= 2 && (rows.firstOrNull()?.select("th, td")?.size ?: 0) >= 5
                }
                if (!initialHasWideDataTable) {
                    val redirectUrl = extractJsRedirectUrl(html, finalUrl)
                    if (redirectUrl != null) {
                        val redirectRes = runCatching {
                            executeGetWithFallback(
                                url = redirectUrl,
                                httpClient = httpClient,
                                refererUrl = finalUrl
                            )
                        }.getOrNull()
                        if (redirectRes != null && redirectRes.first.isNotBlank()) {
                            html = redirectRes.first
                            finalUrl = redirectRes.second
                            doc = Jsoup.parse(html, finalUrl)
                        }
                    }
                }

                // Only run full printable-report HTML parsing when the form is missing or dropped
                // (avoids double-parsing multi-MB village dropdown pages like Palwal with 13,000+ Khasras).
                val formMissingOrDropped = doc.select("form").isEmpty() ||
                    (page.hiddenFields.containsKey("__VIEWSTATE") &&
                        doc.select("input[name=__VIEWSTATE]").isEmpty())
                val looksLikePrintableNakal = if (formMissingOrDropped) {
                    val parsedReport = NakalReportParser.parseHtml(html, finalUrl)
                    val hasWideDataTable = doc.select("table").any { tbl ->
                        val rows = tbl.select("tr")
                        rows.size >= 2 && (rows.firstOrNull()?.select("th, td")?.size ?: 0) >= 5
                    }
                    (parsedReport != null && parsedReport.hasDetails) || hasWideDataTable
                } else {
                    false
                }

                val droppedForm = !looksLikePrintableNakal && formMissingOrDropped
                if (isPortalErrorPage(doc, finalUrl) || droppedForm) {
                    val failureDetail = when {
                        isPortalErrorPage(doc, finalUrl) -> "Error page: ${doc.title().trim().ifBlank { PortalUrlPolicy.redactUrlForLog(finalUrl) }}"
                        droppedForm -> "Portal dropped ASP.NET form state (__VIEWSTATE)"
                        else -> "Session expired"
                    }
                    recordDiagnostic(
                        stage = "post_error_page",
                        rawUrl = finalUrl,
                        hostPolicyAllowed = true,
                        errorCategory = PortalErrorCode.SESSION_EXPIRED.name,
                        postOutcomeCertainty = "CONFIRMED_ERROR_PAGE"
                    )
                    throw PortalErrorPageException(
                        "jamabandi.nic.in returned an error or expired session ($failureDetail). Return to the portal page and verify state before submitting again."
                    )
                }

                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                val parsed = parseDocumentToPage(
                    doc = doc,
                    currentUrl = finalUrl,
                    fetchCaptchaImage = fetchCaptchaImage,
                    fetchDurationMs = elapsed,
                    preloadedHtml = html
                )
                lastLiveSuccessAtMillis = System.currentTimeMillis()
                lastErrorCode = null
                lastErrorStage = null
                sessionStatus = deriveSessionStatus(parsed)
                parsed
            }.onFailure { err ->
                val (code, failStage) = classifyPortalError(err)
                lastErrorCode = code
                lastErrorStage = failStage
                sessionStatus = if (code == PortalErrorCode.SESSION_EXPIRED) SessionStatus.EXPIRED else SessionStatus.UNREACHABLE
            }
        }
    }

    suspend fun fetchImageBytesWithSession(
        imageUrl: String,
        refererUrl: String
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            runPortalCatching {
                if (imageUrl.startsWith("data:image", ignoreCase = true)) {
                    decodeDataUriImage(imageUrl) ?: error("Invalid data URI captcha")
                } else {
                    val bustedUrl = appendTokenQuery(imageUrl)
                    fetchImageBytesRaw(bustedUrl, refererUrl) ?: error("Empty or invalid captcha image")
                }
            }
        }
    }

    private fun appendTokenQuery(rawUrl: String): String {
        val cleaned = rawUrl
            .replace(Regex("([?&])(_t|_tok)=[^&]*"), "$1")
            .replace("?&", "?")
            .trimEnd('?', '&')
        val separator = if (cleaned.contains("?")) "&" else "?"
        return "$cleaned${separator}_t=${System.currentTimeMillis()}"
    }

    /**
     * Upgrades http:// -> https:// strictly for exact allowlisted official Haryana Jamabandi
     * hosts when loading CAPTCHA/image assets so proxy-generated HTTP image URLs are fetched
     * securely over HTTPS instead of being silently dropped.
     */
    private fun validateOrUpgradeOfficialAssetUrl(rawUrl: String): String? {
        PortalUrlPolicy.validatePortalUrl(rawUrl)?.let { return it }
        val encoded = PortalUrlPolicy.encodeUrlSpaces(rawUrl)
        val parsed = runCatching { encoded.toHttpUrlOrNull() }.getOrNull() ?: return null
        if (parsed.scheme != "http") return null
        if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) return null
        if (parsed.port != 80) return null
        val host = PortalUrlPolicy.normalizeHost(parsed.host)
        if (!PortalUrlPolicy.isAllowedGovernmentHost(host)) return null
        val upgraded = parsed.newBuilder().scheme("https").port(443).host(host).build().toString()
        return PortalUrlPolicy.validatePortalUrl(upgraded)
    }

    private fun fetchImageBytesRaw(imageUrl: String, refererUrl: String): ByteArray? {
        val pinnedRaw = pinUrlToPreferredHost(imageUrl)
        val safeImageUrl = validateOrUpgradeOfficialAssetUrl(pinnedRaw)
            ?: validateOrUpgradeOfficialAssetUrl(imageUrl)
            ?: return null
        val pinnedReferer = pinUrlToPreferredHost(refererUrl)
        val safeReferer = PortalUrlPolicy.validatePortalUrl(pinnedReferer)
            ?: PortalUrlPolicy.validatePortalUrl(refererUrl)
        val candidateImageUrls = buildList {
            add(safeImageUrl)
            alternatePortalUrl(safeImageUrl)?.let { alt ->
                PortalUrlPolicy.validatePortalUrl(alt)?.let { add(it) }
            }
        }
        var okBytes: ByteArray? = null
        for (candidateUrl in candidateImageUrls) {
            okBytes = runCatching {
                var hopUrl = candidateUrl
                val visited = hashSetOf<String>()
                var redirects = 0
                while (true) {
                    if (!visited.add(hopUrl)) return@runCatching null
                    val parsedHop = hopUrl.toHttpUrlOrNull() ?: return@runCatching null
                    val sameOrigin = !safeReferer.isNullOrBlank() && PortalUrlPolicy.isSameOrigin(hopUrl, safeReferer)
                    val reqBuilder = Request.Builder()
                        .url(parsedHop)
                        .header("User-Agent", DESKTOP_USER_AGENT)
                        .header("Cache-Control", "no-cache, no-store, must-revalidate")
                        .header("Pragma", "no-cache")
                        .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                        .header("Sec-Fetch-Dest", "image")
                        .header("Sec-Fetch-Mode", "no-cors")
                        .header("Sec-Fetch-Site", if (sameOrigin) "same-origin" else "cross-site")
                        .header("Connection", "close")
                    if (sameOrigin && !safeReferer.isNullOrBlank()) {
                        reqBuilder.header("Referer", safeReferer)
                    }
                    val (code, loc, bytes) = imageClient.newCall(reqBuilder.build()).execute().use { response ->
                        val status = response.code
                        val location = response.header("Location")
                        val payload = if (status in 200..299) response.body?.bytes() else null
                        Triple(status, location, payload)
                    }
                    if (code in 300..399 && !loc.isNullOrBlank()) {
                        if (redirects >= 3) return@runCatching null
                        val nextRaw = PortalUrlPolicy.resolveRelativeUrl(hopUrl, loc)
                        val nextSafe = validateOrUpgradeOfficialAssetUrl(nextRaw) ?: return@runCatching null
                        redirects++
                        hopUrl = nextSafe
                        continue
                    }
                    if (bytes != null && BitmapFactory.decodeByteArray(bytes, 0, bytes.size) != null) {
                        return@runCatching bytes
                    }
                    return@runCatching null
                }
                @Suppress("UNREACHABLE_CODE")
                null
            }.getOrNull()
            if (okBytes != null) return okBytes
            runCatching { imageClient.connectionPool.evictAll() }
        }

        // Fallback to platform HttpURLConnection with redirects disabled and per-hop validation
        for (candidateUrl in candidateImageUrls) {
            val fallbackBytes = runCatching {
                var hopUrl = candidateUrl
                val visited = hashSetOf<String>()
                var redirects = 0
                while (true) {
                    if (!visited.add(hopUrl)) return@runCatching null
                    var conn: HttpURLConnection? = null
                    try {
                        conn = (URL(hopUrl).openConnection() as HttpURLConnection).apply {
                            instanceFollowRedirects = false
                            useCaches = false
                            connectTimeout = 6_000
                            readTimeout = 10_000
                            requestMethod = "GET"
                            setRequestProperty("User-Agent", DESKTOP_USER_AGENT)
                            if (!safeReferer.isNullOrBlank() && PortalUrlPolicy.isSameOrigin(hopUrl, safeReferer)) {
                                setRequestProperty("Referer", safeReferer)
                            }
                            setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                            setRequestProperty("Pragma", "no-cache")
                            setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                            setRequestProperty("Connection", "close")
                            val cookies = cookieJar.cookieHeaderFor(hopUrl)
                            if (cookies.isNotBlank()) setRequestProperty("Cookie", cookies)
                        }
                        val code = conn.responseCode
                        val setCookies = conn.headerFields["Set-Cookie"].orEmpty()
                        cookieJar.saveRawSetCookies(hopUrl, setCookies)
                        if (code in 300..399) {
                            val loc = conn.getHeaderField("Location") ?: return@runCatching null
                            if (redirects >= 3) return@runCatching null
                            val nextRaw = PortalUrlPolicy.resolveRelativeUrl(hopUrl, loc)
                            val nextSafe = validateOrUpgradeOfficialAssetUrl(nextRaw) ?: return@runCatching null
                            redirects++
                            hopUrl = nextSafe
                            continue
                        }
                        if (code !in 200..299) return@runCatching null
                        val bytes = conn.inputStream.use { it.readBytes() }
                        return@runCatching if (BitmapFactory.decodeByteArray(bytes, 0, bytes.size) != null) bytes else null
                    } finally {
                        conn?.disconnect()
                    }
                }
                @Suppress("UNREACHABLE_CODE")
                null
            }.getOrNull()
            if (fallbackBytes != null) return fallbackBytes
        }
        return null
    }

    private fun decodeDataUriImage(dataUri: String): ByteArray? {
        val commaIdx = dataUri.indexOf(',')
        if (commaIdx <= 0) return null
        val payload = dataUri.substring(commaIdx + 1).trim()
        return runCatching {
            val bytes = Base64.decode(payload, Base64.DEFAULT)
            if (BitmapFactory.decodeByteArray(bytes, 0, bytes.size) != null) bytes else null
        }.getOrNull()
    }

    fun parseDocumentToPage(
        doc: Document,
        currentUrl: String,
        fetchCaptchaImage: Boolean = true,
        fetchDurationMs: Long = 0L,
        preloadedHtml: String? = null
    ): NativePortalPage {
        val rawHtml = preloadedHtml ?: doc.outerHtml()
        if (isPortalErrorPage(doc, currentUrl)) {
            throw PortalErrorPageException("jamabandi.nic.in returned an Error Page — tap Resync API to reconnect.")
        }
        val pageTitle = doc.title().trim().ifBlank { "Jamabandi Haryana" }
        val form = doc.selectFirst("form#aspnetForm, form#form1, form[method=post], form")
        val rawFormAction = form?.attr("action")?.trim().orEmpty()
        val formActionUrl = if (rawFormAction.isBlank() || PortalSection.isErrorPageUrl(rawFormAction)) {
            PortalUrlPolicy.validatePortalUrl(currentUrl) ?: PortalUrlPolicy.INVALID_ACTION_SENTINEL
        } else {
            PortalUrlPolicy.resolveAndValidateFormAction(currentUrl, rawFormAction)
                ?: PortalUrlPolicy.INVALID_ACTION_SENTINEL
        }
        val formScope: Element = form ?: doc

        // 1. Hidden ASP.NET fields
        val hiddenFields = linkedMapOf<String, String>()
        formScope.select("input[type=hidden]").forEach { input ->
            val name = input.attr("name").trim()
            if (name.isNotBlank()) {
                hiddenFields[name] = input.attr("value")
            }
        }

        // 1b. Preserve checked checkboxes inside ASP.NET forms so postbacks never reset them
        formScope.select("input[type=checkbox][checked]").forEach { cb ->
            val name = cb.attr("name").trim()
            if (name.isNotBlank() && !hiddenFields.containsKey(name)) {
                hiddenFields[name] = cb.attr("value").ifBlank { "on" }
            }
        }

        // 2. Select dropdowns (fallback to whole document if form tag wraps only part of controls)
        val selectFields = mutableListOf<FormSelectField>()
        val selectNodes = formScope.select("select").ifEmpty { doc.select("select") }
        selectNodes.forEach { selectEl ->
            val name = selectEl.attr("name").trim()
            if (name.isBlank()) return@forEach
            val id = selectEl.attr("id").trim()
            val label = resolveFieldLabel(doc, selectEl, id, name)
            val options = selectEl.select("option").map { opt ->
                val optLabel = opt.text().replace(Regex("\\s+"), " ").trim()
                val optValue = if (opt.hasAttr("value")) opt.attr("value") else optLabel
                SelectOption(
                    value = optValue,
                    label = optLabel,
                    selected = opt.hasAttr("selected")
                )
            }.toMutableList()
            if (options.isEmpty()) {
                val style = selectEl.attr("style").lowercase().replace(" ", "")
                val hidden = style.contains("display:none") || style.contains("visibility:hidden")
                if (hidden || !isKhasraOrRecordSelect(label, id, name)) return@forEach
                options.add(
                    SelectOption(
                        value = "",
                        label = "Select ${label.ifBlank { "Option" }}",
                        selected = true
                    )
                )
            }
            val selectedVal = options.firstOrNull { it.selected }?.value ?: options.first().value
            val onChangeSnippet = "${selectEl.attr("onchange")} ${selectEl.parent()?.attr("onchange").orEmpty()}"
            val (triggersPb, pbTarget, pbArg) = parsePostBackSnippet(onChangeSnippet)
            selectFields.add(
                FormSelectField(
                    name = name,
                    id = id,
                    label = label,
                    options = options,
                    selectedValue = selectedVal,
                    triggersPostBack = triggersPb,
                    postBackTarget = pbTarget,
                    postBackArgument = pbArg
                )
            )
        }

        // 3. Radio button groups (handles ASP.NET RadioButtonList tables, wrapped labels, single/double quotes)
        val radioMap = linkedMapOf<String, MutableList<FormRadioOption>>()
        val radioElements = linkedMapOf<String, Element>()
        // Avoid the CSS attribute case-insensitive flag here: the bundled Jsoup
        // selector engine does not consistently match it across Android/JVM versions.
        // Select inputs first, then compare the type attribute case-insensitively.
        val radioNodes = formScope.select("input")
            .filter { it.attr("type").equals("radio", ignoreCase = true) }
            .ifEmpty {
                doc.select("input").filter { it.attr("type").equals("radio", ignoreCase = true) }
            }
        radioNodes.forEach { radio ->
            val name = radio.attr("name").trim()
            if (name.isBlank()) return@forEach
            val style = radio.attr("style").lowercase().replace(" ", "")
            if (style.contains("display:none") || style.contains("visibility:hidden")) return@forEach
            val id = radio.attr("id").trim()
            val value = radio.attr("value")
            val checked = radio.hasAttr("checked")
            val parentSnippet = "${radio.parent()?.attr("onclick").orEmpty()} ${radio.parent()?.attr("onchange").orEmpty()}"
            val postBackSnippet = "${radio.attr("onclick")} ${radio.attr("onchange")} $parentSnippet"
            val (triggersPostBack, postBackTarget, postBackArgument) = parsePostBackSnippet(postBackSnippet)
            val optionLabel = findLabelForId(doc, id)?.text()?.replace(Regex("\\s+"), " ")?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: radio.closest("label")?.text()?.replace(Regex("\\s+"), " ")?.trim()
                    ?.takeIf { it.isNotBlank() }
                ?: radio.nextElementSibling()?.takeIf { it.tagName() in setOf("label", "span") }
                    ?.text()?.replace(Regex("\\s+"), " ")?.trim()
                    ?.takeIf { it.isNotBlank() }
                ?: radio.nextSibling()?.toString()?.replace(Regex("<[^>]+>"), "")?.replace(Regex("\\s+"), " ")?.trim()
                    ?.takeIf { it.isNotBlank() }
                ?: cleanIdentifierLabel(value)
            radioMap.getOrPut(name) { mutableListOf() }.add(
                FormRadioOption(
                    value = value,
                    label = optionLabel,
                    checked = checked,
                    triggersPostBack = triggersPostBack,
                    postBackTarget = postBackTarget,
                    postBackArgument = postBackArgument
                )
            )
            radioElements.putIfAbsent(name, radio)
        }
        val radioGroups = radioMap.map { (name, opts) ->
            val selected = opts.firstOrNull { it.checked }?.value ?: opts.firstOrNull()?.value.orEmpty()
            val label = radioElements[name]?.let { resolveRadioGroupLabel(doc, it, name, opts) }
                ?: cleanIdentifierLabel(name)
            FormRadioGroup(
                name = name,
                label = label,
                options = opts,
                selectedValue = selected
            )
        }

        // 4. Text / Search / Captcha inputs
        val textFields = mutableListOf<FormTextField>()
        formScope.select("input[type=text], input:not([type]), input[type=number], input[type=date], input[type=search], input[type=tel]").forEach { input ->
            val name = input.attr("name").trim()
            if (name.isBlank()) return@forEach
            if (input.hasAttr("hidden")) return@forEach
            val style = input.attr("style").lowercase().replace(" ", "")
            if (style.contains("display:none") || style.contains("visibility:hidden")) return@forEach
            val id = input.attr("id").trim()
            val value = input.attr("value")
            val placeholder = input.attr("placeholder").trim()
            val label = resolveFieldLabel(doc, input, id, name)
            val ariaLabel = input.attr("aria-label").trim()
            val titleAttr = input.attr("title").trim()
            val isCaptcha = listOf(name, id, label, placeholder, ariaLabel, titleAttr).any { txt ->
                txt.contains("captcha", ignoreCase = true) ||
                    txt.contains("security code", ignoreCase = true) ||
                    txt.contains("verification code", ignoreCase = true) ||
                    txt.contains("enter code", ignoreCase = true) ||
                    txt.contains("कैप्चा") ||
                    txt.contains("सुरक्षा कोड") ||
                    txt.contains("सत्यापन कोड") ||
                    txt.contains("कोड दर्ज")
            }
            textFields.add(
                FormTextField(
                    name = name,
                    id = id,
                    label = label,
                    value = value,
                    placeholder = placeholder,
                    isCaptchaField = isCaptcha
                )
            )
        }

        // 5. Detect CAPTCHA Refresh PostBack Control + Submit / Search Buttons
        val captchaRefreshControl = detectCaptchaRefreshControl(doc)
        val submitButtons = mutableListOf<FormSubmitButton>()
        val seenButtons = hashSetOf<String>()
        formScope.select("input[type=submit], button[type=submit]").forEach { btn ->
            val style = btn.attr("style").lowercase().replace(" ", "")
            if (style.contains("display:none") || style.contains("visibility:hidden")) return@forEach
            val name = btn.attr("name").trim()
            if (captchaRefreshControl != null && name == captchaRefreshControl.first) return@forEach
            val value = btn.attr("value").ifBlank { btn.text() }.trim()
            val label = value.ifBlank { cleanIdentifierLabel(name) }
            if (label.isBlank()) return@forEach
            val key = "$name:$value"
            if (seenButtons.add(key)) {
                submitButtons.add(FormSubmitButton(name = name, value = value, label = label))
            }
        }
        doc.select("a[href*=__doPostBack]").forEach { link ->
            val href = link.attr("href")
            val match = DO_POST_BACK_REGEX.find(href)
            if (match != null) {
                val target = match.groupValues[1]
                val arg = match.groupValues.getOrNull(2).orEmpty()
                if (captchaRefreshControl != null && target == captchaRefreshControl.first) return@forEach
                val label = link.text().trim()
                if (label.length in 2..40 &&
                    (label.contains("search", ignoreCase = true) ||
                        label.contains("submit", ignoreCase = true) ||
                        label.contains("view", ignoreCase = true) ||
                        label.contains("show", ignoreCase = true) ||
                        label.contains("check", ignoreCase = true) ||
                        label.contains("nakal", ignoreCase = true))
                ) {
                    val key = "pb:$target:$arg"
                    if (seenButtons.add(key)) {
                        submitButtons.add(
                            FormSubmitButton(
                                name = target,
                                value = label,
                                label = label,
                                isPostBackLink = true,
                                postBackTarget = target,
                                postBackArgument = arg
                            )
                        )
                    }
                }
            }
        }
        formScope.select(
            "input[type=button][onclick*=__doPostBack], button[type=button][onclick*=__doPostBack], button:not([type])[onclick*=__doPostBack]"
        ).forEach { btn ->
            val style = btn.attr("style").lowercase().replace(" ", "")
            if (style.contains("display:none") || style.contains("visibility:hidden")) return@forEach
            val onclick = btn.attr("onclick")
            val match = DO_POST_BACK_REGEX.find(onclick) ?: return@forEach
            val target = match.groupValues[1]
            val arg = match.groupValues.getOrNull(2).orEmpty()
            if (captchaRefreshControl != null && target == captchaRefreshControl.first) return@forEach
            val label = btn.attr("value").ifBlank { btn.text() }.trim().ifBlank { cleanIdentifierLabel(target) }
            if (label.isBlank()) return@forEach
            val key = "pb:$target:$arg"
            if (seenButtons.add(key)) {
                submitButtons.add(
                    FormSubmitButton(
                        name = target,
                        value = label,
                        label = label,
                        isPostBackLink = true,
                        postBackTarget = target,
                        postBackArgument = arg
                    )
                )
            }
        }

        // 6. Live CAPTCHA image (skipped on intermediate dropdown postbacks for speed)
        val captchaResolution = resolveCaptcha(
            doc = doc,
            currentUrl = currentUrl,
            textFields = textFields,
            fetchImageOverNetwork = fetchCaptchaImage
        )
        val captchaImageUrl = captchaResolution.imageUrl
        val captchaBytes = captchaResolution.imageBytes
        val captchaTextPrompt = captchaResolution.textPrompt

        // 7. Result Tables (filtering out layout wrapper tables that contain form inputs or nested tables)
        val parsedTables = mutableListOf<ParsedResultTable>()
        doc.select("table").forEach { table ->
            val hasNestedTable = table.select("table").any { it !== table }
            if (hasNestedTable || table.select("select, input[type=text], input[type=search]").isNotEmpty()) {
                return@forEach
            }
            val rows = table.select("tr")
            if (rows.size < 2) return@forEach

            val headerCells = rows.firstOrNull()?.select("th, td")?.map {
                it.text().replace(Regex("\\s+"), " ").trim()
            }.orEmpty()
            if (headerCells.isEmpty() || headerCells.all { it.isBlank() }) return@forEach

            val dataRows = mutableListOf<List<String>>()
            val rowLinks = mutableListOf<ParsedActionLink>()
            rows.drop(1).forEach { tr ->
                val cells = tr.select("td, th").map { cell ->
                    cell.text().replace(Regex("\\s+"), " ").trim()
                }
                if (cells.isNotEmpty() && cells.any { it.isNotBlank() }) {
                    dataRows.add(cells)
                }
                tr.select("a").forEach { a ->
                    extractActionLink(a, currentUrl)?.let { rowLinks.add(it) }
                }
                tr.select("input[type=submit], input[type=button], button").forEach { btn ->
                    val btnName = btn.attr("name").trim()
                    val btnLabel = btn.attr("value").trim().ifBlank { btn.text().trim() }.ifBlank { "Open" }
                    if (btnName.isNotBlank() && btnLabel.length in 2..60) {
                        rowLinks.add(
                            ParsedActionLink(
                                label = btnLabel,
                                url = currentUrl,
                                isPostBack = true,
                                postBackTarget = btnName,
                                postBackArgument = ""
                            )
                        )
                    }
                }
            }
            if (dataRows.isNotEmpty()) {
                val tableCaption = table.selectFirst("caption")?.text()?.trim()
                    ?: table.previousElementSibling()?.takeIf { it.tagName() in setOf("h1", "h2", "h3", "h4", "strong") }
                        ?.text()?.trim()
                    ?: ""
                parsedTables.add(
                    ParsedResultTable(
                        title = tableCaption,
                        headers = headerCells,
                        rows = dataRows.take(250),
                        rowLinks = rowLinks.distinctBy { "${it.isPostBack}|${it.url}|${it.postBackTarget}|${it.postBackArgument}" }.take(50)
                    )
                )
            }
        }

        // 8. Actionable PDF/Result/Nakal Links on page (including window.open & __doPostBack)
        val actionLinks = doc.select(
            "a[href$=.pdf], a[href*=ShowDeed], a[href*=Nakal], a[href*=Print], " +
                "a[onclick*=window.open], a[href*=window.open]"
        )
            .mapNotNull { a ->
                val link = extractActionLink(a, currentUrl) ?: return@mapNotNull null
                if (link.label.length in 2..60) link else null
            }
            .distinctBy { "${it.isPostBack}|${it.url}|${it.postBackTarget}|${it.postBackArgument}" }
            .take(20)

        // 9. Server status / error message
        val notice = listOfNotNull(
            doc.selectFirst("span[id*=lblMsg], span[id*=lblError], span[id*=lblMessage], .alert-danger, .alert-warning, .alert-info")
                ?.text()?.replace(Regex("\\s+"), " ")?.trim()
                ?.takeIf { it.isNotBlank() },
            doc.selectFirst("span[style*=red], font[color=red]")
                ?.text()?.replace(Regex("\\s+"), " ")?.trim()
                ?.takeIf { it.isNotBlank() }
        ).firstOrNull()

        return NativePortalPage(
            currentUrl = currentUrl,
            formActionUrl = formActionUrl,
            pageTitle = pageTitle,
            hiddenFields = hiddenFields,
            selectFields = selectFields,
            radioGroups = radioGroups,
            textFields = textFields,
            submitButtons = submitButtons,
            captchaImageBytes = captchaBytes,
            captchaImageUrl = captchaImageUrl,
            captchaTextPrompt = captchaTextPrompt,
            captchaRefreshTarget = captchaRefreshControl?.first,
            captchaRefreshArgument = captchaRefreshControl?.second.orEmpty(),
            captchaRefreshToken = captchaRefreshCount.get().toString(),
            fetchDurationMs = fetchDurationMs,
            tables = parsedTables,
            actionLinks = actionLinks,
            serverNotice = notice,
            rawHtml = if (rawHtml.length <= 500_000 && (parsedTables.isNotEmpty() || rawHtml.contains("जमाबंदी") || rawHtml.contains("khewat", ignoreCase = true))) rawHtml else ""
        )
    }

    private fun detectCaptchaRefreshControl(doc: Document): Pair<String, String>? {
        val candidates = doc.select(
            "input[type=submit], input[type=image], button, a[href*=__doPostBack], img[onclick*=__doPostBack]"
        )
        for (el in candidates) {
            val id = el.attr("id").lowercase()
            val name = el.attr("name").trim()
            val alt = el.attr("alt").lowercase()
            val title = el.attr("title").lowercase()
            val value = el.attr("value").lowercase()
            val text = el.text().lowercase()
            val src = el.attr("src").lowercase()
            val onclick = el.attr("onclick")
            val href = el.attr("href")

            val descriptor = "$id ${name.lowercase()} $alt $title $value $text $src"
            val looksLikeRefresh = descriptor.contains("refresh") ||
                descriptor.contains("reload") ||
                descriptor.contains("regen") ||
                (descriptor.contains("cap") && (descriptor.contains("new") || descriptor.contains("img") || descriptor.contains("btn")))
            if (!looksLikeRefresh) continue

            val pbMatch = DO_POST_BACK_REGEX.find("$href $onclick")
            if (pbMatch != null) {
                return pbMatch.groupValues[1] to pbMatch.groupValues.getOrNull(2).orEmpty()
            }
            if (name.isNotBlank()) {
                return name to ""
            }
        }
        return null
    }

    private data class CaptchaResolution(
        val imageUrl: String?,
        val imageBytes: ByteArray?,
        val textPrompt: String?
    )

    private fun urlPathForImageCheck(rawSrc: String): String {
        val trimmed = rawSrc.trim()
        if (trimmed.startsWith("data:", ignoreCase = true)) return ""
        val withoutSchemeHost = trimmed.replace(Regex("^https?://[^/]+", RegexOption.IGNORE_CASE), "")
        return withoutSchemeHost.lowercase()
    }

    private fun isCaptchaDecorationOrControl(el: Element): Boolean {
        val rawSrc = el.attr("src").trim()
        val pathLower = urlPathForImageCheck(rawSrc)
        val id = el.attr("id").lowercase()
        val name = el.attr("name").lowercase()
        val alt = el.attr("alt").lowercase()
        val cls = el.attr("class").lowercase()
        // Never match bare "nic"/"gov" against full URLs because jamabandi.nic.in contains "nic"
        val hardDecorations = listOf(
            "logo", "emblem", "ashoka", "header", "footer", "banner",
            "calendar", "audio", "speaker", "sound", "webresource.axd",
            "scriptresource.axd", "nic-logo", "nic_logo", "gov-logo", "gov_logo", ".svg"
        )
        val srcIdNameMeta = "$pathLower $id $name $cls"
        if (hardDecorations.any { token -> srcIdNameMeta.contains(token) || alt.contains(token) }) {
            return true
        }
        // Only treat refresh/reload/reset/arrow as a control when the image source, id, or name
        // indicates a button/icon (so a CAPTCHA image with alt="Click to reload" is kept).
        val controlTokens = listOf("refresh", "reload", "reset", "arrow")
        return controlTokens.any { token -> srcIdNameMeta.contains(token) }
    }

    private fun isExplicitCaptchaImage(el: Element): Boolean {
        if (isCaptchaDecorationOrControl(el)) return false
        val rawSrc = el.attr("src").trim()
        val pathLower = urlPathForImageCheck(rawSrc)
        val meta = "${el.attr("id")} ${el.attr("name")} $pathLower ${el.attr("alt")} ${el.attr("class")} ${el.attr("title")}".lowercase()
        val explicitTokens = listOf(
            "captcha", "cimage", "verify", "verifyimage", "secimg", "random", "randimg",
            "security", "turing", "generatecaptcha", "getcaptcha", "getcap", "showcaptcha",
            "botdetect", "drawtext", "drawimage", "capimg", "cap.aspx", "captchacode",
            "captchaimg", "codeimg", "codeimage", "code.aspx", "jpegimage", "kaptcha",
            "imagehandler", "validate", "image.aspx", "img.aspx", "img.ashx", ".ashx",
            "captchaimage.axd", ".axd", "imgcode", "imgcap"
        )
        return explicitTokens.any { token -> meta.contains(token) }
    }

    private fun resolveCaptcha(
        doc: Document,
        currentUrl: String,
        textFields: List<FormTextField>,
        fetchImageOverNetwork: Boolean = true
    ): CaptchaResolution {
        val candidateImgs = linkedSetOf<Element>()

        // Strategy A: Case-insensitive CAPTCHA image & ASP.NET handler detection (including .axd and <input type="image">)
        doc.select("img, input[type=image]").forEach { el ->
            if (isExplicitCaptchaImage(el)) {
                candidateImgs.add(el)
            }
        }

        // Strategy B: Proximity search from any detected captcha <input> field
        val captchaInputs = textFields.filter { it.isCaptchaField }
        captchaInputs.forEach { field ->
            val inputEl = if (field.id.isNotBlank()) {
                doc.getElementById(field.id)
            } else {
                doc.select("input").firstOrNull { it.attr("name") == field.name }
            }
            var parent = inputEl?.parent()
            var depth = 0
            while (parent != null && depth < 5) {
                parent.select("img, input[type=image]").forEach { img ->
                    if (!isCaptchaDecorationOrControl(img)) {
                        candidateImgs.add(img)
                    }
                }
                parent = parent.parent()
                depth++
            }
        }

        // Strategy C: Inline data:image base64 CAPTCHA images
        doc.select("img[src^=data:image], input[type=image][src^=data:image]").forEach { img ->
            if (!isCaptchaDecorationOrControl(img)) {
                candidateImgs.add(img)
            }
        }

        for (img in candidateImgs.take(12)) {
            val rawSrc = img.attr("src").trim()
            if (rawSrc.isBlank()) continue
            if (rawSrc.startsWith("data:image", ignoreCase = true)) {
                val decoded = decodeDataUriImage(rawSrc)
                if (decoded != null) {
                    return CaptchaResolution(imageUrl = rawSrc, imageBytes = decoded, textPrompt = null)
                }
                continue
            }
            val absUrl = img.absUrl("src").trim().ifBlank { resolveRelativeUrl(currentUrl, rawSrc) }
            val pinnedUrl = pinUrlToPreferredHost(absUrl)
            val safeAbsUrl = validateOrUpgradeOfficialAssetUrl(pinnedUrl) ?: validateOrUpgradeOfficialAssetUrl(absUrl)
            if (safeAbsUrl != null && fetchImageOverNetwork) {
                val bytes = fetchImageBytesRaw(safeAbsUrl, currentUrl)
                if (bytes != null) {
                    return CaptchaResolution(imageUrl = safeAbsUrl, imageBytes = bytes, textPrompt = null)
                }
            }
        }

        // Fallback URL if an image candidate existed even when bytes failed
        val fallbackUrl = candidateImgs.firstOrNull()?.let { img ->
            val rawSrc = img.attr("src").trim()
            if (rawSrc.startsWith("data:image", ignoreCase = true)) {
                rawSrc
            } else {
                val absUrl = img.absUrl("src").trim().ifBlank { resolveRelativeUrl(currentUrl, rawSrc) }
                val pinnedUrl = pinUrlToPreferredHost(absUrl)
                validateOrUpgradeOfficialAssetUrl(pinnedUrl) ?: validateOrUpgradeOfficialAssetUrl(absUrl)
            }
        }

        // Strategy D: Text/Math CAPTCHA inside span/label/div near captcha input
        val textPrompt = doc.select(
            "span[id*=captcha], label[id*=captcha], div[id*=captcha], " +
                "span[class*=captcha], span[id*=lblCode], span[id*=lblCap], " +
                "span[id*=Captcha], label[id*=Captcha], div[id*=Captcha]"
        ).mapNotNull { el ->
            el.text().replace(Regex("\\s+"), " ").trim()
                .takeIf { it.length in 2..32 && !it.contains("enter captcha", ignoreCase = true) }
        }.firstOrNull()

        return CaptchaResolution(
            imageUrl = fallbackUrl,
            imageBytes = null,
            textPrompt = textPrompt
        )
    }

    private fun extractActionLink(a: Element, currentUrl: String): ParsedActionLink? {
        val label = a.text().replace(Regex("\\s+"), " ").trim().ifBlank { "Open" }
        val rawHref = a.attr("href").trim()
        val onclick = a.attr("onclick").trim()

        val pbMatch = DO_POST_BACK_REGEX.find("$rawHref $onclick")
        if (pbMatch != null) {
            return ParsedActionLink(
                label = label,
                url = currentUrl,
                isPostBack = true,
                postBackTarget = pbMatch.groupValues[1],
                postBackArgument = pbMatch.groupValues.getOrNull(2).orEmpty()
            )
        }

        val winOpenMatch = Regex("(?:window\\.open\\(\\s*|window\\.location\\s*=\\s*|location\\.href\\s*=\\s*)['\"]([^'\"]+)['\"]", RegexOption.IGNORE_CASE)
            .find("$rawHref $onclick")
        if (winOpenMatch != null) {
            val resolved = PortalUrlPolicy.resolveRelativeUrl(currentUrl, winOpenMatch.groupValues[1])
            val safeResolved = PortalUrlPolicy.validatePortalUrl(resolved)
            if (safeResolved != null) {
                return ParsedActionLink(label = label, url = safeResolved)
            }
            return null
        }

        val abs = a.absUrl("href").trim().ifBlank {
            if (rawHref.isNotBlank() && !rawHref.startsWith("javascript:", ignoreCase = true) && !rawHref.startsWith("#")) {
                PortalUrlPolicy.resolveRelativeUrl(currentUrl, rawHref)
            } else {
                ""
            }
        }
        val safeAbs = PortalUrlPolicy.validatePortalUrl(abs)
        if (safeAbs != null) {
            return ParsedActionLink(label = label, url = safeAbs)
        }
        return null
    }

    private fun resolveRelativeUrl(baseUrl: String, relative: String): String {
        return PortalUrlPolicy.resolveRelativeUrl(baseUrl, relative)
    }

    private fun findLabelForId(doc: Document, id: String): Element? {
        if (id.isBlank()) return null
        return doc.select("label[for]").firstOrNull { it.attr("for") == id }
    }

    private fun resolveRadioGroupLabel(
        doc: Document,
        firstRadio: Element,
        name: String,
        options: List<FormRadioOption>
    ): String {
        val optionLabelsLower = options.map { it.label.trim().lowercase() }.toSet()
        fun isMeaningfulGroupLabel(text: String): Boolean {
            if (text.length < 3 || text.length > 50) return false
            if (text.count { it.isLetter() } < 2) return false
            return text.lowercase() !in optionLabelsLower
        }
        // If inside an ASP.NET RadioButtonList table, inspect outside the radio table for the group caption
        val radioTable = firstRadio.closest("table")
        val searchAnchor = if (radioTable != null && radioTable.select("input[type=radio]").size > 1) {
            radioTable
        } else {
            firstRadio
        }
        val ignoredTags = setOf("select", "input", "button", "textarea", "option", "script", "style", "table")
        var prevSibling = searchAnchor.previousElementSibling()
        while (prevSibling != null) {
            if (prevSibling.tagName().lowercase() !in ignoredTags) {
                val prevText = prevSibling.text().replace(Regex("\\s+"), " ").trim().trimEnd(':', '*', ' ')
                if (isMeaningfulGroupLabel(prevText)) {
                    return prevText
                }
            }
            prevSibling = prevSibling.previousElementSibling()
        }
        val parentRow = searchAnchor.parent()?.closest("tr, div.form-group, div.row, fieldset")
        if (parentRow != null) {
            val legend = parentRow.selectFirst("legend")?.text()?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
            if (isMeaningfulGroupLabel(legend)) {
                return legend
            }
            val labelEl = parentRow.select("label, th, span[id*=lbl], td:first-child")
                .firstOrNull { candidate ->
                    val insideRadioTable = radioTable != null && candidate.parents().any { it === radioTable }
                    val txt = candidate.text().replace(Regex("\\s+"), " ").trim().trimEnd(':', '*', ' ')
                    !insideRadioTable && isMeaningfulGroupLabel(txt)
                }
            val text = labelEl?.text()?.replace(Regex("\\s+"), " ")?.trim()?.trimEnd(':', '*', ' ').orEmpty()
            if (text.isNotBlank()) return text
        }
        val genericNames = setOf("select", "option", "radio", "rbl", "search", "mode", "type", "group", "list")
        val cleaned = cleanIdentifierLabel(name)
        return if (!isMeaningfulGroupLabel(cleaned) || cleaned.lowercase() in genericNames) {
            "Search By"
        } else {
            cleaned
        }
    }

    private fun resolveFieldLabel(doc: Document, el: Element, id: String, name: String): String {
        findLabelForId(doc, id)?.text()?.replace(Regex("\\s+"), " ")?.trim()
            ?.takeIf { it.isNotBlank() }?.let { return it }
        val parentRow = el.closest("tr, div.form-group, div.row")
        if (parentRow != null) {
            val labelEl = parentRow.selectFirst("label, th, span[id*=lbl], td:first-child")
            val text = labelEl?.text()?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
            if (text.isNotBlank() && text.length <= 50 && !text.equals(el.text(), ignoreCase = true)) {
                return text.trimEnd(':', '*', ' ')
            }
        }
        val placeholder = el.attr("placeholder").trim()
        if (placeholder.isNotBlank()) return placeholder
        return cleanIdentifierLabel(name)
    }

    private fun cleanIdentifierLabel(raw: String): String {
        val tail = raw.substringAfterLast('$').substringAfterLast('_')
            .removePrefix("ddl")
            .removePrefix("txt")
            .removePrefix("rbl")
            .removePrefix("btn")
        return tail.replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .replace('_', ' ')
            .trim()
            .replaceFirstChar { it.uppercase() }
            .ifBlank { "Option" }
    }

    private fun extractJsRedirectUrl(html: String, baseUrl: String): String? {
        val pattern = Regex(
            "(?:window\\.open\\(\\s*|window\\.location(?:\\.href)?\\s*=\\s*|location\\.href\\s*=\\s*)['\"]([^'\"]+)['\"]",
            RegexOption.IGNORE_CASE
        )
        val candidate = pattern.find(html)?.groupValues?.getOrNull(1)?.trim() ?: return null
        if (candidate.isBlank() || candidate.startsWith("javascript:", ignoreCase = true)) return null
        val resolved = PortalUrlPolicy.resolveRelativeUrl(baseUrl, candidate)
        return PortalUrlPolicy.validatePortalUrl(resolved)
    }

    private fun extractOrigin(url: String): String {
        return PortalUrlPolicy.extractOrigin(url)
    }
}
