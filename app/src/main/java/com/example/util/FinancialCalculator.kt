package com.example.util

import com.example.data.directory.BangladeshBankCatalog
import com.example.data.local.AccountEntity
import com.example.data.local.AccountStatus
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow

data class DpsProjection(
    val monthlyInstallment: Double,
    val tenureMonths: Int,
    val paidInstallments: Int,
    val remainingInstallments: Int,
    val actualDeposited: Double,
    val projectedTotalDeposited: Double,
    val expectedProfit: Double,
    val maturityReceivable: Double
)

data class FdrProjection(
    val principal: Double,
    val grossInterest: Double,
    val taxAndExciseDeduction: Double,
    val netProfit: Double,
    val netMaturityReceivable: Double,
    val sourceTaxDeduction: Double = taxAndExciseDeduction,
    val bdAnnualExciseDuty: Double = 0.0,
    val bdTotalExciseDuty: Double = 0.0
)

data class UpcomingDpsItem(
    val account: AccountEntity,
    val daysUntilDue: Int,
    val dueDateMillis: Long,
    val isPaidThisMonth: Boolean
)

data class UpcomingFdrItem(
    val account: AccountEntity,
    val daysUntilMaturity: Int
)

data class FisherRealReturnResult(
    val averageNominalRatePercent: Double,
    val inflationRatePercent: Double,
    val fisherRealRatePercent: Double,
    val nominalNetProfit: Double,
    val purchasingPowerAdjustedProfit: Double
)

data class PortfolioSummary(
    val totalSavings: Double,
    val totalExpectedProfit: Double,
    val totalDepositedForComparison: Double,
    val totalNetProfitForComparison: Double,
    val activeAccountCount: Int,
    val bankBreakdown: Map<String, Double>,
    val typeBreakdown: Map<AccountType, Double>,
    val upcomingDps7Days: List<UpcomingDpsItem>,
    val upcomingFdr30Days: List<UpcomingFdrItem>,
    val weightedAverageNominalRate: Double,
    val averageTenureYears: Double,
    val overdueDpsCount: Int = 0,
    val overdueDpsTotalAmount: Double = 0.0,
    val maturedFdrCount: Int = 0
)

data class SavingsGoalProgress(
    val targetAmount: Double,
    val currentSavings: Double,
    val remainingAmount: Double,
    val progressFraction: Float,
    val percentComplete: Double
)

data class MonthlyCashflowItem(
    val monthKey: String,
    val monthStartMillis: Long,
    val totalDeposits: Double,
    val totalWithdrawals: Double,
    val netFlow: Double
)

data class FdrReinvestmentCycle(
    val cycleNumber: Int,
    val startingPrincipal: Double,
    val netProfit: Double,
    val endingBalance: Double
)

data class FdrReinvestmentProjection(
    val initialPrincipal: Double,
    val cycles: List<FdrReinvestmentCycle>,
    val totalTaxDeducted: Double,
    val totalNetProfit: Double,
    val finalMaturityValue: Double
)

enum class CalendarEventType {
    DPS_INSTALLMENT,
    FDR_MATURITY
}

data class CalendarMilestoneEvent(
    val account: AccountEntity,
    val eventType: CalendarEventType,
    val eventDateMillis: Long,
    val daysFromToday: Int,
    val amount: Double,
    val isOverdue: Boolean,
    val isCompleted: Boolean
)

data class OfferComparisonInput(
    val label: String,
    val accountType: AccountType,
    val amount: Double,
    val tenureMonths: Int,
    val annualRatePercent: Double,
    val sourceTaxPercent: Double = 10.0,
    val includeBdExciseDuty: Boolean = true
)

data class OfferComparisonBreakdown(
    val input: OfferComparisonInput,
    val totalDeposited: Double,
    val grossProfit: Double,
    val sourceTaxDeduction: Double,
    val bdExciseDuty: Double,
    val netProfit: Double,
    val maturityReceivable: Double,
    val effectiveAnnualReturnPercent: Double
)

data class BankOfferComparisonResult(
    val offerA: OfferComparisonBreakdown,
    val offerB: OfferComparisonBreakdown,
    val profitDifference: Double,
    val winnerIndex: Int // 1 = Offer A, 2 = Offer B, 0 = Tie
)

