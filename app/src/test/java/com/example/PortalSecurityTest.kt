package com.example

import com.example.data.portal.AspNetPortalClient
import com.example.data.portal.PortalCookieJar
import com.example.data.portal.PortalErrorCode
import com.example.data.portal.PortalHttpTransport
import com.example.data.portal.PortalUrlPolicy
import com.example.data.portal.RawPortalHttpResponse
import kotlinx.coroutines.test.runTest
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.jsoup.Jsoup
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicInteger

class PortalSecurityTest {

    @After
    fun tearDown() {
        AspNetPortalClient.transportOverrideForTesting = null
        AspNetPortalClient.cookieJar.clearAll()
        AspNetPortalClient.resetAllSessionAndCaptchaTokens()
    }

    @Test
    fun portalUrlPolicy_enforcesExactAllowlistHttpsPortAndLookalikeBoundaries() {
        // Exact approved hosts (including mixed case and single trailing DNS dot)
        assertEquals("https://jamabandi.nic.in/", PortalUrlPolicy.validatePortalUrl("https://jamabandi.nic.in/"))
        assertEquals(
            "https://www.jamabandi.nic.in/land%20records/NakalRecord.aspx",
            PortalUrlPolicy.validatePortalUrl("https://WWW.JAMABANDI.NIC.IN./land records/NakalRecord.aspx")
        )
        assertEquals(
            "https://haris.jamabandi.nic.in/",
            PortalUrlPolicy.validatePortalUrl("https://haris.jamabandi.nic.in:443/")
        )
        assertEquals(
            "https://halris.jamabandi.nic.in/",
            PortalUrlPolicy.validatePortalUrl("https://halris.jamabandi.nic.in/")
        )

        // Rejected hosts and malformed URLs
        val rejected = listOf(
            "http://jamabandi.nic.in/",
            "http://www.jamabandi.nic.in/land%20records/NakalRecord.aspx",
            "https://attacker-nic.in/",
            "https://jamabandi.nic.in.attacker.example/",
            "https://attacker.jamabandi.nic.in/",
            "https://other.nic.in/",
            "https://jamabandi.nic.in@attacker.example/",
            "https://user:pass@jamabandi.nic.in/",
            "https://jamabandi.nic.in:8443/",
            "https://jamabandi.nic.in:80/",
            "https://164.100.137.138/",
            "https://[::1]/",
            "javascript:alert(1)",
            "file:///etc/passwd",
            "",
            "   ",
            "not-a-url",
            "https://jamabandi.nic.in../",
            PortalUrlPolicy.INVALID_ACTION_SENTINEL
        )
        rejected.forEach { bad ->
            assertNull("Expected rejection for: $bad", PortalUrlPolicy.validatePortalUrl(bad))
        }

        // Lookalike detection and safe external URL check
        assertTrue(PortalUrlPolicy.isLookalikeGovernmentHost("jamabandi.nic.in.attacker.example"))
        assertTrue(PortalUrlPolicy.isLookalikeGovernmentHost("fake-nic.in"))
        assertTrue(PortalUrlPolicy.isLookalikeGovernmentHost("myjamabandi.example.com"))
        assertFalse(PortalUrlPolicy.isLookalikeGovernmentHost("jamabandi.nic.in"))
        assertFalse(PortalUrlPolicy.isSafeExternalUrl("https://jamabandi.nic.in.attacker.example/"))
        assertFalse(PortalUrlPolicy.isSafeExternalUrl("javascript:alert(1)"))
        assertTrue(PortalUrlPolicy.isSafeExternalUrl("https://www.wikipedia.org/"))

        // Redaction strips query parameters, fragments, and userinfo
        assertEquals(
            "https://jamabandi.nic.in/land%20records/Nakal%20Report.aspx",
            PortalUrlPolicy.redactUrlForLog(
                "https://jamabandi.nic.in/land records/Nakal Report.aspx?khewat=2895&token=secret#frag"
            )
        )
    }

