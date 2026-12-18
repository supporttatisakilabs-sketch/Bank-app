package com.example.util

import kotlin.math.pow
import kotlin.math.roundToLong

enum class SanchaypatraScheme(
    val defaultTenureMonths: Int,
    val payoutsPerYear: Int,
    val slabRatesPercent: List<Double>
) {
    PARIBAR(
        defaultTenureMonths = 60,
        payoutsPerYear = 12,
        slabRatesPercent = listOf(11.52, 10.50, 9.50)
    ),
    PENSIONER(
        defaultTenureMonths = 60,
        payoutsPerYear = 4,
        slabRatesPercent = listOf(11.76, 10.75, 9.75)
    ),
    TIN_MASH(
        defaultTenureMonths = 36,
        payoutsPerYear = 4,
        slabRatesPercent = listOf(11.04, 10.00, 9.00)
    ),
    FIVE_YEAR_BD(
        defaultTenureMonths = 60,
        payoutsPerYear = 1,
        slabRatesPercent = listOf(11.28, 10.30, 9.30)
    )
}

data class SanchaypatraResult(
    val scheme: SanchaypatraScheme,
    val investmentAmount: Double,
    val tenureMonths: Int,
    val payoutsPerYear: Int,
    val annualRatePercent: Double,
    val sourceTaxPercent: Double,
    val grossAnnualProfit: Double,
    val annualSourceTax: Double,
    val netAnnualProfit: Double,
    val grossPerPayout: Double,
    val netPerPayout: Double,
    val totalNetProfit: Double,
    val totalMaturityValue: Double
)

data class SavingsGoalPlanResult(
    val targetAmount: Double,
    val tenureMonths: Int,
    val annualRatePercent: Double,
    val taxRatePercent: Double,
    val requiredMonthlyDps: Double,
    val totalDpsDeposited: Double,
    val dpsExpectedNetProfit: Double,
    val equivalentFdrPrincipal: Double,
    val fdrExpectedNetProfit: Double
)

object SanchaypatraAndGoalCalculator {

    fun suggestDefaultRate(scheme: SanchaypatraScheme, investmentAmount: Double): Double {
        val safeAmt = investmentAmount.coerceAtLeast(0.0)
        return when {
            safeAmt <= 1_500_000.0 -> scheme.slabRatesPercent[0]
            safeAmt <= 3_000_000.0 -> scheme.slabRatesPercent[1]
            else -> scheme.slabRatesPercent[2]
        }
    }

    fun suggestDefaultSourceTaxPercent(scheme: SanchaypatraScheme, investmentAmount: Double): Double {
        val safeAmt = investmentAmount.coerceAtLeast(0.0)
        return when {
            scheme == SanchaypatraScheme.PENSIONER && safeAmt <= 500_000.0 -> 0.0
            safeAmt <= 500_000.0 -> 5.0
            else -> 10.0
        }
    }

    fun calculateSanchaypatra(
        scheme: SanchaypatraScheme,
        investmentAmount: Double,
        annualRateOverridePercent: Double? = null,
        sourceTaxOverridePercent: Double? = null
    ): SanchaypatraResult {
        val safePrincipal = investmentAmount.coerceAtLeast(0.0)
        val ratePercent = (annualRateOverridePercent ?: suggestDefaultRate(scheme, safePrincipal))
            .coerceIn(0.0, 50.0)
        val taxPercent = (sourceTaxOverridePercent ?: suggestDefaultSourceTaxPercent(scheme, safePrincipal))
            .coerceIn(0.0, 100.0)

        val grossAnnual = safePrincipal * (ratePercent / 100.0)
        val annualTax = grossAnnual * (taxPercent / 100.0)
        val netAnnual = (grossAnnual - annualTax).coerceAtLeast(0.0)

        val divisor = scheme.payoutsPerYear.coerceAtLeast(1)
        val grossPerPayout = grossAnnual / divisor
        val netPerPayout = netAnnual / divisor
        val tenureYears = scheme.defaultTenureMonths / 12.0
        val totalNetProfit = netAnnual * tenureYears
        val totalMaturity = safePrincipal + totalNetProfit

        return SanchaypatraResult(
            scheme = scheme,
            investmentAmount = safePrincipal,
            tenureMonths = scheme.defaultTenureMonths,
            payoutsPerYear = divisor,
            annualRatePercent = ratePercent,
            sourceTaxPercent = taxPercent,
            grossAnnualProfit = grossAnnual,
            annualSourceTax = annualTax,
            netAnnualProfit = netAnnual,
            grossPerPayout = grossPerPayout,
            netPerPayout = netPerPayout,
            totalNetProfit = totalNetProfit,
            totalMaturityValue = totalMaturity
        )
    }

