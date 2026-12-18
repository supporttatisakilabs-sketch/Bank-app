package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.ui.theme.GoldAccent
import com.example.util.BanglaFormatters
import com.example.util.CalendarEventType
import com.example.util.CalendarMilestoneEvent
import com.example.util.FilteredReportsBundle
import com.example.util.TaxAndLiquidityCalculator
import kotlin.math.abs

@Composable
fun ReportsCashflowTab(
    bundle: FilteredReportsBundle,
    isBangla: Boolean,
    hideBalances: Boolean = false,
    onAccountClick: (String) -> Unit
) {
    val liquidityReport = androidx.compose.runtime.remember(
        bundle.filteredAccounts,
        bundle.filteredTransactions,
        isBangla
    ) {
        TaxAndLiquidityCalculator.analyzeLiquidityAndFdrLadder(
            accounts = bundle.filteredAccounts,
            transactions = bundle.filteredTransactions,
            isBangla = isBangla
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ReportsLiquidityLadderCard(
            report = liquidityReport,
            isBangla = isBangla,
            hideBalances = hideBalances
        )
        MonthlyCashflowExecutiveCard(
            bundle = bundle,
            isBangla = isBangla,
            hideBalances = hideBalances
        )
        CalendarTimelineExecutiveCard(
            events = bundle.calendarEvents,
            isBangla = isBangla,
            hideBalances = hideBalances,
            onAccountClick = onAccountClick
        )
    }
}

@Composable
private fun MonthlyCashflowExecutiveCard(
    bundle: FilteredReportsBundle,
    isBangla: Boolean,
    hideBalances: Boolean
) {
    val cashflow = bundle.cashflow
    val maxAmount = cashflow.maxOfOrNull { maxOf(it.totalDeposits, it.totalWithdrawals) }
        ?.takeIf { it > 0.0 } ?: 0.0

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reports_monthly_flow_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(
                        R.string.reports_cashflow_window_title,
                        BanglaFormatters.formatInt(bundle.cashflowMonths, isBangla)
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            // 3-Pill Cashflow Totals Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CashflowSummaryPill(
                    label = stringResource(R.string.reports_cashflow_total_in),
                    value = BanglaFormatters.formatTakaMaybeMasked(bundle.totalCashflowDeposits, isBangla, hideBalances),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                CashflowSummaryPill(
                    label = stringResource(R.string.reports_cashflow_total_out),
                    value = BanglaFormatters.formatTakaMaybeMasked(bundle.totalCashflowWithdrawals, isBangla, hideBalances),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                CashflowSummaryPill(
                    label = stringResource(R.string.reports_cashflow_net_total),
                    value = BanglaFormatters.formatTakaMaybeMasked(bundle.totalCashflowNet, isBangla, hideBalances),
                    color = if (bundle.totalCashflowNet < 0.0) MaterialTheme.colorScheme.error else GoldAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            if (maxAmount <= 0.0) {
                Text(
                    text = stringResource(R.string.reports_monthly_no_data),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                cashflow.forEach { month ->
                    val depFrac = (month.totalDeposits / maxAmount).toFloat().coerceIn(0f, 1f)
                    val wdFrac = (month.totalWithdrawals / maxAmount).toFloat().coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = BanglaFormatters.formatMonthYear(month.monthStartMillis, isBangla),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(
                                    R.string.reports_monthly_net,
                                    BanglaFormatters.formatTakaMaybeMasked(month.netFlow, isBangla, hideBalances)
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (month.netFlow < 0.0) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                        if (depFrac > 0f) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(depFrac)
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                                Text(
                                    text = if (hideBalances) "৳ ••••••" else "+${BanglaFormatters.formatTaka(month.totalDeposits, isBangla)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (wdFrac > 0f) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(wdFrac)
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(MaterialTheme.colorScheme.error)
                                    )
                                }
                                Text(
                                    text = if (hideBalances) "৳ ••••••" else "-${BanglaFormatters.formatTaka(month.totalWithdrawals, isBangla)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CashflowSummaryPill(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(9.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CalendarTimelineExecutiveCard(
    events: List<CalendarMilestoneEvent>,
    isBangla: Boolean,
    hideBalances: Boolean,
    onAccountClick: (String) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reports_calendar_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.reports_calendar_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            if (events.isEmpty()) {
                Text(
                    text = stringResource(R.string.reports_calendar_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                events.take(16).forEachIndexed { idx, ev ->
                    if (idx > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                    val isUrgent = ev.isOverdue || (!ev.isCompleted && ev.daysFromToday <= 3)
                    Surface(
                        onClick = { onAccountClick(ev.account.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (ev.isOverdue) {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = if (isUrgent) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = BanglaFormatters.formatShortDate(ev.eventDateMillis, isBangla),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isUrgent) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${ev.account.bankName} — ${ev.account.nickname}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (ev.eventType == CalendarEventType.DPS_INSTALLMENT) {
                                        stringResource(R.string.reports_calendar_dps_event)
                                    } else {
                                        stringResource(R.string.reports_calendar_fdr_event)
                                    } + " • " + when {
                                        ev.isCompleted -> stringResource(R.string.reports_calendar_paid)
                                        ev.isOverdue -> stringResource(
                                            R.string.home_overdue_days,
                                            BanglaFormatters.formatInt(abs(ev.daysFromToday), isBangla)
                                        )
                                        ev.daysFromToday == 0 -> stringResource(R.string.reports_calendar_today)
                                        else -> stringResource(
                                            R.string.reports_calendar_in_days,
                                            BanglaFormatters.formatInt(ev.daysFromToday, isBangla)
                                        )
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ev.isOverdue || (!ev.isCompleted && ev.daysFromToday == 0)) {
                                        MaterialTheme.colorScheme.error
                                    } else if (ev.isCompleted) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = BanglaFormatters.formatTakaMaybeMasked(ev.amount, isBangla, hideBalances),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (ev.isOverdue) {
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
    }
}