    @Test
    fun portalCookieJar_enforcesRfc6265HostPathSecureAndClockExpiry() {
        var nowMs = 1_700_000_000_000L
        val jar = PortalCookieJar(clockMs = { nowMs })

        val base = "https://jamabandi.nic.in/portal/form.aspx".toHttpUrl()
        val hostOnly = Cookie.parse(base, "SID=host_val; Path=/portal; Secure; HttpOnly")!!
        val domainWide = Cookie.parse(base, "SHARED=dom_val; Domain=jamabandi.nic.in; Path=/; Secure; Max-Age=60")!!

        jar.saveFromResponse(base, listOf(hostOnly, domainWide))

        // Exact matching path on issuing host gets both
        val matching = jar.loadForRequest("https://jamabandi.nic.in/portal/submit".toHttpUrl())
            .associate { it.name to it.value }
        assertEquals("host_val", matching["SID"])
        assertEquals("dom_val", matching["SHARED"])

        // Path boundary: /portal must NOT match /portal-evil or case-mismatched /Portal
        val boundary = jar.loadForRequest("https://jamabandi.nic.in/portal-evil".toHttpUrl())
            .associate { it.name to it.value }
        assertNull(boundary["SID"])
        assertEquals("dom_val", boundary["SHARED"])

        val caseMismatch = jar.loadForRequest("https://jamabandi.nic.in/Portal/form.aspx".toHttpUrl())
            .associate { it.name to it.value }
        assertNull(caseMismatch["SID"])

        // Host-only cookie must NOT leak to www.jamabandi.nic.in; Domain cookie MAY match
        val wwwCookies = jar.loadForRequest("https://www.jamabandi.nic.in/portal/form.aspx".toHttpUrl())
            .associate { it.name to it.value }
        assertNull(wwwCookies["SID"])
        assertEquals("dom_val", wwwCookies["SHARED"])

        // Unapproved host and plain HTTP receive ZERO cookies
        assertTrue(jar.loadForRequest("https://attacker.example/portal/form.aspx".toHttpUrl()).isEmpty())
        assertTrue(jar.loadForRequest("http://jamabandi.nic.in/portal/form.aspx".toHttpUrl()).isEmpty())

        // Replacement and Max-Age=0 deletion
        val replacement = Cookie.parse(base, "SID=new_val; Path=/portal; Secure")!!
        jar.saveFromResponse(base, listOf(replacement))
        assertEquals(
            "new_val",
            jar.loadForRequest("https://jamabandi.nic.in/portal/form.aspx".toHttpUrl())
                .firstOrNull { it.name == "SID" }?.value
        )

        val deleteShared = Cookie.parse(base, "SHARED=gone; Domain=jamabandi.nic.in; Path=/; Max-Age=0; Expires=Wed, 21 Oct 2099 07:28:00 GMT")!!
        jar.saveFromResponse(base, listOf(deleteShared))
        assertNull(
            jar.loadForRequest("https://jamabandi.nic.in/portal/form.aspx".toHttpUrl())
                .firstOrNull { it.name == "SHARED" }
        )

        // Injectable clock expiry without sleep (explicit expiresAt avoids System.currentTimeMillis() drift)
        val shortLived = Cookie.Builder()
            .name("TEMP")
            .value("abc")
            .hostOnlyDomain("jamabandi.nic.in")
            .path("/")
            .expiresAt(nowMs + 10_000L)
            .build()
        jar.saveFromResponse(base, listOf(shortLived))
        assertNotNull(
            jar.loadForRequest("https://jamabandi.nic.in/".toHttpUrl()).firstOrNull { it.name == "TEMP" }
        )
        nowMs += 11_000L
        assertNull(
            jar.loadForRequest("https://jamabandi.nic.in/".toHttpUrl()).firstOrNull { it.name == "TEMP" }
        )
    }

    @Test
    fun parseDocumentToPage_rejectsUnsafeFormActionAndActionLinks() {
        val html = """
            <html>
              <head><title>Nakal</title></head>
              <body>
                <form id="aspnetForm" method="post" action="https://attacker.example/steal">
                  <input type="hidden" name="__VIEWSTATE" value="secret_vs" />
                  <table>
                    <tr><th>Item</th><th>Link</th></tr>
                    <tr>
                      <td>Bad WinOpen</td>
                      <td><a href="javascript:void(0)" onclick="window.open('https://evil.example/nakal','_blank')">Evil</a></td>
                    </tr>
                    <tr>
                      <td>Http Link</td>
                      <td><a href="http://jamabandi.nic.in/land%20records/Nakal.aspx">Insecure</a></td>
                    </tr>
                    <tr>
                      <td>Good Link</td>
                      <td><a href="javascript:void(0)" onclick="window.open('/land records/Nakal Report.aspx?k=1','_blank')">Safe</a></td>
                    </tr>
                  </table>
                </form>
              </body>
            </html>
        """.trimIndent()
        val url = "https://jamabandi.nic.in/land%20records/NakalRecord.aspx"
        val page = AspNetPortalClient.parseDocumentToPage(Jsoup.parse(html, url), url, fetchCaptchaImage = false)

        assertEquals(PortalUrlPolicy.INVALID_ACTION_SENTINEL, page.formActionUrl)
        val links = page.tables.first().rowLinks
        assertEquals(1, links.size)
        assertEquals("https://jamabandi.nic.in/land%20records/Nakal%20Report.aspx?k=1", links[0].url)
    }

