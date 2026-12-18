package com.example

import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountStatus
import com.example.data.local.AccountType
import com.example.data.local.FamilyVaultItemEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.local.VaultCategory
import com.example.util.BackupManager
import com.example.util.BanglaFormatters
import com.example.util.BankSmsParser
import com.example.util.LiquidityHealthLevel
import com.example.util.TaxAndLiquidityCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.concurrent.TimeUnit

class TaxAndUpgradeFeaturesTest {

    private fun dateMillis(year: Int, monthZeroBased: Int, day: Int): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun availableFiscalYears_usesJulyToJuneBoundaryCorrectly() {
        val aug2025 = dateMillis(2025, Calendar.AUGUST, 15)
        val fysAug = TaxAndLiquidityCalculator.availableFiscalYears(aug2025)
        assertEquals(listOf(2025, 2024, 2023), fysAug.map { it.startYear })

        val feb2026 = dateMillis(2026, Calendar.FEBRUARY, 10)
        val fysFeb = TaxAndLiquidityCalculator.availableFiscalYears(feb2026)
        assertEquals(listOf(2025, 2024, 2023), fysFeb.map { it.startYear })
    }

    @Test
    fun calculateFiscalYearTaxSummary_appliesEtinVsNonEtinTdsAndDpsRebateCap() {
        val fy2025 = TaxAndLiquidityCalculator.buildFiscalYearOption(2025)
        val startBeforeFy = dateMillis(2025, Calendar.JUNE, 1)

        val fdr = AccountEntity(
            id = "fdr-1",
            bankName = "BRAC Bank PLC",
            accountType = AccountType.FDR,
            nickname = "Test FDR",
            last4Digits = "1234",
            interestRate = 10.0,
            startDateMillis = startBeforeFy,
            maturityDateMillis = dateMillis(2026, Calendar.JULY, 1),
            principalAmount = 1_000_000.0,
            tenureMonths = 12,
            taxExciseRate = 10.0
        )
        val dps5Yr = AccountEntity(
            id = "dps-5yr",
            bankName = "City Bank PLC",
            accountType = AccountType.DPS,
            nickname = "5Y Rebate DPS",
            last4Digits = "5678",
            interestRate = 8.0,
            startDateMillis = startBeforeFy,
            maturityDateMillis = dateMillis(2030, Calendar.JUNE, 1),
            monthlyInstallment = 15_000.0,
            tenureMonths = 60,
            taxExciseRate = 10.0
        )
        val dpsDeposits = (0 until 10).map { m ->
            TransactionEntity(
                id = "tx-dps-$m",
                accountId = "dps-5yr",
                txType = TransactionType.DEPOSIT,
                amount = 15_000.0,
                transactionDateMillis = dateMillis(2025, Calendar.JULY, 1) + TimeUnit.DAYS.toMillis(m * 28L)
            )
        }

        val withEtin = TaxAndLiquidityCalculator.calculateFiscalYearTaxSummary(
            accounts = listOf(fdr, dps5Yr),
            transactions = dpsDeposits,
            fiscalYear = fy2025,
            hasEtin = true
        )
        val withoutEtin = TaxAndLiquidityCalculator.calculateFiscalYearTaxSummary(
            accounts = listOf(fdr, dps5Yr),
            transactions = dpsDeposits,
            fiscalYear = fy2025,
            hasEtin = false
        )

        assertTrue(withEtin.totalGrossProfit > 0.0)
        assertTrue(withoutEtin.totalTds > withEtin.totalTds)
        assertEquals(150_000.0, withEtin.totalDpsRebateEligibleDeposit, 0.01)
        assertEquals(TaxAndLiquidityCalculator.BD_DPS_TAX_REBATE_CAP_BDT, withEtin.rebateQualifyingCapBdt, 0.01)
        assertEquals(2, withEtin.bankRows.size)
    }

