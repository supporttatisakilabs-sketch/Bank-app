package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.BankTrackerApp
import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountType
import com.example.data.local.AppLanguage
import com.example.data.local.FamilyVaultItemEntity
import com.example.data.local.SyncConflictEntity
import com.example.data.local.SyncIndicatorState
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.UserSettingsState
import com.example.data.remote.BankSyncEngine
import com.example.data.repository.BankRepository
import com.example.ui.theme.ThemeMode
import com.example.util.BackupManager
import com.example.util.CalendarMilestoneEvent
import com.example.util.FinancialCalculator
import com.example.util.FiscalYearTaxSummary
import com.example.util.MonthlyCashflowItem
import com.example.util.MonthlyDepositPulse
import com.example.util.MonthlyPulseAndPaymentCard
import com.example.util.PdfLedgerAndTaxGenerator
import com.example.util.PdfPortfolioGenerator
import com.example.util.PortfolioSummary
import com.example.util.SavingsGoalProgress
import com.example.util.SecurityUtils
import com.example.util.TaxAndLiquidityCalculator
import com.example.util.UnifiedLedgerResult
import com.example.util.UnpaidDpsCandidate
import com.example.widget.BankTrackerWidget
import com.example.worker.ReminderNotificationWorker
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class BankTrackerUiState(
    val allAccounts: List<AccountEntity> = emptyList(),
    val allTransactions: List<TransactionEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val vaultItems: List<FamilyVaultItemEntity> = emptyList(),
    val unpaidDpsCandidates: List<UnpaidDpsCandidate> = emptyList(),
    val summary: PortfolioSummary = FinancialCalculator.buildPortfolioSummary(emptyList(), emptyList()),
    val monthlyDepositPulse: MonthlyDepositPulse = MonthlyPulseAndPaymentCard.computeMonthlyDepositPulse(emptyList(), emptyList()),
    val savingsGoalProgress: SavingsGoalProgress? = null,
    val monthlyCashflow: List<MonthlyCashflowItem> = emptyList(),
    val calendarEvents: List<CalendarMilestoneEvent> = emptyList(),
    val settings: UserSettingsState = UserSettingsState(),
    val syncIndicator: SyncIndicatorState = SyncIndicatorState.OfflineOnly,
    val lastSyncError: String? = null,
    val conflicts: List<SyncConflictEntity> = emptyList(),
    val currentUserEmail: String? = null,
    val isSignedIn: Boolean = false,
    val isLocked: Boolean = false,
    val incomingSharedSms: String? = null,
    val storageStats: SecurityUtils.StorageFootprintStats = SecurityUtils.StorageFootprintStats()
)

