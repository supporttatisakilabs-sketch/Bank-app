package com.example

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.AppLanguage
import com.example.data.local.AccountType
import com.example.data.local.TransactionType
import com.example.ui.components.PinLockScreen
import com.example.ui.screens.AccountDetailScreen
import com.example.ui.screens.AccountFormScreen
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SanchaypatraGoalScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmsParserScreen
import com.example.ui.screens.TransactionFormScreen
import com.example.ui.screens.TransactionLedgerScreen
import com.example.ui.theme.BankTrackerTheme
import com.example.ui.viewmodel.BankTrackerViewModel
import com.example.util.BanglaFormatters
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable data object Home : AppRoute
    @Serializable data object Accounts : AppRoute
    @Serializable data class Reports(val initialTab: Int = 0) : AppRoute
    @Serializable data object Settings : AppRoute
    @Serializable data object TransactionLedger : AppRoute
    @Serializable data object SanchaypatraGoal : AppRoute
    @Serializable data class AccountDetail(val accountId: String) : AppRoute
    @Serializable data class AccountForm(
        val accountId: String? = null,
        val draftBank: String? = null,
        val draftBranch: String? = null,
        val draftType: String? = null,
        val draftAmount: Double? = null,
        val draftTenureMonths: Int? = null,
        val draftRate: Double? = null,
        val draftNickname: String? = null
    ) : AppRoute
    @Serializable data class TransactionForm(
        val accountId: String? = null,
        val txId: String? = null,
        val draftAmount: Double? = null,
        val draftType: String? = null,
        val draftNotes: String? = null
    ) : AppRoute
    @Serializable data class SmsParser(val initialText: String? = null) : AppRoute
}

class MainActivity : AppCompatActivity() {

    private var viewModelRef: BankTrackerViewModel? = null
    private var wasStopped = false
    private var pendingWidgetRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialSharedSms = extractSharedText(intent)
        pendingWidgetRoute = extractWidgetRoute(intent)

