package com.example

import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.util.BanglaFormatters
import com.example.util.BankSmsParser
import com.example.util.FinancialCalculator
import com.example.util.SecurityUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialAndParserTest {

    @Test
    fun bangladeshiCommaAndBengaliDigitsFormatCorrectly() {
        val bn = BanglaFormatters.formatTaka(1250000.0, isBangla = true)
        assertEquals("৳ ১২,৫০,০০০", bn)

        val en = BanglaFormatters.formatTaka(1250000.0, isBangla = false)
        assertEquals("৳ 12,50,000", en)
    }

    @Test
    fun fdrCalculationAppliesTaxAndExciseDeduction() {
        val fdr = AccountEntity(
            id = "fdr1",
            bankName = "DBBL",
            accountType = AccountType.FDR,
            nickname = "Test FDR",
            last4Digits = "7390",
            principalAmount = 100000.0,
            interestRate = 8.0,
            tenureMonths = 12,
            taxExciseRate = 10.0
        )
        val proj = FinancialCalculator.calculateFdr(fdr)
        assertTrue(proj.grossInterest > 8000.0)
        assertEquals(proj.grossInterest * 0.10, proj.taxAndExciseDeduction, 0.01)
        assertEquals(proj.principal + proj.netProfit, proj.netMaturityReceivable, 0.01)
    }

    @Test
    fun dpsQuarterlyCompoundingExceedsPrincipal() {
        val dps = AccountEntity(
            id = "dps1",
            bankName = "BRAC Bank",
            accountType = AccountType.DPS,
            nickname = "Future DPS",
            last4Digits = "4821",
            monthlyInstallment = 10000.0,
            tenureMonths = 60,
            interestRate = 8.5
        )
        val proj = FinancialCalculator.calculateDps(dps, emptyList())
        assertEquals(600000.0, proj.projectedTotalDeposited, 0.01)
        assertTrue(proj.expectedProfit > 100000.0)
        assertEquals(proj.projectedTotalDeposited + proj.expectedProfit, proj.maturityReceivable, 0.01)
    }

    @Test
    fun smsParserExtractsAmountTypeAndMatchesLast4() {
        val brac = AccountEntity(
            id = "acc1",
            bankName = "BRAC Bank",
            accountType = AccountType.DPS,
            nickname = "Future DPS",
            last4Digits = "4821"
        )
        val draft = BankSmsParser.parse(
            "Your A/C *4821 has been credited with BDT 10,000.00 on 15-Dec-26.",
            listOf(brac)
        )
        assertEquals(10000.0, draft.amount ?: 0.0, 0.01)
        assertEquals(TransactionType.DEPOSIT, draft.transactionType)
        assertEquals("4821", draft.last4Digits)
        assertNotNull(draft.matchedAccount)

        val debitDraft = BankSmsParser.parse(
            "Tk 3,500 withdrawn from A/C XX1904 at ATM.",
            listOf(brac)
        )
        assertEquals(3500.0, debitDraft.amount ?: 0.0, 0.01)
        assertEquals(TransactionType.WITHDRAWAL, debitDraft.transactionType)
        assertEquals("1904", debitDraft.last4Digits)
    }

    @Test
    fun saltedPinHashingVerifiesCorrectly() {
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPin("2580", salt)
        assertTrue(SecurityUtils.verifyPin("2580", hash, salt))
        assertFalse(SecurityUtils.verifyPin("1234", hash, salt))
    }

    @Test
    fun fisherRealReturnReducesProfitUnderInflation() {
        val res = FinancialCalculator.calculateFisherRealReturn(
            nominalRatePercent = 9.0,
            inflationRatePercent = 8.0,
            nominalNetProfit = 100000.0,
            averageYears = 2.0
        )
        assertTrue(res.fisherRealRatePercent < 1.5)
        assertTrue(res.purchasingPowerAdjustedProfit < 100000.0)
    }

    @Test
    fun ledgerBalanceAllowsNegativeOverdrawnAmount() {
        val txs = listOf(
            TransactionEntity(
                id = "t1",
                accountId = "sav1",
                txType = TransactionType.DEPOSIT,
                amount = 2000.0,
                transactionDateMillis = 1000L
            ),
            TransactionEntity(
                id = "t2",
                accountId = "sav1",
                txType = TransactionType.WITHDRAWAL,
                amount = 5500.0,
                transactionDateMillis = 2000L
            )
        )
        assertEquals(-3500.0, FinancialCalculator.calculateLedgerBalance(txs), 0.01)
    }

    @Test
    fun overdueDpsAndMaturedFdrAppearInSummary() {
        val cal = java.util.Calendar.getInstance()
        val todayDay = cal.get(java.util.Calendar.DAY_OF_MONTH)
        val pastDay = if (todayDay > 2) todayDay - 2 else 1

        val dps = AccountEntity(
            id = "dps_overdue",
            bankName = "City Bank",
            accountType = AccountType.DPS,
            nickname = "Overdue DPS",
            last4Digits = "9012",
            monthlyInstallment = 5000.0,
            tenureMonths = 60,
            installmentDay = pastDay
        )
        val fdr = AccountEntity(
            id = "fdr_matured",
            bankName = "DBBL",
            accountType = AccountType.FDR,
            nickname = "Matured FDR",
            last4Digits = "7390",
            principalAmount = 100000.0,
            maturityDateMillis = System.currentTimeMillis() - 86_400_000L * 3
        )

        val summary = FinancialCalculator.buildPortfolioSummary(listOf(dps, fdr), emptyList())
        if (todayDay > 2) {
            assertTrue(summary.upcomingDps7Days.any { it.account.id == "dps_overdue" && it.daysUntilDue < 0 })
        }
        assertTrue(summary.upcomingFdr30Days.any { it.account.id == "fdr_matured" && it.daysUntilMaturity < 0 })
    }

    @Test
    fun smsParserHandlesBengaliTextAndColonBdtFormat() {
        val acc = AccountEntity(
            id = "acc_bn",
            bankName = "Islami Bank",
            accountType = AccountType.SAVINGS,
            nickname = "Savings",
            last4Digits = "4821"
        )
        val bnDraft = BankSmsParser.parse(
            "আপনার হিসাব *4821 এ ৫,০০০ টাকা জমা হয়েছে।",
            listOf(acc)
        )
        assertEquals(5000.0, bnDraft.amount ?: 0.0, 0.01)
        assertEquals(TransactionType.DEPOSIT, bnDraft.transactionType)
        assertEquals("4821", bnDraft.last4Digits)
        assertNotNull(bnDraft.matchedAccount)

        val colonDraft = BankSmsParser.parse(
            "BDT: 12,500 debited from account 4821",
            listOf(acc)
        )
        assertEquals(12500.0, colonDraft.amount ?: 0.0, 0.01)
        assertEquals(TransactionType.WITHDRAWAL, colonDraft.transactionType)
    }

    @Test
    fun fullAccountNumberSanitizesMasksAndMatchesSmsLast4() {
        assertEquals("0101-1210004821", BanglaFormatters.sanitizeAccountNumber("০১০১-১২১০০০৪৮২১"))
        assertEquals("4821", BanglaFormatters.maskedLast4("0101-1210004821"))
        assertEquals("7390", BanglaFormatters.maskedLast4("7390"))

        val fullAcc = AccountEntity(
            id = "full_1",
            bankName = "Dutch-Bangla Bank PLC",
            accountType = AccountType.SAVINGS,
            nickname = "Salary Account",
            last4Digits = "1051010004821"
        )
        val draft = BankSmsParser.parse(
            "Your A/C *4821 credited by BDT 25,000.",
            listOf(fullAcc)
        )
        assertEquals(25000.0, draft.amount ?: 0.0, 0.01)
        assertEquals("full_1", draft.matchedAccount?.id)

        val unmaskedFullDraft = BankSmsParser.parse(
            "A/C 1051-010004821 has been debited Tk 4,250.00.",
            listOf(fullAcc)
        )
        assertEquals(4250.0, unmaskedFullDraft.amount ?: 0.0, 0.01)
        assertEquals(TransactionType.WITHDRAWAL, unmaskedFullDraft.transactionType)
        assertEquals("4821", unmaskedFullDraft.last4Digits)
        assertEquals("full_1", unmaskedFullDraft.matchedAccount?.id)
    }

    @Test
    fun negativeTakaPlacesMinusSignBeforeCurrencySymbol() {
        assertEquals("-৳ 3,500", BanglaFormatters.formatTaka(-3500.0, isBangla = false))
        assertEquals("-৳ ৩,৫০০", BanglaFormatters.formatTaka(-3500.0, isBangla = true))
        assertEquals("৳ 0", BanglaFormatters.formatTaka(-0.1, isBangla = false))
    }
}

