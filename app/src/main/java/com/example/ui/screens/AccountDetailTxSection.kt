package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.util.BanglaFormatters
import java.io.File

enum class DetailTxFilter {
    ALL,
    DEPOSIT,
    WITHDRAWAL,
    RECEIPT
}

@Composable
fun AccountDetailTxSectionHeader(
    hasTransactions: Boolean,
    txSearchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    txFilter: DetailTxFilter,
    onFilterChange: (DetailTxFilter) -> Unit,
    filteredTransactions: List<TransactionEntity>,
    isBangla: Boolean,
    hideBalances: Boolean,
    onAddTransactionClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                onClick = onAddTransactionClick,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("detail_add_tx_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.tx_add_button))
            }
        }

        if (hasTransactions) {
            OutlinedTextField(
                value = txSearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        stringResource(R.string.detail_tx_search_hint),
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (txSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.accounts_clear_search_cd), modifier = Modifier.size(18.dp))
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
                    onClick = { onFilterChange(DetailTxFilter.ALL) },
                    label = { Text(stringResource(R.string.detail_filter_all), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("detail_filter_all")
                )
                FilterChip(
                    selected = txFilter == DetailTxFilter.DEPOSIT,
                    onClick = { onFilterChange(DetailTxFilter.DEPOSIT) },
                    label = { Text(stringResource(R.string.detail_filter_deposit), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("detail_filter_deposit")
                )
                FilterChip(
                    selected = txFilter == DetailTxFilter.WITHDRAWAL,
                    onClick = { onFilterChange(DetailTxFilter.WITHDRAWAL) },
                    label = { Text(stringResource(R.string.detail_filter_withdrawal), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("detail_filter_withdrawal")
                )
                FilterChip(
                    selected = txFilter == DetailTxFilter.RECEIPT,
                    onClick = { onFilterChange(DetailTxFilter.RECEIPT) },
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

@Composable
fun AccountDetailTxCard(
    tx: TransactionEntity,
    depositLabel: String,
    withdrawalLabel: String,
    isBangla: Boolean,
    hideBalances: Boolean,
    onPreviewReceipt: (String) -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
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
                    text = if (tx.txType == TransactionType.DEPOSIT) depositLabel else withdrawalLabel,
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
                    Text(text = tx.notes, style = MaterialTheme.typography.bodySmall)
                }
                if (tx.attachmentPath.isNotBlank() && File(tx.attachmentPath).exists()) {
                    Row(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clickable { onPreviewReceipt(tx.attachmentPath) },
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
                    IconButton(onClick = onEditClick) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = stringResource(R.string.detail_edit),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDeleteClick) {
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

@Composable
fun AccountDetailDialogs(
    showDeleteAccountConfirm: Boolean,
    onDismissDeleteAccount: () -> Unit,
    onConfirmDeleteAccount: () -> Unit,
    pendingDeleteTxId: String?,
    onDismissDeleteTx: () -> Unit,
    onConfirmDeleteTx: (String) -> Unit,
    previewImagePath: String?,
    onDismissPreviewImage: () -> Unit
) {
    if (showDeleteAccountConfirm) {
        AlertDialog(
            onDismissRequest = onDismissDeleteAccount,
            title = { Text(stringResource(R.string.detail_delete_confirm_title)) },
            text = { Text(stringResource(R.string.detail_delete_confirm_msg)) },
            confirmButton = {
                TextButton(onClick = onConfirmDeleteAccount) {
                    Text(stringResource(R.string.detail_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDeleteAccount) {
                    Text(stringResource(R.string.detail_cancel))
                }
            }
        )
    }

    if (pendingDeleteTxId != null) {
        AlertDialog(
            onDismissRequest = onDismissDeleteTx,
            title = { Text(stringResource(R.string.detail_delete_tx_title)) },
            text = { Text(stringResource(R.string.detail_delete_tx_msg)) },
            confirmButton = {
                TextButton(onClick = { onConfirmDeleteTx(pendingDeleteTxId) }) {
                    Text(stringResource(R.string.detail_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDeleteTx) {
                    Text(stringResource(R.string.detail_cancel))
                }
            }
        )
    }

    if (previewImagePath != null) {
        AlertDialog(
            onDismissRequest = onDismissPreviewImage,
            confirmButton = {
                TextButton(onClick = onDismissPreviewImage) {
                    Text(stringResource(R.string.detail_cancel))
                }
            },
            text = {
                AsyncImage(
                    model = File(previewImagePath),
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
