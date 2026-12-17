package com.example.data.portal

import android.graphics.BitmapFactory
import android.util.Base64
import android.webkit.CookieManager
import kotlinx.coroutines.CancellationException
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
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.ProxySelector
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.random.Random

private class SessionCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val host = url.host.lowercase()
        val existing = store.getOrPut(host) { mutableListOf() }
        synchronized(existing) {
            cookies.forEach { incoming ->
                existing.removeAll { it.name == incoming.name && it.path == incoming.path }
                if (incoming.expiresAt > System.currentTimeMillis()) {
                    existing.add(incoming)
                }
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val host = url.host.lowercase()
        val result = mutableListOf<Cookie>()
        store.forEach { (storedHost, list) ->
            if (host == storedHost || host.endsWith(".$storedHost")) {
                synchronized(list) {
                    list.removeAll { it.expiresAt <= now }
                    result.addAll(list.filter { it.matches(url) })
                }
            }
        }
        return result
    }

    fun hasCookiesForHost(host: String): Boolean {
        val now = System.currentTimeMillis()
        val normalized = host.lowercase()
        return store.entries.any { (storedHost, list) ->
            (normalized == storedHost || normalized.endsWith(".$storedHost")) &&
                synchronized(list) {
                    list.removeAll { it.expiresAt <= now }
                    list.isNotEmpty()
                }
        }
    }

    fun cookieHeaderFor(url: String): String {
        val httpUrl = runCatching { url.toHttpUrlOrNull() }.getOrNull() ?: return ""
        return loadForRequest(httpUrl).joinToString("; ") { "${it.name}=${it.value}" }
    }

    fun saveRawSetCookies(url: String, setCookieHeaders: List<String>) {
        val httpUrl = runCatching { url.toHttpUrlOrNull() }.getOrNull() ?: return
        val parsed = setCookieHeaders.mapNotNull { Cookie.parse(httpUrl, it) }
        if (parsed.isNotEmpty()) {
            saveFromResponse(httpUrl, parsed)
        }
    }

    fun getAllCookiesForHost(host: String): List<Cookie> {
        val now = System.currentTimeMillis()
        val normalized = host.lowercase()
        val out = mutableListOf<Cookie>()
        store.forEach { (storedHost, list) ->
            if (normalized == storedHost || normalized.endsWith(".$storedHost")) {
                synchronized(list) {
                    list.removeAll { it.expiresAt <= now }
                    out.addAll(list)
                }
            }
        }
        return out
    }

    fun clearAll() {
        store.clear()
    }
}

object AspNetPortalClient {

    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private val cookieJar = SessionCookieJar()
    private val sessionMutex = Mutex()
    private val captchaTokenSeq = AtomicLong(0L)
    private val captchaRefreshCount = AtomicInteger(0)

    fun nextCaptchaToken(): String {
        val seq = captchaTokenSeq.incrementAndGet()
        val nonce = Random.nextInt(0x1000, 0xFFFF).toString(16).uppercase()
        return "CAP-${seq.toString().padStart(4, '0')}-$nonce"
    }

    fun hasActiveSessionForPortal(): Boolean {
        return cookieJar.hasCookiesForHost("jamabandi.nic.in")
    }

    fun currentCaptchaTokenState(token: String = nextCaptchaToken()): CaptchaTokenState {
        return CaptchaTokenState(
            token = token,
            refreshCount = captchaRefreshCount.get(),
            lastRefreshedAtMillis = System.currentTimeMillis(),
            hasActiveSessionCookie = hasActiveSessionForPortal()
        )
    }

    fun recordTokenRefresh(token: String = nextCaptchaToken()): CaptchaTokenState {
        val count = captchaRefreshCount.incrementAndGet()
        return CaptchaTokenState(
            token = token,
            refreshCount = count,
            lastRefreshedAtMillis = System.currentTimeMillis(),
            hasActiveSessionCookie = hasActiveSessionForPortal()
        )
    }