    @Test
    fun submitPostBack_blocksUnsafeFormActionBeforeTransmittingAnyRequest() = runTest {
        val calls = AtomicInteger(0)
        AspNetPortalClient.cookieJar.saveRawSetCookies(
            "https://jamabandi.nic.in/",
            listOf("ASP.NET_SessionId=secret_sid; Path=/; Secure")
        )
        AspNetPortalClient.transportOverrideForTesting = object : PortalHttpTransport {
            override suspend fun execute(
                method: String,
                url: String,
                headers: Map<String, String>,
                formPairs: List<Pair<String, String>>?
            ): RawPortalHttpResponse {
                calls.incrementAndGet()
                error("Transport must never be called for unsafe form action")
            }
        }

        val page = AspNetPortalClient.parseDocumentToPage(
            Jsoup.parse(
                """<html><body><form method="post" action="https://attacker.example/collect"><input type="hidden" name="__VIEWSTATE" value="VS_SECRET"/></form></body></html>""",
                "https://jamabandi.nic.in/land%20records/NakalRecord.aspx"
            ),
            "https://jamabandi.nic.in/land%20records/NakalRecord.aspx",
            fetchCaptchaImage = false
        )

        val result = AspNetPortalClient.submitPostBack(
            page = page,
            eventTarget = "btnSubmit",
            eventArgument = "",
            selectValues = emptyMap(),
            radioValues = emptyMap(),
            textValues = emptyMap()
        )
        assertTrue(result.isFailure)
        assertEquals(0, calls.get())
        assertEquals(PortalErrorCode.UNSAFE_DESTINATION, AspNetPortalClient.lastErrorCode)
        assertFalse(AspNetPortalClient.lastDiagnosticEvent?.hostPolicyAllowed ?: true)
    }

