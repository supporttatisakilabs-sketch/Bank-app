package com.example.util

import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity

data class PortfolioTaxAndRiskReport(
    val estimatedAnnualSourceTax: Double,
    val estimatedAnnualBdExciseDuty: Double,
    val estimatedTotalAnnualDeduction: Double,
    val totalProjectedSourceTax: Double,
    val totalProjectedFdrExciseDuty: Double,
    val topBankName: String?,
    val topBankSharePercent: Double,
    val isHighBankConcentration: Boolean,
    val totalActiveAccounts: Int,
    val nomineeCompletedCount: Int,
    val nomineeMissingAccounts: List<AccountEntity>,
    val nomineeCompletionPercent: Double
)

data class FilteredReportsBundle(
    val selectedHolder: AccountHolder?,
    val cashflowMonths: Int,
    val filteredAccounts: List<AccountEntity>,
    val filteredTransactions: List<TransactionEntity>,
    val summary: PortfolioSummary,
    val cashflow: List<MonthlyCashflowItem>,
    val totalCashflowDeposits: Double,
    val totalCashflowWithdrawals: Double,
    val totalCashflowNet: Double,
    val calendarEvents: List<CalendarMilestoneEvent>,
    val taxAndRisk: PortfolioTaxAndRiskReport
)

data class CalculatorAccountPrefill(
    val accountId: String,
    val displayTitle: String,
    val accountType: AccountType,
    val amountInput: String,
    val tenureInput: String,
    val rateInput: String,
    val taxInput: String
)

object ReportsAnalytics {

    fun buildFilteredReport(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        selectedHolder: AccountHolder? = null,
        cashflowMonths: Int = 6,
        nowMillis: Long = System.currentTimeMillis(),
        isBangla: Boolean = false
    ): FilteredReportsBundle {
        val safeMonths = cashflowMonths.coerceIn(1, 24)
        val activeAccounts = accounts.filter { !it.deleted }
        val filteredAccounts = if (selectedHolder == null) {
            activeAccounts
        } else {
            activeAccounts.filter { it.accountHolder == selectedHolder }
        }
        val allowedAccountIds = filteredAccounts.mapTo(HashSet()) { it.id }
        val filteredTransactions = transactions.filter { !it.deleted && it.accountId in allowedAccountIds }

        val summary = FinancialCalculator.buildPortfolioSummary(
            accounts = filteredAccounts,
            transactions = filteredTransactions,
            nowMillis = nowMillis,
            isBangla = isBangla
        )
        val cashflow = FinancialCalculator.calculateMonthlyCashflow(
            transactions = filteredTransactions,
            monthsBack = safeMonths,
            nowMillis = nowMillis
        )
        val totalDep = cashflow.sumOf { it.totalDeposits }
        val totalWd = cashflow.sumOf { it.totalWithdrawals }
        val calendarEvents = FinancialCalculator.buildUpcomingCalendarEvents(
            accounts = filteredAccounts,
            transactions = filteredTransactions,
            horizonDays = 90,
            nowMillis = nowMillis
        )
        val taxAndRisk = buildTaxAndRiskReport(
            activeAccounts = filteredAccounts,
            activeTransactions = filteredTransactions,
            summary = summary
        )

        return FilteredReportsBundle(
            selectedHolder = selectedHolder,
            cashflowMonths = safeMonths,
            filteredAccounts = filteredAccounts,
            filteredTransactions = filteredTransactions,
            summary = summary,
            cashflow = cashflow,
            totalCashflowDeposits = totalDep,
            totalCashflowWithdrawals = totalWd,
            totalCashflowNet = totalDep - totalWd,
            calendarEvents = calendarEvents,
            taxAndRisk = taxAndRisk
        )
    }

