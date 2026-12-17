package com.example.data.portal

import android.webkit.CookieManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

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

    fun getAllCookiesForHost(host: String): List<Cookie> {
        val normalized = host.lowercase()
        return store[normalized]?.toList().orEmpty()
    }
}

object AspNetPortalClient {

    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private val cookieJar = SessionCookieJar()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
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

    suspend fun fetchLivePortalMenu(
        homeUrl: String = PortalSection.PORTAL_HOME_URL
    ): Result<List<DiscoveredMenuLink>> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(homeUrl)
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val html = response.body?.string() ?: error("Empty response from portal")
                val finalUrl = response.request.url.toString()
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
                    if (!absUrl.startsWith("http", ignoreCase = true)) return@forEach
                    val lowerUrl = absUrl.lowercase()
                    if (!lowerUrl.contains("jamabandi.nic.in") &&
                        !lowerUrl.contains("halris") &&
                        !lowerUrl.contains("haris") &&
                        !lowerUrl.contains("haryana.gov.in") &&
                        !lowerUrl.contains("nic.in")
                    ) {
                        return@forEach
                    }
                    if (seenUrls.add(absUrl)) {
                        val parentGroup = anchor.closest("li.dropdown, li.nav-item, div.dropdown")
                            ?.selectFirst("> a, > button")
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

    suspend fun loadFormPage(url: String): Result<NativePortalPage> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val html = response.body?.string() ?: error("Empty response from server")
                val finalUrl = response.request.url.toString()
                val doc = Jsoup.parse(html, finalUrl)
                parseDocumentToPage(doc, finalUrl)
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
        submitButton: FormSubmitButton? = null
    ): Result<NativePortalPage> = withContext(Dispatchers.IO) {
        runCatching {
            val formBuilder = FormBody.Builder()

            // Carry all hidden ASP.NET state tokens (__VIEWSTATE, __EVENTVALIDATION, etc.)
            page.hiddenFields.forEach { (k, v) ->
                when (k) {
                    "__EVENTTARGET" -> formBuilder.add(k, eventTarget)
                    "__EVENTARGUMENT" -> formBuilder.add(k, eventArgument)
                    else -> formBuilder.add(k, v)
                }
            }
            if (!page.hiddenFields.containsKey("__EVENTTARGET")) {
                formBuilder.add("__EVENTTARGET", eventTarget)
            }
            if (!page.hiddenFields.containsKey("__EVENTARGUMENT")) {
                formBuilder.add("__EVENTARGUMENT", eventArgument)
            }

            page.selectFields.forEach { select ->
                val value = selectValues[select.name] ?: select.selectedValue
                formBuilder.add(select.name, value)
            }

            page.radioGroups.forEach { group ->
                val value = radioValues[group.name] ?: group.selectedValue
                if (value.isNotBlank()) {
                    formBuilder.add(group.name, value)
                }
            }

            page.textFields.forEach { field ->
                val value = textValues[field.name] ?: field.value
                formBuilder.add(field.name, value)
            }

            if (submitButton != null && !submitButton.isPostBackLink && submitButton.name.isNotBlank()) {
                formBuilder.add(submitButton.name, submitButton.value)
            }

            val postUrl = page.formActionUrl.ifBlank { page.currentUrl }
            val request = Request.Builder()
                .url(postUrl)
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Referer", page.currentUrl)
                .header("Origin", extractOrigin(page.currentUrl))
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .post(formBuilder.build())
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val html = response.body?.string() ?: error("Empty response from server")
                val finalUrl = response.request.url.toString()
                val doc = Jsoup.parse(html, finalUrl)
                parseDocumentToPage(doc, finalUrl)
            }
        }
    }

    suspend fun fetchImageBytesWithSession(
        imageUrl: String,
        refererUrl: String
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val separator = if (imageUrl.contains("?")) "&" else "?"
            val bustedUrl = "$imageUrl${separator}_t=${System.currentTimeMillis()}"
            val request = Request.Builder()
                .url(bustedUrl)
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Referer", refererUrl)
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                response.body?.bytes() ?: error("Empty image")
            }
        }
    }

    private fun parseDocumentToPage(doc: Document, currentUrl: String): NativePortalPage {
        val pageTitle = doc.title().trim().ifBlank { "Jamabandi Haryana" }
        val form = doc.selectFirst("form")
        val formActionUrl = form?.absUrl("action")?.takeIf { it.isNotBlank() } ?: currentUrl

        // 1. Hidden ASP.NET fields
        val hiddenFields = linkedMapOf<String, String>()
        doc.select("input[type=hidden]").forEach { input ->
            val name = input.attr("name").trim()
            if (name.isNotBlank()) {
                hiddenFields[name] = input.attr("value")
            }
        }

        // 2. Select dropdowns
        val selectFields = mutableListOf<FormSelectField>()
        doc.select("select").forEach { selectEl ->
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
        doc.select("input[type=radio]").forEach { radio ->
            val name = radio.attr("name").trim()
            if (name.isBlank()) return@forEach
            val id = radio.attr("id").trim()
            val value = radio.attr("value")
            val checked = radio.hasAttr("checked")
            val triggersPostBack = radio.attr("onclick").contains("__doPostBack", ignoreCase = true) ||
                radio.attr("onchange").contains("__doPostBack", ignoreCase = true)
            val optionLabel = doc.selectFirst("label[for=$id]")?.text()?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: radio.nextSibling()?.toString()?.replace(Regex("<[^>]+>"), "")?.trim()
                    ?.takeIf { it.isNotBlank() }
                ?: cleanIdentifierLabel(value)
            radioMap.getOrPut(name) { mutableListOf() }.add(
                FormRadioOption(
                    value = value,
                    label = optionLabel,
                    checked = checked,
                    triggersPostBack = triggersPostBack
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
        doc.select("input[type=text], input:not([type]), input[type=number], input[type=date]").forEach { input ->
            val name = input.attr("name").trim()
            if (name.isBlank()) return@forEach
            val style = input.attr("style").lowercase()
            if (style.contains("display:none") || style.contains("display: none")) return@forEach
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

        // 5. Submit buttons and __doPostBack action buttons
        val submitButtons = mutableListOf<FormSubmitButton>()
        val seenButtons = hashSetOf<String>()
        doc.select("input[type=submit], button[type=submit]").forEach { btn ->
            val style = btn.attr("style").lowercase()
            if (style.contains("display:none") || style.contains("display: none")) return@forEach
            val name = btn.attr("name").trim()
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

        // 6. Live CAPTCHA image
        val captchaImgEl = doc.selectFirst(
            "img[id*=captcha i], img[src*=captcha i], img[alt*=captcha i], img[src*=.ashx i]"
        )
        val captchaImageUrl = captchaImgEl?.absUrl("src")?.takeIf { it.isNotBlank() }
        val captchaBytes = captchaImageUrl?.let { imgUrl ->
            runCatching {
                val req = Request.Builder()
                    .url(imgUrl)
                    .header("User-Agent", DESKTOP_USER_AGENT)
                    .header("Referer", currentUrl)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.body?.bytes() else null
                }
            }.getOrNull()
        }

        // 7. Result Tables (filtering out layout wrapper tables that contain form inputs)
        val parsedTables = mutableListOf<ParsedResultTable>()
        doc.select("table").forEach { table ->
            // Skip tables that wrap inputs/selects or nested tables
            if (table.select("select, input[type=text], table").isNotEmpty()) return@forEach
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
            tables = parsedTables,
            actionLinks = actionLinks,
            serverNotice = notice
        )
    }

    private fun resolveFieldLabel(doc: Document, el: Element, id: String, name: String): String {
        if (id.isNotBlank()) {
            doc.selectFirst("label[for=$id]")?.text()?.replace(Regex("\\s+"), " ")?.trim()
                ?.takeIf { it.isNotBlank() }?.let { return it }
        }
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
