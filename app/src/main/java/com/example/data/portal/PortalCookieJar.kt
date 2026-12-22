package com.example.data.portal

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * Standards-compliant RFC 6265 cookie jar backed by OkHttp's Cookie.matches(url).
 *
 * Enforces:
 * - Host-only vs Domain cookie semantics strictly (no unauthorized cross-host sharing).
 * - Case-sensitive RFC 6265 path boundary matching (/portal never matches /portal-evil).
 * - Secure attribute (HTTPS only).
 * - Expiry and Max-Age=0 deletion/replacement using an injectable clock for deterministic tests.
 * - Optional exact Set-Cookie metadata retention for safe cookie serialization.
 * - Never logs cookie values or session identifiers.
 */
internal class PortalCookieJar(
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) : CookieJar {

    private data class CookieKey(
        val name: String,
        val domain: String,
        val path: String
    )

    private val store = ConcurrentHashMap<CookieKey, Cookie>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (!PortalUrlPolicy.isAllowedPortalUrl(url.toString())) return
        val now = clockMs()
        cookies.forEach { incoming ->
            val key = CookieKey(
                name = incoming.name,
                domain = PortalUrlPolicy.normalizeHost(incoming.domain),
                path = incoming.path
            )
            // Enforce deletion/expiry immediately (Max-Age=0 / past Expires)
            if (incoming.expiresAt <= now) {
                store.remove(key)
            } else {
                store[key] = incoming
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        if (!PortalUrlPolicy.isAllowedPortalUrl(url.toString())) return emptyList()
        val now = clockMs()
        val matched = mutableListOf<Cookie>()
        val iterator = store.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            val cookie = entry.value
            if (cookie.expiresAt <= now) {
                iterator.remove()
                continue
            }
            if (cookie.matches(url)) {
                matched.add(cookie)
            }
        }
        // RFC 6265 section 5.4: longer paths first
        return matched.sortedByDescending { it.path.length }
    }

    fun hasCookiesForUrl(url: HttpUrl): Boolean = loadForRequest(url).isNotEmpty()

    fun hasCookiesForHost(host: String): Boolean {
        val normalized = PortalUrlPolicy.normalizeHost(host)
        if (!PortalUrlPolicy.isAllowedGovernmentHost(normalized)) return false
        val probe = "https://$normalized/".toHttpUrlOrNull() ?: return false
        val now = clockMs()
        return store.values.any { cookie ->
            cookie.expiresAt > now && (cookie.matches(probe) || PortalUrlPolicy.normalizeHost(cookie.domain) == normalized)
        }
    }

    fun cookieHeaderFor(url: String): String {
        val safeUrl = PortalUrlPolicy.validatePortalUrl(url) ?: return ""
        val httpUrl = safeUrl.toHttpUrlOrNull() ?: return ""
        return loadForRequest(httpUrl).joinToString("; ") { "${it.name}=${it.value}" }
    }

    fun saveRawSetCookies(url: String, setCookieHeaders: List<String>) {
        val safeUrl = PortalUrlPolicy.validatePortalUrl(url) ?: return
        val httpUrl = safeUrl.toHttpUrlOrNull() ?: return
        val parsed = setCookieHeaders.mapNotNull { Cookie.parse(httpUrl, it) }
        if (parsed.isNotEmpty()) {
            saveFromResponse(httpUrl, parsed)
        }
    }

    /**
     * Serializes a matching cookie into a Set-Cookie header preserving full RFC 6265
     * attributes (Domain only when not host-only, Path, Secure, HttpOnly, Expires).
     */
    fun getMatchingCookiesForWebView(url: String): List<Cookie> {
        val safeUrl = PortalUrlPolicy.validatePortalUrl(url) ?: return emptyList()
        val httpUrl = safeUrl.toHttpUrlOrNull() ?: return emptyList()
        return loadForRequest(httpUrl)
    }

    fun formatSetCookieHeader(cookie: Cookie): String {
        val sb = StringBuilder()
        sb.append(cookie.name).append('=').append(cookie.value)
        if (!cookie.hostOnly) {
            sb.append("; Domain=").append(cookie.domain)
        }
        sb.append("; Path=").append(cookie.path)
        if (cookie.secure) {
            sb.append("; Secure")
        }
        if (cookie.httpOnly) {
            sb.append("; HttpOnly")
        }
        if (cookie.persistent) {
            val fmt = java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", java.util.Locale.US).apply {
                timeZone = java.util.TimeZone.getTimeZone("GMT")
            }
            sb.append("; Expires=").append(fmt.format(java.util.Date(cookie.expiresAt)))
        }
        return sb.toString()
    }

    fun clearAll() {
        store.clear()
    }
}
