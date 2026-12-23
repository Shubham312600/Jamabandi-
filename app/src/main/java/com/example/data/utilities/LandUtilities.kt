package com.example.data.utilities

import kotlin.math.roundToLong

enum class LocalityType { URBAN, RURAL }
enum class BuyerCategory { MALE, JOINT, FEMALE }
enum class RateVerificationStatus { UNVERIFIED_REFERENCE, USER_OVERRIDE, VERIFIED_OFFICIAL }
enum class LandUnit(val label: String) {
    ACRE("Acre (एकड़)"),
    KANAL("Kanal (कनाल)"),
    MARLA("Marla (मरला)"),
    SQ_YD("Sq Yard / Gaj (गज)"),
    SQ_FT("Sq Foot (वर्ग फुट)"),
    SQ_M("Sq Metre (वर्ग मीटर)"),
    HECTARE("Hectare (हेक्टेयर)"),
    BIGHA("Bigha (बीघा)")
}
enum class BighaBasis(val label: String, val sqYd: Double) {
    PUCCA("Pucca Bigha (3,025 sq yd / 5 kanal)", 3025.0),
    KACHA("Kacha Bigha (1,008.33 sq yd)", 3025.0 / 3.0),
    CUSTOM("Custom Bigha (sq yd)", 3025.0)
}
enum class LinearUnit(val label: String, val toMeters: Double) {
    M("m", 1.0),
    FT("ft", 0.3048),
    YD("yd", 0.9144)
}

data class RegFeeSlab(val maxPropertyValue: Long?, val feeInr: Long)

data class StampDutyRateSchedule(
    val jurisdiction: String,
    val source: String,
    val effectiveDate: String?,
    val verificationStatus: RateVerificationStatus,
    val disclaimer: String,
    val regFeeSlabs: List<RegFeeSlab>
) {
    fun dutyRatePercent(locality: LocalityType, category: BuyerCategory): Double = when (locality) {
        LocalityType.URBAN -> when (category) {
            BuyerCategory.MALE -> 7.0
            BuyerCategory.JOINT -> 6.0
            BuyerCategory.FEMALE -> 5.0
        }
        LocalityType.RURAL -> when (category) {
            BuyerCategory.MALE -> 5.0
            BuyerCategory.JOINT -> 4.0
            BuyerCategory.FEMALE -> 3.0
        }
    }
}

object HaryanaRateScheduleData {
    val REFERENCE = StampDutyRateSchedule(
        jurisdiction = "Haryana, India",
        source = "Historical reference slabs — confirm latest notification on jamabandi.nic.in or local Sub-Registrar before payment.",
        effectiveDate = null,
        verificationStatus = RateVerificationStatus.UNVERIFIED_REFERENCE,
        disclaimer = "Offline estimate only — not an official valuation, demand notice, or legal advice.",
        regFeeSlabs = listOf(
            RegFeeSlab(50_000L, 100L),
            RegFeeSlab(500_000L, 1_000L),
            RegFeeSlab(1_000_000L, 5_000L),
            RegFeeSlab(2_000_000L, 10_000L),
            RegFeeSlab(2_500_000L, 12_500L),
            RegFeeSlab(3_000_000L, 15_000L),
            RegFeeSlab(4_000_000L, 20_000L),
            RegFeeSlab(5_000_000L, 25_000L),
            RegFeeSlab(6_000_000L, 30_000L),
            RegFeeSlab(7_000_000L, 35_000L),
            RegFeeSlab(8_000_000L, 40_000L),
            RegFeeSlab(9_000_000L, 45_000L),
            RegFeeSlab(null, 50_000L)
        )
    )
}

data class ParsedDecimal(
    val ok: Boolean,
    val isBlank: Boolean,
    val value: Double?,
    val error: String?
)

data class DetailedStampDutyResult(
    val valid: Boolean,
    val fieldErrors: Map<String, String>,
    val declaredValue: Long,
    val collectorComputedValue: Long,
    val assessedBasisValue: Long,
    val dutyRatePercent: Double,
    val verificationStatus: RateVerificationStatus,
    val rateSource: String,
    val stampDuty: Long,
    val registrationFee: Long,
    val extraFees: Long,
    val totalEstimatedCost: Long,
    val formulaExplanation: String,
    val disclaimer: String
)

