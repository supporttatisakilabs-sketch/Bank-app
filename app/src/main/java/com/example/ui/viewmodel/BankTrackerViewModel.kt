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
import com.example.data.local.AppLanguage
import com.example.data.local.SyncConflictEntity
import com.example.data.local.SyncIndicatorState
import com.example.data.local.TransactionEntity
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.UserSettingsState
import com.example.data.remote.BankSyncEngine
import com.example.data.repository.BankRepository
import com.example.ui.theme.ThemeMode
import com.example.util.BackupManager
import com.example.util.FinancialCalculator
import com.example.util.PdfPortfolioGenerator
import com.example.util.PortfolioSummary
import com.example.util.SecurityUtils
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

data class BankTrackerUiState(
    val accounts: List<AccountEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val summary: PortfolioSummary = FinancialCalculator.buildPortfolioSummary(emptyList(), emptyList()),
    val settings: UserSettingsState = UserSettingsState(),
    val syncIndicator: SyncIndicatorState = SyncIndicatorState.OfflineOnly,
    val conflicts: List<SyncConflictEntity> = emptyList(),
    val sampleAccountCount: Int = 0,
    val currentUserEmail: String? = null,
    val isSignedIn: Boolean = false,
    val isLocked: Boolean = false,
    val incomingSharedSms: String? = null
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
    private var lockInitialized = false

    private val baseDataFlow = combine(
        repository.activeAccounts,
        repository.activeTransactions,
        preferences.settingsFlow,
        repository.sampleAccountCount
    ) { accounts, transactions, settings, sampleCount ->
        Quad(accounts, transactions, settings, sampleCount)
    }

    private val syncMetaFlow = combine(
        syncEngine.isSyncing,
        repository.pendingUploadCount,
        repository.conflicts,
        Firebase.auth.userFlow()
    ) { syncing, pendingCount, conflicts, user ->
        SyncMeta(syncing, pendingCount, conflicts, user)
    }

    val uiState: StateFlow<BankTrackerUiState> = combine(
        baseDataFlow,
        syncMetaFlow,
        _isLocked,
        _incomingSharedSms
    ) { base, syncMeta, locked, sharedSms ->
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
        val summary = FinancialCalculator.buildPortfolioSummary(base.accounts, base.transactions)
        BankTrackerUiState(
            accounts = base.accounts,
            transactions = base.transactions,
            summary = summary,
            settings = base.settings,
            syncIndicator = indicator,
            conflicts = syncMeta.conflicts,
            sampleAccountCount = base.sampleCount,
            currentUserEmail = syncMeta.user?.email,
            isSignedIn = syncMeta.user != null,
            isLocked = locked,
            incomingSharedSms = sharedSms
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
            onDone()
        }
    }

    fun deleteAccount(accountId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteAccount(accountId)
            onDone()
        }
    }

    fun saveTransaction(tx: TransactionEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveTransaction(tx)
            onDone()
        }
    }

    fun deleteTransaction(txId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteTransaction(txId)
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
            onResult(inserted)
        }
    }

    fun clearSampleData() {
        viewModelScope.launch {
            repository.clearSampleData()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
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
                ReminderNotificationWorker.scheduleDailyMorning(appContext)
            } else {
                ReminderNotificationWorker.cancel(appContext)
            }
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

    fun verifyPinAndUnlock(pin: String): Boolean {
        val s = uiState.value.settings
        val valid = SecurityUtils.verifyPin(pin, s.pinHash, s.pinSalt)
        if (valid) _isLocked.value = false
        return valid
    }

    fun unlockWithBiometric() {
        _isLocked.value = false
    }

    fun lockOnResumeIfConfigured() {
        if (uiState.value.settings.isPinLockEnabled) {
            _isLocked.value = true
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

    fun exportPdfToUri(uri: Uri, isBangla: Boolean, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val (accounts, txs) = repository.getSnapshotForBackup()
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        PdfPortfolioGenerator.writePortfolioPdf(appContext, out, accounts, txs, isBangla)
                    } ?: error("Cannot open output stream")
                }
            }
            onResult(result)
        }
    }

    fun generateSharePdfUri(isBangla: Boolean, onResult: (Result<Uri>) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val (accounts, txs) = repository.getSnapshotForBackup()
                    PdfPortfolioGenerator.generateShareablePdfUri(appContext, accounts, txs, isBangla)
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
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        BackupManager.writeJsonBackup(out, accounts, txs)
                    } ?: error("Cannot open output stream")
                }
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
                    repository.restoreFromBackup(payload.accounts, payload.transactions)
                    payload.accounts.size to payload.transactions.size
                }
            }
            onResult(result)
        }
    }

    private data class Quad(
        val accounts: List<AccountEntity>,
        val transactions: List<TransactionEntity>,
        val settings: UserSettingsState,
        val sampleCount: Int
    )

    private data class SyncMeta(
        val syncing: Boolean,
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