object FinancialCalculator {

    /**
     * DPS calculation using Quarterly Compounding across monthly installments.
     */
    fun calculateDps(
        account: AccountEntity,
        transactions: List<TransactionEntity>
    ): DpsProjection {
        val monthly = account.monthlyInstallment.coerceAtLeast(0.0)
        val tenure = account.tenureMonths.coerceAtLeast(0)
        val rateDecimal = (account.interestRate.coerceAtLeast(0.0)) / 100.0
        val quarterlyRate = rateDecimal / 4.0

        val deposits = transactions.filter { !it.deleted && it.txType == TransactionType.DEPOSIT }
        val withdrawals = transactions.filter { !it.deleted && it.txType == TransactionType.WITHDRAWAL }
        val actualDeposited = (deposits.sumOf { it.amount } - withdrawals.sumOf { it.amount }).coerceAtLeast(0.0)

        val paidInstallments = if (monthly > 0.0) {
            val distinctMonths = deposits.mapNotNull { it.installmentMonthKey.takeIf(String::isNotBlank) }.toSet().size
            val byAmount = (actualDeposited / monthly).toInt()
            max(distinctMonths, byAmount).coerceAtMost(max(tenure, byAmount))
        } else {
            deposits.size
        }
        val remaining = (tenure - paidInstallments).coerceAtLeast(0)
        val projectedTotalDeposited = monthly * tenure

        var maturity = 0.0
        if (monthly > 0.0 && tenure > 0) {
            if (quarterlyRate == 0.0) {
                maturity = projectedTotalDeposited
            } else {
                for (monthIdx in 1..tenure) {
                    val monthsRemaining = tenure - monthIdx + 1
                    val quarters = monthsRemaining / 3.0
                    maturity += monthly * (1.0 + quarterlyRate).pow(quarters)
                }
            }
        }
        val expectedProfit = (maturity - projectedTotalDeposited).coerceAtLeast(0.0)

        return DpsProjection(
            monthlyInstallment = monthly,
            tenureMonths = tenure,
            paidInstallments = paidInstallments,
            remainingInstallments = remaining,
            actualDeposited = actualDeposited,
            projectedTotalDeposited = projectedTotalDeposited,
            expectedProfit = expectedProfit,
            maturityReceivable = maturity
        )
    }

    /**
     * Bangladesh FY 2026-27 annual bank excise duty slabs (NBR SRO No. 126-Ain/2026/331-Excise, effective July 1, 2026).
     * Peak balance <= ৳ 4,00,000 is duty-free.
     */
    fun calculateBangladeshExciseDuty(peakBalance: Double): Double {
        return when {
            peakBalance <= 400_000.0 -> 0.0
            peakBalance <= 500_000.0 -> 150.0
            peakBalance <= 1_000_000.0 -> 500.0
            peakBalance <= 5_000_000.0 -> 3_000.0
            peakBalance <= 10_000_000.0 -> 5_000.0
            peakBalance <= 20_000_000.0 -> 10_000.0
            peakBalance <= 50_000_000.0 -> 20_000.0
            else -> 50_000.0
        }
    }

    /**
     * FDR calculation with Source Tax deduction + FY 2026-27 Bangladesh Excise Duty slab deduction.
     */
    fun calculateFdr(account: AccountEntity, includeBdExciseDuty: Boolean = true): FdrProjection {
        val principal = account.principalAmount.coerceAtLeast(0.0)
        val tenureMonths = account.tenureMonths.coerceAtLeast(1)
        val annualRate = account.interestRate.coerceAtLeast(0.0) / 100.0
        val taxRate = account.taxExciseRate.coerceIn(0.0, 100.0) / 100.0

        val grossInterest = if (principal <= 0.0 || annualRate <= 0.0) {
            0.0
        } else if (tenureMonths < 3) {
            principal * annualRate * (tenureMonths / 12.0)
        } else {
            val quarters = tenureMonths / 3.0
            principal * ((1.0 + annualRate / 4.0).pow(quarters) - 1.0)
        }

        val sourceTax = grossInterest * taxRate
        val bdAnnualExcise = calculateBangladeshExciseDuty(principal)
        val yearsCount = ((tenureMonths + 11) / 12).coerceAtLeast(1)
        val bdTotalExcise = if (includeBdExciseDuty) bdAnnualExcise * yearsCount else 0.0
        val totalDeduction = sourceTax + bdTotalExcise
        val netProfit = (grossInterest - totalDeduction).coerceAtLeast(0.0)
        val netMaturity = principal + netProfit

        return FdrProjection(
            principal = principal,
            grossInterest = grossInterest,
            taxAndExciseDeduction = totalDeduction,
            netProfit = netProfit,
            netMaturityReceivable = netMaturity,
            sourceTaxDeduction = sourceTax,
            bdAnnualExciseDuty = bdAnnualExcise,
            bdTotalExciseDuty = bdTotalExcise
        )
    }