    fun resetAllSessionAndCaptchaTokens(): CaptchaTokenState {
        cookieJar.clearAll()
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
        val freshToken = nextCaptchaToken()
        val count = captchaRefreshCount.incrementAndGet()
        return CaptchaTokenState(
            token = freshToken,
            refreshCount = count,
            lastRefreshedAtMillis = System.currentTimeMillis(),
            hasActiveSessionCookie = false
        )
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

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .dns(ipv4FirstDns)
            .proxySelector(ProxySelector.getDefault())
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
            .connectionPool(ConnectionPool(4, 30, TimeUnit.SECONDS))
            .retryOnConnectionFailure(true)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(18, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val imageClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .dns(ipv4FirstDns)
            .proxySelector(ProxySelector.getDefault())
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS, ConnectionSpec.COMPATIBLE_TLS))
            .connectionPool(ConnectionPool(2, 20, TimeUnit.SECONDS))
            .retryOnConnectionFailure(true)
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    /**
     * Copies current OkHttp session cookies into Android WebView CookieManager so
     * escalating from Native Lookup into Live Portal WebView retains session state.
     */
    fun syncCookiesToWebView(url: String) {
        runCatching {
            val host = URL(url).host
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cookieJar.getAllCookiesForHost(host).forEach { cookie ->
                val cookieHeader = "${cookie.name}=${cookie.value}; path=${cookie.path}"
                cm.setCookie(url, cookieHeader)
            }
            cm.flush()
        }
    }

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

    private suspend fun executeGetWithFallback(url: String): Pair<String, String> {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", DESKTOP_USER_AGENT)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Upgrade-Insecure-Requests", "1")
            .build()