    @Test
    fun analyzeLiquidityAndFdrLadder_detectsHealthAndMaturityCliff() {
        val now = dateMillis(2026, Calendar.MARCH, 15)
        val savings = AccountEntity(
            id = "sav-1",
            bankName = "Dutch-Bangla Bank PLC",
            accountType = AccountType.SAVINGS,
            nickname = "Emergency Savings",
            last4Digits = "1111"
        )
        val savingsDeposit = TransactionEntity(
            id = "tx-sav",
            accountId = "sav-1",
            txType = TransactionType.DEPOSIT,
            amount = 250_000.0,
            transactionDateMillis = now - TimeUnit.DAYS.toMillis(10)
        )
        val fdr1 = AccountEntity(
            id = "fdr-a",
            bankName = "BRAC Bank PLC",
            accountType = AccountType.FDR,
            nickname = "FDR A",
            last4Digits = "2222",
            principalAmount = 500_000.0,
            maturityDateMillis = now + TimeUnit.DAYS.toMillis(45)
        )
        val fdr2 = AccountEntity(
            id = "fdr-b",
            bankName = "City Bank PLC",
            accountType = AccountType.FDR,
            nickname = "FDR B",
            last4Digits = "3333",
            principalAmount = 250_000.0,
            maturityDateMillis = now + TimeUnit.DAYS.toMillis(30)
        )

        val report = TaxAndLiquidityCalculator.analyzeLiquidityAndFdrLadder(
            accounts = listOf(savings, fdr1, fdr2),
            transactions = listOf(savingsDeposit),
            nowMillis = now,
            isBangla = false
        )

        assertEquals(250_000.0, report.liquidCashTotal, 0.01)
        assertEquals(750_000.0, report.lockedCapitalTotal, 0.01)
        assertEquals(25.0, report.liquidRatioPercent, 0.01)
        assertEquals(LiquidityHealthLevel.HEALTHY, report.healthLevel)
        assertTrue(report.hasMaturityCliff)
        assertEquals(100.0, report.maxBucketSharePercent, 0.01)
    }

    @Test
    fun previewReconciliation_handlesCreditDebitAndExactMatch() {
        val creditCase = TaxAndLiquidityCalculator.previewReconciliation(
            appBalance = 10_000.0,
            statementBalance = 10_450.0
        )
        assertTrue(creditCase.hasDifference)
        assertEquals(TransactionType.DEPOSIT, creditCase.adjustmentType)
        assertEquals(450.0, creditCase.adjustmentAmount, 0.01)

        val debitCase = TaxAndLiquidityCalculator.previewReconciliation(
            appBalance = 10_000.0,
            statementBalance = 9_655.0
        )
        assertTrue(debitCase.hasDifference)
        assertEquals(TransactionType.WITHDRAWAL, debitCase.adjustmentType)
        assertEquals(345.0, debitCase.adjustmentAmount, 0.01)

        val matchedCase = TaxAndLiquidityCalculator.previewReconciliation(
            appBalance = 10_000.0,
            statementBalance = 10_000.0
        )
        assertFalse(matchedCase.hasDifference)
    }

    @Test
    fun findUnpaidDpsCandidates_excludesPaidThisMonthAndClosedAccounts() {
        val now = dateMillis(2026, Calendar.MARCH, 15)
        val currentMonthKey = BanglaFormatters.monthKey(now)
        val dueDps = AccountEntity(
            id = "dps-due",
            bankName = "BRAC Bank PLC",
            accountType = AccountType.DPS,
            nickname = "Due DPS",
            last4Digits = "1001",
            monthlyInstallment = 5_000.0,
            installmentDay = 10,
            maturityDateMillis = now + TimeUnit.DAYS.toMillis(400)
        )
        val paidDps = AccountEntity(
            id = "dps-paid",
            bankName = "City Bank PLC",
            accountType = AccountType.DPS,
            nickname = "Paid DPS",
            last4Digits = "1002",
            monthlyInstallment = 3_000.0,
            installmentDay = 12,
            maturityDateMillis = now + TimeUnit.DAYS.toMillis(400)
        )
        val closedDps = dueDps.copy(id = "dps-closed", status = AccountStatus.CLOSED)
        val paidTx = TransactionEntity(
            id = "tx-paid",
            accountId = "dps-paid",
            txType = TransactionType.DEPOSIT,
            amount = 3_000.0,
            transactionDateMillis = now - TimeUnit.DAYS.toMillis(2),
            installmentMonthKey = currentMonthKey
        )

        val candidates = TaxAndLiquidityCalculator.findUnpaidDpsCandidates(
            accounts = listOf(dueDps, paidDps, closedDps),
            transactions = listOf(paidTx),
            nowMillis = now
        )

        assertEquals(1, candidates.size)
        assertEquals("dps-due", candidates.first().account.id)
        assertTrue(candidates.first().isOverdue)
    }

