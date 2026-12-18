package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountType
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright
import com.example.util.BanglaFormatters
import com.example.util.SanchaypatraAndGoalCalculator
import com.example.util.SanchaypatraScheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SanchaypatraGoalScreen(
    isBangla: Boolean,
    defaultSourceTaxRate: Double,
    onBack: () -> Unit,
    onOpenPrefilledAccountForm: (
        type: AccountType,
        amount: Double,
        tenureMonths: Int,
        ratePercent: Double,
        nicknameHint: String
    ) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.sanchaypatra_screen_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("sanchaypatra_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SecondaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(stringResource(R.string.sanchaypatra_tab_calc)) },
                    icon = { Icon(Icons.Default.Calculate, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("sanchaypatra_tab_calc")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(stringResource(R.string.sanchaypatra_tab_goal)) },
                    icon = { Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("sanchaypatra_tab_goal")
                )
            }

            if (selectedTab == 0) {
                SanchaypatraCalculatorContent(isBangla = isBangla)
            } else {
                GoalPlannerContent(
                    isBangla = isBangla,
                    defaultSourceTaxRate = defaultSourceTaxRate,
                    onOpenPrefilledAccountForm = onOpenPrefilledAccountForm
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SanchaypatraCalculatorContent(isBangla: Boolean) {
    var selectedScheme by remember { mutableStateOf(SanchaypatraScheme.PARIBAR) }
    var amountInput by remember { mutableStateOf("500000") }
    var rateInput by remember {
        mutableStateOf(SanchaypatraAndGoalCalculator.suggestDefaultRate(SanchaypatraScheme.PARIBAR, 500000.0).toString())
    }
    var taxInput by remember {
        mutableStateOf(SanchaypatraAndGoalCalculator.suggestDefaultSourceTaxPercent(SanchaypatraScheme.PARIBAR, 500000.0).toString())
    }
    var hasCustomRate by remember { mutableStateOf(false) }
    var hasCustomTax by remember { mutableStateOf(false) }

    val parsedAmount = BanglaFormatters.toAsciiDigits(amountInput).replace(",", "").trim().toDoubleOrNull() ?: 0.0
    val parsedRate = BanglaFormatters.toAsciiDigits(rateInput).replace(",", "").trim().toDoubleOrNull()
    val parsedTax = BanglaFormatters.toAsciiDigits(taxInput).replace(",", "").trim().toDoubleOrNull()

    val syncSlabsForAmountAndScheme: (SanchaypatraScheme, Double, Boolean) -> Unit = { scheme, amt, force ->
        if (force || !hasCustomRate) {
            rateInput = SanchaypatraAndGoalCalculator.suggestDefaultRate(scheme, amt).toString()
        }
        if (force || !hasCustomTax) {
            taxInput = SanchaypatraAndGoalCalculator.suggestDefaultSourceTaxPercent(scheme, amt).toString()
        }
    }

    val result = remember(selectedScheme, parsedAmount, parsedRate, parsedTax) {
        SanchaypatraAndGoalCalculator.calculateSanchaypatra(
            scheme = selectedScheme,
            investmentAmount = parsedAmount,
            annualRateOverridePercent = parsedRate,
            sourceTaxOverridePercent = parsedTax
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(PaddingValues(12.dp)),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SanchaypatraScheme.entries.forEach { scheme ->
                FilterChip(
                    selected = selectedScheme == scheme,
                    onClick = {
                        selectedScheme = scheme
                        hasCustomRate = false
                        hasCustomTax = false
                        syncSlabsForAmountAndScheme(scheme, parsedAmount, true)
                    },
                    label = {
                        Text(
                            text = when (scheme) {
                                SanchaypatraScheme.PARIBAR -> stringResource(R.string.sanchaypatra_scheme_paribar)
                                SanchaypatraScheme.PENSIONER -> stringResource(R.string.sanchaypatra_scheme_pensioner)
                                SanchaypatraScheme.TIN_MASH -> stringResource(R.string.sanchaypatra_scheme_tinmash)
                                SanchaypatraScheme.FIVE_YEAR_BD -> stringResource(R.string.sanchaypatra_scheme_fiveyear)
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    modifier = Modifier.testTag("sanchaypatra_scheme_${scheme.name.lowercase()}")
                )
            }
        }

        OutlinedTextField(
            value = amountInput,
            onValueChange = { raw ->
                amountInput = raw
                val amt = BanglaFormatters.toAsciiDigits(raw).replace(",", "").trim().toDoubleOrNull() ?: 0.0
                syncSlabsForAmountAndScheme(selectedScheme, amt, false)
            },
            label = { Text(stringResource(R.string.sanchaypatra_amount_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sanchaypatra_amount_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = rateInput,
                onValueChange = {
                    rateInput = it
                    hasCustomRate = true
                },
                label = { Text(stringResource(R.string.sanchaypatra_rate_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("sanchaypatra_rate_input")
            )
            OutlinedTextField(
                value = taxInput,
                onValueChange = {
                    taxInput = it
                    hasCustomTax = true
                },
                label = { Text(stringResource(R.string.sanchaypatra_tax_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("sanchaypatra_tax_input")
            )
        }

        if (hasCustomRate || hasCustomTax) {
            TextButton(
                onClick = {
                    hasCustomRate = false
                    hasCustomTax = false
                    syncSlabsForAmountAndScheme(selectedScheme, parsedAmount, true)
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.sanchaypatra_reset_slab))
            }
        }

        // Emerald-Gold Result Hero
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sanchaypatra_result_card"),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, GoldBright.copy(alpha = 0.55f)),
            shadowElevation = 2.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(colors = listOf(EmeraldDark, EmeraldPrimary)))
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = when (selectedScheme.payoutsPerYear) {
                            12 -> stringResource(R.string.sanchaypatra_net_per_payout_monthly)
                            4 -> stringResource(R.string.sanchaypatra_net_per_payout_quarterly)
                            else -> stringResource(R.string.sanchaypatra_net_per_payout_yearly)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Text(
                        text = BanglaFormatters.formatTaka(result.netPerPayout, isBangla),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = GoldBright
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.18f))
                    Text(
                        text = stringResource(
                            R.string.sanchaypatra_gross_annual,
                            BanglaFormatters.formatTaka(result.grossAnnualProfit, isBangla)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                    Text(
                        text = stringResource(
                            R.string.sanchaypatra_tds_annual,
                            BanglaFormatters.formatTaka(result.annualSourceTax, isBangla)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.86f)
                    )
                    Text(
                        text = stringResource(
                            R.string.sanchaypatra_total_net_profit,
                            BanglaFormatters.formatInt(result.tenureMonths, isBangla),
                            BanglaFormatters.formatTaka(result.totalNetProfit, isBangla)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        text = stringResource(
                            R.string.sanchaypatra_maturity_total,
                            BanglaFormatters.formatTaka(result.totalMaturityValue, isBangla)
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = GoldBright
                    )
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.sanchaypatra_circular_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