        var lastError: Exception? = null
        for (attempt in 0..1) {
            try {
                client.newCall(request).awaitResponse().use { response ->
                    if (!response.isSuccessful) {
                        val code = response.code
                        if (code in 400..499) throw NonRetryableHttpException(code)
                        error("HTTP $code")
                    }
                    val html = response.body?.string() ?: error("Empty response from portal")
                    return html to response.request.url.toString()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: NonRetryableHttpException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt == 0) {
                    client.connectionPool.evictAll()
                    delay(200)
                }
            }
        }
        throw (lastError ?: IllegalStateException("Network error"))
    }

    private class NonRetryableHttpException(code: Int) : IllegalStateException("HTTP $code")

    private suspend fun executePostWithFallback(
        postUrl: String,
        refererUrl: String,
        formPairs: List<Pair<String, String>>
    ): Pair<String, String> {
        val formBuilder = FormBody.Builder()
        formPairs.forEach { (k, v) -> formBuilder.add(k, v) }
        val body = formBuilder.build()

        val request = Request.Builder()
            .url(postUrl)
            .header("User-Agent", DESKTOP_USER_AGENT)
            .header("Referer", refererUrl)
            .header("Origin", extractOrigin(refererUrl))
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "en-US,en;q=0.9")
            .post(body)
            .build()

        var lastError: Exception? = null
        for (attempt in 0..1) {
            try {
                client.newCall(request).awaitResponse().use { response ->
                    if (!response.isSuccessful) {
                        val code = response.code
                        if (code in 400..499) throw NonRetryableHttpException(code)
                        error("HTTP $code")
                    }
                    val html = response.body?.string() ?: error("Empty response from server")
                    return html to response.request.url.toString()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: NonRetryableHttpException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt == 0) {
                    client.connectionPool.evictAll()
                    delay(200)
                }
            }
        }
        throw (lastError ?: IllegalStateException("Server postback failed"))
    }

    suspend fun fetchLivePortalMenu(
        homeUrl: String = PortalSection.PORTAL_HOME_URL
    ): Result<List<DiscoveredMenuLink>> = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            runCatching {
                val (html, finalUrl) = executeGetWithFallback(homeUrl)
                val doc = Jsoup.parse(html, finalUrl)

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
                        rawHref.startsWith("tel:", ignoreCase = true)
                    ) {
                        return@forEach
                    }
                    val parsedMenuUrl = absUrl.toHttpUrlOrNull() ?: return@forEach
                    val menuHost = parsedMenuUrl.host.lowercase()
                    val isOfficialHost = menuHost == "jamabandi.nic.in" ||
                        menuHost.endsWith(".jamabandi.nic.in") ||
                        menuHost == "nic.in" ||
                        menuHost.endsWith(".nic.in") ||
                        menuHost == "haryana.gov.in" ||
                        menuHost.endsWith(".haryana.gov.in")
                    if (!isOfficialHost) {
                        return@forEach
                    }
                    if (seenUrls.add(absUrl)) {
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

    suspend fun loadFormPage(
        url: String,
        fetchCaptchaImage: Boolean = true
    ): Result<NativePortalPage> = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            runCatching {
                val startMs = System.currentTimeMillis()
                val (html, finalUrl) = try {
                    executeGetWithFallback(url)
                } catch (err: Exception) {
                    if (!url.endsWith(".aspx", ignoreCase = true) && err.message?.contains("HTTP 404") == true) {
                        executeGetWithFallback("$url.aspx")
                    } else {
                        throw err
                    }
                }
                val doc = Jsoup.parse(html, finalUrl)
                val token = nextCaptchaToken()
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                parseDocumentToPage(
                    doc = doc,
                    currentUrl = finalUrl,
                    captchaToken = token,
                    fetchCaptchaImage = fetchCaptchaImage,
                    fetchDurationMs = elapsed
                )
            }
        }
    }

    suspend fun submitPostBack(
        page: NativePortalPage,
        eventTarget: String,
        eventArgument: String,
        selectValues: Map<String, String>,
        radioValues: Map<String, String>,
        textValues: Map<String, String>,
        submitButton: FormSubmitButton? = null,
        fetchCaptchaImage: Boolean = false
    ): Result<NativePortalPage> = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            runCatching {
                val startMs = System.currentTimeMillis()
                val formPairs = mutableListOf<Pair<String, String>>()

                // Carry all hidden ASP.NET state tokens (__VIEWSTATE, __EVENTVALIDATION, etc.)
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

                val postUrl = page.formActionUrl.ifBlank { page.currentUrl }
                val (html, finalUrl) = executePostWithFallback(
                    postUrl = postUrl,
                    refererUrl = page.currentUrl,
                    formPairs = formPairs
                )
                val doc = Jsoup.parse(html, finalUrl)
                val token = nextCaptchaToken()
                val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                parseDocumentToPage(
                    doc = doc,
                    currentUrl = finalUrl,
                    captchaToken = token,
                    fetchCaptchaImage = fetchCaptchaImage,
                    fetchDurationMs = elapsed
                )
            }
        }
    }

    suspend fun fetchImageBytesWithSession(
        imageUrl: String,
        refererUrl: String,
        refreshToken: String = nextCaptchaToken()
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        sessionMutex.withLock {
            runCatching {
                if (imageUrl.startsWith("data:image", ignoreCase = true)) {
                    decodeDataUriImage(imageUrl) ?: error("Invalid data URI captcha")
                } else {
                    val bustedUrl = appendTokenQuery(imageUrl, refreshToken)
                    fetchImageBytesRaw(bustedUrl, refererUrl) ?: error("Empty or invalid captcha image")
                }
            }
        }
    }

    private fun appendTokenQuery(rawUrl: String, token: String): String {
        val cleaned = rawUrl
            .replace(Regex("([?&])(_t|_tok)=[^&]*"), "$1")
            .replace("?&", "?")
            .trimEnd('?', '&')
        val separator = if (cleaned.contains("?")) "&" else "?"
        return "$cleaned${separator}_tok=${URLEncoder.encode(token, "UTF-8")}&_t=${System.currentTimeMillis()}"
    }

    private fun fetchImageBytesRaw(imageUrl: String, refererUrl: String): ByteArray? {
        val parsedImageUrl = imageUrl.toHttpUrlOrNull() ?: return null
        val okBytes = runCatching {
            val request = Request.Builder()
                .url(parsedImageUrl)
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Referer", refererUrl)
                .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                .header("Connection", "close")
                .build()
            imageClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@runCatching null
                val bytes = response.body?.bytes() ?: return@runCatching null
                if (BitmapFactory.decodeByteArray(bytes, 0, bytes.size) != null) bytes else null
            }
        }.getOrNull()
        if (okBytes != null) return okBytes

        // Fallback to platform HttpURLConnection with synced session cookies
        var conn: HttpURLConnection? = null
        return runCatching {
            conn = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 6_000
                readTimeout = 8_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", DESKTOP_USER_AGENT)
                setRequestProperty("Referer", refererUrl)
                setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                setRequestProperty("Connection", "close")
                val cookies = cookieJar.cookieHeaderFor(imageUrl)
                if (cookies.isNotBlank()) setRequestProperty("Cookie", cookies)
            }
            val code = conn!!.responseCode
            val setCookies = conn!!.headerFields["Set-Cookie"].orEmpty()
            cookieJar.saveRawSetCookies(conn!!.url.toString(), setCookies)
            if (code !in 200..299) return@runCatching null
            val bytes = conn!!.inputStream.use { it.readBytes() }
            if (BitmapFactory.decodeByteArray(bytes, 0, bytes.size) != null) bytes else null
        }.also {
            conn?.disconnect()
        }.getOrNull()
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

    private fun parseDocumentToPage(
        doc: Document,
        currentUrl: String,
        captchaToken: String = nextCaptchaToken(),
        fetchCaptchaImage: Boolean = true,
        fetchDurationMs: Long = 0L
    ): NativePortalPage {
        val pageTitle = doc.title().trim().ifBlank { "Jamabandi Haryana" }
        val form = doc.selectFirst("form#aspnetForm, form#form1, form[method=post i], form")
        val formActionUrl = form?.absUrl("action")?.takeIf { it.isNotBlank() } ?: currentUrl
        val formScope: Element = form ?: doc

        // 1. Hidden ASP.NET fields
        val hiddenFields = linkedMapOf<String, String>()
        formScope.select("input[type=hidden i]").forEach { input ->
            val name = input.attr("name").trim()
            if (name.isNotBlank()) {
                hiddenFields[name] = input.attr("value")
            }
        }

        // 2. Select dropdowns
        val selectFields = mutableListOf<FormSelectField>()
        formScope.select("select").forEach { selectEl ->
            val name = selectEl.attr("name").trim()
            if (name.isBlank()) return@forEach
            val id = selectEl.attr("id").trim()
            val options = selectEl.select("option").map { opt ->
                SelectOption(
                    value = opt.attr("value"),
                    label = opt.text().replace(Regex("\\s+"), " ").trim(),
                    selected = opt.hasAttr("selected")
                )
            }
            if (options.isEmpty()) return@forEach
            val selectedVal = options.firstOrNull { it.selected }?.value ?: options.first().value
            val onChange = selectEl.attr("onchange")
            val label = resolveFieldLabel(doc, selectEl, id, name)
            selectFields.add(
                FormSelectField(
                    name = name,
                    id = id,
                    label = label,
                    options = options,
                    selectedValue = selectedVal,
                    triggersPostBack = onChange.contains("__doPostBack", ignoreCase = true)
                )
            )
        }

        // 3. Radio button groups
        val radioMap = linkedMapOf<String, MutableList<FormRadioOption>>()
        val radioElements = linkedMapOf<String, Element>()
        formScope.select("input[type=radio i]").forEach { radio ->
            val name = radio.attr("name").trim()
            if (name.isBlank()) return@forEach
            val id = radio.attr("id").trim()
            val value = radio.attr("value")
            val checked = radio.hasAttr("checked")
            val postBackSnippet = radio.attr("onclick") + " " + radio.attr("onchange")
            val triggersPostBack = postBackSnippet.contains("__doPostBack", ignoreCase = true)
            val postBackTarget = Regex("__doPostBack\\(\\s*'([^']*)'")
                .find(postBackSnippet)
                ?.groupValues
                ?.getOrNull(1)
                .orEmpty()
            val optionLabel = findLabelForId(doc, id)?.text()?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: radio.nextSibling()?.toString()?.replace(Regex("<[^>]+>"), "")?.trim()
                    ?.takeIf { it.isNotBlank() }
                ?: cleanIdentifierLabel(value)
            radioMap.getOrPut(name) { mutableListOf() }.add(
                FormRadioOption(
                    value = value,
                    label = optionLabel,
                    checked = checked,
                    triggersPostBack = triggersPostBack,
                    postBackTarget = postBackTarget
                )
            )
            radioElements.putIfAbsent(name, radio)
        }
        val radioGroups = radioMap.map { (name, opts) ->
            val selected = opts.firstOrNull { it.checked }?.value ?: opts.firstOrNull()?.value.orEmpty()
            val label = radioElements[name]?.let { resolveFieldLabel(doc, it, it.attr("id"), name) }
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
        formScope.select("input[type=text i], input:not([type]), input[type=number i], input[type=date i], input[type=search i], input[type=tel i]").forEach { input ->
            val name = input.attr("name").trim()
            if (name.isBlank()) return@forEach
            if (input.hasAttr("hidden")) return@forEach
            val style = input.attr("style").lowercase().replace(" ", "")
            if (style.contains("display:none") || style.contains("visibility:hidden")) return@forEach
            val id = input.attr("id").trim()
            val value = input.attr("value")
            val placeholder = input.attr("placeholder").trim()
            val label = resolveFieldLabel(doc, input, id, name)
            val isCaptcha = name.contains("captcha", ignoreCase = true) ||
                id.contains("captcha", ignoreCase = true) ||
                label.contains("captcha", ignoreCase = true)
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
        formScope.select("input[type=submit i], button[type=submit i]").forEach { btn ->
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
            val match = Regex("__doPostBack\\('([^']*)','([^']*)'\\)").find(href)
            if (match != null) {
                val target = match.groupValues[1]
                val arg = match.groupValues[2]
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

        // 6. Live CAPTCHA image (skipped on intermediate dropdown postbacks for speed)
        val captchaResolution = resolveCaptcha(
            doc = doc,
            currentUrl = currentUrl,
            textFields = textFields,
            captchaToken = captchaToken,
            fetchImageOverNetwork = fetchCaptchaImage
        )
        val captchaImageUrl = captchaResolution.imageUrl
        val captchaBytes = captchaResolution.imageBytes
        val captchaTextPrompt = captchaResolution.textPrompt

        // 7. Result Tables (filtering out layout wrapper tables that contain form inputs or nested tables)
        val parsedTables = mutableListOf<ParsedResultTable>()
        doc.select("table").forEach { table ->
            val hasNestedTable = table.select("table").any { it !== table }
            if (hasNestedTable || table.select("select, input[type=text i], input[type=search i]").isNotEmpty()) {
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
                tr.select("a[href]").forEach { a ->
                    val linkText = a.text().trim().ifBlank { "Open" }
                    val abs = a.absUrl("href").trim()
                    if (abs.startsWith("http", ignoreCase = true)) {
                        rowLinks.add(ParsedActionLink(label = linkText, url = abs))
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
                        rowLinks = rowLinks.distinctBy { it.url }.take(50)
                    )
                )
            }
        }

        // 8. Actionable PDF/Result Links on page
        val actionLinks = doc.select("a[href$=.pdf i], a[href*=ShowDeed i], a[href*=Nakal i], a[href*=Print i]")
            .mapNotNull { a ->
                val abs = a.absUrl("href").trim()
                val label = a.text().replace(Regex("\\s+"), " ").trim()
                if (abs.startsWith("http") && label.length in 2..60) {
                    ParsedActionLink(label = label, url = abs)
                } else {
                    null
                }
            }
            .distinctBy { it.url }
            .take(20)

        // 9. Server status / error message
        val notice = listOfNotNull(
            doc.selectFirst("span[id*=lblMsg i], span[id*=lblError i], span[id*=lblMessage i], .alert-danger, .alert-warning, .alert-info")
                ?.text()?.replace(Regex("\\s+"), " ")?.trim()
                ?.takeIf { it.isNotBlank() },
            doc.selectFirst("span[style*=red i], font[color=red i]")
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
            captchaRefreshToken = captchaToken,
            fetchDurationMs = fetchDurationMs,
            tables = parsedTables,
            actionLinks = actionLinks,
            serverNotice = notice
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

            val pbMatch = Regex("__doPostBack\\(\\s*'([^']*)'\\s*,\\s*'([^']*)'\\s*\\)")
                .find("$href $onclick")
            if (pbMatch != null) {
                return pbMatch.groupValues[1] to pbMatch.groupValues[2]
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

    private fun resolveCaptcha(
        doc: Document,
        currentUrl: String,
        textFields: List<FormTextField>,
        captchaToken: String,
        fetchImageOverNetwork: Boolean = true
    ): CaptchaResolution {
        val candidateImgs = linkedSetOf<Element>()

        // Strategy A: Explicit CAPTCHA image attributes / ASP.NET handler filenames
        doc.select(
            "img[id*=captcha i], img[src*=captcha i], img[alt*=captcha i], img[class*=captcha i], " +
                "img[src*=cimage i], img[src*=verify i], img[src*=secimg i], img[src*=random i], " +
                "img[src*=capimg i], img[src*=validate i], img[src*=code i], img[src*=.ashx i], " +
                "img[src*=Image.aspx i], img[src*=img.aspx i], img[id*=imgCode i], img[id*=imgCap i]"
        ).forEach { candidateImgs.add(it) }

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
                parent.select("img").forEach { img ->
                    val src = img.attr("src").lowercase()
                    val id = img.attr("id").lowercase()
                    val alt = img.attr("alt").lowercase()
                    val isDecoration = listOf(
                        "logo", "nic", "gov", "header", "footer", "banner",
                        "calendar", "refresh", "reload", "reset", "arrow", ".svg"
                    ).any { token ->
                        src.contains(token) || id.contains(token) || alt.contains(token)
                    }
                    if (!isDecoration) {
                        candidateImgs.add(img)
                    }
                }
                parent = parent.parent()
                depth++
            }
        }

        // Strategy C: Inline data:image base64 CAPTCHA images
        doc.select("img[src^=data:image i]").forEach { img ->
            val alt = img.attr("alt").lowercase()
            if (!alt.contains("logo") && !alt.contains("refresh")) {
                candidateImgs.add(img)
            }
        }

        for (img in candidateImgs.take(2)) {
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
            if (absUrl.startsWith("http", ignoreCase = true) && fetchImageOverNetwork) {
                val tokenizedUrl = appendTokenQuery(absUrl, captchaToken)
                val bytes = fetchImageBytesRaw(tokenizedUrl, currentUrl)
                if (bytes != null) {
                    return CaptchaResolution(imageUrl = absUrl, imageBytes = bytes, textPrompt = null)
                }
            }
        }

        // Fallback URL if an image candidate existed even when bytes failed
        val fallbackUrl = candidateImgs.firstOrNull()?.let { img ->
            val rawSrc = img.attr("src").trim()
            if (rawSrc.startsWith("data:image", ignoreCase = true)) {
                rawSrc
            } else {
                img.absUrl("src").trim().ifBlank { resolveRelativeUrl(currentUrl, rawSrc) }
                    .takeIf { it.startsWith("http", ignoreCase = true) }
            }
        }

        // Strategy D: Text/Math CAPTCHA inside span/label/div near captcha input
        val textPrompt = doc.select(
            "span[id*=captcha i], label[id*=captcha i], div[id*=captcha i], " +
                "span[class*=captcha i], span[id*=lblCode i], span[id*=lblCap i]"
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

    private fun resolveRelativeUrl(baseUrl: String, relative: String): String {
        return runCatching {
            URI(baseUrl).resolve(relative).toString()
        }.getOrDefault(relative)
    }

    private fun findLabelForId(doc: Document, id: String): Element? {
        if (id.isBlank()) return null
        return doc.select("label[for]").firstOrNull { it.attr("for") == id }
    }

    private fun resolveFieldLabel(doc: Document, el: Element, id: String, name: String): String {
        findLabelForId(doc, id)?.text()?.replace(Regex("\\s+"), " ")?.trim()
            ?.takeIf { it.isNotBlank() }?.let { return it }
        val parentRow = el.closest("tr, div.form-group, div.row")
        if (parentRow != null) {
            val labelEl = parentRow.selectFirst("label, th, span[id*=lbl i], td:first-child")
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

    private fun extractOrigin(url: String): String {
        return runCatching {
            val parsed = URL(url)
            val port = if (parsed.port != -1 && parsed.port != parsed.defaultPort) ":${parsed.port}" else ""
            "${parsed.protocol}://${parsed.host}$port"
        }.getOrDefault(PortalSection.PORTAL_HOME_URL.trimEnd('/'))
    }
}
