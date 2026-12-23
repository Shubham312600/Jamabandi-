package com.example

import com.example.data.portal.PortalPdfEngine
import com.example.data.utilities.BighaBasis
import com.example.data.utilities.BuyerCategory
import com.example.data.utilities.HaryanaRateScheduleData
import com.example.data.utilities.LandUnit
import com.example.data.utilities.LandUtilities
import com.example.data.utilities.LinearUnit
import com.example.data.utilities.LocalityType
import com.example.data.utilities.PlotShapeInput
import com.example.data.utilities.RateVerificationStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.io.path.createTempDirectory
import kotlin.math.abs

class VaultAndUtilitiesTest {

    @Test
    fun portalPdfEngine_sanitizesTraversalAndGeneratesUniqueNames() {
        assertEquals("passwd.pdf", PortalPdfEngine.sanitizeFileName("../../etc/passwd.pdf"))
        assertEquals("nakal_copy.pdf", PortalPdfEngine.sanitizeFileName("..\\..\\dir\\nakal..copy.pdf"))
        assertEquals("jamabandi_record", PortalPdfEngine.sanitizeFileName("///"))

        val tempDir = createTempDirectory("jb_vault_test").toFile()
        try {
            val first = PortalPdfEngine.generateUniqueRecordFile(tempDir, "sample_nakal", "pdf")
            first.writeText("synthetic")
            val second = PortalPdfEngine.generateUniqueRecordFile(tempDir, "sample_nakal", "pdf")
            assertEquals("sample_nakal.pdf", first.name)
            assertEquals("sample_nakal_1.pdf", second.name)
            assertFalse(first.absolutePath == second.absolutePath)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun landUtilities_validatesLocaleNumbersAndMarksReferenceRatesUnverified() {
        assertEquals(RateVerificationStatus.UNVERIFIED_REFERENCE, HaryanaRateScheduleData.REFERENCE.verificationStatus)
        assertEquals(null, HaryanaRateScheduleData.REFERENCE.effectiveDate)

        assertTrue(LandUtilities.parseLocalePositiveDecimal("25,00,000.50", "Value", required = true).ok)
        assertFalse(LandUtilities.parseLocalePositiveDecimal("   ", "Value", required = true).ok)
        assertFalse(LandUtilities.parseLocalePositiveDecimal("-500", "Value").ok)
        assertFalse(LandUtilities.parseLocalePositiveDecimal("12abc", "Value").ok)
        assertFalse(LandUtilities.parseLocalePositiveDecimal("99999999999999", "Value").ok)

        val empty = LandUtilities.estimateStampDuty("", "", "", LocalityType.URBAN, BuyerCategory.MALE)
        assertFalse(empty.valid)
        assertTrue(empty.fieldErrors.containsKey("propertyValue"))

        val override = LandUtilities.estimateStampDuty(
            propertyValueInput = "20,00,000",
            areaInput = "100",
            collectorRateInput = "25,000",
            locality = LocalityType.URBAN,
            category = BuyerCategory.FEMALE,
            customDutyRateInput = "4.5",
            extraFeesInput = "10,000"
        )
        assertTrue(override.valid)
        assertEquals(2_500_000L, override.assessedBasisValue)
        assertEquals(RateVerificationStatus.USER_OVERRIDE, override.verificationStatus)
        assertEquals(112_500L, override.stampDuty)
        assertEquals(12_500L, override.registrationFee)
        assertEquals(10_000L, override.extraFees)
        assertEquals(135_000L, override.totalEstimatedCost)
    }

    @Test
    fun landUtilities_convertsHaryanaUnitsAndComputesPlotShapes() {
        val pucca = LandUtilities.convertAreaAllUnits(1.0, LandUnit.ACRE, BighaBasis.PUCCA)
        assertTrue(abs((pucca[LandUnit.KANAL] ?: 0.0) - 8.0) < 1e-6)
        assertTrue(abs((pucca[LandUnit.MARLA] ?: 0.0) - 160.0) < 1e-6)
        assertTrue(abs((pucca[LandUnit.SQ_YD] ?: 0.0) - 4840.0) < 1e-6)
        assertTrue(abs((pucca[LandUnit.BIGHA] ?: 0.0) - 1.6) < 1e-6)

        val kacha = LandUtilities.convertAreaAllUnits(1.0, LandUnit.ACRE, BighaBasis.KACHA)
        assertTrue(abs((kacha[LandUnit.BIGHA] ?: 0.0) - 4.8) < 1e-6)

        val (netSqM, errors) = LandUtilities.computePlotShapesSqMeters(
            listOf(
                PlotShapeInput("a", "Main", false, "60", "45", LinearUnit.FT),
                PlotShapeInput("b", "Deduction", true, "30", "10", LinearUnit.FT)
            )
        )
        assertTrue(errors.isEmpty())
        val netSqFt = netSqM / 0.09290304
        assertTrue(abs(netSqFt - 2400.0) < 1e-3)
    }
}