    @Test
    fun bankSmsParser_batchAndClipboardDetection_identifiesMultiSmsAndDuplicates() {
        val now = dateMillis(2026, Calendar.MARCH, 15)
        val brac = AccountEntity(
            id = "acc-brac",
            bankName = "BRAC Bank PLC",
            accountType = AccountType.SAVINGS,
            nickname = "BRAC Main",
            last4Digits = "7890"
        )
        val existing = TransactionEntity(
            id = "tx-dup",
            accountId = "acc-brac",
            txType = TransactionType.DEPOSIT,
            amount = 5_000.0,
            transactionDateMillis = now - TimeUnit.HOURS.toMillis(2)
        )

        val sms1 = "Your A/C **7890 credited by BDT 5,000.00 on 15-Mar."
        val sms2 = "A/C **7890 debited Tk 1,250 at POS."
        assertTrue(BankSmsParser.looksLikeBankSms(sms1))
        assertFalse(BankSmsParser.looksLikeBankSms("Hello how are you"))

        val batch = BankSmsParser.parseBatch(
            multiSmsText = "$sms1\n---\n$sms2",
            accounts = listOf(brac),
            existingTransactions = listOf(existing),
            nowMillis = now
        )

        assertEquals(2, batch.size)
        assertTrue(batch[0].isPossibleDuplicate)
        assertFalse(batch[1].isPossibleDuplicate)
        assertEquals(5_000.0, batch[0].draft.amount ?: 0.0, 0.01)
        assertEquals(TransactionType.WITHDRAWAL, batch[1].draft.transactionType)
    }

    @Test
    fun backupManager_readsLegacyV2JsonAndRoundTripsV3WithVaultItems() {
        val legacyJson = """
            {
              "version": 2,
              "exportedAtMillis": 1700000000000,
              "accounts": [
                {
                  "id": "acc-1",
                  "bankName": "BRAC Bank PLC",
                  "accountType": "SAVINGS",
                  "nickname": "Main",
                  "last4Digits": "4321",
                  "accountHolder": "SELF"
                }
              ],
              "transactions": []
            }
        """.trimIndent()

        val legacyPayload = BackupManager.readJsonBackup(ByteArrayInputStream(legacyJson.toByteArray()))
        assertEquals(1, legacyPayload.accounts.size)
        assertTrue(legacyPayload.vaultItems.isEmpty())

        val vaultItem = FamilyVaultItemEntity(
            id = "v-1",
            category = VaultCategory.TAX_TIN,
            title = "Personal e-TIN",
            referenceCode = "123456789012",
            holder = AccountHolder.SELF
        )
        val out = ByteArrayOutputStream()
        BackupManager.writeJsonBackup(
            outputStream = out,
            accounts = legacyPayload.accounts,
            transactions = emptyList(),
            customBranches = emptyList(),
            vaultItems = listOf(vaultItem)
        )
        val restored = BackupManager.readJsonBackup(ByteArrayInputStream(out.toByteArray()))
        assertEquals(3, restored.version)
        assertEquals(1, restored.vaultItems.size)
        assertEquals("123456789012", restored.vaultItems.first().referenceCode)
    }
}
