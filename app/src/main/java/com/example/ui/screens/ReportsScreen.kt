package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
import com.example.ui.viewmodel.BankTrackerUiState
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator

@Composable
fun ReportsScreen(
    uiState: BankTrackerUiState,
    isBangla: Boolean,
    onExportPdfToUri: (android.net.Uri, Boolean, (Result<Unit>) -> Unit) -> Unit,
    onGenerateSharePdfUri: (Boolean, (Result<android.net.Uri>) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val summary = uiState.summary
    var inflationSlider by remember { mutableFloatStateOf(9.0f) }

    val pdfSavedMsg = stringResource(R.string.reports_pdf_saved)
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
        onResult = { uri ->
            if (uri != null) {
                onExportPdfToUri(uri, isBangla) { res ->
                    res.onSuccess { onShowMessage(pdfSavedMsg) }
                        .onFailure { err ->
                            onShowMessage(context.getString(R.string.reports_pdf_error, err.localizedMessage ?: ""))
                        }
                }
            }
        }
    )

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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.reports_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // Deposit vs Net Profit Comparison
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
                        text = stringResource(R.string.reports_deposit_vs_profit),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    DepositVsProfitComparisonCard(
                        deposited = summary.totalDepositedForComparison,
                        netProfit = summary.totalNetProfitForComparison,
                        isBangla = isBangla
                    )
                }
            }
        }

        // Inflation & Real Return Analyzer (Fisher Real Return Formula)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.reports_inflation_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(
                            R.string.reports_inflation_rate,
                            BanglaFormatters.formatPercent(inflationSlider.toDouble(), isBangla)
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Slider(
                        value = inflationSlider,
                        onValueChange = { inflationSlider = (it * 2).toInt() / 2f },
                        valueRange = 0f..20f,
                        modifier = Modifier.testTag("reports_inflation_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(
                                R.string.reports_nominal_yield,
                                BanglaFormatters.formatPercent(fisherResult.averageNominalRatePercent, isBangla)
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = stringResource(
                                R.string.reports_fisher_real_rate,
                                BanglaFormatters.formatPercent(fisherResult.fisherRealRatePercent, isBangla)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (fisherResult.fisherRealRatePercent >= 0) {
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
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = BanglaFormatters.formatTaka(fisherResult.purchasingPowerAdjustedProfit, isBangla),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        // Bank-wise Donut Chart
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

        // Type-wise Donut Chart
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

        // A4 PDF Portfolio & Nominee Summary Export
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.reports_pdf_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { savePdfLauncher.launch("bank_tracker_portfolio.pdf") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reports_save_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.reports_export_pdf_save))
                        }
                        OutlinedButton(
                            onClick = {
                                onGenerateSharePdfUri(isBangla) { res ->
                                    res.onSuccess { uri ->
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/pdf"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(
                                            Intent.createChooser(shareIntent, context.getString(R.string.reports_export_pdf_share))
                                        )
                                    }.onFailure { err ->
                                        onShowMessage(context.getString(R.string.reports_pdf_error, err.localizedMessage ?: ""))
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reports_share_pdf_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.reports_export_pdf_share))
                        }
                    }
                }
            }
        }
    }
}
