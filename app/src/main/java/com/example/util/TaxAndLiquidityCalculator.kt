package com.example.util

import com.example.data.local.AccountEntity
import com.example.data.local.AccountStatus
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.max

data class FiscalYearOption(
    val startYear: Int,
    val startMillis: Long,
    val endMillis: Long
) {
    fun label(isBangla: Boolean): String {
        val raw = "$startYear-${(startYear + 1).toString().takeLast(2)}"
        return if (isBangla) {
            "অর্থবছর ${BanglaFormatters.toLocalizedDigits(raw, true)} (জুলাই–জুন)"
        } else {
            "FY $raw (Jul–Jun)"
        }
    }
}

data class BankFiscalTaxRow(
    val bankName: String,
    val accountCount: Int,
    val estimatedGrossProfit: Double,
    val estimatedTds: Double,
    val estimatedExciseDuty: Double,
    val netProfitAfterDeductions: Double
)

data class AccountFiscalTaxRow(
    val account: AccountEntity,
    val peakOrPrincipalBalance: Double,
    val estimatedGrossProfit: Double,
    val tdsRatePercent: Double,
    val estimatedTds: Double,
    val estimatedExciseDuty: Double,
    val netProfitAfterDeductions: Double,
    val isDpsRebateEligible: Boolean,
    val fyDpsDepositAmount: Double
)

data class FiscalYearTaxSummary(
    val fiscalYear: FiscalYearOption,
    val hasEtin: Boolean,
    val totalGrossProfit: Double,
    val totalTds: Double,
    val totalExciseDuty: Double,
    val totalNetProfit: Double,
    val totalDpsRebateEligibleDeposit: Double,
    val rebateQualifyingCapBdt: Double,
    val bankRows: List<BankFiscalTaxRow>,
    val accountRows: List<AccountFiscalTaxRow>
)

enum class LiquidityHealthLevel {
    HEALTHY, CAUTION, LOW
}

data class FdrLadderBucket(
    val bucketKey: String,
    val labelEn: String,
    val labelBn: String,
    val accountCount: Int,
    val totalPrincipal: Double,
    val sharePercent: Double,
    val accounts: List<AccountEntity>
)

data class LiquidityAndLadderReport(
    val liquidCashTotal: Double,
    val lockedCapitalTotal: Double,
    val totalPortfolioCapital: Double,
    val liquidRatioPercent: Double,
    val healthLevel: LiquidityHealthLevel,
    val fdrTotalPrincipal: Double,
    val ladderBuckets: List<FdrLadderBucket>,
    val hasMaturityCliff: Boolean,
    val dominantBucketLabel: String?,
    val maxBucketSharePercent: Double
)

enum class ReconciliationReason {
    PROFIT_INTEREST,
    BANK_CHARGE_VAT,
    TAX_EXCISE_FEE,
    OTHER_ADJUSTMENT
}

data class ReconciliationPreview(
    val appBalance: Double,
    val statementBalance: Double,
    val difference: Double,
    val adjustmentType: TransactionType,
    val adjustmentAmount: Double,
    val hasDifference: Boolean
)

data class UnpaidDpsCandidate(
    val account: AccountEntity,
    val defaultAmount: Double,
    val monthKey: String,
    val dueDateMillis: Long,
    val daysUntilDue: Int,
    val isOverdue: Boolean
)

object TaxAndLiquidityCalculator {

    const val BD_DPS_TAX_REBATE_CAP_BDT = 120_000.0

    fun availableFiscalYears(nowMillis: Long = System.currentTimeMillis()): List<FiscalYearOption> {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val month = cal.get(Calendar.MONTH) // 0 = Jan, 6 = July
        val currentFyStartYear = if (month >= Calendar.JULY) cal.get(Calendar.YEAR) else cal.get(Calendar.YEAR) - 1
        return listOf(currentFyStartYear, currentFyStartYear - 1, currentFyStartYear - 2).map { startYr ->
            buildFiscalYearOption(startYr)
        }
    }

