package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountHolder
import com.example.data.local.TransactionType
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright
import com.example.ui.viewmodel.BankTrackerUiState
import com.example.util.BanglaFormatters
import com.example.util.LedgerPeriodFilter
import com.example.util.LedgerTypeFilter
import com.example.util.MonthlyPulseAndPaymentCard
import com.example.util.UnifiedLedgerResult
import com.example.util.UnifiedTransactionRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionLedgerScreen(
    uiState: BankTrackerUiState,
    isBangla: Boolean,
    onBack: () -> Unit,
    onAddTransactionClick: () -> Unit,
    onEditTransactionClick: (accountId: String, txId: String) -> Unit,
    onOpenAccountClick: (accountId: String) -> Unit,
    onExportLedgerPdfToUri: (Uri, UnifiedLedgerResult, Boolean, (Result<Unit>) -> Unit) -> Unit = { _, _, _, cb -> cb(Result.success(Unit)) },
    onExportLedgerCsvToUri: (Uri, UnifiedLedgerResult, Boolean, (Result<Unit>) -> Unit) -> Unit = { _, _, _, cb -> cb(Result.success(Unit)) },
    onGenerateShareLedgerPdfUri: (UnifiedLedgerResult, Boolean, (Result<Uri>) -> Unit) -> Unit = { _, _, _ -> },
    onSuppressAutoLock: () -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val hideBalances = uiState.settings.hideBalances
    var query by remember { mutableStateOf("") }
    var periodFilter by remember { mutableStateOf(LedgerPeriodFilter.ALL) }
    var typeFilter by remember { mutableStateOf(LedgerTypeFilter.ALL) }
    var holderFilter by remember(uiState.settings.selectedMemberProfile) {
        mutableStateOf(uiState.settings.selectedMemberProfile)
    }

    val ledgerResult = remember(
        uiState.allAccounts,
        uiState.allTransactions,
        query,
        periodFilter,
        typeFilter,
        holderFilter
    ) {
        MonthlyPulseAndPaymentCard.filterUnifiedTransactions(
            accounts = uiState.allAccounts,
            transactions = uiState.allTransactions,
            query = query,
            periodFilter = periodFilter,
            typeFilter = typeFilter,
            holderFilter = holderFilter
        )
    }

    val savedMsg = stringResource(R.string.ledger_export_saved)
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
        onResult = { uri ->
            if (uri != null) {
                onExportLedgerPdfToUri(uri, ledgerResult, isBangla) { res ->
                    res.onSuccess { onShowMessage(savedMsg) }
                        .onFailure { onShowMessage(it.localizedMessage ?: "Export error") }
                }
            }
        }
    )
    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
        onResult = { uri ->
            if (uri != null) {
                onExportLedgerCsvToUri(uri, ledgerResult, isBangla) { res ->
                    res.onSuccess { onShowMessage(savedMsg) }
                        .onFailure { onShowMessage(it.localizedMessage ?: "Export error") }
                }
            }
        }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.ledger_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("ledger_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (ledgerResult.rows.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                onSuppressAutoLock()
                                saveCsvLauncher.launch("ledger_statement.csv")
                            },
                            modifier = Modifier.testTag("ledger_export_csv_btn")
                        ) {
                            Icon(
                                Icons.Default.TableChart,
                                contentDescription = stringResource(R.string.ledger_export_csv_cd)
                            )
                        }
                        IconButton(
                            onClick = {
                                onSuppressAutoLock()
                                savePdfLauncher.launch("ledger_statement.pdf")
                            },
                            modifier = Modifier.testTag("ledger_export_pdf_btn")
                        ) {
                            Icon(
                                Icons.Default.PictureAsPdf,
                                contentDescription = stringResource(R.string.ledger_export_pdf_cd),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                onGenerateShareLedgerPdfUri(ledgerResult, isBangla) { res ->
                                    res.onSuccess { uri ->
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/pdf"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        onSuppressAutoLock()
                                        context.startActivity(Intent.createChooser(shareIntent, savedMsg))
                                    }.onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "Share error")
                                    }
                                }
                            },
                            modifier = Modifier.testTag("ledger_share_pdf_btn")
                        ) {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = stringResource(R.string.ledger_share_pdf_cd)
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddTransactionClick,
                containerColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("ledger_add_tx_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.tx_add_button))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                LedgerSummaryStrip(
                    totalDeposit = ledgerResult.totalDeposit,
                    totalWithdrawal = ledgerResult.totalWithdrawal,
                    netFlow = ledgerResult.netFlow,
                    count = ledgerResult.rows.size,
                    isBangla = isBangla,
                    hideBalances = hideBalances
                )
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.ledger_search_hint),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = stringResource(R.string.accounts_clear_search_cd),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ledger_search_input")
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LedgerPeriodFilter.entries.forEach { period ->
                        FilterChip(
                            selected = periodFilter == period,
                            onClick = { periodFilter = period },
                            label = {
                                Text(
                                    text = when (period) {
                                        LedgerPeriodFilter.THIS_MONTH -> stringResource(R.string.ledger_period_month)
                                        LedgerPeriodFilter.LAST_3_MONTHS -> stringResource(R.string.ledger_period_3m)
                                        LedgerPeriodFilter.THIS_YEAR -> stringResource(R.string.ledger_period_year)
                                        LedgerPeriodFilter.ALL -> stringResource(R.string.ledger_period_all)
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("ledger_period_${period.name.lowercase()}")
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LedgerTypeFilter.entries.forEach { tf ->
                        FilterChip(
                            selected = typeFilter == tf,
                            onClick = { typeFilter = tf },
                            label = {
                                Text(
                                    text = when (tf) {
                                        LedgerTypeFilter.ALL -> stringResource(R.string.ledger_type_all)
                                        LedgerTypeFilter.DEPOSIT -> stringResource(R.string.ledger_type_deposit)
                                        LedgerTypeFilter.WITHDRAWAL -> stringResource(R.string.ledger_type_withdrawal)
                                        LedgerTypeFilter.WITH_RECEIPT -> stringResource(R.string.ledger_type_receipt)
                                    },
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            modifier = Modifier.testTag("ledger_type_${tf.name.lowercase()}")
                        )
                    }
                    AccountHolder.entries.forEach { holder ->
                        FilterChip(
                            selected = holderFilter == holder,
                            onClick = { holderFilter = if (holderFilter == holder) null else holder },
                            label = { Text(holderLabel(holder), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            if (ledgerResult.rows.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = stringResource(R.string.ledger_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(ledgerResult.rows, key = { it.transaction.id }) { row ->
                    UnifiedTransactionItemCard(
                        row = row,
                        isBangla = isBangla,
                        hideBalances = hideBalances,
                        onEditClick = {
                            onEditTransactionClick(row.transaction.accountId, row.transaction.id)
                        },
                        onOpenAccountClick = {
                            onOpenAccountClick(row.transaction.accountId)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LedgerSummaryStrip(
    totalDeposit: Double,
    totalWithdrawal: Double,
    netFlow: Double,
    count: Int,
    isBangla: Boolean,
    hideBalances: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ledger_summary_card"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GoldBright.copy(alpha = 0.55f)),
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(colors = listOf(EmeraldDark, EmeraldPrimary)))
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.ledger_summary_net),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.ledger_summary_count,
                                BanglaFormatters.formatInt(count, isBangla)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = BanglaFormatters.formatTakaMaybeMasked(netFlow, isBangla, hideBalances),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = GoldBright
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(
                            R.string.ledger_summary_in,
                            BanglaFormatters.formatTakaMaybeMasked(totalDeposit, isBangla, hideBalances)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                    Text(
                        text = stringResource(
                            R.string.ledger_summary_out,
                            BanglaFormatters.formatTakaMaybeMasked(totalWithdrawal, isBangla, hideBalances)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun UnifiedTransactionItemCard(
    row: UnifiedTransactionRow,
    isBangla: Boolean,
    hideBalances: Boolean,
    onEditClick: () -> Unit,
    onOpenAccountClick: () -> Unit
) {
    val tx = row.transaction
    val acc = row.account
    val isDeposit = tx.txType == TransactionType.DEPOSIT

    Card(
        onClick = onEditClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ledger_tx_card_${tx.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        shape = RoundedCornerShape(13.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.size(36.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isDeposit) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isDeposit) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                            contentDescription = null,
                            tint = if (isDeposit) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (acc != null) "${acc.nickname} • ${acc.bankName}" else stringResource(R.string.nav_accounts),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = BanglaFormatters.formatDate(tx.transactionDateMillis, isBangla) +
                            if (tx.notes.isNotBlank()) " • ${tx.notes}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (tx.attachmentPath.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.ledger_receipt_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = (if (isDeposit) "+ " else "- ") +
                        BanglaFormatters.formatTakaMaybeMasked(tx.amount, isBangla, hideBalances),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isDeposit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                if (acc != null) {
                    TextButton(
                        onClick = onOpenAccountClick,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.ledger_view_account),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}
