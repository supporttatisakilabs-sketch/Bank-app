package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionType
import com.example.util.BanglaFormatters
import com.example.util.ReconciliationReason
import com.example.util.TaxAndLiquidityCalculator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountReconciliationSheet(
    account: AccountEntity,
    appBalance: Double,
    isBangla: Boolean,
    onDismiss: () -> Unit,
    onConfirmReconcile: (adjustmentType: TransactionType, adjustmentAmount: Double, note: String) -> Unit
) {
    var statementInput by remember(appBalance) {
        mutableStateOf(if (appBalance % 1.0 == 0.0) appBalance.toLong().toString() else appBalance.toString())
    }
    var selectedReason by remember { mutableStateOf(ReconciliationReason.PROFIT_INTEREST) }

    val parsedStmt = remember(statementInput) {
        BanglaFormatters.toAsciiDigits(statementInput)
            .replace(",", "")
            .trim()
            .toDoubleOrNull()
    }
    val preview = remember(appBalance, parsedStmt) {
        parsedStmt?.let { TaxAndLiquidityCalculator.previewReconciliation(appBalance, it) }
    }

    val defaultNote = when (selectedReason) {
        ReconciliationReason.PROFIT_INTEREST -> stringResource(R.string.reconcile_reason_profit)
        ReconciliationReason.BANK_CHARGE_VAT -> stringResource(R.string.reconcile_reason_charge)
        ReconciliationReason.TAX_EXCISE_FEE -> stringResource(R.string.reconcile_reason_tax)
        ReconciliationReason.OTHER_ADJUSTMENT -> stringResource(R.string.reconcile_reason_other)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Balance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = stringResource(R.string.reconcile_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.reconcile_app_balance),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = BanglaFormatters.formatTaka(appBalance, isBangla, showDecimals = true),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            OutlinedTextField(
                value = statementInput,
                onValueChange = { statementInput = it },
                label = { Text(stringResource(R.string.reconcile_stmt_input)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                prefix = { Text("৳ ") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reconcile_stmt_input")
            )

            if (preview != null) {
                val isCredit = preview.adjustmentType == TransactionType.DEPOSIT
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (!preview.hasDifference) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    } else if (isCredit) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (!preview.hasDifference || isCredit) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when {
                            !preview.hasDifference -> stringResource(R.string.reconcile_diff_match)
                            isCredit -> stringResource(
                                R.string.reconcile_diff_credit,
                                BanglaFormatters.formatTaka(preview.adjustmentAmount, isBangla, showDecimals = true)
                            )
                            else -> stringResource(
                                R.string.reconcile_diff_debit,
                                BanglaFormatters.formatTaka(preview.adjustmentAmount, isBangla, showDecimals = true)
                            )
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                if (preview.hasDifference) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReconciliationReason.entries.forEach { reason ->
                            val rLabel = when (reason) {
                                ReconciliationReason.PROFIT_INTEREST -> stringResource(R.string.reconcile_reason_profit)
                                ReconciliationReason.BANK_CHARGE_VAT -> stringResource(R.string.reconcile_reason_charge)
                                ReconciliationReason.TAX_EXCISE_FEE -> stringResource(R.string.reconcile_reason_tax)
                                ReconciliationReason.OTHER_ADJUSTMENT -> stringResource(R.string.reconcile_reason_other)
                            }
                            FilterChip(
                                selected = selectedReason == reason,
                                onClick = { selectedReason = reason },
                                label = { Text(rLabel, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val p = preview ?: return@Button
                    if (p.hasDifference) {
                        onConfirmReconcile(
                            p.adjustmentType,
                            p.adjustmentAmount,
                            "[Reconcile] ${account.nickname}: $defaultNote"
                        )
                    }
                },
                enabled = preview != null && preview.hasDifference,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("reconcile_confirm_button")
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.reconcile_confirm_btn))
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