    fun buildFiscalYearOption(startYear: Int): FiscalYearOption {
        val startCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, startYear)
            set(Calendar.MONTH, Calendar.JULY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, startYear + 1)
            set(Calendar.MONTH, Calendar.JUNE)
            set(Calendar.DAY_OF_MONTH, 30)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return FiscalYearOption(
            startYear = startYear,
            startMillis = startCal.timeInMillis,
            endMillis = endCal.timeInMillis
        )
    }

    fun calculateFiscalYearTaxSummary(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        fiscalYear: FiscalYearOption,
        hasEtin: Boolean
    ): FiscalYearTaxSummary {
        val activeAccounts = accounts.filter { !it.deleted && it.startDateMillis <= fiscalYear.endMillis }
        val txByAccount = transactions.filter { !it.deleted }.groupBy { it.accountId }

        val accountRows = activeAccounts.map { acc ->
            val accTx = txByAccount[acc.id].orEmpty()
            val fyDeposits = accTx.filter {
                it.txType == TransactionType.DEPOSIT &&
                    it.transactionDateMillis in fiscalYear.startMillis..fiscalYear.endMillis
            }.sumOf { it.amount }

            val activeMonthsInFy = calculateOverlapMonths(
                startMillis = acc.startDateMillis,
                endMillis = if (acc.status == AccountStatus.CLOSED && acc.closedAtMillis > 0L) {
                    acc.closedAtMillis
                } else if (acc.maturityDateMillis > 0L) {
                    minOf(acc.maturityDateMillis, fiscalYear.endMillis)
                } else {
                    fiscalYear.endMillis
                },
                fyStartMillis = fiscalYear.startMillis,
                fyEndMillis = fiscalYear.endMillis
            )

            val yearFraction = (activeMonthsInFy / 12.0).coerceIn(0.0, 1.0)
            val ledgerBalance = FinancialCalculator.calculateLedgerBalance(accTx).coerceAtLeast(0.0)
            val peakBalance = when (acc.accountType) {
                AccountType.FDR -> max(acc.principalAmount, ledgerBalance)
                AccountType.DPS -> max(
                    FinancialCalculator.calculateDps(acc, accTx).actualDeposited,
                    ledgerBalance
                )
                AccountType.SAVINGS, AccountType.CURRENT -> ledgerBalance
            }

            val grossFyProfit = when (acc.accountType) {
                AccountType.FDR -> {
                    val fdr = FinancialCalculator.calculateFdr(acc, includeBdExciseDuty = false)
                    val totalYears = (acc.tenureMonths.coerceAtLeast(1) / 12.0).coerceAtLeast(1.0 / 12.0)
                    (fdr.grossInterest / totalYears) * yearFraction
                }
                AccountType.DPS -> {
                    val dps = FinancialCalculator.calculateDps(acc, accTx)
                    val totalYears = (acc.tenureMonths.coerceAtLeast(1) / 12.0).coerceAtLeast(1.0 / 12.0)
                    (dps.expectedProfit / totalYears) * yearFraction
                }
                AccountType.SAVINGS, AccountType.CURRENT -> {
                    peakBalance * (acc.interestRate.coerceAtLeast(0.0) / 100.0) * yearFraction
                }
            }.coerceAtLeast(0.0)

            val effectiveTdsRate = if (hasEtin) {
                acc.taxExciseRate.coerceIn(0.0, 100.0)
            } else {
                max(15.0, acc.taxExciseRate.coerceIn(0.0, 100.0))
            }
            val estimatedTds = grossFyProfit * (effectiveTdsRate / 100.0)
            val exciseDuty = if (activeMonthsInFy > 0) {
                FinancialCalculator.calculateBangladeshExciseDuty(peakBalance)
            } else {
                0.0
            }
            val netProfit = (grossFyProfit - estimatedTds - exciseDuty).coerceAtLeast(0.0)
            val isRebateEligibleDps = acc.accountType == AccountType.DPS && acc.tenureMonths >= 60

            AccountFiscalTaxRow(
                account = acc,
                peakOrPrincipalBalance = peakBalance,
                estimatedGrossProfit = grossFyProfit,
                tdsRatePercent = effectiveTdsRate,
                estimatedTds = estimatedTds,
                estimatedExciseDuty = exciseDuty,
                netProfitAfterDeductions = netProfit,
                isDpsRebateEligible = isRebateEligibleDps,
                fyDpsDepositAmount = if (isRebateEligibleDps) {
                    if (fyDeposits > 0.0) fyDeposits else acc.monthlyInstallment * activeMonthsInFy
                } else {
                    0.0
                }
            )
        }

        val bankRows = accountRows
            .groupBy { it.account.bankName }
            .map { (bankName, rows) ->
                BankFiscalTaxRow(
                    bankName = bankName,
                    accountCount = rows.size,
                    estimatedGrossProfit = rows.sumOf { it.estimatedGrossProfit },
                    estimatedTds = rows.sumOf { it.estimatedTds },
                    estimatedExciseDuty = rows.sumOf { it.estimatedExciseDuty },
                    netProfitAfterDeductions = rows.sumOf { it.netProfitAfterDeductions }
                )
            }
            .sortedByDescending { it.estimatedGrossProfit }

        val totalEligibleDps = accountRows
            .filter { it.isDpsRebateEligible }
            .sumOf { it.fyDpsDepositAmount }

        return FiscalYearTaxSummary(
            fiscalYear = fiscalYear,
            hasEtin = hasEtin,
            totalGrossProfit = accountRows.sumOf { it.estimatedGrossProfit },
            totalTds = accountRows.sumOf { it.estimatedTds },
            totalExciseDuty = accountRows.sumOf { it.estimatedExciseDuty },
            totalNetProfit = accountRows.sumOf { it.netProfitAfterDeductions },
            totalDpsRebateEligibleDeposit = totalEligibleDps,
            rebateQualifyingCapBdt = minOf(totalEligibleDps, BD_DPS_TAX_REBATE_CAP_BDT),
            bankRows = bankRows,
            accountRows = accountRows.sortedByDescending { it.estimatedGrossProfit }
        )
    }

    private fun calculateOverlapMonths(
        startMillis: Long,
        endMillis: Long,
        fyStartMillis: Long,
        fyEndMillis: Long
    ): Int {
        val effectiveStart = maxOf(startMillis, fyStartMillis)
        val effectiveEnd = minOf(endMillis, fyEndMillis)
        if (effectiveEnd < effectiveStart) return 0
        val sCal = Calendar.getInstance().apply { timeInMillis = effectiveStart }
        val eCal = Calendar.getInstance().apply { timeInMillis = effectiveEnd }
        val yearDiff = eCal.get(Calendar.YEAR) - sCal.get(Calendar.YEAR)
        val monthDiff = eCal.get(Calendar.MONTH) - sCal.get(Calendar.MONTH)
        return (yearDiff * 12 + monthDiff + 1).coerceIn(1, 12)
    }

    fun analyzeLiquidityAndFdrLadder(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        isBangla: Boolean = false
    ): LiquidityAndLadderReport {
        val active = accounts.filter { !it.deleted && it.status == AccountStatus.ACTIVE }
        val txByAccount = transactions.filter { !it.deleted }.groupBy { it.accountId }

        var liquid = 0.0
        var locked = 0.0
        val fdrAccounts = mutableListOf<Pair<AccountEntity, Double>>()

        for (acc in active) {
            val accTx = txByAccount[acc.id].orEmpty()
            val value = FinancialCalculator.calculateAccountPrincipalOrBalance(acc, accTx)
            when (acc.accountType) {
                AccountType.SAVINGS, AccountType.CURRENT -> liquid += value
                AccountType.DPS -> locked += value
                AccountType.FDR -> {
                    locked += value
                    fdrAccounts += acc to value
                }
            }
        }

        val total = liquid + locked
        val liquidRatio = if (total > 0.0) ((liquid / total) * 100.0).coerceIn(0.0, 100.0) else 0.0
        val health = when {
            total <= 0.0 || liquidRatio >= 20.0 -> LiquidityHealthLevel.HEALTHY
            liquidRatio >= 10.0 -> LiquidityHealthLevel.CAUTION
            else -> LiquidityHealthLevel.LOW
        }

        val todayStart = FinancialCalculator.startOfDayMillis(nowMillis)
        val bucket1 = mutableListOf<Pair<AccountEntity, Double>>() // 0..90d
        val bucket2 = mutableListOf<Pair<AccountEntity, Double>>() // 91..180d
        val bucket3 = mutableListOf<Pair<AccountEntity, Double>>() // 181..365d
        val bucket4 = mutableListOf<Pair<AccountEntity, Double>>() // >365d or no maturity

        for (pair in fdrAccounts) {
            val acc = pair.first
            val days = if (acc.maturityDateMillis > 0L) {
                ((FinancialCalculator.startOfDayMillis(acc.maturityDateMillis) - todayStart) / 86_400_000L).toInt()
            } else {
                Int.MAX_VALUE
            }
            when {
                days <= 90 -> bucket1 += pair
                days <= 180 -> bucket2 += pair
                days <= 365 -> bucket3 += pair
                else -> bucket4 += pair
            }
        }

        val totalFdr = fdrAccounts.sumOf { it.second }
        fun makeBucket(
            key: String,
            en: String,
            bn: String,
            items: List<Pair<AccountEntity, Double>>
        ): FdrLadderBucket {
            val sum = items.sumOf { it.second }
            val share = if (totalFdr > 0.0) ((sum / totalFdr) * 100.0).coerceIn(0.0, 100.0) else 0.0
            return FdrLadderBucket(
                bucketKey = key,
                labelEn = en,
                labelBn = bn,
                accountCount = items.size,
                totalPrincipal = sum,
                sharePercent = share,
                accounts = items.map { it.first }
            )
        }

        val buckets = listOf(
            makeBucket("0_3M", "0–3 Months (Matured/Due)", "০–৩ মাস (নগদায়নযোগ্য)", bucket1),
            makeBucket("3_6M", "3–6 Months", "৩–৬ মাস", bucket2),
            makeBucket("6_12M", "6–12 Months", "৬–১২ মাস", bucket3),
            makeBucket("12M_PLUS", "12+ Months / Long", "১২+ মাস / দীর্ঘমেয়াদি", bucket4)
        )
        val topBucket = buckets.maxByOrNull { it.sharePercent }
        val hasCliff = fdrAccounts.size >= 2 && (topBucket?.sharePercent ?: 0.0) >= 60.0

        return LiquidityAndLadderReport(
            liquidCashTotal = liquid,
            lockedCapitalTotal = locked,
            totalPortfolioCapital = total,
            liquidRatioPercent = liquidRatio,
            healthLevel = health,
            fdrTotalPrincipal = totalFdr,
            ladderBuckets = buckets,
            hasMaturityCliff = hasCliff,
            dominantBucketLabel = if (isBangla) topBucket?.labelBn else topBucket?.labelEn,
            maxBucketSharePercent = topBucket?.sharePercent ?: 0.0
        )
    }

    fun previewReconciliation(
        appBalance: Double,
        statementBalance: Double
    ): ReconciliationPreview {
        val diff = statementBalance - appBalance
        val absDiff = abs(diff)
        return ReconciliationPreview(
            appBalance = appBalance,
            statementBalance = statementBalance,
            difference = diff,
            adjustmentType = if (diff >= 0.0) TransactionType.DEPOSIT else TransactionType.WITHDRAWAL,
            adjustmentAmount = absDiff,
            hasDifference = absDiff >= 0.01
        )
    }

    fun findUnpaidDpsCandidates(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<UnpaidDpsCandidate> {
        val todayStart = FinancialCalculator.startOfDayMillis(nowMillis)
        val monthKey = BanglaFormatters.monthKey(nowMillis)
        val txByAccount = transactions.filter { !it.deleted }.groupBy { it.accountId }

        return accounts
            .asSequence()
            .filter { !it.deleted && it.status == AccountStatus.ACTIVE && it.accountType == AccountType.DPS }
            .filter { it.maturityDateMillis <= 0L || FinancialCalculator.startOfDayMillis(it.maturityDateMillis) >= todayStart }
            .mapNotNull { acc ->
                val accTx = txByAccount[acc.id].orEmpty()
                val alreadyPaid = accTx.any {
                    it.txType == TransactionType.DEPOSIT &&
                        (it.installmentMonthKey == monthKey ||
                            BanglaFormatters.monthKey(it.transactionDateMillis) == monthKey)
                }
                if (alreadyPaid) return@mapNotNull null
                val dueMillis = currentMonthInstallmentDateMillis(acc.installmentDay, nowMillis)
                val daysUntil = ((dueMillis - todayStart) / 86_400_000L).toInt()
                UnpaidDpsCandidate(
                    account = acc,
                    defaultAmount = acc.monthlyInstallment.coerceAtLeast(0.0),
                    monthKey = monthKey,
                    dueDateMillis = dueMillis,
                    daysUntilDue = daysUntil,
                    isOverdue = daysUntil < 0
                )
            }
            .sortedBy { it.daysUntilDue }
            .toList()
    }

    private fun currentMonthInstallmentDateMillis(installmentDay: Int, nowMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = FinancialCalculator.startOfDayMillis(nowMillis)
            val safeDay = installmentDay.coerceIn(1, 31)
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, safeDay.coerceAtMost(maxDay))
        }
        return cal.timeInMillis
    }
}
