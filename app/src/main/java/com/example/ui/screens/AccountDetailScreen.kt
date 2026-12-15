package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountDetailScreen(
    account: AccountEntity?,
    transactions: List<TransactionEntity>,
    isBangla: Boolean,
    onBack: () -> Unit,
    onEditAccount: (String) -> Unit,
    onDeleteAccount: (String) -> Unit,
    onAddTransaction: (String) -> Unit,
    onEditTransaction: (String, String) -> Unit,
    onDeleteTransaction: (String) -> Unit,
    onMarkDpsMonthPaid: (AccountEntity, String, (Boolean) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }

    if (account == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.detail_overview)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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

    Scaffold(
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
                        onClick = { onEditAccount(account.id) },
                        modifier = Modifier.testTag("detail_edit_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.detail_edit))
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("detail_delete_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.detail_delete))
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Account Metadata Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = account.bankName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = stringResource(
                                    R.string.accounts_last4_masked,
                                    BanglaFormatters.toLocalizedDigits(account.last4Digits, isBangla)
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "${accountTypeLabel(account.accountType)} • ${holderLabel(account.accountHolder)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (account.branch.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.detail_branch, account.branch),
                                style = MaterialTheme.typography.bodyMedium
                            )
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
                        val progress = if (dps.tenureMonths > 0) {
                            (dps.paidInstallments.toFloat() / dps.tenureMonths.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.dps_calc_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                                Text(
                                    text = stringResource(
                                        R.string.dps_paid_vs_remaining,
                                        BanglaFormatters.formatInt(dps.paidInstallments, isBangla),
                                        BanglaFormatters.formatInt(dps.remainingInstallments, isBangla)
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                ProjectionRow(
                                    label = stringResource(R.string.dps_total_deposited),
                                    value = BanglaFormatters.formatTaka(dps.projectedTotalDeposited, isBangla)
                                )
                                ProjectionRow(
                                    label = stringResource(R.string.dps_expected_profit),
                                    value = BanglaFormatters.formatTaka(dps.expectedProfit, isBangla)
                                )
                                ProjectionRow(
                                    label = stringResource(R.string.dps_maturity_receivable),
                                    value = BanglaFormatters.formatTaka(dps.maturityReceivable, isBangla),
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
                                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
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
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.fdr_calc_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                ProjectionRow(
                                    label = stringResource(R.string.fdr_principal),
                                    value = BanglaFormatters.formatTaka(fdr.principal, isBangla)
                                )
                                ProjectionRow(
                                    label = stringResource(R.string.fdr_gross_interest),
                                    value = BanglaFormatters.formatTaka(fdr.grossInterest, isBangla)
                                )
                                ProjectionRow(
                                    label = stringResource(
                                        R.string.fdr_tax_excise_deduction,
                                        BanglaFormatters.formatPercent(account.taxExciseRate, isBangla)
                                    ),
                                    value = "-${BanglaFormatters.formatTaka(fdr.taxAndExciseDeduction, isBangla)}"
                                )
                                ProjectionRow(
                                    label = stringResource(R.string.fdr_net_profit),
                                    value = BanglaFormatters.formatTaka(fdr.netProfit, isBangla)
                                )
                                ProjectionRow(
                                    label = stringResource(R.string.fdr_net_maturity),
                                    value = BanglaFormatters.formatTaka(fdr.netMaturityReceivable, isBangla),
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
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.accounts_current_balance),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = BanglaFormatters.formatTaka(bal, isBangla),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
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

            if (transactions.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.tx_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            } else {
                items(transactions, key = { it.id }) { tx ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (tx.txType == TransactionType.DEPOSIT) {
                                        stringResource(R.string.tx_deposit)
                                    } else {
                                        stringResource(R.string.tx_withdrawal)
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
                                            Icons.Default.ReceiptLong,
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
                                    text = (if (tx.txType == TransactionType.DEPOSIT) "+" else "-") +
                                        BanglaFormatters.formatTaka(tx.amount, isBangla),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row {
                                    IconButton(onClick = { onEditTransaction(account.id, tx.id) }) {
                                        Icon(
                                            Icons.Default.Edit,
                                            contentDescription = stringResource(R.string.detail_edit),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { onDeleteTransaction(tx.id) }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = stringResource(R.string.detail_delete),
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
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (highlight) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.SemiBold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