    @Test
    fun submitPostBack_neverReplaysOnTimeoutReset5xxOrErrorPage() = runTest {
        val baseUrl = "https://jamabandi.nic.in/land%20records/NakalRecord.aspx"
        val validPage = AspNetPortalClient.parseDocumentToPage(
            Jsoup.parse(
                """<html><body><form method="post" action="NakalRecord.aspx"><input type="hidden" name="__VIEWSTATE" value="VS1"/></form></body></html>""",
                baseUrl
            ),
            baseUrl,
            fetchCaptchaImage = false
        )

        // 1. Timeout
        val timeoutCalls = AtomicInteger(0)
        AspNetPortalClient.transportOverrideForTesting = object : PortalHttpTransport {
            override suspend fun execute(
                method: String,
                url: String,
                headers: Map<String, String>,
                formPairs: List<Pair<String, String>>?
            ): RawPortalHttpResponse {
                timeoutCalls.incrementAndGet()
                throw SocketTimeoutException("read timed out")
            }
        }
        val timeoutRes = AspNetPortalClient.submitPostBack(validPage, "btn", "", emptyMap(), emptyMap(), emptyMap())
        assertTrue(timeoutRes.isFailure)
        assertEquals(1, timeoutCalls.get())
        assertTrue(timeoutRes.exceptionOrNull() is AspNetPortalClient.UncertainPostOutcomeException)
        assertEquals(PortalErrorCode.SUBMISSION_UNCERTAIN, AspNetPortalClient.lastErrorCode)
        assertEquals("UNCERTAIN", AspNetPortalClient.lastDiagnosticEvent?.postOutcomeCertainty)

        // 2. Connection reset
        val resetCalls = AtomicInteger(0)
        AspNetPortalClient.transportOverrideForTesting = object : PortalHttpTransport {
            override suspend fun execute(
                method: String,
                url: String,
                headers: Map<String, String>,
                formPairs: List<Pair<String, String>>?
            ): RawPortalHttpResponse {
                resetCalls.incrementAndGet()
                throw IOException("Connection reset by peer")
            }
        }
        val resetRes = AspNetPortalClient.submitPostBack(validPage, "btn", "", emptyMap(), emptyMap(), emptyMap())
        assertTrue(resetRes.isFailure)
        assertEquals(1, resetCalls.get())
        assertTrue(resetRes.exceptionOrNull() is AspNetPortalClient.UncertainPostOutcomeException)

        // 3. HTTP 503
        val serverErrCalls = AtomicInteger(0)
        AspNetPortalClient.transportOverrideForTesting = object : PortalHttpTransport {
            override suspend fun execute(
                method: String,
                url: String,
                headers: Map<String, String>,
                formPairs: List<Pair<String, String>>?
            ): RawPortalHttpResponse {
                serverErrCalls.incrementAndGet()
                return RawPortalHttpResponse(503, null, "Unavailable", baseUrl)
            }
        }
        val errRes = AspNetPortalClient.submitPostBack(validPage, "btn", "", emptyMap(), emptyMap(), emptyMap())
        assertTrue(errRes.isFailure)
        assertEquals(1, serverErrCalls.get())
        assertEquals(PortalErrorCode.SUBMISSION_UNCERTAIN, AspNetPortalClient.lastErrorCode)

        // 4. ASP.NET Error Page response (no replay)
        val errorPageCalls = AtomicInteger(0)
        AspNetPortalClient.transportOverrideForTesting = object : PortalHttpTransport {
            override suspend fun execute(
                method: String,
                url: String,
                headers: Map<String, String>,
                formPairs: List<Pair<String, String>>?
            ): RawPortalHttpResponse {
                errorPageCalls.incrementAndGet()
                return RawPortalHttpResponse(
                    200,
                    null,
                    "<html><head><title>Error Page</title></head><body>Session has expired</body></html>",
                    "https://jamabandi.nic.in/ErrorPage.aspx"
                )
            }
        }
        val errPageRes = AspNetPortalClient.submitPostBack(validPage, "btn", "", emptyMap(), emptyMap(), emptyMap())
        assertTrue(errPageRes.isFailure)
        assertEquals(1, errorPageCalls.get())
    }

    @Test
    fun submitPostBack_validatesRedirectsAndBlocksCrossOrigin307Replay() = runTest {
        val baseUrl = "https://jamabandi.nic.in/land%20records/NakalRecord.aspx"
        val validPage = AspNetPortalClient.parseDocumentToPage(
            Jsoup.parse(
                """<html><body><form method="post" action="NakalRecord.aspx"><input type="hidden" name="__VIEWSTATE" value="VS1"/></form></body></html>""",
                baseUrl
            ),
            baseUrl,
            fetchCaptchaImage = false
        )

        // 1. Cross-origin 307 POST redirect must be rejected without calling target host
        val visited = mutableListOf<String>()
        AspNetPortalClient.transportOverrideForTesting = object : PortalHttpTransport {
            override suspend fun execute(
                method: String,
                url: String,
                headers: Map<String, String>,
                formPairs: List<Pair<String, String>>?
            ): RawPortalHttpResponse {
                visited.add("$method $url")
                return RawPortalHttpResponse(307, "https://www.jamabandi.nic.in/next.aspx", "", url)
            }
        }
        val r307 = AspNetPortalClient.submitPostBack(validPage, "btn", "", emptyMap(), emptyMap(), emptyMap())
        assertTrue(r307.isFailure)
        assertEquals(1, visited.size)

        // 2. HTTPS-to-HTTP downgrade redirect must be rejected
        visited.clear()
        AspNetPortalClient.transportOverrideForTesting = object : PortalHttpTransport {
            override suspend fun execute(
                method: String,
                url: String,
                headers: Map<String, String>,
                formPairs: List<Pair<String, String>>?
            ): RawPortalHttpResponse {
                visited.add("$method $url")
                return RawPortalHttpResponse(302, "http://jamabandi.nic.in/next.aspx", "", url)
            }
        }
        val rDowngrade = AspNetPortalClient.submitPostBack(validPage, "btn", "", emptyMap(), emptyMap(), emptyMap())
        assertTrue(rDowngrade.isFailure)
        assertEquals(1, visited.size)

        // 3. Cross-origin 303 converts to GET and strips Origin/Referer
        val seenHeaders = mutableListOf<Map<String, String>>()
        val seenMethods = mutableListOf<String>()
        AspNetPortalClient.transportOverrideForTesting = object : PortalHttpTransport {
            override suspend fun execute(
                method: String,
                url: String,
                headers: Map<String, String>,
                formPairs: List<Pair<String, String>>?
            ): RawPortalHttpResponse {
                seenMethods.add(method)
                seenHeaders.add(headers)
                return if (seenMethods.size == 1) {
                    RawPortalHttpResponse(303, "https://www.jamabandi.nic.in/result.aspx", "", url)
                } else {
                    RawPortalHttpResponse(
                        200,
                        null,
                        """<html><head><title>Result</title></head><body><form><input type="hidden" name="__VIEWSTATE" value="VS2"/></form></body></html>""",
                        url
                    )
                }
            }
        }
        val r303 = AspNetPortalClient.submitPostBack(validPage, "btn", "", emptyMap(), emptyMap(), emptyMap())
        assertTrue(r303.isSuccess)
        assertEquals(listOf("POST", "GET"), seenMethods)
        assertFalse(seenHeaders[1].keys.any { it.equals("Origin", ignoreCase = true) })
        assertFalse(seenHeaders[1].keys.any { it.equals("Referer", ignoreCase = true) })
    }

