package com.example.data.local

import com.example.util.BanglaFormatters
import java.util.Calendar
import java.util.concurrent.TimeUnit

object SampleDataSeeder {

    fun createSampleAccounts(nowMillis: Long = System.currentTimeMillis()): Pair<List<AccountEntity>, List<TransactionEntity>> {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val dueSoonDay = ((cal.get(Calendar.DAY_OF_MONTH) + 2).coerceAtMost(cal.getActualMaximum(Calendar.DAY_OF_MONTH)))

        val fdrMat = nowMillis + TimeUnit.DAYS.toMillis(18)
        val dps1Mat = nowMillis + TimeUnit.DAYS.toMillis(365L * 4)
        val dps2Mat = nowMillis + TimeUnit.DAYS.toMillis(365L * 3)

        val bracDps = AccountEntity(
            id = "sample-brac-dps",
            bankName = "BRAC Bank",
            branch = "Gulshan-1",
            accountType = AccountType.DPS,
            nickname = "Future DPS",
            last4Digits = "4821",
            accountHolder = AccountHolder.SELF,
            nomineeName = "Nusrat Jahan",
            interestRate = 8.5,
            startDateMillis = nowMillis - TimeUnit.DAYS.toMillis(365),
            maturityDateMillis = dps1Mat,
            notes = "Monthly automated DPS savings",
            sampleAccount = true,
            monthlyInstallment = 10000.0,
            tenureMonths = 60,
            installmentDay = dueSoonDay,
            syncStatus = SyncStatus.PENDING_UPLOAD,
            updatedAt = nowMillis,
            createdAtMillis = nowMillis
        )

        val dbblFdr = AccountEntity(
            id = "sample-dbbl-fdr",
            bankName = "Dutch-Bangla Bank (DBBL)",
            branch = "Motijheel",
            accountType = AccountType.FDR,
            nickname = "Emergency FDR",
            last4Digits = "7390",
            accountHolder = AccountHolder.SPOUSE,
            nomineeName = "Tariqul Islam",
            interestRate = 9.25,
            startDateMillis = nowMillis - TimeUnit.DAYS.toMillis(347),
            maturityDateMillis = fdrMat,
            notes = "1-year fixed deposit",
            sampleAccount = true,
            tenureMonths = 12,
            principalAmount = 500000.0,
            autoRenewal = true,
            taxExciseRate = 10.0,
            syncStatus = SyncStatus.PENDING_UPLOAD,
            updatedAt = nowMillis,
            createdAtMillis = nowMillis
        )

        val islamiSavings = AccountEntity(
            id = "sample-ibbl-savings",
            bankName = "Islami Bank Bangladesh",
            branch = "Dhanmondi",
            accountType = AccountType.SAVINGS,
            nickname = "Family Mudaraba",
            last4Digits = "1904",
            accountHolder = AccountHolder.SELF,
            nomineeName = "Nusrat Jahan",
            interestRate = 5.5,
            startDateMillis = nowMillis - TimeUnit.DAYS.toMillis(500),
            maturityDateMillis = 0L,
            notes = "Household emergency & salary savings",
            sampleAccount = true,
            syncStatus = SyncStatus.PENDING_UPLOAD,
            updatedAt = nowMillis,
            createdAtMillis = nowMillis
        )

        val cityDps = AccountEntity(
            id = "sample-city-dps",
            bankName = "City Bank",
            branch = "Banani",
            accountType = AccountType.DPS,
            nickname = "Child Education DPS",
            last4Digits = "5512",
            accountHolder = AccountHolder.CHILD,
            nomineeName = "Tariqul Islam",
            interestRate = 8.75,
            startDateMillis = nowMillis - TimeUnit.DAYS.toMillis(240),
            maturityDateMillis = dps2Mat,
            notes = "Long-term education fund",
            sampleAccount = true,
            monthlyInstallment = 5000.0,
            tenureMonths = 48,
            installmentDay = ((dueSoonDay + 1).coerceAtMost(28)),
            syncStatus = SyncStatus.PENDING_UPLOAD,
            updatedAt = nowMillis,
            createdAtMillis = nowMillis
        )

        val txs = mutableListOf<TransactionEntity>()
        // 11 monthly installments for BRAC DPS (so current month is still due for Quick Mark-Paid demo!)
        for (m in 1..11) {
            val date = nowMillis - TimeUnit.DAYS.toMillis(30L * m)
            txs.add(
                TransactionEntity(
                    id = "sample-tx-brac-$m",
                    accountId = bracDps.id,
                    txType = TransactionType.DEPOSIT,
                    amount = 10000.0,
                    transactionDateMillis = date,
                    installmentMonthKey = BanglaFormatters.monthKey(date),
                    notes = "DPS Installment #$m",
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    updatedAt = nowMillis,
                    createdAtMillis = nowMillis
                )
            )
        }

        // 7 monthly installments for City DPS
        for (m in 1..7) {
            val date = nowMillis - TimeUnit.DAYS.toMillis(30L * m)
            txs.add(
                TransactionEntity(
                    id = "sample-tx-city-$m",
                    accountId = cityDps.id,
                    txType = TransactionType.DEPOSIT,
                    amount = 5000.0,
                    transactionDateMillis = date,
                    installmentMonthKey = BanglaFormatters.monthKey(date),
                    notes = "Education DPS #$m",
                    syncStatus = SyncStatus.PENDING_UPLOAD,
                    updatedAt = nowMillis,
                    createdAtMillis = nowMillis
                )
            )
        }

        // Savings deposits & withdrawal
        txs.add(
            TransactionEntity(
                id = "sample-tx-ibbl-1",
                accountId = islamiSavings.id,
                txType = TransactionType.DEPOSIT,
                amount = 220000.0,
                transactionDateMillis = nowMillis - TimeUnit.DAYS.toMillis(45),
                notes = "Salary & bonus deposit",
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = nowMillis,
                createdAtMillis = nowMillis
            )
        )
        txs.add(
            TransactionEntity(
                id = "sample-tx-ibbl-2",
                accountId = islamiSavings.id,
                txType = TransactionType.WITHDRAWAL,
                amount = 35000.0,
                transactionDateMillis = nowMillis - TimeUnit.DAYS.toMillis(12),
                notes = "Family expenses",
                syncStatus = SyncStatus.PENDING_UPLOAD,
                updatedAt = nowMillis,
                createdAtMillis = nowMillis
            )
        )

        return listOf(bracDps, dbblFdr, islamiSavings, cityDps) to txs
    }
}
