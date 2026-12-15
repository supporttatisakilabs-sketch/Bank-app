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
}
