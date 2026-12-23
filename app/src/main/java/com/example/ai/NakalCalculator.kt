package com.example.ai

import kotlin.math.roundToLong

/**
 * Deterministic Kotlin calculation engine for Jamabandi Nakal share fractions and land units.
 * Mirrors src/utils/nakalIntelligence.ts without LLM math guesswork.
 */
object NakalCalculator {
    private const val SQ_M_PER_SQ_YD = 0.83612736
    private const val SQ_M_PER_SQ_FT = 0.09290304
    private const val SQ_YD_PER_MARLA = 30.25
    private const val SQ_YD_PER_KANAL = 605.0
    private const val SQ_YD_PER_ACRE = 4840.0
    private const val PUCCA_BIGHA_SQ_YD = 3025.0

    fun unitToSqMeters(unit: String): Double? = when (unit.trim().lowercase()) {
        "sq_m", "sqm", "meter", "metre" -> 1.0
        "sq_ft", "sqft", "foot" -> SQ_M_PER_SQ_FT
        "sq_yd", "sqyd", "gaj", "yard" -> SQ_M_PER_SQ_YD
        "marla", "marlas" -> SQ_YD_PER_MARLA * SQ_M_PER_SQ_YD
        "kanal", "kanals" -> SQ_YD_PER_KANAL * SQ_M_PER_SQ_YD
        "acre", "acres" -> SQ_YD_PER_ACRE * SQ_M_PER_SQ_YD
        "hectare", "hectares", "ha" -> 10_000.0
        "bigha", "bighas" -> PUCCA_BIGHA_SQ_YD * SQ_M_PER_SQ_YD
        else -> null
    }

    private fun round4(v: Double): Double = (v * 10_000.0).roundToLong() / 10_000.0
    private fun round2(v: Double): Double = (v * 100.0).roundToLong() / 100.0

    fun calculateRecordedShare(
        totalAreaInput: String,
        areaUnit: String,
        shareInput: String
    ): NakalShareResult {
        val cleanShare = shareInput.trim().replace("\\s+".toRegex(), "")
        val match = Regex("^(\\d+(?:\\.\\d+)?)/(\\d+(?:\\.\\d+)?)$").matchEntire(cleanShare)
            ?: return NakalShareResult(false, "Enter share as a fraction like 1/2 or 3/1581.")

        val numerator = match.groupValues[1].toDoubleOrNull()
        val denominator = match.groupValues[2].toDoubleOrNull()
        if (numerator == null || denominator == null || denominator <= 0.0) {
            return NakalShareResult(false, "Denominator must be greater than zero.")
        }
        val areaValue = totalAreaInput.trim().replace(",", "").toDoubleOrNull()
        if (areaValue == null || areaValue <= 0.0) {
            return NakalShareResult(false, "Total area must be a positive number.")
        }
        val sqMPerUnit = unitToSqMeters(areaUnit)
            ?: return NakalShareResult(false, "Unsupported area unit \"$areaUnit\".")

        val warnings = mutableListOf<String>()
        if (numerator > denominator) {
            warnings.add("Share numerator exceeds denominator — verify original Nakal row.")
        }
        if (areaUnit.lowercase().startsWith("bigha")) {
            warnings.add("Uses Pucca Bigha (3,025 sq yd); confirm local district basis.")
        }

        val ratio = numerator / denominator
        val shareAreaValue = areaValue * ratio
        val shareSqM = shareAreaValue * sqMPerUnit
        val shareSqYd = shareSqM / SQ_M_PER_SQ_YD
        val shareKanal = shareSqM / (SQ_YD_PER_KANAL * SQ_M_PER_SQ_YD)
        val shareMarla = shareSqM / (SQ_YD_PER_MARLA * SQ_M_PER_SQ_YD)
        val percent = ratio * 100.0

        return NakalShareResult(
            valid = true,
            shareFractionText = "$numerator/$denominator",
            sharePercent = round4(percent),
            shareAreaValue = round4(shareAreaValue),
            areaUnit = areaUnit,
            shareSqMeters = round4(shareSqM),
            shareSqYards = round4(shareSqYd),
            shareKanal = round4(shareKanal),
            shareMarla = round4(shareMarla),
            formula = "$areaValue $areaUnit × ($numerator / $denominator) = ${round4(shareAreaValue)} $areaUnit (${round2(shareSqM)} sq m / ${round2(shareMarla)} marla)",
            warnings = warnings
        )
    }
}
