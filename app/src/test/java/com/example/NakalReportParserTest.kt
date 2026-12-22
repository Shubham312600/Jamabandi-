package com.example

import com.example.data.portal.NakalReportParser
import com.example.data.portal.ParsedResultTable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NakalReportParserTest {

    @Test
    fun parseHtml_extractsAllForm10DetailsWithoutDroppingRemarksOrPlots() {
        val html = """
            <html>
              <head><title>Nakal</title></head>
              <body>
                <div>ROR Hits :119991597 Transliterated ROR Hits :177185</div>
                <h2>जमाबंदी नकल</h2>
                <p>पटवारी कानूनगो फॉर्म न. 10</p>
                <p>Nakal Generated on: 23-12-2026 01:04:49 AM</p>
                <p>Digital ROR is available since 2002*</p>
                <div>गांव: पलवल हदबस्त न.: 73 तहसील: पलवल जिला: पलवल साल: 2021-2022</div>
                <select><option>Hindi</option><option>English</option></select>
                <table>
                  <tr>
                    <th>खेवट या जमाबंदी न.</th>
                    <th>खतौनी न.</th>
                    <th>नाम तरफ या पट्टी</th>
                    <th>विवरण सहित मालिक नाम</th>
                    <th>विवरण सहित काश्तकार</th>
                    <th>कुएं या सिंचाई के अन्य साधन का नाम</th>
                    <th>नम्बर खसरा या मुरब्बे और किले का नम्बर</th>
                    <th>रकबा और किस्म जमीन</th>
                    <th>दर और संख्या के ब्योरे के साथ लगान जो मुजारा देता है</th>
                    <th>हिस्सा या हकीकत का पैमाना और बांट का ढंग</th>
                    <th>माल और सवई के ब्योरे सहित मांग</th>
                    <th>अभियुक्ति</th>
                  </tr>
                  <tr>
                    <td>2896</td>
                    <td>2939</td>
                    <td>खेल पट्टी</td>
                    <td>मे. सिस्टेमेटिक स्टेट</td>
                    <td>खुदकाश्त</td>
                    <td></td>
                    <td>1//</td>
                    <td></td>
                    <td></td>
                    <td>कब्जा</td>
                    <td></td>
                    <td>29587 तकसीम</td>
                  </tr>
                  <tr>
                    <td>//</td>
                    <td></td>
                    <td></td>
                    <td>प्रा० लि० नई दिल्ली</td>
                    <td></td>
                    <td></td>
                    <td>17/1</td>
                    <td>5-1 चाही</td>
                    <td>नलकूप</td>
                    <td>पड़ता बशरह खेवट</td>
                    <td>12.50</td>
                    <td>---- पेंसिल आरम्भ ----<br/>रजिस्ट्रेशन विवरण<br/>रजि न.5399<br/>तिथि:21-07-2025<br/>राशि:448505632<br/>पेशकर्ता का नाम<br/>Ms SYSTEMATIC ESTATE PVT. LTD.<br/>दावेदार का नाम<br/>MS ARTTECH RESIDENCY LLP</td>
                  </tr>
                  <tr>
                    <td>2574/1</td>
                    <td></td>
                    <td></td>
                    <td>वासी</td>
                    <td></td>
                    <td></td>
                    <td></td>
                    <td></td>
                    <td></td>
                    <td>न.1</td>
                    <td></td>
                    <td>* इंतकाल पेंडिंग है *<br/>---- लाल आरम्भ ----<br/>53115 बै<br/>---- लाल समाप्त ----</td>
                  </tr>
                </table>
                <p>यह नकल केवल सूचनार्थ है।</p>
              </body>
            </html>
        """.trimIndent()

        val report = NakalReportParser.parseHtml(
            html = html,
            sourceUrl = "https://jamabandi.nic.in/land%20records/Nakal%20Report.aspx",
            fallbackTitle = "Jamabandi Nakal"
        )
        assertNotNull(report)
        report!!
        assertTrue(report.isStructuredNakal)
        assertEquals("पलवल", report.metadata.district)
        assertEquals("पलवल", report.metadata.tehsil)
        assertEquals("पलवल", report.metadata.village)
        assertEquals("73", report.metadata.hadbastNo)
        assertEquals("2021-2022", report.metadata.year)
        assertEquals("2896", report.metadata.khewatNo)
        assertEquals("खेल पट्टी", report.metadata.tarafOrPatti)
        assertEquals("23-12-2026 01:04:49 AM", report.metadata.generatedOn)
        assertTrue(report.metadata.digitalRorNote.contains("2002*"))

        assertEquals(1, report.mainRows.size)
        val main = report.mainRows.first()
        assertTrue(main.khewatNo.contains("2896"))
        assertTrue(main.khewatNo.contains("2574/1"))
        assertEquals("2939", main.khatauniNo)
        assertEquals("खुदकाश्त", main.cultivator)
        assertTrue(main.owners.first().ownerName.contains("सिस्टेमेटिक स्टेट"))
        assertTrue(main.owners.first().ownerName.contains("वासी"))
        assertTrue(main.owners.first().shareText.contains("कब्जा"))

        // Plot details preserve area, land type, irrigation, rent, share, demand
        assertTrue(report.landDetails.any { it.khasraNo.contains("17/1") && it.areaPrimary.contains("5-1") && it.landType.contains("चाही") && it.demandMalSawai == "12.50" })

        // Remarks preserve every key block without dropping characters
        assertEquals(1, report.remarks.size)
        val r = report.remarks.first()
        assertTrue(r.blockDetail.contains("29587 तकसीम"))
        assertTrue(r.deedRegistration.contains("5399"))
        assertTrue(r.deedRegistration.contains("21-07-2025"))
        assertTrue(r.deedRegistration.contains("448505632"))
        assertTrue(r.deedRegistration.contains("MS ARTTECH RESIDENCY LLP"))
        assertTrue(r.mutationDetail.contains("इंतकाल पेंडिंग"))
        assertTrue(r.otherRemarks.contains("पेंसिल आरम्भ"))
        assertTrue(r.otherRemarks.contains("लाल आरम्भ"))
        assertTrue(r.otherRemarks.contains("लाल समाप्त"))
        assertTrue(report.portalNote.contains("सूचनार्थ"))
    }

    @Test
    fun parseHtml_parsesStructured5ColumnNestedOwnerLayout() {
        val html = """
            <html>
              <body>
                <div>जिला: पलवल तहसील: पलवल गाँव: पलवल (01449) ग्राम (एल.जी.डी. कोड): 63731 ग्राम (हदबस्त नंबर): 73 जमाबंदी वर्ष: 2021-2022</div>
                <table>
                  <thead>
                    <tr>
                      <th>खेवट न.</th>
                      <th>खतौनी न.</th>
                      <th>मुरब्बा// खसरा-किला</th>
                      <th>खेवटवार मालिकों का विवरण</th>
                      <th>विवरण सहित काश्तकार</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr>
                      <td>3260</td>
                      <td>NA</td>
                      <td>0//745</td>
                      <td>
                        <table>
                          <tr>
                            <td>अमरसिंह पुत्र बैंदा(निजी)<br/>खेवट (हिस्सा) : 3/1581</td>
                            <td>01449_0_745</td>
                            <td>0 मरला (0.1922 वर्ग मी.)</td>
                          </tr>
                          <tr>
                            <td colspan="2">कुल कित्ते : 1</td>
                            <td>कुल रकबा : 0 मरला (0.1922 वर्ग मी.)</td>
                          </tr>
                        </table>
                      </td>
                      <td>NA</td>
                    </tr>
                  </tbody>
                </table>
              </body>
            </html>
        """.trimIndent()

        val report = NakalReportParser.parseHtml(html, "https://revenueharyana.gov.in/nakal")
        assertNotNull(report)
        report!!
        assertEquals("63731", report.metadata.lgdCode)
        assertEquals("3260", report.mainRows.first().khewatNo)
        val owner = report.mainRows.first().owners.first()
        assertEquals("अमरसिंह पुत्र बैंदा(निजी)", owner.ownerName)
        assertTrue(owner.shareText.contains("3/1581"))
        assertEquals("01449_0_745", owner.surveyOrUlpin)
        assertEquals("1", owner.kittaCount)
        assertTrue(owner.totalAreaText.contains("0.1922"))
    }

    @Test
    fun decodeJsResultString_decodesUnicodeAndEscapes() {
        val raw = "\"<html>\\u091c\\u092e\\u093e\\n<td class=\\\"a\\\">1</td></html>\""
        val decoded = NakalReportParser.decodeJsResultString(raw)
        assertEquals("<html>जमा\n<td class=\"a\">1</td></html>", decoded)
        assertEquals("", NakalReportParser.decodeJsResultString("null"))
    }

    @Test
    fun fromParsedTables_preservesGenericTablesAndMetadataHints() {
        val report = NakalReportParser.fromParsedTables(
            title = "Mutation Status",
            sourceUrl = "https://jamabandi.nic.in/mutation",
            tables = listOf(
                ParsedResultTable(
                    title = "Mutations",
                    headers = listOf("Mutation No", "Date", "Status"),
                    rows = listOf(listOf("53115", "21-07-2025", "Pending"))
                )
            ),
            metadataHints = mapOf("district" to "Palwal", "village" to "Palwal")
        )
        assertTrue(report.hasDetails)
        assertEquals("Palwal", report.metadata.district)
        assertEquals(1, report.fallbackTables.size)
        assertEquals("53115", report.fallbackTables.first().rows.first().first())
    }
}
