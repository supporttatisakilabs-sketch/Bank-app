package com.example

import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountStatus
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.util.AccountMetricsAndStatement
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator
import com.example.util.LedgerPeriodFilter
import com.example.util.LedgerTypeFilter
import com.example.util.MonthlyPulseAndPaymentCard
import com.example.util.SanchaypatraAndGoalCalculator
import com.example.util.SanchaypatraScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.concurrent.TimeUnit

class NewFeaturesLogicTest {

    @Test
    fun sanchaypatra_pensioner_under5L_hasZeroSourceTax_andQuarterlyPayout() {
        val res = SanchaypatraAndGoalCalculator.calculateSanchaypatra(
            scheme = SanchaypatraScheme.PENSIONER,
            investmentAmount = 500_000.0
        )
        assertEquals(11.76, res.annualRatePercent, 0.001)
        assertEquals(0.0, res.sourceTaxPercent, 0.001)
        assertEquals(0.0, res.annualSourceTax, 0.001)
        assertEquals(58_800.0, res.grossAnnualProfit, 0.01)
        assertEquals(14_700.0, res.netPerPayout, 0.01)
        assertEquals(294_000.0, res.totalNetProfit, 0.01)
        assertEquals(794_000.0, res.totalMaturityValue, 0.01)
    }

    @Test
    fun sanchaypatra_paribar_slabs_and_overrides_workCorrectly() {
        val slabLow = SanchaypatraAndGoalCalculator.calculateSanchaypatra(
            scheme = SanchaypatraScheme.PARIBAR,
            investmentAmount = 500_000.0
        )
        assertEquals(11.52, slabLow.annualRatePercent, 0.001)
        assertEquals(5.0, slabLow.sourceTaxPercent, 0.001)
        assertEquals(4_560.0, slabLow.netPerPayout, 0.01)

        val slabMid = SanchaypatraAndGoalCalculator.calculateSanchaypatra(
            scheme = SanchaypatraScheme.PARIBAR,
            investmentAmount = 2_000_000.0
        )
        assertEquals(10.50, slabMid.annualRatePercent, 0.001)
        assertEquals(10.0, slabMid.sourceTaxPercent, 0.001)

        val custom = SanchaypatraAndGoalCalculator.calculateSanchaypatra(
            scheme = SanchaypatraScheme.TIN_MASH,
            investmentAmount = 1_000_000.0,
            annualRateOverridePercent = 12.0,
            sourceTaxOverridePercent = 10.0
        )
        assertEquals(36, custom.tenureMonths)
        assertEquals(27_000.0, custom.netPerPayout, 0.01)
    }

    @Test
    fun savingsGoalPlanner_computesConsistentMonthlyDpsAndFdrPrincipal() {
        val plan = SanchaypatraAndGoalCalculator.calculateSavingsGoalPlan(
            targetAmount = 1_000_000.0,
            tenureMonths = 60,
            annualRatePercent = 9.0,
            taxRatePercent = 10.0
        )
        assertTrue(plan.requiredMonthlyDps > 10_000.0 && plan.requiredMonthlyDps < 16_000.0)
        assertTrue(plan.equivalentFdrPrincipal > 500_000.0 && plan.equivalentFdrPrincipal < 800_000.0)
        assertEquals(1_000_000.0, plan.equivalentFdrPrincipal + plan.fdrExpectedNetProfit, 1.0)
    }

    @Test
    fun monthlyPulse_tracksActiveDpsOnly_andExcludesClosedAccounts() {
        val now = System.currentTimeMillis()
        val monthKey = BanglaFormatters.monthKey(now)
        val futureMaturity = now + TimeUnit.DAYS.toMillis(365)

        val dpsPaid = AccountEntity(
            id = "dps1",
            bankName = "BRAC Bank PLC",
            accountType = AccountType.DPS,
            nickname = "Education DPS",
            last4Digits = "11112222",
            monthlyInstallment = 5000.0,
            maturityDateMillis = futureMaturity,
            status = AccountStatus.ACTIVE
        )
        val dpsUnpaid = AccountEntity(
            id = "dps2",
            bankName = "Dutch-Bangla Bank PLC",
            accountType = AccountType.DPS,
            nickname = "Retirement DPS",
            last4Digits = "33334444",
            monthlyInstallment = 3000.0,
            maturityDateMillis = futureMaturity,
            status = AccountStatus.ACTIVE
        )
        val dpsClosed = AccountEntity(
            id = "dps_closed",
            bankName = "City Bank PLC",
            accountType = AccountType.DPS,
            nickname = "Old Closed DPS",
            last4Digits = "55556666",
            monthlyInstallment = 10000.0,
            maturityDateMillis = futureMaturity,
            status = AccountStatus.CLOSED
        )

        val txs = listOf(
            TransactionEntity(
                id = "t1",
                accountId = "dps1",
                txType = TransactionType.DEPOSIT,
                amount = 5000.0,
                transactionDateMillis = now,
                installmentMonthKey = monthKey
            )
        )

        val pulse = MonthlyPulseAndPaymentCard.computeMonthlyDepositPulse(
            accounts = listOf(dpsPaid, dpsUnpaid, dpsClosed),
            transactions = txs,
            nowMillis = now
        )

        assertEquals(2, pulse.activeDpsCount)
        assertEquals(1, pulse.paidDpsCount)
        assertEquals(1, pulse.unpaidDpsCount)
        assertEquals(8000.0, pulse.expectedMonthlyDpsTotal, 0.01)
        assertEquals(5000.0, pulse.actualMonthlyDpsDeposited, 0.01)
        assertEquals(5000.0f / 8000.0f, pulse.completionFraction, 0.001f)
    }

