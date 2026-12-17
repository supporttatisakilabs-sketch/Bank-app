package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.directory.BangladeshBankCatalog
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.local.maskedLast4
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator
import kotlinx.coroutines.launch
import java.io.File

private enum class DetailTxFilter {
    ALL,
    DEPOSIT,
    WITHDRAWAL,
    RECEIPT
}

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
    onTogglePinned: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showDeleteConfirm by remember { mutableStateOf(false) }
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

    val currentMonthKey = remember { BanglaFormatters.monthKey(System.currentTimeMillis()) }
    val isPaidThisMonth = remember(transactions, currentMonthKey) {
        transactions.any {
            !it.deleted && it.txType == TransactionType.DEPOSIT &&
                (it.installmentMonthKey == currentMonthKey ||
                    BanglaFormatters.monthKey(it.transactionDateMillis) == currentMonthKey)
        }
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

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(account.nickname) },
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
                            contentDescription = if (account.pinned) {
                                stringResource(R.string.unpin_account_cd)
                            } else {
                                stringResource(R.string.pin_account_cd)
                            },
                            tint = if (account.pinned) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    IconButton(
                        onClick = onGoHome,
                        modifier = Modifier.testTag("detail_home_button")
                    ) {
                        Icon(Icons.Default.Home, contentDescription = stringResource(R.string.nav_go_home))
                    }
                    IconButton(
                        onClick = { onEditAccount(account.id) },
                        modifier = Modifier.testTag("detail_edit_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.detail_edit))
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("detail_delete_button")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.detail_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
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
            // Account Metadata Card
            item {
                val routingInfo = remember(account.bankName, account.branch) {
                    BangladeshBankCatalog.resolveRoutingInfo(account.bankName, account.branch)
                }
                val copiedMsg = stringResource(R.string.detail_copied_account_number)
                val clipboardLabel = stringResource(R.string.detail_account_number_label)
                val last4 = account.maskedLast4()
                val displayedAccountNo = if (showFullAccountNumber) {
                    BanglaFormatters.toLocalizedDigits(account.last4Digits, isBangla)
                } else {
                    val localizedLast4 = BanglaFormatters.toLocalizedDigits(last4, isBangla)
                    if (account.last4Digits.length > 4) "•••• •••• $localizedLast4" else "•••• $localizedLast4"
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = account.bankName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${accountTypeLabel(account.accountType)} • ${holderLabel(account.accountHolder)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )

                        // Account Number Card Row with Show/Hide + One-Tap Copy
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = clipboardLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = displayedAccountNo,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("detail_account_number_text")
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { showFullAccountNumber = !showFullAccountNumber },
                                        modifier = Modifier.testTag("detail_toggle_account_no_button")
                                    ) {
                                        Icon(
                                            imageVector = if (showFullAccountNumber) {
                                                Icons.Default.VisibilityOff
                                            } else {
                                                Icons.Default.Visibility
                                            },
                                            contentDescription = if (showFullAccountNumber) {
                                                stringResource(R.string.detail_hide_account_number)
                                            } else {
                                                stringResource(R.string.detail_show_account_number)
                                            },
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText(clipboardLabel, account.last4Digits))
                                            scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
                                        },
                                        modifier = Modifier.testTag("detail_copy_account_no_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = stringResource(R.string.detail_copy_account_number),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        if (account.branch.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.detail_branch, account.branch),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        if (routingInfo.exactRoutingNumber != null || routingInfo.bankPrefix != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (routingInfo.exactRoutingNumber != null) {
                                        stringResource(
                                            R.string.routing_verified_label,
                                            BanglaFormatters.toLocalizedDigits(routingInfo.exactRoutingNumber, isBangla)
                                        )
                                    } else {
                                        stringResource(
                                            R.string.routing_prefix_label,
                                            BanglaFormatters.toLocalizedDigits(routingInfo.bankPrefix!!, isBangla)
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        if (account.nomineeName.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.detail_nominee, account.nomineeName),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.detail_interest_rate,
                                BanglaFormatters.formatPercent(account.interestRate, isBangla)
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.detail_start_date,
                                    BanglaFormatters.formatDate(account.startDateMillis, isBangla)
                                ),
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (account.maturityDateMillis > 0L) {
                                Text(
                                    text = stringResource(
                                        R.string.detail_maturity_date,
                                        BanglaFormatters.formatDate(account.maturityDateMillis, isBangla)
                                    ),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        if ((account.accountType == AccountType.DPS || account.accountType == AccountType.FDR) &&
                            account.tenureMonths > 0
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.form_tenure_years_months,
                                    BanglaFormatters.formatTenureYearsMonths(account.tenureMonths, isBangla)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (account.notes.isNotBlank()) {
                            Text(
                                text = account.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }

            // Account Type Specific Financial Calculator Card
            item {
                when (account.accountType) {
                    AccountType.DPS -> {
                        val dps = FinancialCalculator.calculateDps(account, transactions)
                        val isOverdue = FinancialCalculator.isDpsOverdueThisMonth(account, transactions)
                        val progress = if (dps.tenureMonths > 0) {
                            (dps.paidInstallments.toFloat() / dps.tenureMonths.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val estMaturityExcise = FinancialCalculator.calculateBangladeshExciseDuty(dps.projectedTotalDeposited)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.dps_calc_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isOverdue) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.accounts_overdue_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                                Text(
                                    text = stringResource(
                                        R.string.dps_paid_vs_remaining,
                                        BanglaFormatters.formatInt(dps.paidInstallments, isBangla),
                                        BanglaFormatters.formatInt(dps.remainingInstallments, isBangla)
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                ProjectionRow(
                                    label = stringResource(R.string.dps_total_deposited),
                                    value = BanglaFormatters.formatTakaMaybeMasked(dps.projectedTotalDeposited, isBangla, hideBalances)
                                )
                                ProjectionRow(
                                    label = stringResource(R.string.dps_expected_profit),
                                    value = BanglaFormatters.formatTakaMaybeMasked(dps.expectedProfit, isBangla, hideBalances)
                                )
                                ProjectionRow(
                                    label = stringResource(R.string.dps_bd_excise_est),
                                    value = if (estMaturityExcise == 0.0) {
                                        stringResource(R.string.bd_excise_duty_free)
                                    } else {
                                        BanglaFormatters.formatTakaMaybeMasked(estMaturityExcise, isBangla, hideBalances)
                                    },
                                    valueColor = if (estMaturityExcise > 0.0) MaterialTheme.colorScheme.error else Color.Unspecified
                                )
                                ProjectionRow(
                                    label = stringResource(R.string.dps_maturity_receivable),
                                    value = BanglaFormatters.formatTakaMaybeMasked(dps.maturityReceivable, isBangla, hideBalances),
                                    highlight = true
                                )
                                val noteLabel = stringResource(R.string.dps_mark_month_paid)
                                val dupMsg = stringResource(R.string.dps_duplicate_month_msg)
                                Button(
                                    onClick = {
                                        onMarkDpsMonthPaid(account, noteLabel) { inserted ->
                                            if (!inserted) {
                                                scope.launch { snackbarHostState.showSnackbar(dupMsg) }
                                            }
                                        }
                                    },
                                    enabled = !isPaidThisMonth,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dps_mark_month_paid_button")
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (isPaidThisMonth) stringResource(R.string.home_already_paid_month)
                                        else stringResource(R.string.dps_mark_month_paid)
                                    )
                                }
                            }
                        }
                    }

                    AccountType.FDR -> {
                        val fdr = FinancialCalculator.calculateFdr(account)
                        val yearsCount = ((account.tenureMonths.coerceAtLeast(1) + 11) / 12).coerceAtLeast(1)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.fdr_calc_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                ProjectionRow(
                                    label = stringResource(R.string.fdr_principal),
                                    value = BanglaFormatters.formatTakaMaybeMasked(fdr.principal, isBangla, hideBalances)
                                )
                                ProjectionRow(
                                    label = stringResource(R.string.fdr_gross_interest),
                                    value = BanglaFormatters.formatTakaMaybeMasked(fdr.grossInterest, isBangla, hideBalances)
                                )
                                ProjectionRow(
                                    label = stringResource(
                                        R.string.fdr_source_tax_only,
                                        BanglaFormatters.formatPercent(account.taxExciseRate, isBangla)
                                    ),
                                    value = if (hideBalances) "৳ ••••••" else "-${BanglaFormatters.formatTaka(fdr.sourceTaxDeduction, isBangla)}",
                                    valueColor = if (fdr.sourceTaxDeduction > 0.0) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        Color.Unspecified
                                    }
                                )
                                ProjectionRow(
                                    label = if (fdr.bdTotalExciseDuty > 0.0) {
                                        "${stringResource(R.string.fdr_bd_excise_duty)} (${
                                            stringResource(
                                                R.string.fdr_bd_excise_duty_annual,
                                                BanglaFormatters.formatTakaMaybeMasked(fdr.bdAnnualExciseDuty, isBangla, hideBalances),
                                                BanglaFormatters.formatInt(yearsCount, isBangla)
                                            )
                                        })"
                                    } else {
                                        stringResource(R.string.fdr_bd_excise_duty)
                                    },
                                    value = if (fdr.bdTotalExciseDuty == 0.0) {
                                        stringResource(R.string.bd_excise_duty_free)
                                    } else if (hideBalances) {
                                        "৳ ••••••"
                                    } else {
                                        "-${BanglaFormatters.formatTaka(fdr.bdTotalExciseDuty, isBangla)}"
                                    },
                                    valueColor = if (fdr.bdTotalExciseDuty > 0.0) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        Color.Unspecified
                                    }
                                )
                                ProjectionRow(
                                    label = stringResource(R.string.fdr_net_profit),
                                    value = BanglaFormatters.formatTakaMaybeMasked(fdr.netProfit, isBangla, hideBalances)
                                )
                                ProjectionRow(
                                    label = stringResource(R.string.fdr_net_maturity),
                                    value = BanglaFormatters.formatTakaMaybeMasked(fdr.netMaturityReceivable, isBangla, hideBalances),
                                    highlight = true
                                )
                                Text(
                                    text = if (account.autoRenewal) stringResource(R.string.detail_auto_renewal_yes)
                                    else stringResource(R.string.detail_auto_renewal_no),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    AccountType.SAVINGS, AccountType.CURRENT -> {
                        val bal = FinancialCalculator.calculateLedgerBalance(transactions)
                        val isNeg = bal < 0.0
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.accounts_current_balance),
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    if (isNeg) {
                                        Text(
                                            text = stringResource(R.string.accounts_negative_balance),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Text(
                                    text = BanglaFormatters.formatTakaMaybeMasked(bal, isBangla, hideBalances),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isNeg) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Transaction History Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.tx_history_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = { onAddTransaction(account.id) },
                        modifier = Modifier.testTag("detail_add_tx_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.tx_add_button))
                    }
                }
            }

            if (transactions.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = txSearchQuery,
                            onValueChange = { txSearchQuery = it },
                            placeholder = {
                                Text(
                                    stringResource(R.string.detail_tx_search_hint),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (txSearchQuery.isNotEmpty()) {
                                    IconButton(onClick = { txSearchQuery = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                                    }
                                }
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("detail_tx_search_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = txFilter == DetailTxFilter.ALL,
                                onClick = { txFilter = DetailTxFilter.ALL },
                                label = { Text(stringResource(R.string.detail_filter_all), style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("detail_filter_all")
                            )
                            FilterChip(
                                selected = txFilter == DetailTxFilter.DEPOSIT,
                                onClick = { txFilter = DetailTxFilter.DEPOSIT },
                                label = { Text(stringResource(R.string.detail_filter_deposit), style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("detail_filter_deposit")
                            )
                            FilterChip(
                                selected = txFilter == DetailTxFilter.WITHDRAWAL,
                                onClick = { txFilter = DetailTxFilter.WITHDRAWAL },
                                label = { Text(stringResource(R.string.detail_filter_withdrawal), style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("detail_filter_withdrawal")
                            )
                            FilterChip(
                                selected = txFilter == DetailTxFilter.RECEIPT,
                                onClick = { txFilter = DetailTxFilter.RECEIPT },
                                label = { Text(stringResource(R.string.detail_filter_receipt), style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("detail_filter_receipt")
                            )
                        }

                        val filteredNet = filteredTransactions.sumOf { tx ->
                            if (tx.txType == TransactionType.DEPOSIT) tx.amount else -tx.amount
                        }
                        Text(
                            text = stringResource(
                                R.string.detail_filter_summary,
                                BanglaFormatters.formatInt(filteredTransactions.size, isBangla),
                                BanglaFormatters.formatTakaMaybeMasked(filteredNet, isBangla, hideBalances)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("detail_filter_summary")
                        )
                    }
                }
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
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (tx.txType == TransactionType.DEPOSIT) {
                                        depositLabel
                                    } else {
                                        withdrawalLabel
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (tx.txType == TransactionType.DEPOSIT) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    }
                                )
                                Text(
                                    text = BanglaFormatters.formatDate(tx.transactionDateMillis, isBangla),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (tx.notes.isNotBlank()) {
                                    Text(
                                        text = tx.notes,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (tx.attachmentPath.isNotBlank() && File(tx.attachmentPath).exists()) {
                                    Row(
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .clickable { previewImagePath = tx.attachmentPath },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ReceiptLong,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                        Text(
                                            text = stringResource(R.string.tx_attachment_saved),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (hideBalances) {
                                        "৳ ••••••"
                                    } else {
                                        (if (tx.txType == TransactionType.DEPOSIT) "+" else "-") +
                                            BanglaFormatters.formatTaka(tx.amount, isBangla)
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (tx.txType == TransactionType.DEPOSIT) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    }
                                )
                                Row {
                                    IconButton(onClick = { onEditTransaction(account.id, tx.id) }) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = stringResource(R.string.detail_edit),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { pendingDeleteTxId = tx.id }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = stringResource(R.string.detail_delete),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.detail_delete_confirm_title)) },
            text = { Text(stringResource(R.string.detail_delete_confirm_msg)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDeleteAccount(account.id)
                }) {
                    Text(stringResource(R.string.detail_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.detail_cancel))
                }
            }
        )
    }

    if (pendingDeleteTxId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteTxId = null },
            title = { Text(stringResource(R.string.detail_delete_tx_title)) },
            text = { Text(stringResource(R.string.detail_delete_tx_msg)) },
            confirmButton = {
                TextButton(onClick = {
                    val txId = pendingDeleteTxId
                    pendingDeleteTxId = null
                    if (txId != null) onDeleteTransaction(txId)
                }) {
                    Text(stringResource(R.string.detail_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTxId = null }) {
                    Text(stringResource(R.string.detail_cancel))
                }
            }
        )
    }

    if (previewImagePath != null) {
        AlertDialog(
            onDismissRequest = { previewImagePath = null },
            confirmButton = {
                TextButton(onClick = { previewImagePath = null }) {
                    Text(stringResource(R.string.detail_cancel))
                }
            },
            text = {
                AsyncImage(
                    model = File(previewImagePath!!),
                    contentDescription = stringResource(R.string.tx_attachment_saved),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Fit
                )
            }
        )
    }
}

@Composable
private fun ProjectionRow(
    label: String,
    value: String,
    highlight: Boolean = false,
    valueColor: Color = Color.Unspecified
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = if (highlight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.SemiBold,
            color = when {
                valueColor != Color.Unspecified -> valueColor
                highlight -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}