    /**
     * Live balance for Savings or Current account from ledger transactions.
     */
    fun calculateLedgerBalance(transactions: List<TransactionEntity>): Double {
        val active = transactions.filter { !it.deleted }
        val deposits = active.filter { it.txType == TransactionType.DEPOSIT }.sumOf { it.amount }
        val withdrawals = active.filter { it.txType == TransactionType.WITHDRAWAL }.sumOf { it.amount }
        return deposits - withdrawals
    }

    fun calculateAccountPrincipalOrBalance(
        account: AccountEntity,
        accountTx: List<TransactionEntity>
    ): Double {
        return when (account.accountType) {
            AccountType.DPS -> calculateDps(account, accountTx).actualDeposited
            AccountType.FDR -> account.principalAmount.coerceAtLeast(0.0)
            AccountType.SAVINGS, AccountType.CURRENT -> calculateLedgerBalance(accountTx)
        }
    }

    fun calculateAccountExpectedProfit(
        account: AccountEntity,
        accountTx: List<TransactionEntity>
    ): Double {
        return when (account.accountType) {
            AccountType.DPS -> calculateDps(account, accountTx).expectedProfit
            AccountType.FDR -> calculateFdr(account).netProfit
            AccountType.SAVINGS, AccountType.CURRENT -> {
                val bal = calculateLedgerBalance(accountTx)
                bal * (account.interestRate.coerceAtLeast(0.0) / 100.0)
            }
        }
    }

    fun calculateFisherRealReturn(
        nominalRatePercent: Double,
        inflationRatePercent: Double,
        nominalNetProfit: Double,
        averageYears: Double
    ): FisherRealReturnResult {
        val nom = nominalRatePercent / 100.0
        val inf = inflationRatePercent / 100.0
        val realRate = (((1.0 + nom) / (1.0 + inf)) - 1.0) * 100.0
        val years = averageYears.coerceAtLeast(1.0)
        val purchasingPowerFactor = (1.0 + inf).pow(years)
        val adjustedProfit = if (purchasingPowerFactor > 0.0) {
            nominalNetProfit / purchasingPowerFactor
        } else {
            nominalNetProfit
        }
        return FisherRealReturnResult(
            averageNominalRatePercent = nominalRatePercent,
            inflationRatePercent = inflationRatePercent,
            fisherRealRatePercent = realRate,
            nominalNetProfit = nominalNetProfit,
            purchasingPowerAdjustedProfit = adjustedProfit
        )
    }