        setContent {
            val vm: BankTrackerViewModel = viewModel(factory = BankTrackerViewModel.Factory)
            viewModelRef = vm
            val uiState by vm.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(initialSharedSms) {
                if (!initialSharedSms.isNullOrBlank()) {
                    vm.setIncomingSharedSms(initialSharedSms)
                }
            }

            LaunchedEffect(uiState.settings.screenshotBlocked) {
                if (uiState.settings.screenshotBlocked) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val isBangla = uiState.settings.language == AppLanguage.BN

            BankTrackerTheme(themeMode = uiState.settings.themeMode) {
                if (uiState.isLocked) {
                    val launchBiometric = {
                        showBiometricPrompt(
                            onSuccess = { vm.unlockWithBiometric() }
                        )
                    }
                    LaunchedEffect(uiState.isLocked, uiState.settings.biometricEnabled) {
                        if (uiState.isLocked && uiState.settings.biometricEnabled) {
                            launchBiometric()
                        }
                    }
                    PinLockScreen(
                        isBangla = isBangla,
                        biometricEnabled = uiState.settings.biometricEnabled,
                        onVerifyPin = { pin -> vm.verifyPinAndUnlock(pin) },
                        onRequestBiometric = launchBiometric
                    )
                } else {
                    BankTrackerRoot(
                        vm = vm,
                        isBangla = isBangla,
                        pendingWidgetRoute = pendingWidgetRoute,
                        onClearWidgetRoute = { pendingWidgetRoute = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val sharedText = extractSharedText(intent)
        if (!sharedText.isNullOrBlank()) {
            viewModelRef?.setIncomingSharedSms(sharedText)
        }
        extractWidgetRoute(intent)?.let { route ->
            pendingWidgetRoute = route
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            wasStopped = true
            viewModelRef?.onAppBackgrounded()
        }
    }

    override fun onStart() {
        super.onStart()
        if (wasStopped) {
            wasStopped = false
            if (!isChangingConfigurations) {
                viewModelRef?.lockOnResumeIfConfigured()
            }
        }
    }

    private fun extractSharedText(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            return intent.getStringExtra(Intent.EXTRA_TEXT)
        }
        return null
    }

    private fun extractWidgetRoute(intent: Intent?): String? {
        return intent?.getStringExtra(EXTRA_WIDGET_ROUTE)?.takeIf {
            it == WIDGET_ROUTE_TX_FORM || it == WIDGET_ROUTE_SMS_PARSER
        }
    }

    companion object {
        const val EXTRA_WIDGET_ROUTE = "extra_widget_route"
        const val WIDGET_ROUTE_TX_FORM = "transaction_form"
        const val WIDGET_ROUTE_SMS_PARSER = "sms_parser"
    }

    private fun showBiometricPrompt(onSuccess: () -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }
            }
        )
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.settings_unlock_title))
            .setSubtitle(getString(R.string.settings_unlock_biometric))
            .setNegativeButtonText(getString(R.string.detail_cancel))
            .build()
        prompt.authenticate(promptInfo)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BankTrackerRoot(
    vm: BankTrackerViewModel,
    isBangla: Boolean,
    pendingWidgetRoute: String? = null,
    onClearWidgetRoute: () -> Unit = {}
) {
    val context = LocalContext.current
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showAddSheet by remember { mutableStateOf(false) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination

    val isTopLevel = currentDest?.hasRoute<AppRoute.Home>() == true ||
        currentDest?.hasRoute<AppRoute.Accounts>() == true ||
        currentDest?.hasRoute<AppRoute.Reports>() == true ||
        currentDest?.hasRoute<AppRoute.Settings>() == true

    LaunchedEffect(uiState.incomingSharedSms) {
        val sms = uiState.incomingSharedSms
        if (!sms.isNullOrBlank()) {
            vm.clearIncomingSharedSms()
            navController.navigate(AppRoute.SmsParser(initialText = sms))
        }
    }

    LaunchedEffect(pendingWidgetRoute) {
        when (pendingWidgetRoute) {
            MainActivity.WIDGET_ROUTE_TX_FORM -> {
                onClearWidgetRoute()
                navController.navigate(AppRoute.TransactionForm()) { launchSingleTop = true }
            }
            MainActivity.WIDGET_ROUTE_SMS_PARSER -> {
                onClearWidgetRoute()
                navController.navigate(AppRoute.SmsParser()) { launchSingleTop = true }
            }
        }
    }

    val dupMonthMsg = stringResource(R.string.dps_duplicate_month_msg)
    val paidLabel = stringResource(R.string.dps_mark_month_paid)
    val smsDefaultNote = stringResource(R.string.sms_default_note)
    val batchPaidMsg = stringResource(R.string.batch_dps_paid_snack)
    val batchNoneMsg = stringResource(R.string.batch_dps_none_snack)
    val smsBatchSavedMsg = stringResource(R.string.sms_batch_saved_snack)

    val goHome: () -> Unit = {
        if (!navController.popBackStack<AppRoute.Home>(inclusive = false)) {
            navController.navigate(AppRoute.Home) {
                launchSingleTop = true
            }
        }
    }
    val navigateTopLevel: (AppRoute) -> Unit = { route ->
        if (route == AppRoute.Home) {
            goHome()
        } else {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = route !is AppRoute.Reports || route.initialTab == 0
                }
                launchSingleTop = true
                restoreState = route !is AppRoute.Reports || route.initialTab == 0
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail && isTopLevel) {
                NavigationRail(
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    NavigationRailItem(
                        selected = currentDest?.hasRoute<AppRoute.Home>() == true,
                        onClick = goHome,
                        icon = { Icon(Icons.Default.Home, contentDescription = stringResource(R.string.nav_home), modifier = Modifier.size(20.dp)) },
                        label = { Text(stringResource(R.string.nav_home), style = MaterialTheme.typography.labelSmall) }
                    )
                    NavigationRailItem(
                        selected = currentDest?.hasRoute<AppRoute.Accounts>() == true,
                        onClick = { navigateTopLevel(AppRoute.Accounts) },
                        icon = { Icon(Icons.Default.AccountBalance, contentDescription = stringResource(R.string.nav_accounts), modifier = Modifier.size(20.dp)) },
                        label = { Text(stringResource(R.string.nav_accounts), style = MaterialTheme.typography.labelSmall) }
                    )
                    NavigationRailItem(
                        selected = false,
                        onClick = { showAddSheet = true },
                        icon = { Icon(Icons.Default.AddCircle, contentDescription = stringResource(R.string.nav_add), modifier = Modifier.size(20.dp)) },
                        label = { Text(stringResource(R.string.nav_add), style = MaterialTheme.typography.labelSmall) }
                    )
                    NavigationRailItem(
                        selected = currentDest?.hasRoute<AppRoute.Reports>() == true,
                        onClick = { navigateTopLevel(AppRoute.Reports()) },
                        icon = { Icon(Icons.Default.Assessment, contentDescription = stringResource(R.string.nav_reports), modifier = Modifier.size(20.dp)) },
                        label = { Text(stringResource(R.string.nav_reports), style = MaterialTheme.typography.labelSmall) }
                    )
                    NavigationRailItem(
                        selected = currentDest?.hasRoute<AppRoute.Settings>() == true,
                        onClick = { navigateTopLevel(AppRoute.Settings) },
                        icon = { Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.nav_settings), modifier = Modifier.size(20.dp)) },
                        label = { Text(stringResource(R.string.nav_settings), style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!useNavRail && isTopLevel) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NavigationBarItem(
                                selected = currentDest?.hasRoute<AppRoute.Home>() == true,
                                onClick = goHome,
                                icon = { Icon(Icons.Default.Home, contentDescription = stringResource(R.string.nav_home), modifier = Modifier.size(20.dp)) },
                                label = { Text(stringResource(R.string.nav_home), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_tab_home")
                            )
                            NavigationBarItem(
                                selected = currentDest?.hasRoute<AppRoute.Accounts>() == true,
                                onClick = { navigateTopLevel(AppRoute.Accounts) },
                                icon = { Icon(Icons.Default.AccountBalance, contentDescription = stringResource(R.string.nav_accounts), modifier = Modifier.size(20.dp)) },
                                label = { Text(stringResource(R.string.nav_accounts), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_tab_accounts")
                            )
                            NavigationBarItem(
                                selected = false,
                                onClick = { showAddSheet = true },
                                icon = {
                                    Icon(
                                        Icons.Default.AddCircle,
                                        contentDescription = stringResource(R.string.nav_add),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_add), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_tab_add")
                            )
                            NavigationBarItem(
                                selected = currentDest?.hasRoute<AppRoute.Reports>() == true,
                                onClick = { navigateTopLevel(AppRoute.Reports()) },
                                icon = { Icon(Icons.Default.Assessment, contentDescription = stringResource(R.string.nav_reports), modifier = Modifier.size(20.dp)) },
                                label = { Text(stringResource(R.string.nav_reports), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_tab_reports")
                            )
                            NavigationBarItem(
                                selected = currentDest?.hasRoute<AppRoute.Settings>() == true,
                                onClick = { navigateTopLevel(AppRoute.Settings) },
                                icon = { Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.nav_settings), modifier = Modifier.size(20.dp)) },
                                label = { Text(stringResource(R.string.nav_settings), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_tab_settings")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoute.Home,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 840.dp)
                    ) {
                        composable<AppRoute.Home> {
                            val snoozeMsgTemplate = stringResource(R.string.home_snoozed_snack)
                            HomeScreen(
                                uiState = uiState,
                                isBangla = isBangla,
                                onSyncPillClick = { navigateTopLevel(AppRoute.Settings) },
                                onAccountClick = { id -> navController.navigate(AppRoute.AccountDetail(id)) },
                                onAddAccountClick = { navController.navigate(AppRoute.AccountForm()) },
                                onPasteSmsClick = { navController.navigate(AppRoute.SmsParser()) },
                                onOpenReportsCalendar = { navigateTopLevel(AppRoute.Reports()) },
                                onSetSavingsGoal = { target -> vm.setSavingsGoalTarget(target) },
                                onSnoozeReminder = { accountId, days ->
                                    vm.snoozeReminder(accountId, days)
                                    val msg = String.format(
                                        snoozeMsgTemplate,
                                        BanglaFormatters.formatInt(days, isBangla)
                                    )
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onQuickMarkDpsPaid = { account ->
                                    vm.markDpsInstallmentPaidThisMonth(account, paidLabel) { inserted ->
                                        if (!inserted) {
                                            scope.launch { snackbarHostState.showSnackbar(dupMonthMsg) }
                                        }
                                    }
                                },
                                onToggleHideBalances = {
                                    vm.setHideBalances(!uiState.settings.hideBalances)
                                },
                                onOpenLedger = { navController.navigate(AppRoute.TransactionLedger) },
                                onOpenSanchaypatraGoal = { navController.navigate(AppRoute.SanchaypatraGoal) },
                                onOpenAccountFromRouting = { bank, branch ->
                                    navController.navigate(AppRoute.AccountForm(draftBank = bank, draftBranch = branch))
                                },
                                onSaveCustomBranch = vm::saveCustomBranch,
                                onDeleteCustomBranch = vm::deleteCustomBranch,
                                onSelectMemberProfile = vm::setSelectedMemberProfile,
                                onBatchPayDueDps = { items ->
                                    vm.payBatchDpsInstallments(items, paidLabel) { count ->
                                        val msg = if (count > 0) {
                                            String.format(batchPaidMsg, BanglaFormatters.formatInt(count, isBangla))
                                        } else {
                                            batchNoneMsg
                                        }
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                },
                                onOpenTaxVaultTab = { navigateTopLevel(AppRoute.Reports(initialTab = 2)) },
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }

                        composable<AppRoute.Accounts> {
                            AccountsScreen(
                                uiState = uiState,
                                isBangla = isBangla,
                                onAccountClick = { id -> navController.navigate(AppRoute.AccountDetail(id)) },
                                onAddAccountClick = { navController.navigate(AppRoute.AccountForm()) },
                                onQuickAddTransaction = { accId ->
                                    navController.navigate(AppRoute.TransactionForm(accountId = accId))
                                },
                                onQuickMarkDpsPaid = { account ->
                                    vm.markDpsInstallmentPaidThisMonth(account, paidLabel) { inserted ->
                                        if (!inserted) {
                                            scope.launch { snackbarHostState.showSnackbar(dupMonthMsg) }
                                        }
                                    }
                                },
                                onTogglePinned = vm::toggleAccountPinned,
                                onSelectMemberProfile = vm::setSelectedMemberProfile
                            )
                        }

                        composable<AppRoute.Reports> { backStackEntry ->
                            val route = backStackEntry.toRoute<AppRoute.Reports>()
                            ReportsScreen(
                                uiState = uiState,
                                isBangla = isBangla,
                                initialTab = route.initialTab,
                                onAccountClick = { id -> navController.navigate(AppRoute.AccountDetail(id)) },
                                onExportPdfToUri = vm::exportPdfToUri,
                                onGenerateSharePdfUri = vm::generateSharePdfUri,
                                onExportTaxPdfToUri = vm::exportTaxPdfToUri,
                                onExportTaxCsvToUri = vm::exportTaxCsvToUri,
                                onGenerateShareTaxPdfUri = vm::generateShareTaxPdfUri,
                                onToggleEtin = vm::setHasEtinCertificate,
                                onQuickUpdateNominee = vm::updateAccountNominee,
                                onSaveVaultItem = vm::saveVaultItem,
                                onDeleteVaultItem = vm::deleteVaultItem,
                                onSuppressAutoLock = vm::suppressNextAutoLock,
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }

                        composable<AppRoute.Settings> {
                            SettingsScreen(
                                uiState = uiState,
                                isBangla = isBangla,
                                onLanguageChange = vm::setLanguage,
                                onThemeModeChange = vm::setThemeMode,
                                onNotificationsChange = vm::setNotificationsEnabled,
                                onReminderHourChange = vm::setReminderHourOfDay,
                                onClearSnooze = vm::clearReminderSnooze,
                                onClearAllSnoozes = vm::clearAllReminderSnoozes,
                                onHideBalancesChange = vm::setHideBalances,
                                onScreenshotBlockedChange = vm::setScreenshotBlocked,
                                onAutoLockTimeoutChange = vm::setAutoLockTimeoutMinutes,
                                onDefaultTaxRateChange = vm::setDefaultSourceTaxRate,
                                onVerifyCurrentPin = vm::verifyCurrentPin,
                                onSetPin = vm::setPin,
                                onDisablePin = vm::disablePin,
                                onLockNow = vm::lockNow,
                                onBiometricChange = vm::setBiometricEnabled,
                                onManualSync = vm::triggerManualSync,
                                onBeforeSignOut = vm::stopRemoteListenersBeforeSignOut,
                                onResolveConflictKeepLocal = vm::resolveConflictKeepLocal,
                                onResolveConflictKeepCloud = vm::resolveConflictKeepCloud,
                                onExportCsv = vm::exportCsvToUri,
                                onExportJson = vm::exportJsonToUri,
                                onImportJson = vm::importJsonFromUri,
                                onSuppressAutoLock = vm::suppressNextAutoLock,
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }

                        composable<AppRoute.AccountDetail> { backStackEntry ->
                            val route = backStackEntry.toRoute<AppRoute.AccountDetail>()
                            val account = uiState.allAccounts.firstOrNull { it.id == route.accountId }
                            val accountTx = uiState.allTransactions.filter { it.accountId == route.accountId }
                            AccountDetailScreen(
                                account = account,
                                transactions = accountTx,
                                isBangla = isBangla,
                                hideBalances = uiState.settings.hideBalances,
                                onBack = { navController.popBackStack() },
                                onGoHome = goHome,
                                onEditAccount = { id -> navController.navigate(AppRoute.AccountForm(id)) },
                                onDeleteAccount = { id ->
                                    vm.deleteAccount(id) { navController.popBackStack() }
                                },
                                onAddTransaction = { accId ->
                                    navController.navigate(AppRoute.TransactionForm(accountId = accId))
                                },
                                onEditTransaction = { accId, txId ->
                                    navController.navigate(AppRoute.TransactionForm(accountId = accId, txId = txId))
                                },
                                onDeleteTransaction = { txId -> vm.deleteTransaction(txId) },
                                onMarkDpsMonthPaid = { acc, note, cb ->
                                    vm.markDpsInstallmentPaidThisMonth(acc, note, cb)
                                },
                                onTogglePinned = vm::toggleAccountPinned,
                                onSuppressAutoLock = vm::suppressNextAutoLock,
                                onRenewAccount = vm::renewAccount,
                                onEncashCloseAccount = vm::encashAndCloseAccount,
                                onReopenAccount = { id -> vm.reopenAccount(id) },
                                onNavigateToAccount = { newId ->
                                    navController.navigate(AppRoute.AccountDetail(newId))
                                },
                                onReconcileAccount = vm::reconcileAccountBalance
                            )
                        }

                        composable<AppRoute.TransactionLedger> {
                            TransactionLedgerScreen(
                                uiState = uiState,
                                isBangla = isBangla,
                                onBack = { navController.popBackStack() },
                                onAddTransactionClick = { navController.navigate(AppRoute.TransactionForm()) },
                                onEditTransactionClick = { accId, txId ->
                                    navController.navigate(AppRoute.TransactionForm(accountId = accId, txId = txId))
                                },
                                onOpenAccountClick = { accId ->
                                    navController.navigate(AppRoute.AccountDetail(accId))
                                },
                                onExportLedgerPdfToUri = vm::exportFilteredLedgerPdfToUri,
                                onExportLedgerCsvToUri = vm::exportFilteredLedgerCsvToUri,
                                onGenerateShareLedgerPdfUri = vm::generateShareLedgerPdfUri,
                                onSuppressAutoLock = vm::suppressNextAutoLock,
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }

                        composable<AppRoute.SanchaypatraGoal> {
                            SanchaypatraGoalScreen(
                                isBangla = isBangla,
                                defaultSourceTaxRate = uiState.settings.defaultSourceTaxRate,
                                onBack = { navController.popBackStack() },
                                onOpenPrefilledAccountForm = { type, amount, tenure, rate, nicknameHint ->
                                    navController.navigate(
                                        AppRoute.AccountForm(
                                            draftType = type.name,
                                            draftAmount = amount,
                                            draftTenureMonths = tenure,
                                            draftRate = rate,
                                            draftNickname = nicknameHint
                                        )
                                    )
                                }
                            )
                        }

                        composable<AppRoute.AccountForm> { backStackEntry ->
                            val route = backStackEntry.toRoute<AppRoute.AccountForm>()
                            val existing = route.accountId?.let { id ->
                                uiState.allAccounts.firstOrNull { it.id == id }
                            }
                            val draftAccountType = route.draftType?.let { raw ->
                                AccountType.entries.firstOrNull { it.name == raw }
                            }
                            AccountFormScreen(
                                existingAccount = existing,
                                isBangla = isBangla,
                                defaultTaxRate = uiState.settings.defaultSourceTaxRate,
                                draftBank = route.draftBank,
                                draftBranch = route.draftBranch,
                                draftType = draftAccountType,
                                draftAmount = route.draftAmount,
                                draftTenureMonths = route.draftTenureMonths,
                                draftRate = route.draftRate,
                                draftNickname = route.draftNickname,
                                customBranches = uiState.settings.customBranches,
                                onSaveCustomBranch = vm::saveCustomBranch,
                                onDeleteCustomBranch = vm::deleteCustomBranch,
                                onBack = { navController.popBackStack() },
                                onGoHome = goHome,
                                onSave = { entity ->
                                    vm.saveAccount(entity) { navController.popBackStack() }
                                }
                            )
                        }

                        composable<AppRoute.TransactionForm> { backStackEntry ->
                            val route = backStackEntry.toRoute<AppRoute.TransactionForm>()
                            val existingTx = route.txId?.let { id ->
                                uiState.allTransactions.firstOrNull { it.id == id }
                            }
                            val draftType = route.draftType?.let { raw ->
                                TransactionType.entries.firstOrNull { it.name == raw }
                            }
                            TransactionFormScreen(
                                accounts = uiState.allAccounts,
                                initialAccountId = route.accountId,
                                existingTransaction = existingTx,
                                initialAmount = route.draftAmount,
                                initialType = draftType,
                                initialNotes = route.draftNotes,
                                isBangla = isBangla,
                                onBack = { navController.popBackStack() },
                                onGoHome = goHome,
                                onCreateAccountFirst = { navController.navigate(AppRoute.AccountForm()) },
                                onSuppressAutoLock = vm::suppressNextAutoLock,
                                onSave = { tx ->
                                    vm.saveTransaction(tx) {
                                        if (!navController.popBackStack<AppRoute.SmsParser>(inclusive = true)) {
                                            navController.popBackStack()
                                        }
                                    }
                                }
                            )
                        }

                        composable<AppRoute.SmsParser> { backStackEntry ->
                            val route = backStackEntry.toRoute<AppRoute.SmsParser>()
                            SmsParserScreen(
                                accounts = uiState.allAccounts,
                                existingTransactions = uiState.allTransactions,
                                initialSmsText = route.initialText,
                                isBangla = isBangla,
                                onBack = { navController.popBackStack() },
                                onGoHome = goHome,
                                onOpenDraftTransaction = { draft ->
                                    navController.navigate(
                                        AppRoute.TransactionForm(
                                            accountId = draft.matchedAccount?.id,
                                            draftAmount = draft.amount,
                                            draftType = draft.transactionType.name,
                                            draftNotes = smsDefaultNote
                                        )
                                    )
                                },
                                onSaveBatchSmsTransactions = { txs ->
                                    vm.saveBatchSmsTransactions(txs) { savedCount ->
                                        val msg = String.format(
                                            smsBatchSavedMsg,
                                            BanglaFormatters.formatInt(savedCount, isBangla)
                                        )
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                        navController.popBackStack()
                                    }
                                },
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.add_menu_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.add_menu_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))

                ListItem(
                    headlineContent = { Text(stringResource(R.string.add_menu_account_title)) },
                    supportingContent = { Text(stringResource(R.string.add_menu_account_desc)) },
                    leadingContent = {
                        Icon(
                            Icons.Default.AccountBalance,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier
                        .clickable {
                            showAddSheet = false
                            navController.navigate(AppRoute.AccountForm())
                        }
                        .testTag("add_menu_account")
                )

                ListItem(
                    headlineContent = { Text(stringResource(R.string.add_menu_tx_title)) },
                    supportingContent = { Text(stringResource(R.string.add_menu_tx_desc)) },
                    leadingContent = {
                        Icon(
                            Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    modifier = Modifier
                        .clickable {
                            showAddSheet = false
                            navController.navigate(AppRoute.TransactionForm())
                        }
                        .testTag("add_menu_transaction")
                )

                ListItem(
                    headlineContent = { Text(stringResource(R.string.add_menu_sms_title)) },
                    supportingContent = { Text(stringResource(R.string.add_menu_sms_desc)) },
                    leadingContent = {
                        Icon(
                            Icons.Default.Sms,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    },
                    modifier = Modifier
                        .clickable {
                            showAddSheet = false
                            navController.navigate(AppRoute.SmsParser())
                        }
                        .testTag("add_menu_sms")
                )
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}