data class PlotShapeInput(
    val id: String,
    val label: String,
    val isSubtract: Boolean,
    val lengthInput: String,
    val widthInput: String,
    val unit: LinearUnit
)

object LandUtilities {
    const val MAX_MONETARY_INR = 100_000_000_000.0
    const val MAX_AREA = 100_000_000.0
    private const val SQ_M_PER_SQ_YD = 0.83612736
    private const val SQ_M_PER_SQ_FT = 0.09290304

    fun parseLocalePositiveDecimal(
        raw: String,
        label: String,
        required: Boolean = false,
        allowZero: Boolean = false,
        max: Double = MAX_MONETARY_INR
    ): ParsedDecimal {
        val cleaned = raw.trim().replace("₹", "").replace(" ", "")
        if (cleaned.isEmpty()) {
            return if (required) {
                ParsedDecimal(false, true, null, "$label is required.")
            } else {
                ParsedDecimal(true, true, null, null)
            }
        }
        if (cleaned.startsWith("-")) {
            return ParsedDecimal(false, false, null, "$label cannot be negative.")
        }
        if (!Regex("^[0-9,]+(\\.[0-9]+)?$").matches(cleaned)) {
            return ParsedDecimal(false, false, null, "$label must be a valid number.")
        }
        val num = cleaned.replace(",", "").toDoubleOrNull()
        if (num == null || !num.isFinite()) {
            return ParsedDecimal(false, false, null, "$label is too large or invalid.")
        }
        if (!allowZero && num == 0.0) {
            return ParsedDecimal(false, false, null, "$label must be greater than zero.")
        }
        if (num > max) {
            return ParsedDecimal(false, false, null, "$label exceeds maximum supported limit.")
        }
        return ParsedDecimal(true, false, num, null)
    }

    fun calculateRegFee(
        value: Long,
        schedule: StampDutyRateSchedule = HaryanaRateScheduleData.REFERENCE
    ): Long {
        if (value <= 0L) return 0L
        for (slab in schedule.regFeeSlabs) {
            if (slab.maxPropertyValue == null || value <= slab.maxPropertyValue) {
                return slab.feeInr
            }
        }
        return schedule.regFeeSlabs.lastOrNull()?.feeInr ?: 0L
    }

    fun estimateStampDuty(
        propertyValueInput: String,
        areaInput: String,
        collectorRateInput: String,
        locality: LocalityType,
        category: BuyerCategory,
        customDutyRateInput: String = "",
        extraFeesInput: String = "",
        schedule: StampDutyRateSchedule = HaryanaRateScheduleData.REFERENCE
    ): DetailedStampDutyResult {
        val errors = linkedMapOf<String, String>()
        val direct = parseLocalePositiveDecimal(propertyValueInput, "Declared property value", required = false, allowZero = false)
        if (!direct.ok) errors["propertyValue"] = direct.error.orEmpty()
        val area = parseLocalePositiveDecimal(areaInput, "Area (sq yd)", required = false, allowZero = false, max = MAX_AREA)
        if (!area.ok) errors["area"] = area.error.orEmpty()
        val rate = parseLocalePositiveDecimal(collectorRateInput, "Collector rate", required = false, allowZero = false)
        if (!rate.ok) errors["collectorRate"] = rate.error.orEmpty()
        val customRate = parseLocalePositiveDecimal(customDutyRateInput, "Custom duty rate (%)", required = false, allowZero = true, max = 100.0)
        if (!customRate.ok) errors["customDutyRate"] = customRate.error.orEmpty()
        val extra = parseLocalePositiveDecimal(extraFeesInput, "Additional fees", required = false, allowZero = true)
        if (!extra.ok) errors["extraFees"] = extra.error.orEmpty()

        if (!area.isBlank && rate.isBlank) errors["collectorRate"] = "Enter collector rate to compute area-based value."
        if (!rate.isBlank && area.isBlank) errors["area"] = "Enter area to compute area-based value."

        val declaredVal = if (direct.ok && direct.value != null) direct.value.roundToLong() else 0L
        var collectorVal = 0L
        if (area.ok && area.value != null && rate.ok && rate.value != null) {
            val product = area.value * rate.value
            if (!product.isFinite() || product > MAX_MONETARY_INR) {
                errors["collectorRate"] = "Area × Collector rate exceeds maximum supported limit."
            } else {
                collectorVal = product.roundToLong()
            }
        }
        if (errors.isEmpty() && declaredVal <= 0L && collectorVal <= 0L) {
            errors["propertyValue"] = "Enter a declared property value OR both area and collector rate."
        }

        val customRateVal = customRate.value?.takeIf { customRate.ok }
        val usedCustom = customRateVal != null
        val dutyPct = customRateVal ?: schedule.dutyRatePercent(locality, category)
        val status = if (usedCustom) RateVerificationStatus.USER_OVERRIDE else schedule.verificationStatus
        val valid = errors.isEmpty()
        val basis = if (valid) maxOf(declaredVal, collectorVal) else 0L
        val stampDuty = if (valid) ((basis * dutyPct) / 100.0).roundToLong() else 0L
        val regFee = if (valid) calculateRegFee(basis, schedule) else 0L
        val extraFees = if (valid && extra.value != null) extra.value.roundToLong() else 0L
        val total = stampDuty + regFee + extraFees
        val formula = if (valid) {
            "Basis = max($declaredVal, $collectorVal) = $basis. Stamp Duty = round($basis × $dutyPct% / 100) = $stampDuty. Reg Fee slab = $regFee." +
                if (extraFees > 0L) " User-entered fees = $extraFees." else ""
        } else {
            "Fix highlighted input errors to compute the estimate."
        }

        return DetailedStampDutyResult(
            valid = valid,
            fieldErrors = errors,
            declaredValue = declaredVal,
            collectorComputedValue = collectorVal,
            assessedBasisValue = basis,
            dutyRatePercent = dutyPct,
            verificationStatus = status,
            rateSource = if (usedCustom) "User-entered custom rate override" else schedule.source,
            stampDuty = stampDuty,
            registrationFee = regFee,
            extraFees = extraFees,
            totalEstimatedCost = total,
            formulaExplanation = formula,
            disclaimer = schedule.disclaimer
        )
    }

