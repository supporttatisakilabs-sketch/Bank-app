package com.example

import com.example.data.directory.BangladeshBankCatalog
import com.example.data.directory.BankCategory
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.DemoDataCleanup
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.preferences.UserSettingsState
import com.example.util.BanglaFormatters
import com.example.util.CalendarEventType
import com.example.util.FinancialCalculator
import com.example.util.OfferComparisonInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PhaseFeaturesTest {

    @Test
    fun demoCleanupRemovesAllDemoRecordsWhilePreservingRealData() {
        val localDemo = AccountEntity(
            id = "sample-brac-dps",
            bankName = "BRAC Bank",
            accountType = AccountType.DPS,
            nickname = "Future DPS",
            last4Digits = "4821",
            sampleAccount = true,
            lastSyncedAt = 0L,
            userId = ""
        )
        val syncedDemo = AccountEntity(
            id = "legacy-demo-id",
            bankName = "DBBL",
            accountType = AccountType.FDR,
            nickname = "Demo FDR",
            last4Digits = "7390",
            sampleAccount = true,
            lastSyncedAt = 1700000000L,
            userId = "user123"
        )
        val realAccount = AccountEntity(
            id = "real-uuid-1",
            bankName = "City Bank",
            accountType = AccountType.SAVINGS,
            nickname = "My Real Savings",
            last4Digits = "1234",
            sampleAccount = false,
            lastSyncedAt = 1700000000L,
            userId = "user123"
        )

        val localDemoTx = TransactionEntity(
            id = "sample-tx-1",
            accountId = localDemo.id,
            txType = TransactionType.DEPOSIT,
            amount = 10000.0,
            transactionDateMillis = 1000L
        )
        val syncedDemoTx = TransactionEntity(
            id = "user-tx-on-demo",
            accountId = syncedDemo.id,
            txType = TransactionType.DEPOSIT,
            amount = 50000.0,
            transactionDateMillis = 2000L,
            lastSyncedAt = 1700000000L,
            userId = "user123"
        )
        val realTx = TransactionEntity(
            id = "real-tx-1",
            accountId = realAccount.id,
            txType = TransactionType.DEPOSIT,
            amount = 75000.0,
            transactionDateMillis = 3000L,
            lastSyncedAt = 1700000000L,
            userId = "user123"
        )

        val plan = DemoDataCleanup.buildCleanupPlan(
            accounts = listOf(localDemo, syncedDemo, realAccount),
            transactions = listOf(localDemoTx, syncedDemoTx, realTx)
        )

        assertEquals(setOf("sample-brac-dps"), plan.localOnlyDemoAccountIds)
        assertEquals(setOf("legacy-demo-id"), plan.syncedDemoAccountIds)
        assertEquals(setOf("sample-tx-1"), plan.localOnlyDemoTxIds)
        assertEquals(setOf("user-tx-on-demo"), plan.syncedDemoTxIds)
        assertEquals(setOf("real-uuid-1"), plan.preservedRealAccountIds)
        assertEquals(setOf("real-tx-1"), plan.preservedRealTxIds)

        val (filteredAcc, filteredTx) = DemoDataCleanup.filterRealAccountsAndTransactions(
            listOf(localDemo, syncedDemo, realAccount),
            listOf(localDemoTx, syncedDemoTx, realTx)
        )
        assertEquals(1, filteredAcc.size)
        assertEquals("real-uuid-1", filteredAcc.first().id)
        assertEquals(1, filteredTx.size)
        assertEquals("real-tx-1", filteredTx.first().id)
    }

    @Test
    fun emptyPortfolioSummaryIsStrictlyZeroAndSafe() {
        val summary = FinancialCalculator.buildPortfolioSummary(emptyList(), emptyList())
        assertEquals(0.0, summary.totalSavings, 0.001)
        assertEquals(0.0, summary.totalExpectedProfit, 0.001)
        assertEquals(0, summary.activeAccountCount)
        assertTrue(summary.bankBreakdown.isEmpty())
        assertTrue(summary.typeBreakdown.isEmpty())
        assertTrue(summary.upcomingDps7Days.isEmpty())
        assertTrue(summary.upcomingFdr30Days.isEmpty())
        assertFalse(summary.weightedAverageNominalRate.isNaN())
    }

    @Test
    fun autoMaturityDateAddsMonthsAndClampsMonthEnd() {
        val jan31 = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 31, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val matMillis = FinancialCalculator.calculateAutoMaturityDateMillis(jan31, 1)
        val cal = Calendar.getInstance().apply { timeInMillis = matMillis }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.FEBRUARY, cal.get(Calendar.MONTH))
        assertEquals(28, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun savingsGoalProgressHandlesUnsetPartialAndAchieved() {
        assertNull(FinancialCalculator.calculateSavingsGoalProgress(10000.0, 0.0))

        val partial = FinancialCalculator.calculateSavingsGoalProgress(250000.0, 1000000.0)
        assertNotNull(partial)
        assertEquals(750000.0, partial!!.remainingAmount, 0.01)
        assertEquals(25.0, partial.percentComplete, 0.01)
        assertEquals(0.25f, partial.progressFraction, 0.001f)

        val exceeded = FinancialCalculator.calculateSavingsGoalProgress(1200000.0, 1000000.0)
        assertNotNull(exceeded)
        assertEquals(0.0, exceeded!!.remainingAmount, 0.01)
        assertEquals(1.0f, exceeded.progressFraction, 0.001f)
    }

    @Test
    fun monthlyCashflowAggregatesDepositsWithdrawalsAndNetCorrectly() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.JUNE, 15, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val mayDate = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val txs = listOf(
            TransactionEntity(
                id = "t1",
                accountId = "a1",
                txType = TransactionType.DEPOSIT,
                amount = 20000.0,
                transactionDateMillis = now
            ),
            TransactionEntity(
                id = "t2",
                accountId = "a1",
                txType = TransactionType.WITHDRAWAL,
                amount = 5000.0,
                transactionDateMillis = now
            ),
            TransactionEntity(
                id = "t3",
                accountId = "a1",
                txType = TransactionType.WITHDRAWAL,
                amount = 8000.0,
                transactionDateMillis = mayDate
            )
        )

        val cashflow = FinancialCalculator.calculateMonthlyCashflow(txs, monthsBack = 6, nowMillis = now)
        assertEquals(6, cashflow.size)
        val june = cashflow.last()
        assertEquals(BanglaFormatters.monthKey(now), june.monthKey)
        assertEquals(20000.0, june.totalDeposits, 0.01)
        assertEquals(5000.0, june.totalWithdrawals, 0.01)
        assertEquals(15000.0, june.netFlow, 0.01)

        val may = cashflow[cashflow.size - 2]
        assertEquals(-8000.0, may.netFlow, 0.01)
    }

    @Test
    fun fdrReinvestmentCompoundsAcrossMultipleCycles() {
        val oneCycle = FinancialCalculator.calculateFdrReinvestment(
            initialPrincipal = 100000.0,
            tenureMonths = 12,
            annualRatePercent = 9.0,
            taxExciseRatePercent = 10.0,
            cyclesCount = 1
        )
        val threeCycles = FinancialCalculator.calculateFdrReinvestment(
            initialPrincipal = 100000.0,
            tenureMonths = 12,
            annualRatePercent = 9.0,
            taxExciseRatePercent = 10.0,
            cyclesCount = 3
        )

        assertEquals(3, threeCycles.cycles.size)
        assertTrue(threeCycles.totalNetProfit > oneCycle.totalNetProfit * 3.0)
        assertEquals(
            threeCycles.initialPrincipal + threeCycles.totalNetProfit,
            threeCycles.finalMaturityValue,
            0.05
        )
    }

    @Test
    fun upcomingCalendarEventsIncludeDpsAndFdrWithinHorizon() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 10, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val fdrMat = Calendar.getInstance().apply {
            set(2026, Calendar.APRIL, 20, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val dps = AccountEntity(
            id = "dps1",
            bankName = "BRAC",
            accountType = AccountType.DPS,
            nickname = "Monthly DPS",
            last4Digits = "1111",
            monthlyInstallment = 5000.0,
            installmentDay = 15
        )
        val fdr = AccountEntity(
            id = "fdr1",
            bankName = "DBBL",
            accountType = AccountType.FDR,
            nickname = "Annual FDR",
            last4Digits = "2222",
            principalAmount = 100000.0,
            tenureMonths = 12,
            interestRate = 9.0,
            maturityDateMillis = fdrMat
        )

        val events = FinancialCalculator.buildUpcomingCalendarEvents(
            accounts = listOf(dps, fdr),
            transactions = emptyList(),
            horizonDays = 90,
            nowMillis = now
        )

        assertTrue(events.any { it.eventType == CalendarEventType.DPS_INSTALLMENT })
        assertTrue(events.any { it.eventType == CalendarEventType.FDR_MATURITY })
        assertTrue(events.zipWithNext().all { (a, b) -> a.eventDateMillis <= b.eventDateMillis })
    }

    @Test
    fun snoozeStateRespectsActiveWindowAndExpiration() {
        val now = 1_000_000L
        val settings = UserSettingsState(
            snoozedReminders = mapOf(
                "acc_active" to now + 86_400_000L,
                "acc_expired" to now - 1_000L
            )
        )
        assertTrue(settings.isReminderSnoozed("acc_active", now))
        assertFalse(settings.isReminderSnoozed("acc_expired", now))
        assertFalse(settings.isReminderSnoozed("acc_missing", now))
    }

    @Test
    fun bangladeshBankCatalogSearchesScheduledBanksBranchesAndRoutingNumbers() {
        assertTrue(BangladeshBankCatalog.scheduledBanks.size >= 55)
        assertTrue(BankCategory.entries.all { cat ->
            BangladeshBankCatalog.scheduledBanks.any { it.category == cat }
        })

        val dbblResults = BangladeshBankCatalog.searchBanks("DBBL")
        assertTrue(dbblResults.any { it.id == "dbbl" })

        val bnResults = BangladeshBankCatalog.searchBanks("সোনালী")
        assertTrue(bnResults.any { it.id == "sonali" })

        val bracBranches = BangladeshBankCatalog.branchesForBank("BRAC Bank PLC", "Gulshan")
        assertTrue(bracBranches.any { it.routingNumber == "060261726" })

        val exactRouting = BangladeshBankCatalog.resolveRoutingInfo("BRAC Bank PLC", "Gulshan Branch")
        assertEquals("060261726", exactRouting.exactRoutingNumber)
        assertEquals("060", exactRouting.bankPrefix)

        val customBranchRouting = BangladeshBankCatalog.resolveRoutingInfo("Sonali Bank PLC", "Remote Upazila Branch")
        assertNull(customBranchRouting.exactRoutingNumber)
        assertEquals("200", customBranchRouting.bankPrefix)
    }

    @Test
    fun bidirectionalTenureCalculationIsSymmetricAndFormatsYearsMonths() {
        val jan31 = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 31, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        for (months in listOf(1, 6, 12, 18, 24, 36, 60, 120)) {
            val mat = FinancialCalculator.calculateAutoMaturityDateMillis(jan31, months)
            assertEquals(months, FinancialCalculator.calculateTenureMonthsBetween(jan31, mat))
        }

        val sameDay = FinancialCalculator.calculateTenureMonthsBetween(jan31, jan31)
        assertEquals(0, sameDay)

        assertEquals("৫ বছর (৬০ মাস)", BanglaFormatters.formatTenureYearsMonths(60, isBangla = true))
        assertEquals("২ বছর ৬ মাস (৩০ মাস)", BanglaFormatters.formatTenureYearsMonths(30, isBangla = true))
        assertEquals("5 years (60 months)", BanglaFormatters.formatTenureYearsMonths(60, isBangla = false))
        assertEquals("1 yr 6 mos (18 mos)", BanglaFormatters.formatTenureYearsMonths(18, isBangla = false))
    }

    @Test
    fun bangladeshFy2026ExciseDutySlabsAndFdrIntegrationWorkAccurately() {
        assertEquals(0.0, FinancialCalculator.calculateBangladeshExciseDuty(400_000.0), 0.01)
        assertEquals(150.0, FinancialCalculator.calculateBangladeshExciseDuty(450_000.0), 0.01)
        assertEquals(500.0, FinancialCalculator.calculateBangladeshExciseDuty(800_000.0), 0.01)
        assertEquals(3_000.0, FinancialCalculator.calculateBangladeshExciseDuty(2_500_000.0), 0.01)
        assertEquals(5_000.0, FinancialCalculator.calculateBangladeshExciseDuty(7_500_000.0), 0.01)
        assertEquals(10_000.0, FinancialCalculator.calculateBangladeshExciseDuty(15_000_000.0), 0.01)
        assertEquals(20_000.0, FinancialCalculator.calculateBangladeshExciseDuty(30_000_000.0), 0.01)
        assertEquals(50_000.0, FinancialCalculator.calculateBangladeshExciseDuty(60_000_000.0), 0.01)

        val largeFdr = AccountEntity(
            id = "fdr_10l",
            bankName = "BRAC Bank PLC",
            accountType = AccountType.FDR,
            nickname = "10L FDR",
            last4Digits = "8888",
            principalAmount = 1_000_000.0,
            tenureMonths = 24,
            interestRate = 9.0,
            taxExciseRate = 10.0
        )
        val proj = FinancialCalculator.calculateFdr(largeFdr)
        assertEquals(500.0, proj.bdAnnualExciseDuty, 0.01)
        assertEquals(1_000.0, proj.bdTotalExciseDuty, 0.01)
        assertEquals(proj.sourceTaxDeduction + 1_000.0, proj.taxAndExciseDeduction, 0.01)
    }

    @Test
    fun calendarCutoffAndCanonicalBankGroupingWorkProperly() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 10, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val nextMonthMat = Calendar.getInstance().apply {
            set(2026, Calendar.APRIL, 5, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val veryOldMat = Calendar.getInstance().apply {
            set(2025, Calendar.JANUARY, 5, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val dpsShort = AccountEntity(
            id = "dps_cut",
            bankName = "BRAC Bank PLC",
            accountType = AccountType.DPS,
            nickname = "Ending DPS",
            last4Digits = "1111",
            monthlyInstallment = 5000.0,
            installmentDay = 15,
            maturityDateMillis = nextMonthMat
        )
        val oldFdr = AccountEntity(
            id = "fdr_old",
            bankName = "ব্র্যাক ব্যাংক পিএলসি",
            accountType = AccountType.FDR,
            nickname = "Old FDR",
            last4Digits = "2222",
            principalAmount = 200000.0,
            maturityDateMillis = veryOldMat
        )
        val events = FinancialCalculator.buildUpcomingCalendarEvents(
            accounts = listOf(dpsShort, oldFdr),
            transactions = emptyList(),
            horizonDays = 90,
            nowMillis = now
        )
        // DPS installment should stop at April 5 maturity (only March 15 <= April 5)
        val dpsEvents = events.filter { it.account.id == "dps_cut" }
        assertEquals(1, dpsEvents.size)
        // Years-old FDR must not clutter 90-day upcoming calendar
        assertFalse(events.any { it.account.id == "fdr_old" })

        // Canonical bank grouping merges EN & BN BRAC Bank slices
        val summaryEn = FinancialCalculator.buildPortfolioSummary(
            accounts = listOf(dpsShort, oldFdr),
            transactions = listOf(
                TransactionEntity(
                    id = "tx1",
                    accountId = "dps_cut",
                    txType = TransactionType.DEPOSIT,
                    amount = 50000.0,
                    transactionDateMillis = now
                )
            ),
            nowMillis = now,
            isBangla = false
        )
        assertEquals(1, summaryEn.bankBreakdown.size)
        assertEquals(250000.0, summaryEn.bankBreakdown.values.first(), 0.01)
    }

    @Test
    fun bankOfferComparatorIdentifiesHigherYieldingOffer() {
        val result = FinancialCalculator.compareBankOffers(
            offerA = OfferComparisonInput(
                label = "Bank A FDR",
                accountType = AccountType.FDR,
                amount = 600_000.0,
                tenureMonths = 12,
                annualRatePercent = 8.5,
                sourceTaxPercent = 10.0,
                includeBdExciseDuty = true
            ),
            offerB = OfferComparisonInput(
                label = "Bank B FDR",
                accountType = AccountType.FDR,
                amount = 600_000.0,
                tenureMonths = 12,
                annualRatePercent = 9.5,
                sourceTaxPercent = 10.0,
                includeBdExciseDuty = true
            )
        )
        assertEquals(2, result.winnerIndex)
        assertTrue(result.offerB.netProfit > result.offerA.netProfit)
        assertEquals(500.0, result.offerA.bdExciseDuty, 0.01)
        assertEquals(result.offerB.netProfit - result.offerA.netProfit, result.profitDifference, 0.01)
    }
}

