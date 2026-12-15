package com.example.util

import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import java.util.Calendar
import java.util.concurrent.TimeUnit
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
    val netMaturityReceivable: Double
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
    val averageTenureYears: Double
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
     * FDR calculation with editable Source Tax & Excise Duty deduction (default 10%).
     */
    fun calculateFdr(account: AccountEntity): FdrProjection {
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

        val taxDeduction = grossInterest * taxRate
        val netProfit = (grossInterest - taxDeduction).coerceAtLeast(0.0)
        val netMaturity = principal + netProfit

        return FdrProjection(
            principal = principal,
            grossInterest = grossInterest,
            taxAndExciseDeduction = taxDeduction,
            netProfit = netProfit,
            netMaturityReceivable = netMaturity
        )
    }

    /**
     * Live balance for Savings or Current account from ledger transactions.
     */
    fun calculateLedgerBalance(transactions: List<TransactionEntity>): Double {
        val active = transactions.filter { !it.deleted }
        val deposits = active.filter { it.txType == TransactionType.DEPOSIT }.sumOf { it.amount }
        val withdrawals = active.filter { it.txType == TransactionType.WITHDRAWAL }.sumOf { it.amount }
        return (deposits - withdrawals).coerceAtLeast(0.0)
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
        nowMillis: Long = System.currentTimeMillis()
    ): PortfolioSummary {
        val activeAccounts = accounts.filter { !it.deleted }
        val activeTx = transactions.filter { !it.deleted }
        val txByAccount = activeTx.groupBy { it.accountId }

        var totalSavings = 0.0
        var totalExpectedProfit = 0.0
        var totalDepositedComp = 0.0
        var totalNetProfitComp = 0.0
        var weightedRateSum = 0.0
        var weightedYearsSum = 0.0
        var weightBase = 0.0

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

            bankMap[account.bankName] = (bankMap[account.bankName] ?: 0.0) + principalOrBal
            typeMap[account.accountType] = (typeMap[account.accountType] ?: 0.0) + principalOrBal

            if (account.accountType == AccountType.DPS) {
                val dueInfo = nextDpsDueDate(account.installmentDay, nowMillis)
                val diffDays = TimeUnit.MILLISECONDS.toDays(startOfDayMillis(dueInfo) - startOfToday).toInt()
                val paidThisMonth = accTx.any {
                    it.txType == TransactionType.DEPOSIT &&
                        (it.installmentMonthKey == currentMonth || BanglaFormatters.monthKey(it.transactionDateMillis) == currentMonth)
                }
                if (diffDays in 0..7) {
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

            if (account.accountType == AccountType.FDR && account.maturityDateMillis > 0L) {
                val diffDays = TimeUnit.MILLISECONDS.toDays(startOfDayMillis(account.maturityDateMillis) - startOfToday).toInt()
                if (diffDays in 0..30) {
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
            averageTenureYears = avgYears
        )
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
}
