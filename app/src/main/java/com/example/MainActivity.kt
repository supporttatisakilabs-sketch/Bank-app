package com.example

import android.content.Intent
import android.os.Bundle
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ReceiptLong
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.AppLanguage
import com.example.data.local.TransactionType
import com.example.ui.components.PinLockScreen
import com.example.ui.screens.AccountDetailScreen
import com.example.ui.screens.AccountFormScreen
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmsParserScreen
import com.example.ui.screens.TransactionFormScreen
import com.example.ui.theme.BankTrackerTheme
import com.example.ui.viewmodel.BankTrackerViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable data object Home : AppRoute
    @Serializable data object Accounts : AppRoute
    @Serializable data object Reports : AppRoute
    @Serializable data object Settings : AppRoute
    @Serializable data class AccountDetail(val accountId: String) : AppRoute
    @Serializable data class AccountForm(val accountId: String? = null) : AppRoute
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialSharedSms = extractSharedText(intent)

        setContent {
            val vm: BankTrackerViewModel = viewModel(factory = BankTrackerViewModel.Factory)
            viewModelRef = vm
            val uiState by vm.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(initialSharedSms) {
                if (!initialSharedSms.isNullOrBlank()) {
                    vm.setIncomingSharedSms(initialSharedSms)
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
                    BankTrackerRoot(vm = vm, isBangla = isBangla)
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
    }

    override fun onStop() {
        super.onStop()
        wasStopped = true
    }

    override fun onStart() {
        super.onStart()
        if (wasStopped) {
            wasStopped = false
            viewModelRef?.lockOnResumeIfConfigured()
        }
    }

    private fun extractSharedText(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            return intent.getStringExtra(Intent.EXTRA_TEXT)
        }
        return null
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
    isBangla: Boolean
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

    val dupMonthMsg = stringResource(R.string.dps_duplicate_month_msg)
    val paidLabel = stringResource(R.string.dps_mark_month_paid)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail && isTopLevel) {
                NavigationRail(
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    NavigationRailItem(
                        selected = currentDest?.hasRoute<AppRoute.Home>() == true,
                        onClick = {
                            navController.navigate(AppRoute.Home) {
                                popUpTo(AppRoute.Home) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Home, contentDescription = stringResource(R.string.nav_home)) },
                        label = { Text(stringResource(R.string.nav_home)) }
                    )
                    NavigationRailItem(
                        selected = currentDest?.hasRoute<AppRoute.Accounts>() == true,
                        onClick = {
                            navController.navigate(AppRoute.Accounts) {
                                popUpTo(AppRoute.Home) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.AccountBalance, contentDescription = stringResource(R.string.nav_accounts)) },
                        label = { Text(stringResource(R.string.nav_accounts)) }
                    )
                    NavigationRailItem(
                        selected = false,
                        onClick = { showAddSheet = true },
                        icon = { Icon(Icons.Default.AddCircle, contentDescription = stringResource(R.string.nav_add)) },
                        label = { Text(stringResource(R.string.nav_add)) }
                    )
                    NavigationRailItem(
                        selected = currentDest?.hasRoute<AppRoute.Reports>() == true,
                        onClick = {
                            navController.navigate(AppRoute.Reports) {
                                popUpTo(AppRoute.Home) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Assessment, contentDescription = stringResource(R.string.nav_reports)) },
                        label = { Text(stringResource(R.string.nav_reports)) }
                    )
                    NavigationRailItem(
                        selected = currentDest?.hasRoute<AppRoute.Settings>() == true,
                        onClick = {
                            navController.navigate(AppRoute.Settings) {
                                popUpTo(AppRoute.Home) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.nav_settings)) },
                        label = { Text(stringResource(R.string.nav_settings)) }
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
                                onClick = {
                                    navController.navigate(AppRoute.Home) {
                                        popUpTo(AppRoute.Home) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(Icons.Default.Home, contentDescription = stringResource(R.string.nav_home)) },
                                label = { Text(stringResource(R.string.nav_home), maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_home")
                            )
                            NavigationBarItem(
                                selected = currentDest?.hasRoute<AppRoute.Accounts>() == true,
                                onClick = {
                                    navController.navigate(AppRoute.Accounts) {
                                        popUpTo(AppRoute.Home) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(Icons.Default.AccountBalance, contentDescription = stringResource(R.string.nav_accounts)) },
                                label = { Text(stringResource(R.string.nav_accounts), maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_accounts")
                            )
                            NavigationBarItem(
                                selected = false,
                                onClick = { showAddSheet = true },
                                icon = {
                                    Icon(
                                        Icons.Default.AddCircle,
                                        contentDescription = stringResource(R.string.nav_add),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_add), maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_add")
                            )
                            NavigationBarItem(
                                selected = currentDest?.hasRoute<AppRoute.Reports>() == true,
                                onClick = {
                                    navController.navigate(AppRoute.Reports) {
                                        popUpTo(AppRoute.Home) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(Icons.Default.Assessment, contentDescription = stringResource(R.string.nav_reports)) },
                                label = { Text(stringResource(R.string.nav_reports), maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_reports")
                            )
                            NavigationBarItem(
                                selected = currentDest?.hasRoute<AppRoute.Settings>() == true,
                                onClick = {
                                    navController.navigate(AppRoute.Settings) {
                                        popUpTo(AppRoute.Home) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = { Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.nav_settings)) },
                                label = { Text(stringResource(R.string.nav_settings), maxLines = 1) },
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
                            HomeScreen(
                                uiState = uiState,
                                isBangla = isBangla,
                                onSyncPillClick = { navController.navigate(AppRoute.Settings) },
                                onAccountClick = { id -> navController.navigate(AppRoute.AccountDetail(id)) },
                                onQuickMarkDpsPaid = { account ->
                                    vm.markDpsInstallmentPaidThisMonth(account, paidLabel) { inserted ->
                                        if (!inserted) {
                                            scope.launch { snackbarHostState.showSnackbar(dupMonthMsg) }
                                        }
                                    }
                                }
                            )
                        }

                        composable<AppRoute.Accounts> {
                            AccountsScreen(
                                uiState = uiState,
                                isBangla = isBangla,
                                onAccountClick = { id -> navController.navigate(AppRoute.AccountDetail(id)) },
                                onClearSampleData = { vm.clearSampleData() }
                            )
                        }

                        composable<AppRoute.Reports> {
                            ReportsScreen(
                                uiState = uiState,
                                isBangla = isBangla,
                                onExportPdfToUri = vm::exportPdfToUri,
                                onGenerateSharePdfUri = vm::generateSharePdfUri,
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
                                onSetPin = vm::setPin,
                                onDisablePin = vm::disablePin,
                                onBiometricChange = vm::setBiometricEnabled,
                                onBeforeSignOut = vm::stopRemoteListenersBeforeSignOut,
                                onResolveConflictKeepLocal = vm::resolveConflictKeepLocal,
                                onResolveConflictKeepCloud = vm::resolveConflictKeepCloud,
                                onExportCsv = vm::exportCsvToUri,
                                onExportJson = vm::exportJsonToUri,
                                onImportJson = vm::importJsonFromUri,
                                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }

                        composable<AppRoute.AccountDetail> { backStackEntry ->
                            val route = backStackEntry.toRoute<AppRoute.AccountDetail>()
                            val account = uiState.accounts.firstOrNull { it.id == route.accountId }
                            val accountTx = uiState.transactions.filter { it.accountId == route.accountId }
                            AccountDetailScreen(
                                account = account,
                                transactions = accountTx,
                                isBangla = isBangla,
                                onBack = { navController.popBackStack() },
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
                                }
                            )
                        }

                        composable<AppRoute.AccountForm> { backStackEntry ->
                            val route = backStackEntry.toRoute<AppRoute.AccountForm>()
                            val existing = route.accountId?.let { id ->
                                uiState.accounts.firstOrNull { it.id == id }
                            }
                            AccountFormScreen(
                                existingAccount = existing,
                                isBangla = isBangla,
                                onBack = { navController.popBackStack() },
                                onSave = { entity ->
                                    vm.saveAccount(entity) { navController.popBackStack() }
                                }
                            )
                        }

                        composable<AppRoute.TransactionForm> { backStackEntry ->
                            val route = backStackEntry.toRoute<AppRoute.TransactionForm>()
                            val existingTx = route.txId?.let { id ->
                                uiState.transactions.firstOrNull { it.id == id }
                            }
                            val draftType = route.draftType?.let { raw ->
                                TransactionType.entries.firstOrNull { it.name == raw }
                            }
                            TransactionFormScreen(
                                accounts = uiState.accounts,
                                initialAccountId = route.accountId,
                                existingTransaction = existingTx,
                                initialAmount = route.draftAmount,
                                initialType = draftType,
                                initialNotes = route.draftNotes,
                                isBangla = isBangla,
                                onBack = { navController.popBackStack() },
                                onSave = { tx ->
                                    vm.saveTransaction(tx) { navController.popBackStack() }
                                }
                            )
                        }

                        composable<AppRoute.SmsParser> { backStackEntry ->
                            val route = backStackEntry.toRoute<AppRoute.SmsParser>()
                            SmsParserScreen(
                                accounts = uiState.accounts,
                                initialSmsText = route.initialText,
                                isBangla = isBangla,
                                onBack = { navController.popBackStack() },
                                onOpenDraftTransaction = { draft ->
                                    navController.navigate(
                                        AppRoute.TransactionForm(
                                            accountId = draft.matchedAccount?.id,
                                            draftAmount = draft.amount,
                                            draftType = draft.transactionType.name,
                                            draftNotes = "SMS"
                                        )
                                    )
                                }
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
                            Icons.Default.ReceiptLong,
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
