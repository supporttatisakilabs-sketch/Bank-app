package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.AccountStatus
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.data.local.maskedLast4
import com.example.ui.theme.EmeraldLight
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldAccent
import com.example.util.AccountMetricsAndStatement
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator
import kotlin.math.abs

@Composable
fun AccountListCard(
    account: AccountEntity,
    transactions: List<TransactionEntity>,
    isBangla: Boolean,
    hideBalances: Boolean,
    onTogglePinned: () -> Unit,
    onQuickMarkDpsPaid: () -> Unit,
    onQuickAddTx: () -> Unit,
    onClick: () -> Unit
) {
    val balanceOrPrincipal = FinancialCalculator.calculateAccountPrincipalOrBalance(account, transactions)
    val dpsProj = if (account.accountType == AccountType.DPS) {
        FinancialCalculator.calculateDps(account, transactions)
    } else null
    val fdrProj = if (account.accountType == AccountType.FDR) {
        FinancialCalculator.calculateFdr(account)
    } else null
    val timeline = AccountMetricsAndStatement.computeMaturityTimeline(
        startDateMillis = account.startDateMillis,
        maturityDateMillis = account.maturityDateMillis
    )
    val isClosed = account.status == AccountStatus.CLOSED
    val isPaidThisMonth = !isClosed && account.accountType == AccountType.DPS &&
        AccountMetricsAndStatement.isPaidThisMonth(transactions)
    val isDpsOverdue = !isClosed && account.accountType == AccountType.DPS &&
        FinancialCalculator.isDpsOverdueThisMonth(account, transactions)
    val isFdrMatured = !isClosed && account.accountType == AccountType.FDR && timeline.isMatured
    val isNegativeBalance = !isClosed && balanceOrPrincipal < 0.0
    val hasAlert = isDpsOverdue || isFdrMatured || isNegativeBalance

    val accentColor = when {
        isClosed -> MaterialTheme.colorScheme.outline
        hasAlert -> MaterialTheme.colorScheme.error
        account.accountType == AccountType.DPS -> EmeraldPrimary
        account.accountType == AccountType.FDR -> GoldAccent
        account.accountType == AccountType.SAVINGS -> EmeraldLight
        else -> MaterialTheme.colorScheme.secondary
    }

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("account_card_${account.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = when {
            hasAlert -> BorderStroke(1.25.dp, MaterialTheme.colorScheme.error)
            account.pinned -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
        },
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(36.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = accentColor.copy(alpha = 0.14f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = account.bankName,
                                    tint = accentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = account.nickname,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(account.bankName)
                                    if (account.branch.isNotBlank()) {
                                        append(" • ${account.branch}")
                                    }
                                    append(" • ")
                                    append(
                                        BanglaFormatters.toLocalizedDigits(account.maskedLast4(), isBangla)
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = accountTypeLabel(account.accountType),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (account.interestRate > 0.0) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = "${BanglaFormatters.formatPercent(account.interestRate, isBangla)}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            if (isClosed) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ) {
                                    Text(
                                        text = stringResource(R.string.detail_closed_badge),
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            } else if (isDpsOverdue) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.accounts_overdue_badge),
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else if (isFdrMatured) {
                                Badge(
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_matured_badge),
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onTogglePinned,
                            modifier = Modifier.testTag("account_pin_${account.id}")
                        ) {
                            Icon(
                                imageVector = if (account.pinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                                contentDescription = if (account.pinned) {
                                    stringResource(R.string.unpin_account_cd)
                                } else {
                                    stringResource(R.string.pin_account_cd)
                                },
                                tint = if (account.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Metrics + Progress Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = holderLabel(account.accountHolder),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (timeline.hasMaturityDate) {
                                Text(
                                    text = "• ${countdownLabel(timeline.daysRemaining, timeline.isMatured, isBangla)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (timeline.isMatured) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        when {
                            dpsProj != null -> {
                                val progress = if (dpsProj.tenureMonths > 0) {
                                    (dpsProj.paidInstallments.toFloat() / dpsProj.tenureMonths.toFloat()).coerceIn(0f, 1f)
                                } else 0f
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth(0.88f)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = accentColor
                                )
                                Text(
                                    text = stringResource(
                                        R.string.accounts_installment_progress,
                                        BanglaFormatters.formatInt(dpsProj.paidInstallments, isBangla),
                                        BanglaFormatters.formatInt(dpsProj.tenureMonths, isBangla)
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            fdrProj != null -> {
                                if (timeline.hasMaturityDate) {
                                    LinearProgressIndicator(
                                        progress = { timeline.elapsedProgress },
                                        modifier = Modifier
                                            .fillMaxWidth(0.88f)
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                        color = accentColor
                                    )
                                }
                                Text(
                                    text = "${stringResource(R.string.accounts_maturity_value)}: ${
                                        BanglaFormatters.formatTakaMaybeMasked(
                                            fdrProj.netMaturityReceivable,
                                            isBangla,
                                            hideBalances
                                        )
                                    }",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            else -> {
                                Text(
                                    text = stringResource(
                                        R.string.accounts_tx_count_label,
                                        BanglaFormatters.formatInt(transactions.size, isBangla)
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = if (isNegativeBalance) {
                                stringResource(R.string.accounts_negative_balance)
                            } else {
                                stringResource(R.string.accounts_current_balance)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isNegativeBalance) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = BanglaFormatters.formatTakaMaybeMasked(
                                balanceOrPrincipal,
                                isBangla,
                                hideBalances
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isNegativeBalance) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Bottom One-Tap Shortcut Strip
                if (!isClosed) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (account.accountType == AccountType.DPS) {
                            FilledTonalButton(
                                onClick = onQuickMarkDpsPaid,
                                enabled = !isPaidThisMonth,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("account_quick_pay_${account.id}")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isPaidThisMonth) {
                                        stringResource(R.string.home_already_paid_month)
                                    } else {
                                        stringResource(R.string.home_quick_mark_paid)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onQuickAddTx,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("account_quick_tx_${account.id}")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.accounts_quick_add_tx),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun countdownLabel(daysRemaining: Int, isMatured: Boolean, isBangla: Boolean): String {
    return when {
        daysRemaining == 0 -> stringResource(R.string.reports_calendar_today)
        isMatured || daysRemaining < 0 -> stringResource(
            R.string.accounts_matured_ago,
            BanglaFormatters.formatInt(abs(daysRemaining), isBangla)
        )
        else -> stringResource(
            R.string.accounts_days_left,
            BanglaFormatters.formatInt(daysRemaining, isBangla)
        )
    }
}
