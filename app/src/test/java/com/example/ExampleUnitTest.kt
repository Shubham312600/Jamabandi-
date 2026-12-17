package com.example

import com.example.data.portal.DiscoveredMenuLink
import com.example.data.portal.PortalSection
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.screens.calculateHaryanaRegFee
import org.junit.Assert.assertEquals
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
        assertEquals(15_000L, calculateHaryanaRegFee(6_500_000L))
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

        assertTrue(en.glossaryTerms.size >= 8)
        assertEquals(en.glossaryTerms.size, hi.glossaryTerms.size)
        assertEquals(en.howToSteps.size, hi.howToSteps.size)
    }
}