    fun unitToSqMeters(unit: LandUnit, bighaBasis: BighaBasis = BighaBasis.PUCCA, customBighaSqYd: Double = 3025.0): Double = when (unit) {
        LandUnit.SQ_M -> 1.0
        LandUnit.SQ_FT -> SQ_M_PER_SQ_FT
        LandUnit.SQ_YD -> SQ_M_PER_SQ_YD
        LandUnit.MARLA -> 30.25 * SQ_M_PER_SQ_YD
        LandUnit.KANAL -> 605.0 * SQ_M_PER_SQ_YD
        LandUnit.ACRE -> 4840.0 * SQ_M_PER_SQ_YD
        LandUnit.HECTARE -> 10_000.0
        LandUnit.BIGHA -> {
            val sqYd = if (bighaBasis == BighaBasis.CUSTOM && customBighaSqYd > 0.0) customBighaSqYd else bighaBasis.sqYd
            sqYd * SQ_M_PER_SQ_YD
        }
    }

    fun convertAreaAllUnits(
        value: Double,
        fromUnit: LandUnit,
        bighaBasis: BighaBasis = BighaBasis.PUCCA,
        customBighaSqYd: Double = 3025.0
    ): Map<LandUnit, Double> {
        val sqM = value * unitToSqMeters(fromUnit, bighaBasis, customBighaSqYd)
        return LandUnit.entries.associateWith { unit ->
            sqM / unitToSqMeters(unit, bighaBasis, customBighaSqYd)
        }
    }

    fun computePlotShapesSqMeters(shapes: List<PlotShapeInput>): Pair<Double, Map<String, String>> {
        val errors = linkedMapOf<String, String>()
        var totalSqM = 0.0
        for (shape in shapes) {
            val len = parseLocalePositiveDecimal(shape.lengthInput, "${shape.label} length", required = true, max = 1_000_000.0)
            val wid = parseLocalePositiveDecimal(shape.widthInput, "${shape.label} width", required = true, max = 1_000_000.0)
            val lenVal = len.value
            val widVal = wid.value
            when {
                !len.ok || lenVal == null -> errors[shape.id] = len.error.orEmpty()
                !wid.ok || widVal == null -> errors[shape.id] = wid.error.orEmpty()
                else -> {
                    val areaSqM = (lenVal * shape.unit.toMeters) * (widVal * shape.unit.toMeters)
                    totalSqM += if (shape.isSubtract) -areaSqM else areaSqM
                }
            }
        }
        return totalSqM to errors
    }
}