    @Test
    fun safePaymentShareCard_includesTransferDetails_andExcludesBalancesOrNotes() {
        val acc = AccountEntity(
            id = "a1",
            bankName = "Dutch-Bangla Bank PLC",
            branch = "Motijheel",
            accountType = AccountType.SAVINGS,
            nickname = "Salary Account",
            last4Digits = "1451010098765",
            interestRate = 7.5,
            principalAmount = 950000.0,
            nomineeName = "Private Nominee",
            notes = "Secret emergency fund note"
        )
        val cardEn = MonthlyPulseAndPaymentCard.buildSafePaymentShareCard(acc, isBangla = false)
        assertTrue(cardEn.contains("Salary Account"))
        assertTrue(cardEn.contains("Dutch-Bangla Bank PLC"))
        assertTrue(cardEn.contains("Motijheel"))
        assertTrue(cardEn.contains("1451010098765"))
        // Balance / rate / private note / nominee must NEVER leak
        assertFalse(cardEn.contains("950000"))
        assertFalse(cardEn.contains("950,000"))
        assertFalse(cardEn.contains("7.5"))
        assertFalse(cardEn.contains("Private Nominee"))
        assertFalse(cardEn.contains("Secret emergency fund note"))
    }

    @Test
    fun unifiedLedgerFilter_supportsBanglaDigits_period_type_andHolderFilters() {
        val cal = Calendar.getInstance()
        val now = cal.timeInMillis
        val sixMonthsAgo = now - TimeUnit.DAYS.toMillis(200)

        val accSelf = AccountEntity(
            id = "a1",
            bankName = "Sonali Bank PLC",
            accountType = AccountType.SAVINGS,
            nickname = "Self Savings",
            last4Digits = "11223344",
            accountHolder = AccountHolder.SELF
        )
        val accSpouse = AccountEntity(
            id = "a2",
            bankName = "BRAC Bank PLC",
            accountType = AccountType.DPS,
            nickname = "Family DPS",
            last4Digits = "55667788",
            accountHolder = AccountHolder.SPOUSE
        )

        val txs = listOf(
            TransactionEntity(
                id = "t1",
                accountId = "a1",
                txType = TransactionType.DEPOSIT,
                amount = 15000.0,
                transactionDateMillis = now,
                notes = "Bonus salary",
                attachmentPath = "/tmp/receipt1.jpg"
            ),
            TransactionEntity(
                id = "t2",
                accountId = "a1",
                txType = TransactionType.WITHDRAWAL,
                amount = 4000.0,
                transactionDateMillis = now,
                notes = "ATM cash"
            ),
            TransactionEntity(
                id = "t3",
                accountId = "a2",
                txType = TransactionType.DEPOSIT,
                amount = 5000.0,
                transactionDateMillis = sixMonthsAgo,
                notes = "Old DPS payment"
            )
        )

        val bnDigitResult = MonthlyPulseAndPaymentCard.filterUnifiedTransactions(
            accounts = listOf(accSelf, accSpouse),
            transactions = txs,
            query = "১৫০০০",
            periodFilter = LedgerPeriodFilter.THIS_MONTH,
            typeFilter = LedgerTypeFilter.WITH_RECEIPT,
            holderFilter = AccountHolder.SELF,
            nowMillis = now
        )
        assertEquals(1, bnDigitResult.rows.size)
        assertEquals("t1", bnDigitResult.rows.first().transaction.id)
        assertEquals(15000.0, bnDigitResult.totalDeposit, 0.01)

        val allRes = MonthlyPulseAndPaymentCard.filterUnifiedTransactions(
            accounts = listOf(accSelf, accSpouse),
            transactions = txs,
            query = "",
            periodFilter = LedgerPeriodFilter.ALL,
            typeFilter = LedgerTypeFilter.ALL,
            holderFilter = null,
            nowMillis = now
        )
        assertEquals(3, allRes.rows.size)
        assertEquals(20000.0, allRes.totalDeposit, 0.01)
        assertEquals(4000.0, allRes.totalWithdrawal, 0.01)
        assertEquals(16000.0, allRes.netFlow, 0.01)
    }

    @Test
    fun closedAccount_excludedFromActiveSummaryAndOverdueAlerts() {
        val now = System.currentTimeMillis()
        val pastMaturity = now - TimeUnit.DAYS.toMillis(5)

        val closedFdr = AccountEntity(
            id = "fdr_closed",
            bankName = "Eastern Bank PLC",
            accountType = AccountType.FDR,
            nickname = "Encashed FDR",
            last4Digits = "99887766",
            principalAmount = 500_000.0,
            maturityDateMillis = pastMaturity,
            status = AccountStatus.CLOSED,
            closedAtMillis = now
        )
        val activeSavings = AccountEntity(
            id = "sav_active",
            bankName = "BRAC Bank PLC",
            accountType = AccountType.SAVINGS,
            nickname = "Active Savings",
            last4Digits = "12345678",
            status = AccountStatus.ACTIVE
        )
        val txs = listOf(
            TransactionEntity(
                id = "tx_sav",
                accountId = "sav_active",
                txType = TransactionType.DEPOSIT,
                amount = 25_000.0,
                transactionDateMillis = now
            )
        )

        val summary = FinancialCalculator.buildPortfolioSummary(
            accounts = listOf(closedFdr, activeSavings),
            transactions = txs,
            nowMillis = now
        )
        assertEquals(1, summary.activeAccountCount)
        assertEquals(25_000.0, summary.totalSavings, 0.01)
        assertEquals(0, summary.maturedFdrCount)
        assertFalse(AccountMetricsAndStatement.needsAccountAttention(closedFdr, emptyList(), now))
        assertFalse(FinancialCalculator.isDpsOverdueThisMonth(closedFdr.copy(accountType = AccountType.DPS), emptyList(), now))
    }
}
