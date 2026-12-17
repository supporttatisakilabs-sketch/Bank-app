package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.util.AccountMetricsAndStatement
import com.example.util.BanglaFormatters
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDetailScreen(
    account: AccountEntity?,
    transactions: List<TransactionEntity>,
    isBangla: Boolean,
    hideBalances: Boolean = false,
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    onEditAccount: (String) -> Unit,
    onDeleteAccount: (String) -> Unit,
    onAddTransaction: (String) -> Unit,
    onEditTransaction: (String, String) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onMarkDpsMonthPaid: (AccountEntity, String, (Boolean) -> Unit) -> Unit,
    onTogglePinned: (String) -> Unit = {},
    onSuppressAutoLock: () -> Unit = {}
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showFullAccountNumber by remember(account?.id) { mutableStateOf(false) }
    var txSearchQuery by remember(account?.id) { mutableStateOf("") }
    var txFilter by remember(account?.id) { mutableStateOf(DetailTxFilter.ALL) }
    var pendingDeleteTxId by remember { mutableStateOf<String?>(null) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }

    if (account == null) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.detail_overview)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = onGoHome, modifier = Modifier.testTag("detail_home_button")) {
                            Icon(Icons.Default.Home, contentDescription = stringResource(R.string.nav_go_home))
                        }
                    }
                )
            }
        ) { inner ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(inner)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(stringResource(R.string.accounts_no_results))
            }
        }
        return
    }

    val isPaidThisMonth = remember(transactions) {
        AccountMetricsAndStatement.isPaidThisMonth(transactions)
    }

    val depositLabel = stringResource(R.string.tx_deposit)
    val withdrawalLabel = stringResource(R.string.tx_withdrawal)
    val filteredTransactions = remember(transactions, txSearchQuery, txFilter, isBangla, depositLabel, withdrawalLabel) {
        val q = txSearchQuery.trim().lowercase()
        transactions.filter { tx ->
            val matchesFilter = when (txFilter) {
                DetailTxFilter.ALL -> true
                DetailTxFilter.DEPOSIT -> tx.txType == TransactionType.DEPOSIT
                DetailTxFilter.WITHDRAWAL -> tx.txType == TransactionType.WITHDRAWAL
                DetailTxFilter.RECEIPT -> tx.attachmentPath.isNotBlank() && File(tx.attachmentPath).exists()
            }
            val dateText = BanglaFormatters.formatDate(tx.transactionDateMillis, isBangla).lowercase()
            val amountText = BanglaFormatters.formatTaka(tx.amount, isBangla).lowercase()
            val typeLabel = (if (tx.txType == TransactionType.DEPOSIT) depositLabel else withdrawalLabel).lowercase()
            val matchesQuery = q.isBlank() ||
                tx.notes.lowercase().contains(q) ||
                dateText.contains(q) ||
                amountText.contains(q) ||
                tx.amount.toLong().toString().contains(q) ||
                typeLabel.contains(q)
            matchesFilter && matchesQuery
        }
    }

    val shareTitle = stringResource(R.string.detail_share_statement)
    val dupMsg = stringResource(R.string.dps_duplicate_month_msg)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(account.nickname, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onTogglePinned(account.id) },
                        modifier = Modifier.testTag("detail_pin_button")
                    ) {
                        Icon(
                            imageVector = if (account.pinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                            contentDescription = stringResource(
                                if (account.pinned) R.string.unpin_account_cd else R.string.pin_account_cd
                            ),
                            tint = if (account.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            onSuppressAutoLock()
                            val statementText = AccountMetricsAndStatement.buildAccountStatementText(
                                account = account,
                                transactions = transactions,
                                isBangla = isBangla,
                                maskBalances = hideBalances
                            )
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "${account.bankName} - ${account.nickname}")
                                putExtra(Intent.EXTRA_TEXT, statementText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, shareTitle))
                        },
                        modifier = Modifier.testTag("detail_share_statement_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = shareTitle,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { onEditAccount(account.id) },
                        modifier = Modifier.testTag("detail_edit_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.detail_edit))
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("detail_more_menu_button")
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.detail_more_actions_cd))
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.nav_go_home)) },
                                leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onGoHome()
                                },
                                modifier = Modifier.testTag("detail_home_button")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.detail_delete), color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                },
                                onClick = {
                                    showOverflowMenu = false
                                    showDeleteConfirm = true
                                },
                                modifier = Modifier.testTag("detail_delete_button")
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                AccountDetailEmeraldHeroCard(
                    account = account,
                    transactions = transactions,
                    isBangla = isBangla,
                    hideBalances = hideBalances,
                    showFullAccountNumber = showFullAccountNumber,
                    onToggleShowAccountNumber = { showFullAccountNumber = !showFullAccountNumber },
                    onCopiedMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                )
            }

            item {
                AccountDetailCalculatorCard(
                    account = account,
                    transactions = transactions,
                    isBangla = isBangla,
                    hideBalances = hideBalances,
                    isPaidThisMonth = isPaidThisMonth,
                    onMarkDpsMonthPaid = { acc, note ->
                        onMarkDpsMonthPaid(acc, note) { inserted ->
                            if (!inserted) {
                                scope.launch { snackbarHostState.showSnackbar(dupMsg) }
                            }
                        }
                    }
                )
            }

            item {
                AccountDetailTxSectionHeader(
                    hasTransactions = transactions.isNotEmpty(),
                    txSearchQuery = txSearchQuery,
                    onSearchQueryChange = { txSearchQuery = it },
                    txFilter = txFilter,
                    onFilterChange = { txFilter = it },
                    filteredTransactions = filteredTransactions,
                    isBangla = isBangla,
                    hideBalances = hideBalances,
                    onAddTransactionClick = { onAddTransaction(account.id) }
                )
            }

            if (transactions.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.tx_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
            } else if (filteredTransactions.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.accounts_no_results),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 10.dp)
                    )
                }
            } else {
                items(filteredTransactions, key = { it.id }) { tx ->
                    AccountDetailTxCard(
                        tx = tx,
                        depositLabel = depositLabel,
                        withdrawalLabel = withdrawalLabel,
                        isBangla = isBangla,
                        hideBalances = hideBalances,
                        onPreviewReceipt = { previewImagePath = it },
                        onEditClick = { onEditTransaction(account.id, tx.id) },
                        onDeleteClick = { pendingDeleteTxId = tx.id }
                    )
                }
            }
        }
    }

    AccountDetailDialogs(
        showDeleteAccountConfirm = showDeleteConfirm,
        onDismissDeleteAccount = { showDeleteConfirm = false },
        onConfirmDeleteAccount = {
            showDeleteConfirm = false
            onDeleteAccount(account.id)
        },
        pendingDeleteTxId = pendingDeleteTxId,
        onDismissDeleteTx = { pendingDeleteTxId = null },
        onConfirmDeleteTx = { txId ->
            pendingDeleteTxId = null
            onDeleteTransaction(txId)
        },
        previewImagePath = previewImagePath,
        onDismissPreviewImage = { previewImagePath = null }
    )
}
