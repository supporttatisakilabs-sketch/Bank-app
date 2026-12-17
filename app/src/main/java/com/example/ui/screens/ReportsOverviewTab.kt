package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountType
import com.example.ui.components.ChartSlice
import com.example.ui.components.DepositVsProfitComparisonCard
import com.example.ui.components.InteractiveDonutChart
import com.example.ui.theme.ChartColors
import com.example.util.BanglaFormatters
import com.example.util.FilteredReportsBundle
import com.example.util.FinancialCalculator

@Composable
fun ReportsOverviewTab(
    bundle: FilteredReportsBundle,
    inflationSlider: Float,
    onInflationChange: (Float) -> Unit,
    isBangla: Boolean,
    hideBalances: Boolean = false,
    onAccountClick: (String) -> Unit
) {
    val summary = bundle.summary
    val bankSlices = remember(summary.bankBreakdown) {
        summary.bankBreakdown.entries.mapIndexed { idx, e ->
            ChartSlice(e.key, e.value, ChartColors[idx % ChartColors.size])
        }
    }
    val dpsLabel = stringResource(R.string.type_dps)
    val fdrLabel = stringResource(R.string.type_fdr)
    val savingsLabel = stringResource(R.string.type_savings)
    val currentLabel = stringResource(R.string.type_current)
    val typeSlices = remember(summary.typeBreakdown, dpsLabel, fdrLabel, savingsLabel, currentLabel) {
        summary.typeBreakdown.entries.mapIndexed { idx, e ->
            val label = when (e.key) {
                AccountType.DPS -> dpsLabel
                AccountType.FDR -> fdrLabel
                AccountType.SAVINGS -> savingsLabel
                AccountType.CURRENT -> currentLabel
            }
            ChartSlice(label, e.value, ChartColors[idx % ChartColors.size])
        }
    }

    val fisherResult = remember(
        summary.weightedAverageNominalRate,
        inflationSlider,
        summary.totalNetProfitForComparison,
        summary.averageTenureYears
    ) {
        FinancialCalculator.calculateFisherRealReturn(
            nominalRatePercent = summary.weightedAverageNominalRate,
            inflationRatePercent = inflationSlider.toDouble(),
            nominalNetProfit = summary.totalNetProfitForComparison,
            averageYears = summary.averageTenureYears
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PortfolioTaxAndRiskCard(
            riskReport = bundle.taxAndRisk,
            isBangla = isBangla,
            hideBalances = hideBalances,
            onAccountClick = onAccountClick
        )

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
                    text = stringResource(R.string.reports_deposit_vs_profit),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                DepositVsProfitComparisonCard(
                    deposited = summary.totalDepositedForComparison,
                    netProfit = summary.totalNetProfitForComparison,
                    isBangla = isBangla,
                    hideBalances = hideBalances
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val wide = maxWidth >= 600.dp
            if (wide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DonutSectionCard(
                        title = stringResource(R.string.home_breakdown_bank),
                        slices = bankSlices,
                        defaultCenterLabel = stringResource(R.string.home_total_savings),
                        isBangla = isBangla,
                        hideBalances = hideBalances,
                        modifier = Modifier.weight(1f)
                    )
                    DonutSectionCard(
                        title = stringResource(R.string.home_breakdown_type),
                        slices = typeSlices,
                        defaultCenterLabel = stringResource(R.string.home_total_savings),
                        isBangla = isBangla,
                        hideBalances = hideBalances,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DonutSectionCard(
                        title = stringResource(R.string.home_breakdown_bank),
                        slices = bankSlices,
                        defaultCenterLabel = stringResource(R.string.home_total_savings),
                        isBangla = isBangla,
                        hideBalances = hideBalances
                    )
                    DonutSectionCard(
                        title = stringResource(R.string.home_breakdown_type),
                        slices = typeSlices,
                        defaultCenterLabel = stringResource(R.string.home_total_savings),
                        isBangla = isBangla,
                        hideBalances = hideBalances
                    )
                }
            }
        }

        InflationRealReturnCard(
            inflationSlider = inflationSlider,
            onInflationChange = onInflationChange,
            averageNominalRatePercent = fisherResult.averageNominalRatePercent,
            fisherRealRatePercent = fisherResult.fisherRealRatePercent,
            purchasingPowerAdjustedProfit = fisherResult.purchasingPowerAdjustedProfit,
            isBangla = isBangla,
            hideBalances = hideBalances
        )
    }
}

@Composable
private fun DonutSectionCard(
    title: String,
    slices: List<ChartSlice>,
    defaultCenterLabel: String,
    isBangla: Boolean,
    hideBalances: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            InteractiveDonutChart(
                slices = slices,
                defaultCenterLabel = defaultCenterLabel,
                isBangla = isBangla,
                hideBalances = hideBalances
            )
        }
    }
}

@Composable
private fun InflationRealReturnCard(
    inflationSlider: Float,
    onInflationChange: (Float) -> Unit,
    averageNominalRatePercent: Double,
    fisherRealRatePercent: Double,
    purchasingPowerAdjustedProfit: Double,
    isBangla: Boolean,
    hideBalances: Boolean
) {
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
                text = stringResource(R.string.reports_inflation_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(
                    R.string.reports_inflation_rate,
                    BanglaFormatters.formatPercent(inflationSlider.toDouble(), isBangla)
                ),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Slider(
                value = inflationSlider,
                onValueChange = { onInflationChange((it * 2).toInt() / 2f) },
                valueRange = 0f..20f,
                modifier = Modifier.testTag("reports_inflation_slider")
            )

            val isRealNegative = fisherRealRatePercent < 0.0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(
                        R.string.reports_nominal_yield,
                        BanglaFormatters.formatPercent(averageNominalRatePercent, isBangla)
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = stringResource(
                        R.string.reports_fisher_real_rate,
                        BanglaFormatters.formatPercent(fisherRealRatePercent, isBangla)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = if (!isRealNegative) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.reports_real_profit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = BanglaFormatters.formatTakaMaybeMasked(purchasingPowerAdjustedProfit, isBangla, hideBalances),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isRealNegative) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.secondary
                    }
                )
            }

            if (isRealNegative) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.reports_negative_real_warning),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
