package com.example.data.portal

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.URI

/**
 * Single shared URL, hostname, HTTPS, port, redirect, and redaction policy for all
 * Android portal entry points (AspNetPortalClient, PortalPdfEngine, PortalScreen, JamabandiApp).
 *
 * Security rules:
 * - HTTPS only (no HTTP navigation, POST, download, or redirect downgrade).
 * - Exact approved host allowlist (never raw suffix matching like endsWith("nic.in")).
 * - Rejects userinfo (@), custom ports, IP literals, malformed URLs, and blank hosts.
 * - Normalizes hostnames safely (lowercase, strip single trailing DNS dot).
 */
object PortalUrlPolicy {

    val ALLOWED_PORTAL_HOSTS: Set<String> = setOf(
        "jamabandi.nic.in",
        "www.jamabandi.nic.in",
        "haris.jamabandi.nic.in",
        "halris.jamabandi.nic.in"
    )

    val APEX_PORTAL_PAIR: Set<String> = setOf(
        "jamabandi.nic.in",
        "www.jamabandi.nic.in"
    )

    const val INVALID_ACTION_SENTINEL = "invalid:unsafe-form-action"

    fun encodeUrlSpaces(raw: String): String = raw.trim().replace(" ", "%20")

    fun normalizeHost(rawHost: String?): String {
        if (rawHost.isNullOrBlank()) return ""
        val trimmed = rawHost.trim().lowercase()
        if (trimmed.contains("..") || trimmed.startsWith('.') || trimmed.endsWith("..")) {
            return ""
        }
        return if (trimmed.endsWith('.')) trimmed.dropLast(1) else trimmed
    }

    fun isIpLiteral(rawHost: String): Boolean {
        val h = rawHost.trim().lowercase().removePrefix("[").removeSuffix("]")
        if (h.isBlank()) return false
        // IPv6 literal contains ':'
        if (h.contains(':')) return true
        // IPv4 dotted quad or decimal/octal/hex numeric-only forms
        val parts = h.split('.')
        if (parts.size == 4 && parts.all { it.toIntOrNull() != null && it.toInt() in 0..255 }) {
            return true
        }
        if (parts.all { it.isNotEmpty() && it.all { ch -> ch.isDigit() } }) {
            return true
        }
        return false
    }

    fun isAllowedGovernmentHost(rawHost: String?): Boolean {
        val host = normalizeHost(rawHost)
        if (host.isBlank() || isIpLiteral(host)) return false
        return host in ALLOWED_PORTAL_HOSTS
    }

    fun isSubdomainOrExact(host: String, domain: String): Boolean {
        val h = normalizeHost(host)
        val d = normalizeHost(domain)
        if (h.isBlank() || d.isBlank()) return false
        return h == d || h.endsWith(".$d")
    }

    fun isLookalikeGovernmentHost(rawHost: String?): Boolean {
        val host = normalizeHost(rawHost)
        if (host.isBlank() || host in ALLOWED_PORTAL_HOSTS) return false
        return host.contains("jamabandi") ||
            host.endsWith("-nic.in") ||
            host.contains("nic.in.") ||
            host.contains("haryana.gov.in.")
    }

    /**
     * Validates a candidate portal URL strictly. Returns the normalized HTTPS URL string
     * if valid and allowlisted, or null otherwise.
     */
    fun validatePortalUrl(rawUrl: String?): String? {
        if (rawUrl.isNullOrBlank()) return null
        val encoded = encodeUrlSpaces(rawUrl)
        if (encoded.startsWith(INVALID_ACTION_SENTINEL)) return null

        val uri = runCatching { URI(encoded) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "https") return null
        if (!uri.rawUserInfo.isNullOrEmpty() || !uri.userInfo.isNullOrEmpty()) return null

        val rawAuthority = uri.rawAuthority.orEmpty()
        if (rawAuthority.isBlank() || rawAuthority.contains('@')) return null

        val parsed = encoded.toHttpUrlOrNull() ?: return null
        if (parsed.scheme != "https") return null
        if (parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) return null
        if (parsed.port != 443) return null

        // Check explicit port in authority string (reject even :80 or :8443)
        val hostPort = rawAuthority
        if (hostPort.contains(':')) {
            val portPart = hostPort.substringAfterLast(':')
            if (portPart != "443") return null
        }

        val host = normalizeHost(parsed.host)
        if (!isAllowedGovernmentHost(host)) return null
        return parsed.newBuilder().host(host).build().toString()
    }

