package com.example.data.local

data class DemoCleanupPlan(
    val localOnlyDemoAccountIds: Set<String>,
    val syncedDemoAccountIds: Set<String>,
    val localOnlyDemoTxIds: Set<String>,
    val syncedDemoTxIds: Set<String>,
    val preservedRealAccountIds: Set<String>,
    val preservedRealTxIds: Set<String>
)

object DemoDataCleanup {

    private const val SAMPLE_ID_PREFIX = "sample-"

    fun isDemoAccount(account: AccountEntity): Boolean {
        return account.sampleAccount || account.id.startsWith(SAMPLE_ID_PREFIX)
    }

    fun isDemoTransaction(
        tx: TransactionEntity,
        demoAccountIds: Set<String>
    ): Boolean {
        return tx.id.startsWith(SAMPLE_ID_PREFIX) || tx.accountId in demoAccountIds
    }

    fun filterRealAccountsAndTransactions(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>
    ): Pair<List<AccountEntity>, List<TransactionEntity>> {
        val demoIds = accounts.filter(::isDemoAccount).map { it.id }.toSet()
        val realAccounts = accounts.filterNot(::isDemoAccount)
        val realTxs = transactions.filterNot { isDemoTransaction(it, demoIds) }
        return realAccounts to realTxs
    }

    fun buildCleanupPlan(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>
    ): DemoCleanupPlan {
        val demoAccounts = accounts.filter(::isDemoAccount)
        val allDemoAccountIds = demoAccounts.map { it.id }.toSet()
        val realAccounts = accounts.filterNot(::isDemoAccount)

        val localOnlyDemoAccIds = demoAccounts
            .filter { it.lastSyncedAt == 0L && it.userId.isBlank() }
            .map { it.id }
            .toSet()
        val syncedDemoAccIds = demoAccounts
            .filterNot { it.lastSyncedAt == 0L && it.userId.isBlank() }
            .map { it.id }
            .toSet()

        val demoTxs = transactions.filter { isDemoTransaction(it, allDemoAccountIds) }
        val realTxs = transactions.filterNot { isDemoTransaction(it, allDemoAccountIds) }

        val localOnlyDemoTxIds = demoTxs
            .filter { it.lastSyncedAt == 0L && it.userId.isBlank() }
            .map { it.id }
            .toSet()
        val syncedDemoTxIds = demoTxs
            .filterNot { it.lastSyncedAt == 0L && it.userId.isBlank() }
            .map { it.id }
            .toSet()

        return DemoCleanupPlan(
            localOnlyDemoAccountIds = localOnlyDemoAccIds,
            syncedDemoAccountIds = syncedDemoAccIds,
            localOnlyDemoTxIds = localOnlyDemoTxIds,
            syncedDemoTxIds = syncedDemoTxIds,
            preservedRealAccountIds = realAccounts.map { it.id }.toSet(),
            preservedRealTxIds = realTxs.map { it.id }.toSet()
        )
    }
}
