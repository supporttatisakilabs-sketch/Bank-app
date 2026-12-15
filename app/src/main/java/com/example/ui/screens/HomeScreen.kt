package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.ui.components.ChartSlice
import com.example.ui.components.InteractiveDonutChart
import com.example.ui.components.SyncStatusPill
import com.example.ui.theme.ChartColors
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright
import com.example.ui.viewmodel.BankTrackerUiState
import com.example.util.BanglaFormatters

@Composable
fun HomeScreen(
    uiState: BankTrackerUiState,
    isBangla: Boolean,
    onSyncPillClick: () -> Unit,
    onAccountClick: (String) -> Unit,
    onQuickMarkDpsPaid: (AccountEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = uiState.summary

    val bankSlices = remember(summary.bankBreakdown) {
        summary.bankBreakdown.entries.mapIndexed { idx, entry ->
            ChartSlice(
                label = entry.key,
                value = entry.value,
                color = ChartColors[idx % ChartColors.size]
            )
        }
    }

    val dpsLabel = stringResource(R.string.type_dps)
    val fdrLabel = stringResource(R.string.type_fdr)
    val savingsLabel = stringResource(R.string.type_savings)
    val currentLabel = stringResource(R.string.type_current)

    val typeSlices = remember(summary.typeBreakdown, dpsLabel, fdrLabel, savingsLabel, currentLabel) {
        summary.typeBreakdown.entries.mapIndexed { idx, entry ->
            val label = when (entry.key) {
                AccountType.DPS -> dpsLabel
                AccountType.FDR -> fdrLabel
                AccountType.SAVINGS -> savingsLabel
                AccountType.CURRENT -> currentLabel
            }
            ChartSlice(
                label = label,
                value = entry.value,
                color = ChartColors[idx % ChartColors.size]
            )
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Auto-Sync Status Pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.home_greeting),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SyncStatusPill(
                    state = uiState.syncIndicator,
                    isBangla = isBangla,
                    onClick = onSyncPillClick
                )
            }
        }

        // Hero Portfolio Summary Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(EmeraldPrimary, EmeraldDark)
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = GoldBright,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.home_total_savings),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                        Surface(
                            color = GoldBright.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.home_active_accounts,
                                    BanglaFormatters.formatInt(summary.activeAccountCount, isBangla)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFFF1C7),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Column {
                        Text(
                            text = BanglaFormatters.formatTaka(summary.totalSavings, isBangla),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.testTag("home_total_savings_text")
                        )
                        Text(
                            text = stringResource(R.string.home_total_savings_sub),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }

                    Surface(
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.TrendingUp,
                                    contentDescription = null,
                                    tint = GoldBright,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.home_expected_profit),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = BanglaFormatters.formatTaka(summary.totalExpectedProfit, isBangla),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = GoldBright
                            )
                        }
                    }
                }
            }
        }

        // In-App Alert Banners (DPS due soon + FDR 30d / 7d maturity warnings)
        val unpaidDueDps = summary.upcomingDps7Days.filter { !it.isPaidThisMonth }
        if (unpaidDueDps.isNotEmpty()) {
            items(unpaidDueDps, key = { "alert_dps_${it.account.id}" }) { item ->
                AlertBannerCard(
                    text = stringResource(
                        R.string.home_alert_dps_due,
                        item.account.bankName,
                        item.account.nickname,
                        BanglaFormatters.formatTaka(item.account.monthlyInstallment, isBangla)
                    ),
                    urgent = item.daysUntilDue <= 2,
                    onClick = { onAccountClick(item.account.id) }
                )
            }
        }

        if (summary.upcomingFdr30Days.isNotEmpty()) {
            items(summary.upcomingFdr30Days, key = { "alert_fdr_${it.account.id}" }) { item ->
                val isUrgent7d = item.daysUntilMaturity <= 7
                AlertBannerCard(
                    text = stringResource(
                        if (isUrgent7d) R.string.home_alert_fdr_7d else R.string.home_alert_fdr_30d,
                        "${item.account.bankName} (${item.account.nickname})",
                        BanglaFormatters.formatDate(item.account.maturityDateMillis, isBangla)
                    ),
                    urgent = isUrgent7d,
                    onClick = { onAccountClick(item.account.id) }
                )
            }
        }

        if (uiState.accounts.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.home_empty_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            // Upcoming Milestones Section
            item {
                Text(
                    text = stringResource(R.string.home_upcoming_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            if (summary.upcomingDps7Days.isEmpty() && summary.upcomingFdr30Days.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EventAvailable,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.home_no_upcoming),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            } else {
                if (summary.upcomingDps7Days.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.home_upcoming_dps_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    items(summary.upcomingDps7Days, key = { "up_dps_${it.account.id}" }) { item ->
                        Card(
                            onClick = { onAccountClick(item.account.id) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.account.bankName} — ${item.account.nickname}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = BanglaFormatters.formatTaka(item.account.monthlyInstallment, isBangla),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (item.daysUntilDue == 0) {
                                            stringResource(R.string.home_due_today)
                                        } else {
                                            stringResource(
                                                R.string.home_due_in_days,
                                                BanglaFormatters.formatInt(item.daysUntilDue, isBangla),
                                                BanglaFormatters.formatInt(item.account.installmentDay, isBangla)
                                            )
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Button(
                                    onClick = { onQuickMarkDpsPaid(item.account) },
                                    enabled = !item.isPaidThisMonth,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("home_quick_mark_paid_${item.account.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        if (item.isPaidThisMonth) stringResource(R.string.home_already_paid_month)
                                        else stringResource(R.string.home_quick_mark_paid)
                                    )
                                }
                            }
                        }
                    }
                }

                if (summary.upcomingFdr30Days.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.home_upcoming_fdr_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    items(summary.upcomingFdr30Days, key = { "up_fdr_${it.account.id}" }) { item ->
                        Card(
                            onClick = { onAccountClick(item.account.id) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.account.bankName} — ${item.account.nickname}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = BanglaFormatters.formatTaka(item.account.principalAmount, isBangla),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.home_matures_in_days,
                                            BanglaFormatters.formatInt(item.daysUntilMaturity, isBangla)
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Interactive Breakdown Charts
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_breakdown_bank),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        InteractiveDonutChart(
                            slices = bankSlices,
                            defaultCenterLabel = stringResource(R.string.home_total_savings),
                            isBangla = isBangla
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_breakdown_type),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        InteractiveDonutChart(
                            slices = typeSlices,
                            defaultCenterLabel = stringResource(R.string.home_total_savings),
                            isBangla = isBangla
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertBannerCard(
    text: String,
    urgent: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (urgent) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            }
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (urgent) Icons.Default.Warning else Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = if (urgent) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                }
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = if (urgent) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                }
            )
        }
    }
}
