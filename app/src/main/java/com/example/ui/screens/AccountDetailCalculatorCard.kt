package com.example.ui.screens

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator

@Composable
fun AccountDetailCalculatorCard(
    account: AccountEntity,
    transactions: List<TransactionEntity>,
    isBangla: Boolean,
    hideBalances: Boolean,
    isPaidThisMonth: Boolean,
    onMarkDpsMonthPaid: (AccountEntity, String) -> Unit
) {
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
                    Button(
                        onClick = { onMarkDpsMonthPaid(account, noteLabel) },
                        enabled = !isPaidThisMonth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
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
                        valueColor = if (fdr.sourceTaxDeduction > 0.0) MaterialTheme.colorScheme.error else Color.Unspecified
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
                        valueColor = if (fdr.bdTotalExciseDuty > 0.0) MaterialTheme.colorScheme.error else Color.Unspecified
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
                        text = stringResource(
                            if (account.autoRenewal) R.string.detail_auto_renewal_yes
                            else R.string.detail_auto_renewal_no
                        ),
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
                        Text(text = stringResource(R.string.accounts_current_balance), style = MaterialTheme.typography.titleSmall)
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
                        color = if (isNeg) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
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