    fun buildPortfolioSummary(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        isBangla: Boolean = false
    ): PortfolioSummary {
        val activeAccounts = accounts.filter { !it.deleted && it.status == AccountStatus.ACTIVE }
        val activeTx = transactions.filter { !it.deleted }
        val txByAccount = activeTx.groupBy { it.accountId }

        var totalSavings = 0.0
        var totalExpectedProfit = 0.0
        var totalDepositedComp = 0.0
        var totalNetProfitComp = 0.0
        var weightedRateSum = 0.0
        var weightedYearsSum = 0.0
        var weightBase = 0.0
        var overdueDpsCount = 0
        var overdueDpsTotalAmount = 0.0
        var maturedFdrCount = 0

        val bankMap = linkedMapOf<String, Double>()
        val typeMap = linkedMapOf<AccountType, Double>()
        val upcomingDps = mutableListOf<UpcomingDpsItem>()
        val upcomingFdr = mutableListOf<UpcomingFdrItem>()

        val currentMonth = BanglaFormatters.monthKey(nowMillis)
        val startOfToday = startOfDayMillis(nowMillis)

        for (account in activeAccounts) {
            val accTx = txByAccount[account.id].orEmpty()
            val principalOrBal = calculateAccountPrincipalOrBalance(account, accTx)
            val profit = calculateAccountExpectedProfit(account, accTx)

            totalSavings += principalOrBal
            totalExpectedProfit += profit

            when (account.accountType) {
                AccountType.DPS -> {
                    val proj = calculateDps(account, accTx)
                    totalDepositedComp += proj.projectedTotalDeposited
                    totalNetProfitComp += proj.expectedProfit
                    val w = proj.projectedTotalDeposited.coerceAtLeast(1.0)
                    weightedRateSum += account.interestRate * w
                    weightedYearsSum += (account.tenureMonths / 12.0).coerceAtLeast(1.0) * w
                    weightBase += w
                }
                AccountType.FDR -> {
                    val proj = calculateFdr(account)
                    totalDepositedComp += proj.principal
                    totalNetProfitComp += proj.netProfit
                    val w = proj.principal.coerceAtLeast(1.0)
                    weightedRateSum += account.interestRate * w
                    weightedYearsSum += (account.tenureMonths / 12.0).coerceAtLeast(1.0) * w
                    weightBase += w
                }
                AccountType.SAVINGS, AccountType.CURRENT -> {
                    totalDepositedComp += principalOrBal
                    totalNetProfitComp += profit
                    val w = principalOrBal.coerceAtLeast(1.0)
                    weightedRateSum += account.interestRate * w
                    weightedYearsSum += 1.0 * w
                    weightBase += w
                }
            }

            val chartSliceVal = principalOrBal.coerceAtLeast(0.0)
            if (chartSliceVal > 0.0) {
                val canonicalBankName = BangladeshBankCatalog.findBank(account.bankName)
                    ?.localizedName(isBangla)
                    ?: account.bankName.trim()
                bankMap[canonicalBankName] = (bankMap[canonicalBankName] ?: 0.0) + chartSliceVal
                typeMap[account.accountType] = (typeMap[account.accountType] ?: 0.0) + chartSliceVal
            }

            if (account.accountType == AccountType.DPS) {
                val isMaturedDps = account.maturityDateMillis > 0L &&
                    startOfDayMillis(account.maturityDateMillis) < startOfToday
                if (!isMaturedDps) {
                    val paidThisMonth = accTx.any {
                        it.txType == TransactionType.DEPOSIT &&
                            (it.installmentMonthKey == currentMonth || BanglaFormatters.monthKey(it.transactionDateMillis) == currentMonth)
                    }
                    val thisMonthDue = thisMonthDpsDueDate(account.installmentDay, nowMillis)
                    val overdueDays = TimeUnit.MILLISECONDS.toDays(startOfDayMillis(thisMonthDue) - startOfToday).toInt()
                    if (!paidThisMonth && overdueDays < 0) {
                        overdueDpsCount += 1
                        overdueDpsTotalAmount += account.monthlyInstallment.coerceAtLeast(0.0)
                        upcomingDps.add(
                            UpcomingDpsItem(
                                account = account,
                                daysUntilDue = overdueDays,
                                dueDateMillis = thisMonthDue,
                                isPaidThisMonth = false
                            )
                        )
                    } else {
                        val dueInfo = nextDpsDueDate(account.installmentDay, nowMillis)
                        val beforeMaturity = account.maturityDateMillis <= 0L ||
                            startOfDayMillis(dueInfo) <= startOfDayMillis(account.maturityDateMillis)
                        val diffDays = TimeUnit.MILLISECONDS.toDays(startOfDayMillis(dueInfo) - startOfToday).toInt()
                        if (beforeMaturity && diffDays in 0..7) {
                            upcomingDps.add(
                                UpcomingDpsItem(
                                    account = account,
                                    daysUntilDue = diffDays,
                                    dueDateMillis = dueInfo,
                                    isPaidThisMonth = paidThisMonth
                                )
                            )
                        }
                    }
                }
            }

            if (account.accountType == AccountType.FDR && account.maturityDateMillis > 0L) {
                val diffDays = TimeUnit.MILLISECONDS.toDays(startOfDayMillis(account.maturityDateMillis) - startOfToday).toInt()
                if (diffDays <= 0) {
                    maturedFdrCount += 1
                }
                if (diffDays <= 30) {
                    upcomingFdr.add(UpcomingFdrItem(account = account, daysUntilMaturity = diffDays))
                }
            }
        }

        val avgRate = if (weightBase > 0.0) weightedRateSum / weightBase else 0.0
        val avgYears = if (weightBase > 0.0) weightedYearsSum / weightBase else 1.0

        return PortfolioSummary(
            totalSavings = totalSavings,
            totalExpectedProfit = totalExpectedProfit,
            totalDepositedForComparison = totalDepositedComp,
            totalNetProfitForComparison = totalNetProfitComp,
            activeAccountCount = activeAccounts.size,
            bankBreakdown = bankMap.toList().sortedByDescending { it.second }.toMap(),
            typeBreakdown = typeMap,
            upcomingDps7Days = upcomingDps.sortedBy { it.daysUntilDue },
            upcomingFdr30Days = upcomingFdr.sortedBy { it.daysUntilMaturity },
            weightedAverageNominalRate = avgRate,
            averageTenureYears = avgYears,
            overdueDpsCount = overdueDpsCount,
            overdueDpsTotalAmount = overdueDpsTotalAmount,
            maturedFdrCount = maturedFdrCount
        )
    }

