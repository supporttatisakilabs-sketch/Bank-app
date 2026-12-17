package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountType
import com.example.ui.theme.GoldAccent
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator
import com.example.util.OfferComparisonBreakdown
import com.example.util.OfferComparisonInput

@Composable
fun BankOfferComparatorCard(
    formState: ReportsToolsFormState,
    onFormStateChange: (ReportsToolsFormState) -> Unit,
    isBangla: Boolean
) {
    val labelOfferA = stringResource(R.string.reports_compare_offer_a)
    val labelOfferB = stringResource(R.string.reports_compare_offer_b)

    fun parseNum(raw: String, fallback: Double): Double =
        BanglaFormatters.toAsciiDigits(raw).replace(",", "").trim().toDoubleOrNull() ?: fallback

    fun parseIntVal(raw: String, fallback: Int): Int =
        BanglaFormatters.toAsciiDigits(raw).trim().toIntOrNull()?.coerceIn(1, 600) ?: fallback

    val comparison = remember(labelOfferA, labelOfferB, formState) {
        FinancialCalculator.compareBankOffers(
            offerA = OfferComparisonInput(
                label = labelOfferA,
                accountType = formState.typeA,
                amount = parseNum(formState.amountA, 0.0),
                tenureMonths = parseIntVal(formState.tenureA, 12),
                annualRatePercent = parseNum(formState.rateA, 0.0),
                sourceTaxPercent = parseNum(formState.taxA, 10.0),
                includeBdExciseDuty = formState.applyExcise
            ),
            offerB = OfferComparisonInput(
                label = labelOfferB,
                accountType = formState.typeB,
                amount = parseNum(formState.amountB, 0.0),
                tenureMonths = parseIntVal(formState.tenureB, 12),
                annualRatePercent = parseNum(formState.rateB, 0.0),
                sourceTaxPercent = parseNum(formState.taxB, 10.0),
                includeBdExciseDuty = formState.applyExcise
            )
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reports_compare_card"),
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
                    imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.reports_compare_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompareOfferEditorColumn(
                    title = labelOfferA,
                    type = formState.typeA,
                    onTypeChange = { onFormStateChange(formState.copy(typeA = it)) },
                    amount = formState.amountA,
                    onAmountChange = { onFormStateChange(formState.copy(amountA = it)) },
                    tenure = formState.tenureA,
                    onTenureChange = { onFormStateChange(formState.copy(tenureA = it)) },
                    rate = formState.rateA,
                    onRateChange = { onFormStateChange(formState.copy(rateA = it)) },
                    tax = formState.taxA,
                    onTaxChange = { onFormStateChange(formState.copy(taxA = it)) },
                    modifier = Modifier.weight(1f)
                )
                CompareOfferEditorColumn(
                    title = labelOfferB,
                    type = formState.typeB,
                    onTypeChange = { onFormStateChange(formState.copy(typeB = it)) },
                    amount = formState.amountB,
                    onAmountChange = { onFormStateChange(formState.copy(amountB = it)) },
                    tenure = formState.tenureB,
                    onTenureChange = { onFormStateChange(formState.copy(tenureB = it)) },
                    rate = formState.rateB,
                    onRateChange = { onFormStateChange(formState.copy(rateB = it)) },
                    tax = formState.taxB,
                    onTaxChange = { onFormStateChange(formState.copy(taxB = it)) },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.reports_compare_excise_toggle),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = formState.applyExcise,
                    onCheckedChange = { onFormStateChange(formState.copy(applyExcise = it)) },
                    modifier = Modifier.testTag("reports_compare_excise_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompareResultColumn(
                    title = labelOfferA,
                    breakdown = comparison.offerA,
                    isWinner = comparison.winnerIndex == 1,
                    isBangla = isBangla,
                    modifier = Modifier.weight(1f)
                )
                CompareResultColumn(
                    title = labelOfferB,
                    breakdown = comparison.offerB,
                    isWinner = comparison.winnerIndex == 2,
                    isBangla = isBangla,
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reports_compare_winner_banner")
            ) {
                val bannerText = when (comparison.winnerIndex) {
                    1 -> stringResource(
                        R.string.reports_compare_winner,
                        labelOfferA,
                        BanglaFormatters.formatTaka(comparison.profitDifference, isBangla)
                    )
                    2 -> stringResource(
                        R.string.reports_compare_winner,
                        labelOfferB,
                        BanglaFormatters.formatTaka(comparison.profitDifference, isBangla)
                    )
                    else -> stringResource(R.string.reports_compare_tie)
                }
                Text(
                    text = bannerText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun CompareOfferEditorColumn(
    title: String,
    type: AccountType,
    onTypeChange: (AccountType) -> Unit,
    amount: String,
    onAmountChange: (String) -> Unit,
    tenure: String,
    onTenureChange: (String) -> Unit,
    rate: String,
    onRateChange: (String) -> Unit,
    tax: String,
    onTaxChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = type == AccountType.FDR,
                    onClick = { onTypeChange(AccountType.FDR) },
                    label = { Text(stringResource(R.string.type_fdr), style = MaterialTheme.typography.labelSmall) }
                )
                FilterChip(
                    selected = type == AccountType.DPS,
                    onClick = { onTypeChange(AccountType.DPS) },
                    label = { Text(stringResource(R.string.type_dps), style = MaterialTheme.typography.labelSmall) }
                )
            }
            OutlinedTextField(
                value = amount,
                onValueChange = onAmountChange,
                label = {
                    Text(
                        if (type == AccountType.FDR) stringResource(R.string.reports_compare_amount_fdr)
                        else stringResource(R.string.reports_compare_amount_dps),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = tenure,
                    onValueChange = onTenureChange,
                    label = {
                        Text(
                            stringResource(R.string.reports_compare_tenure),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = rate,
                    onValueChange = onRateChange,
                    label = {
                        Text(
                            stringResource(R.string.reports_compare_rate),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = tax,
                onValueChange = onTaxChange,
                label = {
                    Text(
                        stringResource(R.string.reports_compare_tax),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CompareResultColumn(
    title: String,
    breakdown: OfferComparisonBreakdown,
    isWinner: Boolean,
    isBangla: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isWinner) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        border = if (isWinner) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (isWinner) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            CompareMetricLine(
                label = stringResource(R.string.reports_compare_deposited),
                value = BanglaFormatters.formatTaka(breakdown.totalDeposited, isBangla)
            )
            CompareMetricLine(
                label = stringResource(R.string.reports_compare_net_profit),
                value = BanglaFormatters.formatTaka(breakdown.netProfit, isBangla),
                boldValue = true
            )
            CompareMetricLine(
                label = stringResource(R.string.reports_compare_maturity),
                value = BanglaFormatters.formatTaka(breakdown.maturityReceivable, isBangla)
            )
            CompareMetricLine(
                label = stringResource(R.string.reports_compare_effective_yield),
                value = "${BanglaFormatters.formatPercent(breakdown.effectiveAnnualReturnPercent, isBangla)}%"
            )
        }
    }
}

@Composable
private fun CompareMetricLine(
    label: String,
    value: String,
    boldValue: Boolean = false
) {
    Column {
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
            fontWeight = if (boldValue) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