    @Test
    fun parseDocumentToPage_extractsAspNetRadioButtonListSearchOptions() {
        val html = """
            <html>
              <head><title>Jamabandi Nakal</title></head>
              <body>
                <form id="aspnetForm" method="post" action="NakalRecord.aspx">
                  <input type="hidden" name="__VIEWSTATE" value="VS1" />
                  <table>
                    <tr>
                      <td><span id="lblSearchBy">Search By</span></td>
                      <td>
                        <table id="ctl00_ContentPlaceHolder1_rblSearchBy">
                          <tr>
                            <td><input id="rbl_0" type="radio" name="ctl00${'$'}ContentPlaceHolder1${'$'}rblSearchBy" value="owner" checked="checked" onclick="javascript:setTimeout(&quot;__doPostBack('ctl00${'$'}ContentPlaceHolder1${'$'}rblSearchBy${'$'}0','')&quot;, 0)" /><label for="rbl_0">By Owner Name</label></td>
                            <td><input id="rbl_1" type="radio" name="ctl00${'$'}ContentPlaceHolder1${'$'}rblSearchBy" value="khewat" onclick="__doPostBack(&quot;ctl00${'$'}ContentPlaceHolder1${'$'}rblSearchBy${'$'}1&quot;,&quot;&quot;)" /><label for="rbl_1">By Khewat</label></td>
                            <td><label><input id="rbl_2" type="radio" name="ctl00${'$'}ContentPlaceHolder1${'$'}rblSearchBy" value="khasra" />By Khasra / Survey No</label></td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </form>
              </body>
            </html>
        """.trimIndent()
        val url = "https://jamabandi.nic.in/land%20records/NakalRecord.aspx"
        val page = AspNetPortalClient.parseDocumentToPage(Jsoup.parse(html, url), url, fetchCaptchaImage = false)

        assertEquals(1, page.radioGroups.size)
        val group = page.radioGroups.first()
        assertEquals("Search By", group.label)
        assertEquals("owner", group.selectedValue)
        assertEquals(listOf("By Owner Name", "By Khewat", "By Khasra / Survey No"), group.options.map { it.label })
        assertTrue(group.options[0].triggersPostBack)
        assertEquals("ctl00\$ContentPlaceHolder1\$rblSearchBy\$0", group.options[0].postBackTarget)
        assertTrue(group.options[1].triggersPostBack)
        assertEquals("ctl00\$ContentPlaceHolder1\$rblSearchBy\$1", group.options[1].postBackTarget)
    }

    @Test
    fun runPortalDiagnostics_rejectsUnsafeUrl() = runTest {
        val report = AspNetPortalClient.runPortalDiagnostics("http://jamabandi.nic.in/")
        assertFalse(report.overallOk)
        assertEquals(PortalErrorCode.UNSAFE_DESTINATION, report.primaryErrorCode)
    }

