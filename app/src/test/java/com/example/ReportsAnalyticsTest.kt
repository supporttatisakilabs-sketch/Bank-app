package com.example

import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.util.FinancialCalculator
import com.example.util.ReportsAnalytics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ReportsAnalyticsTest {

    @Test
    fun holderFilterAndTimeWindowSynchronizeAllReportMetrics() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.JUNE, 15, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val selfFdr = AccountEntity(
            id = "self-fdr",
            bankName = "BRAC Bank PLC",
            accountType = AccountType.FDR,
            nickname = "Self FDR",
            last4Digits = "1111",
            accountHolder = AccountHolder.SELF,
            nomineeName = "Spouse",
            principalAmount = 1_000_000.0,
            tenureMonths = 12,
            interestRate = 9.0,
            taxExciseRate = 10.0,
            maturityDateMillis = now + 20 * 86_400_000L
        )
        val spouseDps = AccountEntity(
            id = "spouse-dps",
            bankName = "City Bank PLC",
            accountType = AccountType.DPS,
            nickname = "Spouse DPS",
            last4Digits = "2222",
            accountHolder = AccountHolder.SPOUSE,
            nomineeName = "",
            monthlyInstallment = 10_000.0,
            tenureMonths = 24,
            installmentDay = 20,
            interestRate = 8.5,
            taxExciseRate = 10.0
        )

        val txs = listOf(
            TransactionEntity(
                id = "tx-self",
                accountId = "self-fdr",
                txType = TransactionType.DEPOSIT,
                amount = 100_000.0,
                transactionDateMillis = now
            ),
            TransactionEntity(
                id = "tx-spouse",
                accountId = "spouse-dps",
                txType = TransactionType.DEPOSIT,
                amount = 30_000.0,
                transactionDateMillis = now
            )
        )

        val allBundle = ReportsAnalytics.buildFilteredReport(
            accounts = listOf(selfFdr, spouseDps),
            transactions = txs,
            selectedHolder = null,
            cashflowMonths = 3,
            nowMillis = now,
            isBangla = false
        )
        assertEquals(2, allBundle.filteredAccounts.size)
        assertEquals(3, allBundle.cashflow.size)
        assertEquals(130_000.0, allBundle.totalCashflowDeposits, 0.01)
        assertEquals(1, allBundle.taxAndRisk.nomineeMissingAccounts.size)
        assertEquals("spouse-dps", allBundle.taxAndRisk.nomineeMissingAccounts.first().id)

        val spouseOnly = ReportsAnalytics.buildFilteredReport(
            accounts = listOf(selfFdr, spouseDps),
            transactions = txs,
            selectedHolder = AccountHolder.SPOUSE,
            cashflowMonths = 12,
            nowMillis = now,
            isBangla = false
        )
        assertEquals(1, spouseOnly.filteredAccounts.size)
        assertEquals("spouse-dps", spouseOnly.filteredAccounts.first().id)
        assertEquals(12, spouseOnly.cashflow.size)
        assertEquals(30_000.0, spouseOnly.totalCashflowDeposits, 0.01)
        assertEquals(30_000.0, spouseOnly.summary.totalSavings, 0.01)
        assertTrue(spouseOnly.calendarEvents.all { it.account.accountHolder == AccountHolder.SPOUSE })
        assertEquals(0, spouseOnly.taxAndRisk.nomineeCompletedCount)
        assertEquals(100.0, spouseOnly.taxAndRisk.topBankSharePercent, 0.01)
        assertTrue(spouseOnly.taxAndRisk.isHighBankConcentration)
    }

    @Test
    fun taxAndRiskDetectsFy2026ExciseDutyAndDiversification() {
        val fdr = AccountEntity(
            id = "fdr1",
            bankName = "Dutch-Bangla Bank PLC",
            accountType = AccountType.FDR,
            nickname = "DBBL FDR",
            last4Digits = "3333",
            nomineeName = "Child",
            principalAmount = 800_000.0, // FY26-27 excise slab: 500
            tenureMonths = 24,
            interestRate = 9.0,
            taxExciseRate = 10.0
        )
        val savings = AccountEntity(
            id = "sav1",
            bankName = "Sonali Bank PLC",
            accountType = AccountType.SAVINGS,
            nickname = "Salary",
            last4Digits = "4444",
            nomineeName = "Spouse",
            interestRate = 4.0,
            taxExciseRate = 10.0
        )
        val txs = listOf(
            TransactionEntity(
                id = "t1",
                accountId = "sav1",
                txType = TransactionType.DEPOSIT,
                amount = 450_000.0, // FY26-27 excise slab: 150
                transactionDateMillis = 1000L
            )
        )

        val bundle = ReportsAnalytics.buildFilteredReport(
            accounts = listOf(fdr, savings),
            transactions = txs
        )

        assertEquals(650.0, bundle.taxAndRisk.estimatedAnnualBdExciseDuty, 0.01)
        assertEquals(1000.0, bundle.taxAndRisk.totalProjectedFdrExciseDuty, 0.01)
        assertEquals(2, bundle.taxAndRisk.nomineeCompletedCount)
        assertEquals(100.0, bundle.taxAndRisk.nomineeCompletionPercent, 0.01)
        assertTrue(bundle.taxAndRisk.estimatedAnnualSourceTax > 0.0)
        assertTrue(bundle.taxAndRisk.topBankSharePercent > 50.0)
        assertTrue(bundle.taxAndRisk.isHighBankConcentration)
    }

    @Test
    fun emptyPortfolioTaxAndRiskHasSafeZeroDefaults() {
        val empty = ReportsAnalytics.buildFilteredReport(
            accounts = emptyList(),
            transactions = emptyList(),
            cashflowMonths = 6
        )
        assertEquals(0.0, empty.taxAndRisk.estimatedTotalAnnualDeduction, 0.001)
        assertEquals(0.0, empty.taxAndRisk.topBankSharePercent, 0.001)
        assertFalse(empty.taxAndRisk.isHighBankConcentration)
        assertEquals(100.0, empty.taxAndRisk.nomineeCompletionPercent, 0.001)
        assertFalse(empty.taxAndRisk.estimatedTotalAnnualDeduction.isNaN())
    }

    @Test
    fun accountPrefillMapsFdrDpsAndSavingsCleanly() {
        val dps = AccountEntity(
            id = "dps-pre",
            bankName = "Islami Bank Bangladesh PLC",
            accountType = AccountType.DPS,
            nickname = "Hajj DPS",
            last4Digits = "9900",
            monthlyInstallment = 5000.0,
            tenureMonths = 60,
            interestRate = 8.75,
            taxExciseRate = 10.0
        )
        val fdr = AccountEntity(
            id = "fdr-pre",
            bankName = "BRAC Bank PLC",
            accountType = AccountType.FDR,
            nickname = "Reserve FDR",
            last4Digits = "7788",
            principalAmount = 500_000.0,
            tenureMonths = 12,
            interestRate = 9.5,
            taxExciseRate = 15.0
        )

        val dpsPrefill = ReportsAnalytics.buildCalculatorPrefill(dps, emptyList())
        assertEquals(AccountType.DPS, dpsPrefill.accountType)
        assertEquals("5000", dpsPrefill.amountInput)
        assertEquals("60", dpsPrefill.tenureInput)
        assertEquals("8.75", dpsPrefill.rateInput)
        assertEquals("10.0", dpsPrefill.taxInput)

        val fdrPrefill = ReportsAnalytics.buildCalculatorPrefill(fdr, emptyList())
        assertEquals(AccountType.FDR, fdrPrefill.accountType)
        assertEquals("500000", fdrPrefill.amountInput)
        assertEquals("12", fdrPrefill.tenureInput)
        assertEquals("9.5", fdrPrefill.rateInput)
        assertEquals("15.0", fdrPrefill.taxInput)
    }

    @Test
    fun zeroBalanceAndBangladeshExciseBoundaryStayAccurate() {
        assertEquals(0.0, FinancialCalculator.calculateBangladeshExciseDuty(0.0), 0.01)
        assertEquals(0.0, FinancialCalculator.calculateBangladeshExciseDuty(400_000.0), 0.01)
        assertEquals(150.0, FinancialCalculator.calculateBangladeshExciseDuty(400_001.0), 0.01)
    }
}