private fun FirebaseAuth.userFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class BankTrackerViewModel(
    private val appContext: Context,
    private val repository: BankRepository,
    private val preferences: AppPreferences,
    private val syncEngine: BankSyncEngine
) : ViewModel() {

    private val _isLocked = MutableStateFlow(false)
    private val _incomingSharedSms = MutableStateFlow<String?>(null)
    private val _storageStats = MutableStateFlow(SecurityUtils.StorageFootprintStats())
    private var lockInitialized = false
    @Volatile
    private var suppressNextLock = false
    @Volatile
    private var lastBackgroundedMillis = 0L

    init {
        refreshStorageStats()
    }

    fun refreshStorageStats() {
        viewModelScope.launch(Dispatchers.IO) {
            _storageStats.value = SecurityUtils.computeStorageFootprint(appContext)
        }
    }

    private val baseDataFlow = combine(
        repository.activeAccounts,
        repository.activeTransactions,
        repository.activeVaultItems,
        preferences.settingsFlow
    ) { accounts, transactions, vaultItems, settings ->
        com.example.data.directory.BangladeshBankCatalog.updateCustomBranches(settings.customBranches)
        BaseDataBundle(accounts, transactions, vaultItems, settings)
    }

    private val syncMetaFlow = combine(
        syncEngine.isSyncing,
        syncEngine.lastSyncError,
        repository.pendingUploadCount,
        repository.conflicts,
        Firebase.auth.userFlow()
    ) { syncing, syncError, pendingCount, conflicts, user ->
        SyncMeta(syncing, syncError, pendingCount, conflicts, user)
    }

    private val extraMetaFlow = combine(
        _isLocked,
        _incomingSharedSms,
        _storageStats
    ) { locked, sharedSms, stats ->
        Triple(locked, sharedSms, stats)
    }

    val uiState: StateFlow<BankTrackerUiState> = combine(
        baseDataFlow,
        syncMetaFlow,
        extraMetaFlow
    ) { base, syncMeta, extra ->
        val (locked, sharedSms, stats) = extra
        if (!lockInitialized) {
            lockInitialized = true
            if (base.settings.isPinLockEnabled) {
                _isLocked.value = true
            }
        }
        val indicator = when {
            syncMeta.conflicts.isNotEmpty() -> SyncIndicatorState.Conflicts(syncMeta.conflicts.size)
            syncMeta.user == null -> SyncIndicatorState.OfflineOnly
            syncMeta.syncing -> SyncIndicatorState.Syncing
            syncMeta.pendingCount > 0 -> SyncIndicatorState.OfflinePending(syncMeta.pendingCount)
            else -> SyncIndicatorState.AutoSynced
        }
        val isBangla = base.settings.language.tag == "bn"
        val profileFilter = base.settings.selectedMemberProfile
        val scopedAccounts = if (profileFilter == null) {
            base.accounts
        } else {
            base.accounts.filter { it.accountHolder == profileFilter }
        }
        val scopedIds = scopedAccounts.mapTo(HashSet()) { it.id }
        val scopedTransactions = if (profileFilter == null) {
            base.transactions
        } else {
            base.transactions.filter { it.accountId in scopedIds }
        }

        val summary = FinancialCalculator.buildPortfolioSummary(
            accounts = scopedAccounts,
            transactions = scopedTransactions,
            isBangla = isBangla
        )
        val goalProgress = FinancialCalculator.calculateSavingsGoalProgress(
            currentSavings = summary.totalSavings,
            targetAmount = base.settings.savingsGoalTarget
        )
        val monthlyCashflow = FinancialCalculator.calculateMonthlyCashflow(scopedTransactions, monthsBack = 6)
        val monthlyPulse = MonthlyPulseAndPaymentCard.computeMonthlyDepositPulse(scopedAccounts, scopedTransactions)
        val unpaidCandidates = TaxAndLiquidityCalculator.findUnpaidDpsCandidates(scopedAccounts, scopedTransactions)
        val calendarEvents = FinancialCalculator.buildUpcomingCalendarEvents(
            accounts = scopedAccounts,
            transactions = scopedTransactions,
            horizonDays = 90
        )
        BankTrackerUiState(
            allAccounts = base.accounts,
            allTransactions = base.transactions,
            accounts = scopedAccounts,
            transactions = scopedTransactions,
            vaultItems = base.vaultItems,
            unpaidDpsCandidates = unpaidCandidates,
            summary = summary,
            monthlyDepositPulse = monthlyPulse,
            savingsGoalProgress = goalProgress,
            monthlyCashflow = monthlyCashflow,
            calendarEvents = calendarEvents,
            settings = base.settings,
            syncIndicator = indicator,
            lastSyncError = syncMeta.lastSyncError,
            conflicts = syncMeta.conflicts,
            currentUserEmail = syncMeta.user?.email,
            isSignedIn = syncMeta.user != null,
            isLocked = locked,
            incomingSharedSms = sharedSms,
            storageStats = stats
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = BankTrackerUiState()
    )

    fun setIncomingSharedSms(text: String?) {
        if (!text.isNullOrBlank()) {
            _incomingSharedSms.value = text
        }
    }

    fun clearIncomingSharedSms() {
        _incomingSharedSms.value = null
    }

    fun saveAccount(account: AccountEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveAccount(account)
            refreshStorageStats()
            onDone()
        }
    }

    fun toggleAccountPinned(accountId: String) {
        viewModelScope.launch { repository.toggleAccountPinned(accountId) }
    }

    fun deleteAccount(accountId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteAccount(accountId)
            refreshStorageStats()
            onDone()
        }
    }

    fun saveTransaction(tx: TransactionEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveTransaction(tx)
            refreshStorageStats()
            onDone()
        }
    }

    fun deleteTransaction(txId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteTransaction(txId)
            refreshStorageStats()
            onDone()
        }
    }

    fun markDpsInstallmentPaidThisMonth(
        account: AccountEntity,
        noteText: String,
        onResult: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val inserted = repository.markDpsInstallmentPaidThisMonth(account, noteText)
            if (inserted) refreshStorageStats()
            onResult(inserted)
        }
    }

    fun payBatchDpsInstallments(
        items: List<Pair<AccountEntity, Double>>,
        noteText: String,
        onResult: (Int) -> Unit
    ) {
        viewModelScope.launch {
            val count = repository.payBatchDpsInstallments(items, noteText)
            if (count > 0) refreshStorageStats()
            onResult(count)
        }
    }

    fun saveBatchSmsTransactions(
        transactions: List<TransactionEntity>,
        onResult: (Int) -> Unit
    ) {
        viewModelScope.launch {
            val saved = repository.saveBatchTransactions(transactions)
            if (saved > 0) refreshStorageStats()
            onResult(saved)
        }
    }

    fun reconcileAccountBalance(
        account: AccountEntity,
        adjustmentType: TransactionType,
        adjustmentAmount: Double,
        noteText: String,
        onDone: () -> Unit
    ) {
        if (adjustmentAmount < 0.01) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val tx = TransactionEntity(
                id = UUID.randomUUID().toString(),
                accountId = account.id,
                userId = account.userId,
                txType = adjustmentType,
                amount = adjustmentAmount,
                transactionDateMillis = now,
                notes = noteText.trim().take(240)
            )
            repository.saveTransaction(tx)
            refreshStorageStats()
            onDone()
        }
    }

    fun saveVaultItem(item: FamilyVaultItemEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveVaultItem(item)
            onDone()
        }
    }

    fun deleteVaultItem(id: String) {
        viewModelScope.launch {
            repository.deleteVaultItem(id)
        }
    }

    fun updateAccountNominee(accountId: String, nomineeName: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateAccountNominee(accountId, nomineeName)
            onDone()
        }
    }

    fun setSelectedMemberProfile(holder: AccountHolder?) {
        viewModelScope.launch {
            preferences.setSelectedMemberProfile(holder)
            BankTrackerWidget.refreshAll(appContext)
        }
    }

    fun setHasEtinCertificate(hasEtin: Boolean) {
        viewModelScope.launch {
            preferences.setHasEtinCertificate(hasEtin)
        }
    }

    fun renewAccount(
        sourceAccountId: String,
        targetType: AccountType,
        newPrincipalOrInstallment: Double,
        newInterestRate: Double,
        newTenureMonths: Int,
        newStartDateMillis: Long,
        newAutoRenewal: Boolean,
        renewalNote: String,
        onDone: (String?) -> Unit
    ) {
        viewModelScope.launch {
            val newId = repository.renewAccount(
                sourceAccountId = sourceAccountId,
                targetType = targetType,
                newPrincipalOrInstallment = newPrincipalOrInstallment,
                newInterestRate = newInterestRate,
                newTenureMonths = newTenureMonths,
                newStartDateMillis = newStartDateMillis,
                newAutoRenewal = newAutoRenewal,
                renewalNote = renewalNote
            )
            if (newId != null) refreshStorageStats()
            onDone(newId)
        }
    }

    fun encashAndCloseAccount(
        accountId: String,
        finalPayoutAmount: Double,
        closingDateMillis: Long,
        noteText: String,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val closed = repository.encashAndCloseAccount(
                accountId = accountId,
                finalPayoutAmount = finalPayoutAmount,
                closingDateMillis = closingDateMillis,
                noteText = noteText
            )
            if (closed) refreshStorageStats()
            onDone(closed)
        }
    }

    fun reopenAccount(accountId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.reopenAccount(accountId)
            refreshStorageStats()
            onDone()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun setSavingsGoalTarget(targetAmount: Double) {
        viewModelScope.launch {
            preferences.setSavingsGoalTarget(targetAmount)
        }
    }

    fun snoozeReminder(accountId: String, days: Int) {
        viewModelScope.launch {
            val safeDays = days.coerceIn(1, 30)
            val untilMillis = System.currentTimeMillis() + safeDays * 86_400_000L
            preferences.snoozeReminder(accountId, untilMillis)
            BankTrackerWidget.refreshAll(appContext)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferences.setLanguage(language)
            AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(language.tag)
            )
            BankTrackerWidget.refreshAll(appContext)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setNotificationsEnabled(enabled)
            if (enabled) {
                ReminderNotificationWorker.scheduleDailyMorning(
                    context = appContext,
                    hourOfDay = uiState.value.settings.reminderHourOfDay
                )
            } else {
                ReminderNotificationWorker.cancel(appContext)
            }
        }
    }

    fun setHideBalances(hide: Boolean) {
        viewModelScope.launch {
            preferences.setHideBalances(hide)
            BankTrackerWidget.refreshAll(appContext)
        }
    }

    fun setScreenshotBlocked(blocked: Boolean) {
        viewModelScope.launch { preferences.setScreenshotBlocked(blocked) }
    }

    fun setAutoLockTimeoutMinutes(minutes: Int) {
        viewModelScope.launch { preferences.setAutoLockTimeoutMinutes(minutes) }
    }

    fun setDefaultSourceTaxRate(ratePercent: Double) {
        viewModelScope.launch { preferences.setDefaultSourceTaxRate(ratePercent) }
    }

    fun setReminderHourOfDay(hour: Int) {
        viewModelScope.launch {
            preferences.setReminderHourOfDay(hour)
            if (uiState.value.settings.notificationsEnabled) {
                ReminderNotificationWorker.scheduleDailyMorning(appContext, hour)
            }
        }
    }

    fun clearReminderSnooze(accountId: String) {
        viewModelScope.launch {
            preferences.clearReminderSnooze(accountId)
            BankTrackerWidget.refreshAll(appContext)
        }
    }

    fun clearAllReminderSnoozes() {
        viewModelScope.launch {
            preferences.clearAllReminderSnoozes()
            BankTrackerWidget.refreshAll(appContext)
        }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            val salt = SecurityUtils.generateSalt()
            val hash = SecurityUtils.hashPin(pin, salt)
            preferences.setPin(hash, salt)
        }
    }

    fun disablePin() {
        viewModelScope.launch {
            preferences.clearPin()
            _isLocked.value = false
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setBiometricEnabled(enabled)
        }
    }

    fun verifyCurrentPin(pin: String): Boolean {
        val s = uiState.value.settings
        return SecurityUtils.verifyPin(pin, s.pinHash, s.pinSalt)
    }

    fun verifyPinAndUnlock(pin: String): Boolean {
        val valid = verifyCurrentPin(pin)
        if (valid) _isLocked.value = false
        return valid
    }

    fun unlockWithBiometric() {
        _isLocked.value = false
    }

    fun lockNow() {
        if (uiState.value.settings.isPinLockEnabled) _isLocked.value = true
    }

    fun suppressNextAutoLock() {
        suppressNextLock = true
    }

    fun onAppBackgrounded() {
        lastBackgroundedMillis = System.currentTimeMillis()
    }

    fun lockOnResumeIfConfigured() {
        if (suppressNextLock) {
            suppressNextLock = false
            return
        }
        val settings = uiState.value.settings
        if (!settings.isPinLockEnabled) return
        val timeoutMinutes = settings.autoLockTimeoutMinutes
        val shouldLock = timeoutMinutes <= 0 ||
            (lastBackgroundedMillis > 0L && (System.currentTimeMillis() - lastBackgroundedMillis) >= timeoutMinutes * 60_000L)
        if (shouldLock) {
            _isLocked.value = true
        }
    }

    fun triggerManualSync(onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val res = syncEngine.syncNow()
            onResult(res)
        }
    }

    fun resolveConflictKeepLocal(conflict: SyncConflictEntity) {
        viewModelScope.launch {
            repository.resolveConflictKeepLocal(conflict)
        }
    }

    fun resolveConflictKeepCloud(conflict: SyncConflictEntity) {
        viewModelScope.launch {
            repository.resolveConflictKeepCloud(conflict)
        }
    }

    fun stopRemoteListenersBeforeSignOut() {
        syncEngine.stopRemoteListeners()
    }

    fun saveCustomBranch(record: com.example.data.directory.CustomBranchRecord) {
        viewModelScope.launch {
            preferences.saveCustomBranch(record)
        }
    }

    fun deleteCustomBranch(recordId: String) {
        viewModelScope.launch {
            preferences.deleteCustomBranch(recordId)
        }
    }

    fun exportPdfToUri(
        uri: Uri,
        isBangla: Boolean,
        holderFilter: com.example.data.local.AccountHolder? = null,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val (accounts, txs) = repository.getSnapshotForBackup()
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        PdfPortfolioGenerator.writePortfolioPdf(
                            context = appContext,
                            outputStream = out,
                            accounts = accounts,
                            transactions = txs,
                            isBangla = isBangla,
                            holderFilter = holderFilter
                        )
                    } ?: error("Cannot open output stream")
                }
            }
            onResult(result)
        }
    }

    fun generateSharePdfUri(
        isBangla: Boolean,
        holderFilter: com.example.data.local.AccountHolder? = null,
        onResult: (Result<Uri>) -> Unit
    ) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val (accounts, txs) = repository.getSnapshotForBackup()
                    PdfPortfolioGenerator.generateShareablePdfUri(
                        context = appContext,
                        accounts = accounts,
                        transactions = txs,
                        isBangla = isBangla,
                        holderFilter = holderFilter
                    )
                }
            }
            onResult(result)
        }
    }

    fun exportCsvToUri(uri: Uri, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val (accounts, txs) = repository.getSnapshotForBackup()
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        BackupManager.writeUtf8BomCsv(out, accounts, txs)
                    } ?: error("Cannot open output stream")
                }
            }
            onResult(result)
        }
    }

    fun exportJsonToUri(uri: Uri, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val (accounts, txs) = repository.getSnapshotForBackup()
                    val vaultItems = repository.getVaultSnapshotForBackup()
                    val customBranches = uiState.value.settings.customBranches
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        BackupManager.writeJsonBackup(out, accounts, txs, customBranches, vaultItems)
                    } ?: error("Cannot open output stream")
                }
            }
            if (result.isSuccess) {
                preferences.updateLastBackupMillis(System.currentTimeMillis())
            }
            onResult(result)
        }
    }

    fun importJsonFromUri(uri: Uri, onResult: (Result<Pair<Int, Int>>) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = appContext.contentResolver.openInputStream(uri)?.use { input ->
                        BackupManager.readJsonBackup(input)
                    } ?: error("Cannot open backup file")
                    repository.restoreFromBackup(payload.accounts, payload.transactions, payload.vaultItems)
                    preferences.mergeRestoredCustomBranches(payload.customBranches)
                    payload.accounts.size to payload.transactions.size
                }
            }
            refreshStorageStats()
            onResult(result)
        }
    }

    fun exportFilteredLedgerCsvToUri(
        uri: Uri,
        resultLedger: UnifiedLedgerResult,
        isBangla: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        PdfLedgerAndTaxGenerator.writeFilteredLedgerCsv(out, resultLedger, isBangla)
                    } ?: error("Cannot open output stream")
                }
            }
            onResult(res)
        }
    }

    fun exportFilteredLedgerPdfToUri(
        uri: Uri,
        resultLedger: UnifiedLedgerResult,
        isBangla: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        PdfLedgerAndTaxGenerator.writeFilteredLedgerPdf(appContext, out, resultLedger, isBangla)
                    } ?: error("Cannot open output stream")
                }
            }
            onResult(res)
        }
    }

    fun generateShareLedgerPdfUri(
        resultLedger: UnifiedLedgerResult,
        isBangla: Boolean,
        onResult: (Result<Uri>) -> Unit
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    PdfLedgerAndTaxGenerator.generateShareableLedgerPdfUri(appContext, resultLedger, isBangla)
                }
            }
            onResult(res)
        }
    }

    fun exportTaxCsvToUri(
        uri: Uri,
        taxSummary: FiscalYearTaxSummary,
        isBangla: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        PdfLedgerAndTaxGenerator.writeFiscalTaxCsv(out, taxSummary, isBangla)
                    } ?: error("Cannot open output stream")
                }
            }
            onResult(res)
        }
    }

    fun exportTaxPdfToUri(
        uri: Uri,
        taxSummary: FiscalYearTaxSummary,
        isBangla: Boolean,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        PdfLedgerAndTaxGenerator.writeFiscalTaxPdf(appContext, out, taxSummary, isBangla)
                    } ?: error("Cannot open output stream")
                }
            }
            onResult(res)
        }
    }

    fun generateShareTaxPdfUri(
        taxSummary: FiscalYearTaxSummary,
        isBangla: Boolean,
        onResult: (Result<Uri>) -> Unit
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    PdfLedgerAndTaxGenerator.generateShareableTaxPdfUri(appContext, taxSummary, isBangla)
                }
            }
            onResult(res)
        }
    }

    private data class BaseDataBundle(
        val accounts: List<AccountEntity>,
        val transactions: List<TransactionEntity>,
        val vaultItems: List<FamilyVaultItemEntity>,
        val settings: UserSettingsState
    )

    private data class SyncMeta(
        val syncing: Boolean,
        val lastSyncError: String?,
        val pendingCount: Int,
        val conflicts: List<SyncConflictEntity>,
        val user: FirebaseUser?
    )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as BankTrackerApp
                BankTrackerViewModel(
                    appContext = app.applicationContext,
                    repository = app.repository,
                    preferences = app.preferences,
                    syncEngine = app.syncEngine
                )
            }
        }
    }
}
