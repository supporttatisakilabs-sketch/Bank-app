package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountType
import com.example.util.BanglaFormatters
import com.example.util.SanchaypatraAndGoalCalculator

@Composable
fun GoalPlannerContent(
    isBangla: Boolean,
    defaultSourceTaxRate: Double,
    onOpenPrefilledAccountForm: (
        type: AccountType,
        amount: Double,
        tenureMonths: Int,
        ratePercent: Double,
        nicknameHint: String
    ) -> Unit
) {
    var targetInput by remember { mutableStateOf("1000000") }
    var tenureInput by remember { mutableStateOf("60") }
    var rateInput by remember { mutableStateOf("9.0") }
    var taxInput by remember { mutableStateOf(defaultSourceTaxRate.toString()) }

    val targetAmt = BanglaFormatters.toAsciiDigits(targetInput).replace(",", "").trim().toDoubleOrNull() ?: 0.0
    val tenureMonths = (BanglaFormatters.toAsciiDigits(tenureInput).trim().toIntOrNull() ?: 12).coerceIn(1, 600)
    val rate = (BanglaFormatters.toAsciiDigits(rateInput).replace(",", "").trim().toDoubleOrNull() ?: 0.0).coerceIn(0.0, 50.0)
    val tax = (BanglaFormatters.toAsciiDigits(taxInput).replace(",", "").trim().toDoubleOrNull() ?: 10.0).coerceIn(0.0, 100.0)

    val plan = remember(targetAmt, tenureMonths, rate, tax) {
        SanchaypatraAndGoalCalculator.calculateSavingsGoalPlan(
            targetAmount = targetAmt,
            tenureMonths = tenureMonths,
            annualRatePercent = rate,
            taxRatePercent = tax
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(PaddingValues(12.dp)),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = targetInput,
            onValueChange = { targetInput = it },
            label = { Text(stringResource(R.string.goal_planner_target_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("goal_planner_target_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = tenureInput,
                onValueChange = { tenureInput = it },
                label = { Text(stringResource(R.string.goal_planner_tenure_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = rateInput,
                onValueChange = { rateInput = it },
                label = { Text(stringResource(R.string.goal_planner_rate_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedTextField(
            value = taxInput,
            onValueChange = { taxInput = it },
            label = { Text(stringResource(R.string.goal_planner_tax_label)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("goal_planner_result_card"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.goal_planner_dps_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = stringResource(
                        R.string.goal_planner_dps_monthly,
                        BanglaFormatters.formatTaka(plan.requiredMonthlyDps, isBangla)
                    ),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(
                        R.string.goal_planner_dps_breakdown,
                        BanglaFormatters.formatTaka(plan.totalDpsDeposited, isBangla),
                        BanglaFormatters.formatTaka(plan.dpsExpectedNetProfit, isBangla)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                Text(
                    text = stringResource(
                        R.string.goal_planner_fdr_alt,
                        BanglaFormatters.formatTaka(plan.equivalentFdrPrincipal, isBangla),
                        BanglaFormatters.formatTaka(plan.fdrExpectedNetProfit, isBangla)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        Button(
            onClick = {
                onOpenPrefilledAccountForm(
                    AccountType.DPS,
                    plan.requiredMonthlyDps,
                    tenureMonths,
                    rate,
                    if (isBangla) "লক্ষ্য DPS" else "Goal DPS"
                )
            },
            enabled = plan.requiredMonthlyDps > 0.0,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("goal_open_dps_button")
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.goal_planner_open_dps_cta))
        }

        OutlinedButton(
            onClick = {
                onOpenPrefilledAccountForm(
                    AccountType.FDR,
                    plan.equivalentFdrPrincipal,
                    tenureMonths,
                    rate,
                    if (isBangla) "লক্ষ্য FDR" else "Goal FDR"
                )
            },
            enabled = plan.equivalentFdrPrincipal > 0.0,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("goal_open_fdr_button")
        ) {
            Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.goal_planner_open_fdr_cta))
        }
    }
}