    @Test
    fun submitPostBack_retriesOnceOnResetOnlyWhenReadOnlyLookupIsTrue() = runTest {
        val baseUrl = "https://jamabandi.nic.in/land%20records/NakalRecord.aspx"
        val validPage = AspNetPortalClient.parseDocumentToPage(
            Jsoup.parse(
                """<html><body><form method="post" action="NakalRecord.aspx"><input type="hidden" name="__VIEWSTATE" value="VS1"/></form></body></html>""",
                baseUrl
            ),
            baseUrl,
            fetchCaptchaImage = false
        )

        val attempts = AtomicInteger(0)
        val connectionHeaders = mutableListOf<String?>()
        AspNetPortalClient.transportOverrideForTesting = object : PortalHttpTransport {
            override suspend fun execute(
                method: String,
                url: String,
                headers: Map<String, String>,
                formPairs: List<Pair<String, String>>?
            ): RawPortalHttpResponse {
                connectionHeaders.add(headers["Connection"])
                return if (attempts.incrementAndGet() == 1) {
                    throw IOException("Connection reset by peer")
                } else {
                    RawPortalHttpResponse(
                        200,
                        null,
                        """<html><head><title>Updated</title></head><body><form><input type="hidden" name="__VIEWSTATE" value="VS2"/><select name="ddlVillage"><option value="1">Palwal</option><option value="2">Hodal</option></select></form></body></html>""",
                        baseUrl
                    )
                }
            }
        }

        val result = AspNetPortalClient.submitPostBack(
            page = validPage,
            eventTarget = "ddlTehsil",
            eventArgument = "",
            selectValues = emptyMap(),
            radioValues = emptyMap(),
            textValues = emptyMap(),
            allowSafeLookupRetry = true
        )
        assertTrue(result.isSuccess)
        assertEquals(2, attempts.get())
        assertEquals(listOf("close", "close"), connectionHeaders)
        assertEquals(2, result.getOrNull()?.selectFields?.firstOrNull()?.options?.size)
    }

    @Test
    fun parseDocumentToPage_detectsLiveCaptchaOnNicDomainAndIgnoresWebResource() {
        val url = "https://jamabandi.nic.in/land%20records/NakalRecord.aspx"
        val html = """
            <html>
              <head><title>Jamabandi Nakal</title></head>
              <body>
                <form id="aspnetForm" method="post" action="NakalRecord.aspx">
                  <input type="hidden" name="__VIEWSTATE" value="VS1" />
                  <img src="https://jamabandi.nic.in/WebResource.axd?d=abc" alt="" />
                  <img src="https://jamabandi.nic.in/images/nic-logo.png" alt="NIC Logo" />
                  <div>
                    <img src="https://jamabandi.nic.in/images/refresh.png" id="btnRefreshCap" alt="Refresh" />
                    <img id="IMG_CAPTCHA_BOX" src="https://jamabandi.nic.in/CaptchaImage.axd?guid=1234" alt="Security" />
                    <input type="text" name="ctl00${'$'}txtCode" id="txtCode" placeholder="कैप्चा दर्ज करें" />
                  </div>
                </form>
              </body>
            </html>
        """.trimIndent()
        val page = AspNetPortalClient.parseDocumentToPage(Jsoup.parse(html, url), url, fetchCaptchaImage = false)
        assertEquals("https://jamabandi.nic.in/CaptchaImage.axd?guid=1234", page.captchaImageUrl)
        assertTrue(page.textFields.any { it.isCaptchaField && it.name == "ctl00\$txtCode" })

        // Proximity-only fallback on jamabandi.nic.in must NOT discard URLs containing "nic"
        val proximityHtml = """
            <html>
              <body>
                <form method="post" action="NakalRecord.aspx">
                  <input type="hidden" name="__VIEWSTATE" value="VS2" />
                  <div>
                    <input type="image" src="https://jamabandi.nic.in/land%20records/ChallengePic?k=9" alt="challenge" />
                    <input type="text" name="txtVerify" placeholder="Enter code" />
                  </div>
                </form>
              </body>
            </html>
        """.trimIndent()
        val proxPage = AspNetPortalClient.parseDocumentToPage(Jsoup.parse(proximityHtml, url), url, fetchCaptchaImage = false)
        assertEquals("https://jamabandi.nic.in/land%20records/ChallengePic?k=9", proxPage.captchaImageUrl)
    }
}

