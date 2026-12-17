package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.ui.theme.GoldAccent
import com.example.util.BanglaFormatters
import com.example.util.CalculatorAccountPrefill
import com.example.util.FinancialCalculator
import com.example.util.ReportsAnalytics

data class ReportsToolsFormState(
    val typeA: AccountType = AccountType.FDR,
    val amountA: String = "500000",
    val tenureA: String = "12",
    val rateA: String = "10.0",
    val taxA: String = "10.0",
    val typeB: AccountType = AccountType.FDR,
    val amountB: String = "500000",
    val tenureB: String = "12",
    val rateB: String = "9.5",
    val taxB: String = "10.0",
    val applyExcise: Boolean = true,
    val reinvestPrincipal: String = "100000",
    val reinvestTenure: String = "12",
    val reinvestRate: String = "9.0",
    val reinvestTax: String = "10.0",
    val reinvestCycles: Int = 3
)

@Composable
fun ReportsToolsTab(
    accounts: List<AccountEntity>,
    transactions: List<TransactionEntity>,
    totalPortfolioCount: Int,
    selectedHolder: AccountHolder?,
    exportFilteredOnly: Boolean,
    onExportFilteredOnlyChange: (Boolean) -> Unit,
    formState: ReportsToolsFormState,
    onFormStateChange: (ReportsToolsFormState) -> Unit,
    isBangla: Boolean,
    onSavePdfClick: () -> Unit,
    onSharePdfClick: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AccountCalculatorPrefillCard(
            accounts = accounts,
            transactions = transactions,
            onLoadIntoOfferA = { prefill ->
                onFormStateChange(
                    formState.copy(
                        typeA = prefill.accountType,
                        amountA = prefill.amountInput,
                        tenureA = prefill.tenureInput,
                        rateA = prefill.rateInput,
                        taxA = prefill.taxInput
                    )
                )
                onShowMessage(context.getString(R.string.reports_prefill_loaded, prefill.displayTitle))
            },
            onLoadIntoOfferB = { prefill ->
                onFormStateChange(
                    formState.copy(
                        typeB = prefill.accountType,
                        amountB = prefill.amountInput,
                        tenureB = prefill.tenureInput,
                        rateB = prefill.rateInput,
                        taxB = prefill.taxInput
                    )
                )
                onShowMessage(context.getString(R.string.reports_prefill_loaded, prefill.displayTitle))
            },
            onLoadIntoReinvest = { prefill ->
                onFormStateChange(
                    formState.copy(
                        reinvestPrincipal = prefill.amountInput,
                        reinvestTenure = prefill.tenureInput,
                        reinvestRate = prefill.rateInput,
                        reinvestTax = prefill.taxInput
                    )
                )
                onShowMessage(context.getString(R.string.reports_prefill_loaded, prefill.displayTitle))
            }
        )

        BankOfferComparatorCard(
            formState = formState,
            onFormStateChange = onFormStateChange,
            isBangla = isBangla
        )

        FdrReinvestmentCalculatorCard(
            formState = formState,
            onFormStateChange = onFormStateChange,
            isBangla = isBangla
        )

        ExecutivePdfExportCard(
            selectedHolder = selectedHolder,
            filteredCount = accounts.size,
            totalPortfolioCount = totalPortfolioCount,
            exportFilteredOnly = exportFilteredOnly,
            onExportFilteredOnlyChange = onExportFilteredOnlyChange,
            isBangla = isBangla,
            onSavePdfClick = onSavePdfClick,
            onSharePdfClick = onSharePdfClick
        )
    }
}