    fun buildTaxAndRiskReport(
        activeAccounts: List<AccountEntity>,
        activeTransactions: List<TransactionEntity>,
        summary: PortfolioSummary
    ): PortfolioTaxAndRiskReport {
        val cleanAccounts = activeAccounts.filter { !it.deleted }
        val txByAccount = activeTransactions.filter { !it.deleted }.groupBy { it.accountId }

        var annualSourceTax = 0.0
        var annualBdExcise = 0.0
        var projectedSourceTax = 0.0
        var projectedFdrExcise = 0.0

        for (acc in cleanAccounts) {
            val accTx = txByAccount[acc.id].orEmpty()
            val taxRate = acc.taxExciseRate.coerceIn(0.0, 100.0) / 100.0
            when (acc.accountType) {
                AccountType.FDR -> {
                    val fdr = FinancialCalculator.calculateFdr(acc, includeBdExciseDuty = true)
                    val durationYears = (acc.tenureMonths.coerceAtLeast(1) / 12.0).coerceAtLeast(1.0 / 12.0)
                    annualSourceTax += fdr.sourceTaxDeduction / durationYears
                    annualBdExcise += fdr.bdAnnualExciseDuty
                    projectedSourceTax += fdr.sourceTaxDeduction
                    projectedFdrExcise += fdr.bdTotalExciseDuty
                }
                AccountType.DPS -> {
                    val dps = FinancialCalculator.calculateDps(acc, accTx)
                    val durationYears = (acc.tenureMonths.coerceAtLeast(1) / 12.0).coerceAtLeast(1.0 / 12.0)
                    val dpsSourceTax = dps.expectedProfit * taxRate
                    annualSourceTax += dpsSourceTax / durationYears
                    annualBdExcise += FinancialCalculator.calculateBangladeshExciseDuty(dps.actualDeposited)
                    projectedSourceTax += dpsSourceTax
                }
                AccountType.SAVINGS, AccountType.CURRENT -> {
                    val bal = FinancialCalculator.calculateLedgerBalance(accTx).coerceAtLeast(0.0)
                    val annualProfit = bal * (acc.interestRate.coerceAtLeast(0.0) / 100.0)
                    val sourceTax = annualProfit * taxRate
                    annualSourceTax += sourceTax
                    annualBdExcise += FinancialCalculator.calculateBangladeshExciseDuty(bal)
                    projectedSourceTax += sourceTax
                }
            }
        }

        val totalBankSlices = summary.bankBreakdown.values.sum()
        val topBankEntry = summary.bankBreakdown.entries.maxByOrNull { it.value }
        val topSharePct = if (totalBankSlices > 0.0 && topBankEntry != null) {
            ((topBankEntry.value / totalBankSlices) * 100.0).coerceIn(0.0, 100.0)
        } else {
            0.0
        }

        val missingNominees = cleanAccounts.filter { it.nomineeName.isBlank() }
        val totalCount = cleanAccounts.size
        val completedCount = (totalCount - missingNominees.size).coerceAtLeast(0)
        val completionPct = if (totalCount > 0) {
            (completedCount.toDouble() / totalCount.toDouble()) * 100.0
        } else {
            100.0
        }

        return PortfolioTaxAndRiskReport(
            estimatedAnnualSourceTax = annualSourceTax,
            estimatedAnnualBdExciseDuty = annualBdExcise,
            estimatedTotalAnnualDeduction = annualSourceTax + annualBdExcise,
            totalProjectedSourceTax = projectedSourceTax,
            totalProjectedFdrExciseDuty = projectedFdrExcise,
            topBankName = topBankEntry?.key,
            topBankSharePercent = topSharePct,
            isHighBankConcentration = topSharePct > 50.0 && totalBankSlices > 0.0,
            totalActiveAccounts = totalCount,
            nomineeCompletedCount = completedCount,
            nomineeMissingAccounts = missingNominees,
            nomineeCompletionPercent = completionPct
        )
    }

    fun buildCalculatorPrefill(
        account: AccountEntity,
        transactions: List<TransactionEntity>
    ): CalculatorAccountPrefill {
        val accTx = transactions.filter { !it.deleted && it.accountId == account.id }
        val targetType = if (account.accountType == AccountType.DPS) AccountType.DPS else AccountType.FDR
        val rawAmount = when (account.accountType) {
            AccountType.DPS -> account.monthlyInstallment.takeIf { it > 0.0 }
                ?: FinancialCalculator.calculateDps(account, accTx).actualDeposited
            AccountType.FDR -> account.principalAmount.takeIf { it > 0.0 } ?: 100_000.0
            AccountType.SAVINGS, AccountType.CURRENT ->
                FinancialCalculator.calculateLedgerBalance(accTx).takeIf { it > 0.0 } ?: 100_000.0
        }.coerceAtLeast(0.0)

        val formattedAmount = if (rawAmount % 1.0 == 0.0) {
            rawAmount.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", rawAmount)
        }

        val tenure = account.tenureMonths.takeIf { it > 0 } ?: 12
        val rate = account.interestRate.takeIf { it > 0.0 } ?: 9.0
        val tax = account.taxExciseRate.coerceIn(0.0, 100.0)

        return CalculatorAccountPrefill(
            accountId = account.id,
            displayTitle = "${account.bankName} — ${account.nickname}".trim(' ', '—'),
            accountType = targetType,
            amountInput = formattedAmount,
            tenureInput = tenure.toString(),
            rateInput = formatCleanDecimal(rate),
            taxInput = formatCleanDecimal(tax)
        )
    }

    private fun formatCleanDecimal(value: Double): String {
        return if (value % 1.0 == 0.0) {
            String.format(java.util.Locale.US, "%.1f", value)
        } else {
            String.format(java.util.Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }
}
