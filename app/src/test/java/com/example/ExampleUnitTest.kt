package com.example

import com.example.data.portal.AspNetPortalClient
import com.example.data.portal.DiscoveredMenuLink
import com.example.data.portal.PortalSection
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.screens.calculateHaryanaRegFee
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun registrationFeeSlabs_matchHaryanaRules() {
        assertEquals(0L, calculateHaryanaRegFee(0L))
        assertEquals(100L, calculateHaryanaRegFee(45_000L))
        assertEquals(1_000L, calculateHaryanaRegFee(500_000L))
        assertEquals(5_000L, calculateHaryanaRegFee(750_000L))
        assertEquals(10_000L, calculateHaryanaRegFee(1_800_000L))
        assertEquals(12_500L, calculateHaryanaRegFee(2_500_000L))
        assertEquals(15_000L, calculateHaryanaRegFee(3_000_000L))
        assertEquals(25_000L, calculateHaryanaRegFee(5_000_000L))
        assertEquals(35_000L, calculateHaryanaRegFee(6_500_000L))
        assertEquals(50_000L, calculateHaryanaRegFee(9_500_000L))
    }

    @Test
    fun portalSection_resolveUrl_prefersDiscoveredLiveLink() {
        val discovered = listOf(
            DiscoveredMenuLink(
                title = "Collector Rate",
                url = "https://jamabandi.nic.in/HARIS/LiveCollectorRate.aspx"
            ),
            DiscoveredMenuLink(
                title = "Jamabandi Nakal for Checking",
                url = "https://jamabandi.nic.in/land%20records/NakalRecord.aspx"
            )
        )

        assertEquals(
            "https://jamabandi.nic.in/HARIS/LiveCollectorRate.aspx",
            PortalSection.COLLECTOR_RATES.resolveUrl(discovered)
        )
        assertEquals(
            "https://jamabandi.nic.in/land%20records/NakalRecord.aspx",
            PortalSection.NAKAL.resolveUrl(discovered)
        )
    }

    @Test
    fun bilingualStrings_containAllGlossaryAndSteps() {
        val en = stringsFor(AppLanguage.ENGLISH)
        val hi = stringsFor(AppLanguage.HINDI)

        // Guard against JVM ClassFormatError regression (>255 constructor parameters)
        val constructors = com.example.i18n.AppStrings::class.java.declaredConstructors
        assertEquals(1, constructors.size)
        assertEquals(1, constructors[0].parameterCount)

        assertTrue(en.glossaryTerms.size >= 8)
        assertEquals(en.glossaryTerms.size, hi.glossaryTerms.size)
        assertTrue(en.howToSteps.size >= 4)
        assertEquals(en.howToSteps.size, hi.howToSteps.size)

        en.howToSteps.forEachIndexed { idx, step ->
            assertTrue("en.howToSteps[$idx] must not be blank", step.isNotBlank())
        }
        hi.howToSteps.forEachIndexed { idx, step ->
            assertTrue("hi.howToSteps[$idx] must not be blank", step.isNotBlank())
        }
        en.glossaryTerms.forEachIndexed { idx, term ->
            assertTrue("en.glossaryTerms[$idx].term must not be blank", term.term.isNotBlank())
            assertTrue("en.glossaryTerms[$idx].regionalTerm must not be blank", term.regionalTerm.isNotBlank())
            assertTrue("en.glossaryTerms[$idx].summary must not be blank", term.summary.isNotBlank())
        }
        hi.glossaryTerms.forEachIndexed { idx, term ->
            assertTrue("hi.glossaryTerms[$idx].term must not be blank", term.term.isNotBlank())
            assertTrue("hi.glossaryTerms[$idx].regionalTerm must not be blank", term.regionalTerm.isNotBlank())
            assertTrue("hi.glossaryTerms[$idx].summary must not be blank", term.summary.isNotBlank())
        }

        // Verify every map-backed property getter resolves cleanly in both English and Hindi
        val getters = com.example.i18n.AppStrings::class.java.declaredMethods
            .filter { m ->
                java.lang.reflect.Modifier.isPublic(m.modifiers) &&
                    !java.lang.reflect.Modifier.isStatic(m.modifiers) &&
                    m.parameterCount == 0 &&
                    m.name.startsWith("get") &&
                    m.name != "getClass"
            }
        assertTrue("Expected at least 250 AppStrings getters, got ${getters.size}", getters.size >= 250)
        listOf("en" to en, "hi" to hi).forEach { (lang, instance) ->
            getters.forEach { method ->
                val value = method.invoke(instance)
                when (value) {
                    is String -> assertTrue("$lang.${method.name} must not be blank", value.isNotBlank())
                    is List<*> -> assertTrue("$lang.${method.name} must not be empty", value.isNotEmpty())
                    else -> throw AssertionError("$lang.${method.name} returned unexpected type: ${value?.javaClass}")
                }
            }
        }

        assertTrue(en.sessionCookieActiveLabel.isNotBlank())
        assertTrue(en.sessionCookieNoneLabel.isNotBlank())
        assertNotEquals(en.sessionCookieActiveLabel, en.sessionCookieNoneLabel)
        assertTrue(hi.sessionCookieActiveLabel.isNotBlank())
        assertTrue(hi.sessionCookieNoneLabel.isNotBlank())
        assertNotEquals(hi.sessionCookieActiveLabel, hi.sessionCookieNoneLabel)
        assertTrue(en.capabilityOfflineCalculatorLabel.isNotBlank())
        assertTrue(hi.capabilityOfflineCalculatorLabel.isNotBlank())
    }

    @Test
    fun sessionReset_clearsCookiesAndUsesTruthfulCaptchaState() {
        val resetState = AspNetPortalClient.resetAllSessionAndCaptchaTokens()
        assertFalse(resetState.hasActiveSessionCookie)
        assertFalse(resetState.challengePresent)
        assertTrue(resetState.refreshCount >= 1)
        assertEquals(
            com.example.data.portal.CaptchaState.NOT_REQUESTED,
            resetState.captchaState
        )
    }

    @Test
    fun portalCatalog_capabilityParityAndSafeFallback() {
        assertEquals(11, PortalSection.catalogModules.size)
        assertEquals(
            listOf(
                "nakal",
                "nakal_verify",
                "girdawari",
                "mutation",
                "court_cases",
                "deed",
                "appointment_slots",
                "collector_rates",
                "stamp_duty",
                "map",
                "deed_templates"
            ),
            PortalSection.catalogModules.map { it.id }
        )

        // Unknown/future capability strings must never resolve to VERIFIED_LIVE
        assertEquals(
            com.example.data.portal.ModuleCapabilityStatus.NOT_TESTED,
            PortalSection.parseCapabilityStatus("unknown_future_status")
        )
        assertEquals(
            com.example.data.portal.ModuleCapabilityStatus.NOT_TESTED,
            PortalSection.parseCapabilityStatus(null)
        )
        assertEquals(
            com.example.data.portal.ModuleCapabilityStatus.CAPTCHA_REQUIRED,
            PortalSection.parseCapabilityStatus("captcha_required")
        )
        assertEquals(
            com.example.data.portal.ModuleCapabilityStatus.OFFLINE_CALCULATOR,
            PortalSection.parseCapabilityStatus("offline_calculator")
        )
        assertEquals(
            com.example.data.portal.ModuleCapabilityStatus.BROWSER_ONLY,
            PortalSection.MAP.capabilityStatus
        )
        assertEquals(
            com.example.data.portal.ModuleCapabilityStatus.OFFLINE_CALCULATOR,
            PortalSection.STAMP_DUTY.capabilityStatus
        )
        assertEquals(null, PortalSection.STAMP_DUTY.lastVerifiedAt)

        // No module may be marked VERIFIED_LIVE without authorized live E2E evidence
        PortalSection.catalogModules.forEach { mod ->
            assertNotEquals(
                com.example.data.portal.ModuleCapabilityStatus.VERIFIED_LIVE,
                mod.capabilityStatus
            )
            assertTrue(mod.statusNote.isNotBlank())
        }
    }

    @Test
    fun captchaRejectionDetector_identifiesInvalidCaptchaNotices() {
        assertTrue(AspNetPortalClient.isCaptchaRejectedNotice("Invalid Captcha code, please try again."))
        assertTrue(AspNetPortalClient.isCaptchaRejectedNotice("Verification code mismatch or expired"))
        assertFalse(AspNetPortalClient.isCaptchaRejectedNotice("No records found for selected Khewat."))
        assertFalse(AspNetPortalClient.isCaptchaRejectedNotice(null))
    }

    @Test
    fun dropdownCacheSerializer_handlesPlaceholdersAndKeys() {
        assertTrue(com.example.data.local.DropdownCacheSerializer.isPlaceholderValue("-1", "--Select--"))
        assertTrue(com.example.data.local.DropdownCacheSerializer.isPlaceholderValue("0", "Select District"))
        assertFalse(com.example.data.local.DropdownCacheSerializer.isPlaceholderValue("19", "Palwal"))

        val key = com.example.data.local.DropdownCacheSerializer.buildCacheKey(
            sectionId = "Nakal",
            fieldName = "ctl00\$ddlTehsil",
            parentSignature = "ctl00\$ddlDistrict=19"
        )
        assertEquals("nakal::ctl00\$ddltehsil::ctl00\$ddlDistrict=19", key)
    }

    @Test
    fun nakalPriority_andErrorPageRejection_workAsExpected() {
        assertEquals(PortalSection.NAKAL, PortalSection.catalogModules.first())
        assertTrue(PortalSection.NAKAL.isHighestPriority)
        assertFalse(PortalSection.MUTATION.isHighestPriority)

        assertTrue(PortalSection.isErrorPageUrl("https://jamabandi.nic.in/ErrorPage.aspx"))
        assertTrue(PortalSection.isErrorPageUrl("https://jamabandi.nic.in/land%20records/Error.aspx?aspxerrorpath=/NakalRecord.aspx"))
        assertFalse(PortalSection.isErrorPageUrl("https://jamabandi.nic.in/land%20records/NakalRecord.aspx"))

        val errorDoc = org.jsoup.Jsoup.parse("<html><head><title>Error Page</title></head><body><div>An unexpected error has occurred.</div></body></html>")
        assertTrue(AspNetPortalClient.isPortalErrorPage(errorDoc, "https://jamabandi.nic.in/land%20records/NakalRecord.aspx"))

        val validDoc = org.jsoup.Jsoup.parse(
            "<html><head><title>WEB-HALRIS Haryana</title></head><body><form><select name='ddlDistrict'><option value='01'>Ambala</option></select></form></body></html>"
        )
        assertFalse(AspNetPortalClient.isPortalErrorPage(validDoc, "https://jamabandi.nic.in/land%20records/NakalRecord.aspx"))

        val discoveredWithError = listOf(
            DiscoveredMenuLink(title = "Jamabandi Nakal", url = "https://jamabandi.nic.in/ErrorPage.aspx")
        )
        assertEquals(PortalSection.NAKAL.defaultUrl, PortalSection.NAKAL.resolveUrl(discoveredWithError))
    }

    @Test
    fun drawerActions_matchExactRequestedOrderAndMappings() {
        val primary = com.example.ui.components.drawerOrderedPrimaryActions()
        val secondary = com.example.ui.components.drawerOrderedSecondaryActions()

        assertEquals(
            listOf(
                com.example.ui.components.DrawerAction.PORTAL_HOME,
                com.example.ui.components.DrawerAction.NAKAL,
                com.example.ui.components.DrawerAction.INTKAL,
                com.example.ui.components.DrawerAction.NAKSHA,
                com.example.ui.components.DrawerAction.REFRESH_SESSION,
                com.example.ui.components.DrawerAction.DESKTOP_FIT,
                com.example.ui.components.DrawerAction.PRINT,
                com.example.ui.components.DrawerAction.PDF
            ),
            primary
        )
        assertEquals(
            listOf(
                com.example.ui.components.DrawerAction.ABOUT,
                com.example.ui.components.DrawerAction.RATE,
                com.example.ui.components.DrawerAction.SHARE,
                com.example.ui.components.DrawerAction.PRIVACY,
                com.example.ui.components.DrawerAction.SETTINGS
            ),
            secondary
        )

        assertEquals(
            PortalSection.HOME,
            com.example.ui.components.drawerActionToPortalSection(com.example.ui.components.DrawerAction.PORTAL_HOME)
        )
        assertEquals(
            PortalSection.NAKAL,
            com.example.ui.components.drawerActionToPortalSection(com.example.ui.components.DrawerAction.NAKAL)
        )
        assertEquals(
            PortalSection.MUTATION,
            com.example.ui.components.drawerActionToPortalSection(com.example.ui.components.DrawerAction.INTKAL)
        )
        assertEquals(
            PortalSection.MAP,
            com.example.ui.components.drawerActionToPortalSection(com.example.ui.components.DrawerAction.NAKSHA)
        )
        assertEquals(
            null,
            com.example.ui.components.drawerActionToPortalSection(com.example.ui.components.DrawerAction.PDF)
        )

        assertTrue(
            com.example.ui.components.isDrawerActionSelected(
                action = com.example.ui.components.DrawerAction.NAKAL,
                currentRoute = com.example.ui.ROUTE_PORTAL,
                currentSection = PortalSection.NAKAL,
                desktopViewport = false
            )
        )
        assertTrue(
            com.example.ui.components.isDrawerActionSelected(
                action = com.example.ui.components.DrawerAction.DESKTOP_FIT,
                currentRoute = com.example.ui.ROUTE_PORTAL,
                currentSection = PortalSection.HOME,
                desktopViewport = true
            )
        )
        assertTrue(
            com.example.ui.components.isDrawerActionSelected(
                action = com.example.ui.components.DrawerAction.SETTINGS,
                currentRoute = com.example.ui.ROUTE_GUIDE,
                currentSection = PortalSection.HOME,
                desktopViewport = false
            )
        )

        val en = stringsFor(AppLanguage.ENGLISH)
        val hi = stringsFor(AppLanguage.HINDI)
        assertEquals("Haryana Land Records", en.drawerFooterText)
        assertEquals("Haryana Land Records", hi.drawerFooterText)
        assertEquals("Jamabandi", en.headerTitle)
        assertEquals("Haryana Land Record Documents", en.headerSubtitle)
        assertEquals(
            "PDF",
            com.example.ui.components.drawerActionLabel(com.example.ui.components.DrawerAction.PDF, en)
        )
        (primary + secondary).forEach { action ->
            assertTrue(com.example.ui.components.drawerActionLabel(action, en).isNotBlank())
            assertTrue(com.example.ui.components.drawerActionLabel(action, hi).isNotBlank())
        }

        assertTrue(en.loadingScreenTitle.isNotBlank())
        assertTrue(en.loadingScreenSubtitle.isNotBlank())
        assertTrue(hi.loadingScreenTitle.isNotBlank())
        assertTrue(hi.loadingScreenSubtitle.isNotBlank())

        // Edge swipe open: quick rightward flick or >= 12% drag stays open cleanly
        assertTrue(com.example.ui.components.resolveEdgeSwipeOpenTarget(progress = 0.05f, velocityPxPerSec = 350f))
        assertTrue(com.example.ui.components.resolveEdgeSwipeOpenTarget(progress = 0.14f, velocityPxPerSec = 0f))
        assertFalse(com.example.ui.components.resolveEdgeSwipeOpenTarget(progress = 0.04f, velocityPxPerSec = 50f))

        // Panel swipe close: strong leftward flick or dragging past 28% closes; small jitters keep open
        assertTrue(com.example.ui.components.resolvePanelSwipeKeepOpen(progress = 0.90f, velocityPxPerSec = 0f))
        assertFalse(com.example.ui.components.resolvePanelSwipeKeepOpen(progress = 0.90f, velocityPxPerSec = -500f))
        assertFalse(com.example.ui.components.resolvePanelSwipeKeepOpen(progress = 0.60f, velocityPxPerSec = 0f))
    }

    @Test
    fun parseDocumentToPage_extractsPostBackTargetAndNakalLinks() {
        val html = """
            <html>
              <head><title>Jamabandi Nakal</title></head>
              <body>
                <form id="aspnetForm" method="post" action="NakalRecord.aspx">
                  <input type="hidden" name="__VIEWSTATE" value="abc123" />
                  <select name="ctl00${'$'}ContentPlaceHolder1${'$'}ddlDistrict" onchange="javascript:setTimeout(&quot;__doPostBack('ctl00${'$'}ContentPlaceHolder1${'$'}ddlDistrict','')&quot;, 0)">
                    <option value="-1">--Select--</option>
                    <option value="19" selected="selected">Palwal</option>
                  </select>
                  <table>
                    <tr><th></th><th>Khewat</th><th>Khatoni</th></tr>
                    <tr>
                      <td><a href="javascript:void(0);" onclick="window.open('/land records/Nakal Report.aspx?khewat=2895','_blank');">Nakal</a></td>
                      <td>2895</td>
                      <td>2938</td>
                    </tr>
                    <tr>
                      <td><a href="javascript:__doPostBack('ctl00${'$'}gvResults','Select${'$'}1')">Nakal PostBack</a></td>
                      <td>2896</td>
                      <td>2939</td>
                    </tr>
                  </table>
                </form>
              </body>
            </html>
        """.trimIndent()

        val doc = org.jsoup.Jsoup.parse(html, "https://jamabandi.nic.in/land%20records/NakalRecord.aspx")
        val page = AspNetPortalClient.parseDocumentToPage(
            doc = doc,
            currentUrl = "https://jamabandi.nic.in/land%20records/NakalRecord.aspx",
            fetchCaptchaImage = false
        )

        val select = page.selectFields.first()
        assertTrue(select.triggersPostBack)
        assertEquals("ctl00\$ContentPlaceHolder1\$ddlDistrict", select.postBackTarget)
        assertEquals("", select.postBackArgument)

        val rowLinks = page.tables.first().rowLinks
        assertEquals(2, rowLinks.size)
        assertEquals(
            "https://jamabandi.nic.in/land%20records/Nakal%20Report.aspx?khewat=2895",
            rowLinks[0].url
        )
        assertFalse(rowLinks[0].isPostBack)

        assertTrue(rowLinks[1].isPostBack)
        assertEquals("ctl00\$gvResults", rowLinks[1].postBackTarget)
        assertEquals("Select\$1", rowLinks[1].postBackArgument)
    }

    @Test
    fun isPortalErrorPage_acceptsWideNakalForm10ReportWithoutControls() {
        val nakalReportHtml = """
            <html>
              <head><title>Jamabandi Nakal</title></head>
              <body>
                <h2>जमाबंदी नकल</h2>
                <p>पटवारी कानूनगो फॉर्म न. 10</p>
                <table>
                  <tr><th>खेवट</th><th>खतौनी</th><th>खसरा</th><th>रकबा</th></tr>
                  <tr><td>2896</td><td>2939</td><td>1//17/1</td><td>5-1 चाही</td></tr>
                </table>
              </body>
            </html>
        """.trimIndent()
        val doc = org.jsoup.Jsoup.parse(nakalReportHtml)
        assertFalse(
            AspNetPortalClient.isPortalErrorPage(
                doc,
                "https://jamabandi.nic.in/land%20records/Nakal%20Report.aspx"
            )
        )
    }

    @Test
    fun pullToRefreshMath_requiresHardVerticalSwipeFromTop() {
        val math = com.example.ui.screens.PortalPullToRefreshMath
        val slop = 24f

        // Must be at top, single finger, strong downward swipe, not horizontal pan
        assertTrue(math.shouldBeginPull(canScrollUp = false, pointerCount = 1, dx = 8f, dy = 60f, touchSlop = slop))
        assertFalse(math.shouldBeginPull(canScrollUp = true, pointerCount = 1, dx = 0f, dy = 120f, touchSlop = slop))
        assertFalse(math.shouldBeginPull(canScrollUp = false, pointerCount = 2, dx = 0f, dy = 120f, touchSlop = slop))
        assertFalse(math.shouldBeginPull(canScrollUp = false, pointerCount = 1, dx = 45f, dy = 60f, touchSlop = slop))
        assertFalse(math.shouldBeginPull(canScrollUp = false, pointerCount = 1, dx = 0f, dy = 30f, touchSlop = slop))

        // Damped offset resists pull and only triggers once firm threshold is crossed
        val triggerPx = 312f // 104dp @ 3x
        val maxPx = 432f     // 144dp @ 3x
        val gentleOffset = math.computeDampedOffset(rawDy = 180f, triggerPx = triggerPx, maxPx = maxPx)
        assertFalse(math.shouldTriggerReload(gentleOffset, triggerPx))
        assertTrue(math.computeProgress(gentleOffset, triggerPx) in 0.25f..0.40f)

        val hardOffset = math.computeDampedOffset(rawDy = 640f, triggerPx = triggerPx, maxPx = maxPx)
        assertTrue(math.shouldTriggerReload(hardOffset, triggerPx))
        assertEquals(1f, math.computeProgress(hardOffset, triggerPx), 0.0001f)
        assertTrue(hardOffset <= maxPx)
    }

    @Test
    fun parseDocumentToPage_extractsRadioSearchModesAndDoubleQuotedPostBack() {
        val html = """
            <html>
              <head><title>Jamabandi Nakal</title></head>
              <body>
                <form id="aspnetForm" method="post" action="NakalRecord.aspx">
                  <input type="hidden" name="__VIEWSTATE" value="vs123" />
                  <select name="ctl00${'$'}ddlVillage" onchange="__doPostBack(&quot;ctl00${'$'}ddlVillage&quot;,&quot;argV&quot;)">
                    <option value="-1">--Select--</option>
                    <option value="73" selected="selected">Palwal</option>
                  </select>
                  <table id="ctl00_rblSelect">
                    <tr>
                      <td><label><input type="radio" name="ctl00${'$'}rblSelect" value="owner" checked="checked" onclick="__doPostBack('ctl00${'$'}rblSelect${'$'}0','m0')" /> By Owner Name</label></td>
                      <td><input type="radio" name="ctl00${'$'}rblSelect" value="khewat" id="rbl_1" /> <label for="rbl_1">By Khewat</label></td>
                      <td><input type="radio" name="ctl00${'$'}rblSelect" value="khasra" /><span>By Khasra</span></td>
                      <td><input type="radio" name="ctl00${'$'}rblSelect" value="mutation" /> By Date of Mutation</td>
                    </tr>
                  </table>
                  <input type="button" value="Search by Owner" onclick="__doPostBack('ctl00${'$'}btnOwner','go')" />
                </form>
              </body>
            </html>
        """.trimIndent()

        val url = "https://jamabandi.nic.in/land%20records/NakalRecord.aspx"
        val page = AspNetPortalClient.parseDocumentToPage(org.jsoup.Jsoup.parse(html, url), url, fetchCaptchaImage = false)

        val select = page.selectFields.first()
        assertTrue(select.triggersPostBack)
        assertEquals("ctl00\$ddlVillage", select.postBackTarget)
        assertEquals("argV", select.postBackArgument)

        assertEquals(1, page.radioGroups.size)
        val group = page.radioGroups.first()
        assertEquals("Search By", group.label)
        assertEquals(
            listOf("By Owner Name", "By Khewat", "By Khasra", "By Date of Mutation"),
            group.options.map { it.label }
        )
        assertEquals("owner", group.selectedValue)
        assertTrue(group.options[0].triggersPostBack)
        assertEquals("ctl00\$rblSelect\$0", group.options[0].postBackTarget)
        assertEquals("m0", group.options[0].postBackArgument)

        assertTrue(page.submitButtons.any { it.isPostBackLink && it.label == "Search by Owner" })
    }

    @Test
    fun portalSelectPickerJs_handlesBypassMutationAndTrustChecks() {
        val js = com.example.ui.screens.PORTAL_SELECT_PICKER_JS
        assertTrue(js.contains("bypassSelect"))
        assertTrue(js.contains("ev.isTrusted===false"))
        assertTrue(js.contains("getMissingParents"))
        assertTrue(js.contains("liveNow.form"))
        assertTrue(js.contains("setAttribute('selected','selected')"))
        assertTrue(js.contains("var prevVal=target.value"))
        assertTrue(js.contains("initialLabel"))
        assertTrue(js.contains("prmEndTimerA"))
        assertTrue(js.contains("2500"))
    }
}