@Composable
private fun AccountCalculatorPrefillCard(
    accounts: List<AccountEntity>,
    transactions: List<TransactionEntity>,
    onLoadIntoOfferA: (CalculatorAccountPrefill) -> Unit,
    onLoadIntoOfferB: (CalculatorAccountPrefill) -> Unit,
    onLoadIntoReinvest: (CalculatorAccountPrefill) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedAccountId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }
    val selectedAccount = accounts.firstOrNull { it.id == selectedAccountId } ?: accounts.firstOrNull()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                    imageVector = Icons.Default.AccountBalanceWallet,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.reports_prefill_label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            if (selectedAccount == null) {
                Text(
                    text = stringResource(R.string.reports_prefill_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { expanded = true }
                        .testTag("reports_prefill_picker_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedAccount.bankName} — ${selectedAccount.nickname}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ExpandMore,
                            contentDescription = stringResource(R.string.reports_prefill_hint),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        accounts.forEach { acc ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${acc.bankName} — ${acc.nickname} (${acc.accountType.name})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                onClick = {
                                    selectedAccountId = acc.id
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                val prefill = remember(selectedAccount, transactions) {
                    ReportsAnalytics.buildCalculatorPrefill(selectedAccount, transactions)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { onLoadIntoOfferA(prefill) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.reports_prefill_target_a),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { onLoadIntoOfferB(prefill) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.reports_prefill_target_b),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { onLoadIntoReinvest(prefill) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = stringResource(R.string.reports_prefill_target_reinvest),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FdrReinvestmentCalculatorCard(
    formState: ReportsToolsFormState,
    onFormStateChange: (ReportsToolsFormState) -> Unit,
    isBangla: Boolean
) {
    val parsedPrincipal = BanglaFormatters.toAsciiDigits(formState.reinvestPrincipal)
        .replace(",", "").trim().toDoubleOrNull() ?: 0.0
    val parsedTenure = BanglaFormatters.toAsciiDigits(formState.reinvestTenure)
        .trim().toIntOrNull()?.coerceAtLeast(1) ?: 12
    val parsedRate = BanglaFormatters.toAsciiDigits(formState.reinvestRate)
        .replace(",", "").trim().toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 0.0
    val parsedTax = BanglaFormatters.toAsciiDigits(formState.reinvestTax)
        .replace(",", "").trim().toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 10.0

    val projection = remember(parsedPrincipal, parsedTenure, parsedRate, parsedTax, formState.reinvestCycles) {
        FinancialCalculator.calculateFdrReinvestment(
            initialPrincipal = parsedPrincipal,
            tenureMonths = parsedTenure,
            annualRatePercent = parsedRate,
            taxExciseRatePercent = parsedTax,
            cyclesCount = formState.reinvestCycles
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reports_fdr_reinvest_card"),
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
                    imageVector = Icons.Default.Autorenew,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.reports_fdr_reinvest_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = formState.reinvestPrincipal,
                    onValueChange = { onFormStateChange(formState.copy(reinvestPrincipal = it)) },
                    label = { Text(stringResource(R.string.form_principal_amount)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = formState.reinvestTenure,
                    onValueChange = { onFormStateChange(formState.copy(reinvestTenure = it)) },
                    label = { Text(stringResource(R.string.form_tenure_months)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.75f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = formState.reinvestRate,
                    onValueChange = { onFormStateChange(formState.copy(reinvestRate = it)) },
                    label = { Text(stringResource(R.string.form_interest_rate)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = formState.reinvestTax,
                    onValueChange = { onFormStateChange(formState.copy(reinvestTax = it)) },
                    label = { Text(stringResource(R.string.form_tax_rate)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = stringResource(
                    R.string.reports_fdr_reinvest_cycles,
                    BanglaFormatters.formatInt(formState.reinvestCycles, isBangla)
                ),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Slider(
                value = formState.reinvestCycles.toFloat(),
                onValueChange = { onFormStateChange(formState.copy(reinvestCycles = it.toInt().coerceIn(1, 5))) },
                valueRange = 1f..5f,
                steps = 3,
                modifier = Modifier.testTag("reports_reinvest_cycles_slider")
            )

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = stringResource(R.string.reports_fdr_reinvest_final),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = BanglaFormatters.formatTaka(projection.finalMaturityValue, isBangla),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(
                            R.string.reports_fdr_reinvest_profit,
                            BanglaFormatters.formatTaka(projection.totalNetProfit, isBangla)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            projection.cycles.forEach { cycle ->
                Text(
                    text = stringResource(
                        R.string.reports_fdr_reinvest_cycle_row,
                        BanglaFormatters.formatInt(cycle.cycleNumber, isBangla),
                        BanglaFormatters.formatTaka(cycle.startingPrincipal, isBangla),
                        BanglaFormatters.formatTaka(cycle.endingBalance, isBangla)
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
