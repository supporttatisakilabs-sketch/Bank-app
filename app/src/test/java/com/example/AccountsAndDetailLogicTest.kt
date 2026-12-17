package com.example

import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.util.AccountMetricsAndStatement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AccountsAndDetailLogicTest {

    @Test
    fun maturityTimelineHandlesUnsetSameDayActiveAndMaturedSafely() {
        val start = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 1, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val mid = Calendar.getInstance().apply {
            set(2026, Calendar.JULY, 2, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 1, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val unset = AccountMetricsAndStatement.computeMaturityTimeline(start, 0L, mid)
        assertFalse(unset.hasMaturityDate)
        assertEquals(0f, unset.elapsedProgress, 0.001f)

        val sameDay = AccountMetricsAndStatement.computeMaturityTimeline(start, start, start)
        assertTrue(sameDay.hasMaturityDate)
        assertTrue(sameDay.isMatured)
        assertEquals(1f, sameDay.elapsedProgress, 0.001f)

        val activeMid = AccountMetricsAndStatement.computeMaturityTimeline(start, end, mid)
        assertTrue(activeMid.hasMaturityDate)
        assertFalse(activeMid.isMatured)
        assertTrue(activeMid.daysRemaining in 180..186)
        assertTrue(activeMid.elapsedProgress in 0.45f..0.55f)

        val overdue = AccountMetricsAndStatement.computeMaturityTimeline(start, mid, end)
        assertTrue(overdue.isMatured)
        assertTrue(overdue.daysRemaining < 0)
        assertEquals(1f, overdue.elapsedProgress, 0.001f)
    }

    @Test
    fun filteredAccountsSummaryAndAttentionDetectionWorkAccurately() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.JUNE, 20, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val maturedDate = Calendar.getInstance().apply {
            set(2026, Calendar.JUNE, 10, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val dpsOverdue = AccountEntity(
            id = "dps_overdue",
            bankName = "BRAC Bank PLC",
            accountType = AccountType.DPS,
            nickname = "Education DPS",
            last4Digits = "4821",
            monthlyInstallment = 5000.0,
            installmentDay = 5
        )
        val fdrMatured = AccountEntity(
            id = "fdr_matured",
            bankName = "DBBL",
            accountType = AccountType.FDR,
            nickname = "Matured FDR",
            last4Digits = "1122",
            principalAmount = 200_000.0,
            tenureMonths = 12,
            interestRate = 9.0,
            maturityDateMillis = maturedDate
        )
        val healthySavings = AccountEntity(
            id = "sav_ok",
            bankName = "City Bank PLC",
            accountType = AccountType.SAVINGS,
            nickname = "Daily Savings",
            last4Digits = "9900"
        )

        val txMap = mapOf(
            "dps_overdue" to emptyList(),
            "fdr_matured" to emptyList(),
            "sav_ok" to listOf(
                TransactionEntity(
                    id = "tx1",
                    accountId = "sav_ok",
                    txType = TransactionType.DEPOSIT,
                    amount = 50_000.0,
                    transactionDateMillis = now
                )
            )
        )

        assertTrue(AccountMetricsAndStatement.needsAccountAttention(dpsOverdue, emptyList(), now))
        assertTrue(AccountMetricsAndStatement.needsAccountAttention(fdrMatured, emptyList(), now))
        assertFalse(AccountMetricsAndStatement.needsAccountAttention(healthySavings, txMap["sav_ok"].orEmpty(), now))

        val summary = AccountMetricsAndStatement.computeFilteredAccountsSummary(
            accounts = listOf(dpsOverdue, fdrMatured, healthySavings),
            txByAccount = txMap,
            nowMillis = now
        )
        assertEquals(3, summary.count)
        assertEquals(250_000.0, summary.totalBalance, 0.01)
        assertEquals(2, summary.attentionCount)
    }

    @Test
    fun accountStatementBuilderFormatsBanglaEnglishAndRespectsPrivacyMask() {
        val fdr = AccountEntity(
            id = "fdr1",
            bankName = "BRAC Bank PLC",
            branch = "Gulshan Branch",
            accountType = AccountType.FDR,
            nickname = "Emergency FDR",
            last4Digits = "1051010004821",
            accountHolder = AccountHolder.SELF,
            nomineeName = "Rahim",
            interestRate = 9.25,
            principalAmount = 500_000.0,
            tenureMonths = 12,
            taxExciseRate = 10.0
        )

        val plainEn = AccountMetricsAndStatement.buildAccountStatementText(
            account = fdr,
            transactions = emptyList(),
            isBangla = false,
            maskBalances = false
        )
        assertTrue(plainEn.contains("BRAC Bank PLC (Gulshan Branch)"))
        assertTrue(plainEn.contains("•••• 4821"))
        assertTrue(plainEn.contains("060261726"))
        assertTrue(plainEn.contains("৳ 5,00,000"))

        val maskedBn = AccountMetricsAndStatement.buildAccountStatementText(
            account = fdr,
            transactions = emptyList(),
            isBangla = true,
            maskBalances = true
        )
        assertTrue(maskedBn.contains("অ্যাকাউন্ট বিবরণী"))
        assertTrue(maskedBn.contains("৳ ••••••"))
        assertFalse(maskedBn.contains("5,00,000"))
        assertFalse(maskedBn.contains("৫,০০,০০০"))
    }
}
