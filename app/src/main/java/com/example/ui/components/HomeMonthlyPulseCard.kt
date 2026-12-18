package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.directory.BangladeshBankCatalog
import com.example.ui.theme.GoldAccent
import com.example.util.BanglaFormatters
import com.example.util.MonthlyDepositPulse

@Composable
fun HomeMonthlyPulseCard(
    pulse: MonthlyDepositPulse,
    isBangla: Boolean,
    hideBalances: Boolean,
    onOpenLedger: () -> Unit,
    onBatchPayDueClick: (() -> Unit)? = null
) {
    val allDpsPaid = pulse.activeDpsCount > 0 && pulse.unpaidDpsCount == 0
    val remainingDps = (pulse.expectedMonthlyDpsTotal - pulse.actualMonthlyDpsDeposited).coerceAtLeast(0.0)

    Card(
        onClick = onOpenLedger,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_monthly_pulse_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (allDpsPaid) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            else GoldAccent.copy(alpha = 0.45f)
        ),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (allDpsPaid) Icons.Default.CheckCircle else Icons.Default.TrendingUp,
                        contentDescription = null,
                        tint = if (allDpsPaid) MaterialTheme.colorScheme.primary else GoldAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.home_monthly_pulse_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (pulse.activeDpsCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (allDpsPaid) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        }
                    ) {
                        Text(
                            text = if (allDpsPaid) {
                                stringResource(
                                    R.string.home_monthly_pulse_all_paid,
                                    BanglaFormatters.formatInt(pulse.activeDpsCount, isBangla)
                                )
                            } else {
                                stringResource(
                                    R.string.home_monthly_pulse_dps_count,
                                    BanglaFormatters.formatInt(pulse.paidDpsCount, isBangla),
                                    BanglaFormatters.formatInt(pulse.activeDpsCount, isBangla)
                                )
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (allDpsPaid) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (pulse.activeDpsCount > 0) {
                LinearProgressIndicator(
                    progress = { pulse.completionFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (allDpsPaid) MaterialTheme.colorScheme.primary else GoldAccent
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            R.string.home_monthly_pulse_dps_progress,
                            BanglaFormatters.formatTakaMaybeMasked(pulse.actualMonthlyDpsDeposited, isBangla, hideBalances),
                            BanglaFormatters.formatTakaMaybeMasked(pulse.expectedMonthlyDpsTotal, isBangla, hideBalances)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (pulse.unpaidDpsCount > 0 && remainingDps > 0.0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                R.string.home_monthly_pulse_remaining,
                                BanglaFormatters.formatTakaMaybeMasked(remainingDps, isBangla, hideBalances),
                                BanglaFormatters.formatInt(pulse.unpaidDpsCount, isBangla)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                if (pulse.unpaidDpsCount > 0 && onBatchPayDueClick != null) {
                    OutlinedButton(
                        onClick = onBatchPayDueClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("home_batch_dps_pay_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                R.string.batch_dps_pay_btn,
                                BanglaFormatters.formatInt(pulse.unpaidDpsCount, isBangla)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(
                        R.string.home_monthly_pulse_no_dps,
                        BanglaFormatters.formatTakaMaybeMasked(pulse.totalDepositedThisMonthAllAccounts, isBangla, hideBalances)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun HomeWorkflowShortcutStrip(
    onOpenLedger: () -> Unit,
    onOpenRoutingLookup: () -> Unit,
    onOpenSanchaypatraGoal: () -> Unit,
    onOpenSmsParser: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_workflow_shortcut_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HomeWorkflowTile(
            icon = Icons.Default.ReceiptLong,
            label = stringResource(R.string.home_shortcut_ledger),
            onClick = onOpenLedger,
            modifier = Modifier
                .weight(1f)
                .testTag("home_shortcut_ledger")
        )
        HomeWorkflowTile(
            icon = Icons.Default.Search,
            label = stringResource(R.string.home_shortcut_routing),
            onClick = onOpenRoutingLookup,
            modifier = Modifier
                .weight(1f)
                .testTag("home_shortcut_routing")
        )
        HomeWorkflowTile(
            icon = Icons.Default.Calculate,
            label = stringResource(R.string.home_shortcut_sanchaypatra),
            onClick = onOpenSanchaypatraGoal,
            modifier = Modifier
                .weight(1f)
                .testTag("home_shortcut_sanchaypatra")
        )
        HomeWorkflowTile(
            icon = Icons.Default.Sms,
            label = stringResource(R.string.home_shortcut_sms),
            onClick = onOpenSmsParser,
            modifier = Modifier
                .weight(1f)
                .testTag("home_shortcut_sms")
        )
    }
}

@Composable
private fun HomeWorkflowTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun RoutingLookupResultDialog(
    bankName: String,
    branchName: String,
    isBangla: Boolean,
    onCopiedMessage: (String) -> Unit,
    onOpenAccountForm: (bankName: String, branchName: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val routingInfo = BangladeshBankCatalog.resolveRoutingInfo(bankName, branchName)
    val copyCode = routingInfo.exactRoutingNumber ?: routingInfo.bankPrefix ?: ""
    val copiedTemplate = stringResource(R.string.routing_lookup_copied)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.AccountBalance,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = stringResource(R.string.routing_lookup_result_title),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "$bankName — $branchName",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = when {
                            routingInfo.exactRoutingNumber != null -> stringResource(
                                R.string.routing_lookup_exact,
                                BanglaFormatters.toLocalizedDigits(routingInfo.exactRoutingNumber, isBangla)
                            )
                            routingInfo.bankPrefix != null -> stringResource(
                                R.string.routing_lookup_prefix_only,
                                BanglaFormatters.toLocalizedDigits(routingInfo.bankPrefix, isBangla)
                            )
                            else -> "$bankName — $branchName"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (copyCode.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Routing No", copyCode))
                            onCopiedMessage(
                                String.format(
                                    copiedTemplate,
                                    BanglaFormatters.toLocalizedDigits(copyCode, isBangla),
                                    bankName,
                                    branchName
                                )
                            )
                            onDismiss()
                        }
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.routing_lookup_copy_btn))
                    }
                }
                Button(
                    onClick = {
                        onOpenAccountForm(bankName, branchName)
                        onDismiss()
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.routing_lookup_open_form_btn))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.detail_cancel))
            }
        }
    )
}