    /**
     * Computes exact monthly DPS deposit (quarterly compounding) and equivalent 1-time FDR principal
     * required to achieve [targetAmount] over [tenureMonths] at [annualRatePercent].
     */
    fun calculateSavingsGoalPlan(
        targetAmount: Double,
        tenureMonths: Int,
        annualRatePercent: Double,
        taxRatePercent: Double = 10.0
    ): SavingsGoalPlanResult {
        val safeTarget = targetAmount.coerceAtLeast(0.0)
        val safeTenure = tenureMonths.coerceIn(1, 600)
        val safeRate = annualRatePercent.coerceIn(0.0, 50.0)
        val safeTax = taxRatePercent.coerceIn(0.0, 100.0)

        val quarterlyRate = (safeRate / 100.0) / 4.0
        val unitDpsMaturityGross = if (quarterlyRate == 0.0) {
            safeTenure.toDouble()
        } else {
            var sum = 0.0
            for (monthIdx in 1..safeTenure) {
                val monthsRemaining = safeTenure - monthIdx + 1
                val quarters = monthsRemaining / 3.0
                sum += (1.0 + quarterlyRate).pow(quarters)
            }
            sum
        }
        val unitDpsGrossProfit = (unitDpsMaturityGross - safeTenure).coerceAtLeast(0.0)
        val unitDpsNetMaturity = safeTenure + unitDpsGrossProfit * (1.0 - safeTax / 100.0)

        val rawMonthlyDps = if (unitDpsNetMaturity > 0.0) safeTarget / unitDpsNetMaturity else 0.0
        val roundedMonthlyDps = (rawMonthlyDps / 100.0).roundToLong().coerceAtLeast(0L) * 100.0
        val effectiveMonthlyDps = if (safeTarget > 0.0 && roundedMonthlyDps == 0.0) rawMonthlyDps else roundedMonthlyDps
        val totalDpsDeposited = effectiveMonthlyDps * safeTenure
        val dpsNetProfit = effectiveMonthlyDps * unitDpsGrossProfit * (1.0 - safeTax / 100.0)

        val fdrQuarters = safeTenure / 3.0
        val unitFdrGrossProfit = if (safeRate == 0.0) {
            0.0
        } else if (safeTenure < 3) {
            (safeRate / 100.0) * (safeTenure / 12.0)
        } else {
            (1.0 + quarterlyRate).pow(fdrQuarters) - 1.0
        }
        val unitFdrNetMaturity = 1.0 + unitFdrGrossProfit * (1.0 - safeTax / 100.0)
        val equivalentFdrPrincipal = if (unitFdrNetMaturity > 0.0) safeTarget / unitFdrNetMaturity else safeTarget
        val fdrNetProfit = (safeTarget - equivalentFdrPrincipal).coerceAtLeast(0.0)

        return SavingsGoalPlanResult(
            targetAmount = safeTarget,
            tenureMonths = safeTenure,
            annualRatePercent = safeRate,
            taxRatePercent = safeTax,
            requiredMonthlyDps = effectiveMonthlyDps,
            totalDpsDeposited = totalDpsDeposited,
            dpsExpectedNetProfit = dpsNetProfit,
            equivalentFdrPrincipal = equivalentFdrPrincipal,
            fdrExpectedNetProfit = fdrNetProfit
        )
    }
}