    fun isAllowedPortalUrl(rawUrl: String?): Boolean = validatePortalUrl(rawUrl) != null

    /**
     * Resolves a relative URL safely against a base URL without stripping query/fragment.
     */
    fun resolveRelativeUrl(baseUrl: String, relative: String?): String {
        if (relative.isNullOrBlank()) return ""
        val safeBase = encodeUrlSpaces(baseUrl)
        val safeRel = encodeUrlSpaces(relative)
        return runCatching {
            URI(safeBase).resolve(safeRel).toString()
        }.getOrDefault("")
    }

    /**
     * Resolves an ASP.NET form action against the current page URL and validates it against
     * the shared HTTPS + exact-host policy. Returns null when explicitly unsafe or malformed.
     */
    fun resolveAndValidateFormAction(currentUrl: String, rawAction: String?): String? {
        val safeCurrent = validatePortalUrl(currentUrl) ?: return null
        if (rawAction.isNullOrBlank()) return safeCurrent
        val resolved = resolveRelativeUrl(safeCurrent, rawAction)
        return validatePortalUrl(resolved)
    }

    fun isSameOrigin(urlA: String?, urlB: String?): Boolean {
        if (urlA.isNullOrBlank() || urlB.isNullOrBlank()) return false
        val a = encodeUrlSpaces(urlA).toHttpUrlOrNull() ?: return false
        val b = encodeUrlSpaces(urlB).toHttpUrlOrNull() ?: return false
        return a.scheme == b.scheme &&
            normalizeHost(a.host) == normalizeHost(b.host) &&
            a.port == b.port
    }

    /**
     * Validates an external URL intended for launching outside the portal WebView
     * (never carrying portal cookies or hidden form fields).
     */
    fun isSafeExternalUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val encoded = encodeUrlSpaces(rawUrl)
        val uri = runCatching { URI(encoded) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "https" && scheme != "http") return false
        if (!uri.rawUserInfo.isNullOrEmpty() || uri.rawAuthority.orEmpty().contains('@')) return false
        val host = normalizeHost(uri.host)
        return host.isNotBlank() && !isIpLiteral(host) && !isLookalikeGovernmentHost(host)
    }

    /**
     * Redacts query parameters, fragments, and userinfo from URLs before logging or exporting
     * diagnostics so session identifiers and personal land-record inputs are never leaked.
     */
    fun redactUrlForLog(rawUrl: String?): String {
        if (rawUrl.isNullOrBlank()) return ""
        return runCatching {
            val uri = URI(encodeUrlSpaces(rawUrl))
            val scheme = uri.scheme?.lowercase().orEmpty()
            val host = normalizeHost(uri.host)
            val path = uri.rawPath.orEmpty().ifBlank { "/" }
            if (scheme.isBlank() || host.isBlank()) "[redacted-url]" else "$scheme://$host$path"
        }.getOrDefault("[redacted-url]")
    }

    /**
     * Extracts origin (scheme://host) for Origin header validation without leaking path/query.
     */
    fun extractOrigin(rawUrl: String?): String {
        val parsed = rawUrl?.let { encodeUrlSpaces(it).toHttpUrlOrNull() } ?: return "https://jamabandi.nic.in"
        val host = normalizeHost(parsed.host)
        val portSuffix = if ((parsed.scheme == "https" && parsed.port == 443) || (parsed.scheme == "http" && parsed.port == 80)) {
            ""
        } else {
            ":${parsed.port}"
        }
        return "${parsed.scheme}://$host$portSuffix"
    }
}