    fun thisMonthDpsDueDate(installmentDay: Int, nowMillis: Long): Long {
        val safeDay = installmentDay.coerceIn(1, 31)
        val candidate = Calendar.getInstance().apply {
            timeInMillis = startOfDayMillis(nowMillis)
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, safeDay.coerceAtMost(maxDay))
        }
        return candidate.timeInMillis
    }

    fun isDpsOverdueThisMonth(
        account: AccountEntity,
        transactions: List<TransactionEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (account.accountType != AccountType.DPS || account.deleted || account.status == AccountStatus.CLOSED) return false
        val currentMonth = BanglaFormatters.monthKey(nowMillis)
        val paidThisMonth = transactions.any {
            !it.deleted && it.txType == TransactionType.DEPOSIT &&
                (it.installmentMonthKey == currentMonth || BanglaFormatters.monthKey(it.transactionDateMillis) == currentMonth)
        }
        if (paidThisMonth) return false
        val thisMonthDue = thisMonthDpsDueDate(account.installmentDay, nowMillis)
        return thisMonthDue < startOfDayMillis(nowMillis)
    }

    fun nextDpsDueDate(installmentDay: Int, nowMillis: Long): Long {
        val safeDay = installmentDay.coerceIn(1, 31)
        val today = Calendar.getInstance().apply {
            timeInMillis = startOfDayMillis(nowMillis)
        }
        val candidate = Calendar.getInstance().apply {
            timeInMillis = today.timeInMillis
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, safeDay.coerceAtMost(maxDay))
        }
        if (candidate.timeInMillis < today.timeInMillis) {
            candidate.add(Calendar.MONTH, 1)
            val maxDayNext = candidate.getActualMaximum(Calendar.DAY_OF_MONTH)
            candidate.set(Calendar.DAY_OF_MONTH, safeDay.coerceAtMost(maxDayNext))
        }
        return candidate.timeInMillis
    }

    fun startOfDayMillis(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun calculateAutoMaturityDateMillis(startDateMillis: Long, tenureMonths: Int): Long {
        val safeMonths = tenureMonths.coerceAtLeast(1)
        return Calendar.getInstance().apply {
            timeInMillis = startDateMillis
            add(Calendar.MONTH, safeMonths)
        }.timeInMillis
    }

    /**
     * Computes exact calendar months between startDateMillis and maturityDateMillis.
     * Preserves 1:1 round-trip symmetry with calculateAutoMaturityDateMillis (including month-end clamps).
     */
    fun calculateTenureMonthsBetween(startDateMillis: Long, maturityDateMillis: Long): Int {
        if (maturityDateMillis <= 0L) return 0
        val startCal = Calendar.getInstance().apply { timeInMillis = startOfDayMillis(startDateMillis) }
        val matCal = Calendar.getInstance().apply { timeInMillis = startOfDayMillis(maturityDateMillis) }
        if (!matCal.after(startCal)) return 0

        var months = (matCal.get(Calendar.YEAR) - startCal.get(Calendar.YEAR)) * 12 +
            (matCal.get(Calendar.MONTH) - startCal.get(Calendar.MONTH))

        val startDay = startCal.get(Calendar.DAY_OF_MONTH)
        val matDay = matCal.get(Calendar.DAY_OF_MONTH)
        val matMaxDay = matCal.getActualMaximum(Calendar.DAY_OF_MONTH)

        if (matDay < startDay && matDay < matMaxDay) {
            months -= 1
        }
        return months.coerceIn(0, 600)
    }

    fun calculateSavingsGoalProgress(
        currentSavings: Double,
        targetAmount: Double
    ): SavingsGoalProgress? {
        if (targetAmount <= 0.0) return null
        val safeCurrent = currentSavings.coerceAtLeast(0.0)
        val remaining = (targetAmount - safeCurrent).coerceAtLeast(0.0)
        val pct = ((safeCurrent / targetAmount) * 100.0).coerceAtLeast(0.0)
        val fraction = (safeCurrent / targetAmount).toFloat().coerceIn(0f, 1f)
        return SavingsGoalProgress(
            targetAmount = targetAmount,
            currentSavings = safeCurrent,
            remainingAmount = remaining,
            progressFraction = fraction,
            percentComplete = pct
        )
    }

    fun calculateMonthlyCashflow(
        transactions: List<TransactionEntity>,
        monthsBack: Int = 6,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MonthlyCashflowItem> {
        val safeMonths = monthsBack.coerceIn(1, 24)
        val activeTx = transactions.filter { !it.deleted }
        val txByMonth = activeTx.groupBy { BanglaFormatters.monthKey(it.transactionDateMillis) }

        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfDayMillis(nowMillis)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -(safeMonths - 1))
        }

        val items = mutableListOf<MonthlyCashflowItem>()
        repeat(safeMonths) {
            val monthStart = cal.timeInMillis
            val key = BanglaFormatters.monthKey(monthStart)
            val monthTxs = txByMonth[key].orEmpty()
            val deposits = monthTxs.filter { it.txType == TransactionType.DEPOSIT }.sumOf { it.amount }
            val withdrawals = monthTxs.filter { it.txType == TransactionType.WITHDRAWAL }.sumOf { it.amount }
            items.add(
                MonthlyCashflowItem(
                    monthKey = key,
                    monthStartMillis = monthStart,
                    totalDeposits = deposits,
                    totalWithdrawals = withdrawals,
                    netFlow = deposits - withdrawals
                )
            )
            cal.add(Calendar.MONTH, 1)
        }
        return items
    }

    fun calculateFdrReinvestment(
        initialPrincipal: Double,
        tenureMonths: Int,
        annualRatePercent: Double,
        taxExciseRatePercent: Double,
        cyclesCount: Int
    ): FdrReinvestmentProjection {
        val safeInitial = initialPrincipal.coerceAtLeast(0.0)
        val safeCycles = cyclesCount.coerceIn(1, 10)
        var currentPrincipal = safeInitial
        var totalTax = 0.0
        var totalNet = 0.0
        val cycles = mutableListOf<FdrReinvestmentCycle>()

        for (cycle in 1..safeCycles) {
            val syntheticFdr = AccountEntity(
                id = "sim-$cycle",
                bankName = "",
                accountType = AccountType.FDR,
                nickname = "",
                last4Digits = "0000",
                principalAmount = currentPrincipal,
                tenureMonths = tenureMonths.coerceAtLeast(1),
                interestRate = annualRatePercent.coerceAtLeast(0.0),
                taxExciseRate = taxExciseRatePercent.coerceIn(0.0, 100.0)
            )
            val proj = calculateFdr(syntheticFdr)
            totalTax += proj.taxAndExciseDeduction
            totalNet += proj.netProfit
            cycles.add(
                FdrReinvestmentCycle(
                    cycleNumber = cycle,
                    startingPrincipal = currentPrincipal,
                    netProfit = proj.netProfit,
                    endingBalance = proj.netMaturityReceivable
                )
            )
            currentPrincipal = proj.netMaturityReceivable
        }

        return FdrReinvestmentProjection(
            initialPrincipal = safeInitial,
            cycles = cycles,
            totalTaxDeducted = totalTax,
            totalNetProfit = totalNet,
            finalMaturityValue = currentPrincipal
        )
    }

    fun buildUpcomingCalendarEvents(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        horizonDays: Int = 90,
        nowMillis: Long = System.currentTimeMillis()
    ): List<CalendarMilestoneEvent> {
        val activeAccounts = accounts.filter { !it.deleted && it.status == AccountStatus.ACTIVE }
        val txByAccount = transactions.filter { !it.deleted }.groupBy { it.accountId }
        val startToday = startOfDayMillis(nowMillis)
        val currentMonthKey = BanglaFormatters.monthKey(nowMillis)
        val events = mutableListOf<CalendarMilestoneEvent>()

        for (account in activeAccounts) {
            val accTx = txByAccount[account.id].orEmpty()
            when (account.accountType) {
                AccountType.DPS -> {
                    val paidThisMonth = accTx.any {
                        it.txType == TransactionType.DEPOSIT &&
                            (it.installmentMonthKey == currentMonthKey || BanglaFormatters.monthKey(it.transactionDateMillis) == currentMonthKey)
                    }
                    val safeDay = account.installmentDay.coerceIn(1, 31)
                    val baseCal = Calendar.getInstance().apply {
                        timeInMillis = startToday
                        set(Calendar.DAY_OF_MONTH, 1)
                    }
                    val dpsMaturityDay = account.maturityDateMillis.takeIf { it > 0L }?.let { startOfDayMillis(it) }
                    val monthsAhead = (horizonDays / 28).coerceIn(1, 6)
                    for (offset in 0..monthsAhead) {
                        val monthCal = (baseCal.clone() as Calendar).apply {
                            add(Calendar.MONTH, offset)
                            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                            set(Calendar.DAY_OF_MONTH, safeDay.coerceAtMost(maxDay))
                        }
                        val dueMillis = monthCal.timeInMillis
                        if (dpsMaturityDay != null && dueMillis > dpsMaturityDay) {
                            continue
                        }
                        val diffDays = TimeUnit.MILLISECONDS.toDays(dueMillis - startToday).toInt()
                        if (diffDays <= horizonDays) {
                            val isCurrentMonth = offset == 0
                            val completed = isCurrentMonth && paidThisMonth
                            val overdue = isCurrentMonth && !paidThisMonth && diffDays < 0
                            events.add(
                                CalendarMilestoneEvent(
                                    account = account,
                                    eventType = CalendarEventType.DPS_INSTALLMENT,
                                    eventDateMillis = dueMillis,
                                    daysFromToday = diffDays,
                                    amount = account.monthlyInstallment.coerceAtLeast(0.0),
                                    isOverdue = overdue,
                                    isCompleted = completed
                                )
                            )
                        }
                    }
                }
                AccountType.FDR -> {
                    if (account.maturityDateMillis > 0L) {
                        val matDay = startOfDayMillis(account.maturityDateMillis)
                        val diffDays = TimeUnit.MILLISECONDS.toDays(matDay - startToday).toInt()
                        if (diffDays in -30..horizonDays) {
                            val netMaturity = calculateFdr(account).netMaturityReceivable
                            events.add(
                                CalendarMilestoneEvent(
                                    account = account,
                                    eventType = CalendarEventType.FDR_MATURITY,
                                    eventDateMillis = matDay,
                                    daysFromToday = diffDays,
                                    amount = netMaturity,
                                    isOverdue = diffDays < 0,
                                    isCompleted = false
                                )
                            )
                        }
                    }
                }
                else -> Unit
            }
        }

        return events.sortedWith(compareBy<CalendarMilestoneEvent> { it.eventDateMillis }.thenBy { it.account.nickname })
    }

    fun evaluateOfferForComparison(input: OfferComparisonInput): OfferComparisonBreakdown {
        val safeTenure = input.tenureMonths.coerceIn(1, 600)
        val safeRate = input.annualRatePercent.coerceIn(0.0, 100.0)
        val safeTaxPct = input.sourceTaxPercent.coerceIn(0.0, 100.0)
        val safeAmount = input.amount.coerceAtLeast(0.0)
        val yearsCount = ((safeTenure + 11) / 12).coerceAtLeast(1)
        val durationYears = safeTenure / 12.0

        return if (input.accountType == AccountType.DPS) {
            val syntheticDps = AccountEntity(
                id = "cmp-dps",
                bankName = input.label,
                accountType = AccountType.DPS,
                nickname = input.label,
                last4Digits = "0000",
                monthlyInstallment = safeAmount,
                tenureMonths = safeTenure,
                interestRate = safeRate
            )
            val dpsProj = calculateDps(syntheticDps, emptyList())
            val grossProfit = dpsProj.expectedProfit
            val sourceTax = grossProfit * (safeTaxPct / 100.0)
            val bdExcise = if (input.includeBdExciseDuty) {
                calculateBangladeshExciseDuty(dpsProj.projectedTotalDeposited) * yearsCount
            } else {
                0.0
            }
            val netProfit = (grossProfit - sourceTax - bdExcise).coerceAtLeast(0.0)
            val avgInvested = dpsProj.projectedTotalDeposited * (safeTenure + 1.0) / (2.0 * safeTenure)
            val effectiveAnnual = if (avgInvested > 0.0 && durationYears > 0.0) {
                (netProfit / avgInvested / durationYears) * 100.0
            } else {
                0.0
            }
            OfferComparisonBreakdown(
                input = input,
                totalDeposited = dpsProj.projectedTotalDeposited,
                grossProfit = grossProfit,
                sourceTaxDeduction = sourceTax,
                bdExciseDuty = bdExcise,
                netProfit = netProfit,
                maturityReceivable = dpsProj.projectedTotalDeposited + netProfit,
                effectiveAnnualReturnPercent = effectiveAnnual
            )
        } else {
            val syntheticFdr = AccountEntity(
                id = "cmp-fdr",
                bankName = input.label,
                accountType = AccountType.FDR,
                nickname = input.label,
                last4Digits = "0000",
                principalAmount = safeAmount,
                tenureMonths = safeTenure,
                interestRate = safeRate,
                taxExciseRate = safeTaxPct
            )
            val fdrProj = calculateFdr(syntheticFdr, includeBdExciseDuty = input.includeBdExciseDuty)
            val effectiveAnnual = if (safeAmount > 0.0 && durationYears > 0.0) {
                (fdrProj.netProfit / safeAmount / durationYears) * 100.0
            } else {
                0.0
            }
            OfferComparisonBreakdown(
                input = input,
                totalDeposited = fdrProj.principal,
                grossProfit = fdrProj.grossInterest,
                sourceTaxDeduction = fdrProj.sourceTaxDeduction,
                bdExciseDuty = fdrProj.bdTotalExciseDuty,
                netProfit = fdrProj.netProfit,
                maturityReceivable = fdrProj.netMaturityReceivable,
                effectiveAnnualReturnPercent = effectiveAnnual
            )
        }
    }

    fun compareBankOffers(
        offerA: OfferComparisonInput,
        offerB: OfferComparisonInput
    ): BankOfferComparisonResult {
        val resA = evaluateOfferForComparison(offerA)
        val resB = evaluateOfferForComparison(offerB)
        val diff = resA.netProfit - resB.netProfit
        val winner = when {
            abs(diff) < 1.0 -> 0
            diff > 0.0 -> 1
            else -> 2
        }
        return BankOfferComparisonResult(
            offerA = resA,
            offerB = resB,
            profitDifference = abs(diff),
            winnerIndex = winner
        )
    }
}
