package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountType
import com.example.util.BanglaFormatters

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountFormScreen(
    existingAccount: AccountEntity?,
    isBangla: Boolean,
    onBack: () -> Unit,
    onSave: (AccountEntity) -> Unit
) {
    var bankName by remember(existingAccount) { mutableStateOf(existingAccount?.bankName ?: "") }
    var branch by remember(existingAccount) { mutableStateOf(existingAccount?.branch ?: "") }
    var accountType by remember(existingAccount) {
        mutableStateOf(existingAccount?.accountType ?: AccountType.DPS)
    }
    var nickname by remember(existingAccount) { mutableStateOf(existingAccount?.nickname ?: "") }
    var last4Digits by remember(existingAccount) { mutableStateOf(existingAccount?.last4Digits ?: "") }
    var accountHolder by remember(existingAccount) {
        mutableStateOf(existingAccount?.accountHolder ?: AccountHolder.SELF)
    }
    var nomineeName by remember(existingAccount) { mutableStateOf(existingAccount?.nomineeName ?: "") }
    var interestRate by remember(existingAccount) {
        mutableStateOf(existingAccount?.interestRate?.toString() ?: "8.5")
    }
    var startDateMillis by remember(existingAccount) {
        mutableLongStateOf(existingAccount?.startDateMillis ?: System.currentTimeMillis())
    }
    var maturityDateMillis by remember(existingAccount) {
        mutableLongStateOf(existingAccount?.maturityDateMillis ?: 0L)
    }
    var monthlyInstallment by remember(existingAccount) {
        mutableStateOf(existingAccount?.monthlyInstallment?.takeIf { it > 0 }?.toString() ?: "5000")
    }
    var tenureMonths by remember(existingAccount) {
        mutableStateOf(existingAccount?.tenureMonths?.takeIf { it > 0 }?.toString() ?: "60")
    }
    var installmentDay by remember(existingAccount) {
        mutableStateOf((existingAccount?.installmentDay ?: 10).toString())
    }
    var principalAmount by remember(existingAccount) {
        mutableStateOf(existingAccount?.principalAmount?.takeIf { it > 0 }?.toString() ?: "100000")
    }
    var autoRenewal by remember(existingAccount) { mutableStateOf(existingAccount?.autoRenewal ?: false) }
    var taxExciseRate by remember(existingAccount) {
        mutableStateOf((existingAccount?.taxExciseRate ?: 10.0).toString())
    }
    var notes by remember(existingAccount) { mutableStateOf(existingAccount?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var showStartPicker by remember { mutableStateOf(false) }
    var showMaturityPicker by remember { mutableStateOf(false) }

    val requiredErr = stringResource(R.string.form_error_required)
    val last4Err = stringResource(R.string.form_error_last4)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (existingAccount == null) stringResource(R.string.form_add_account)
                        else stringResource(R.string.form_edit_account)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.form_account_type),
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountType.entries.forEach { type ->
                    FilterChip(
                        selected = accountType == type,
                        onClick = { accountType = type },
                        label = { Text(accountTypeLabel(type)) }
                    )
                }
            }

            OutlinedTextField(
                value = bankName,
                onValueChange = { bankName = it },
                label = { Text(stringResource(R.string.form_bank_name)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_bank_name"),
                singleLine = true
            )

            OutlinedTextField(
                value = branch,
                onValueChange = { branch = it },
                label = { Text(stringResource(R.string.form_branch)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = nickname,
                onValueChange = { nickname = it },
                label = { Text(stringResource(R.string.form_nickname)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_nickname"),
                singleLine = true
            )

            OutlinedTextField(
                value = last4Digits,
                onValueChange = { input ->
                    // Strictly accept at most 4 numeric digits (never store full account number)
                    last4Digits = BanglaFormatters.toAsciiDigits(input).filter { it.isDigit() }.take(4)
                },
                label = { Text(stringResource(R.string.form_last4)) },
                supportingText = { Text(stringResource(R.string.form_last4_helper)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_last4"),
                singleLine = true
            )

            Text(
                text = stringResource(R.string.form_holder),
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountHolder.entries.forEach { holder ->
                    FilterChip(
                        selected = accountHolder == holder,
                        onClick = { accountHolder = holder },
                        label = { Text(holderLabel(holder)) }
                    )
                }
            }

            OutlinedTextField(
                value = nomineeName,
                onValueChange = { nomineeName = it },
                label = { Text(stringResource(R.string.form_nominee)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = interestRate,
                onValueChange = { interestRate = it },
                label = { Text(stringResource(R.string.form_interest_rate)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showStartPicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null)
                    Text(
                        text = " ${stringResource(R.string.form_start_date)}: ${
                            BanglaFormatters.formatShortDate(startDateMillis, isBangla)
                        }",
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = { showMaturityPicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null)
                    Text(
                        text = " ${stringResource(R.string.form_maturity_date)}: ${
                            if (maturityDateMillis > 0L) BanglaFormatters.formatShortDate(maturityDateMillis, isBangla)
                            else "—"
                        }",
                        maxLines = 1
                    )
                }
            }

            if (accountType == AccountType.DPS) {
                OutlinedTextField(
                    value = monthlyInstallment,
                    onValueChange = { monthlyInstallment = it },
                    label = { Text(stringResource(R.string.form_monthly_installment)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = tenureMonths,
                    onValueChange = { tenureMonths = it },
                    label = { Text(stringResource(R.string.form_tenure_months)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = installmentDay,
                    onValueChange = { installmentDay = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text(stringResource(R.string.form_installment_day)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            if (accountType == AccountType.FDR) {
                OutlinedTextField(
                    value = principalAmount,
                    onValueChange = { principalAmount = it },
                    label = { Text(stringResource(R.string.form_principal_amount)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = tenureMonths,
                    onValueChange = { tenureMonths = it },
                    label = { Text(stringResource(R.string.form_tenure_months)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = taxExciseRate,
                    onValueChange = { taxExciseRate = it },
                    label = { Text(stringResource(R.string.form_tax_rate)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.form_auto_renewal), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = autoRenewal, onCheckedChange = { autoRenewal = it })
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.form_notes)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    val cleanLast4 = last4Digits.filter { it.isDigit() }
                    when {
                        bankName.isBlank() || nickname.isBlank() -> errorMsg = requiredErr
                        cleanLast4.length != 4 -> errorMsg = last4Err
                        else -> {
                            errorMsg = null
                            val entity = (existingAccount ?: AccountEntity(
                                id = "",
                                bankName = bankName.trim(),
                                accountType = accountType,
                                nickname = nickname.trim(),
                                last4Digits = cleanLast4
                            )).copy(
                                bankName = bankName.trim(),
                                branch = branch.trim(),
                                accountType = accountType,
                                nickname = nickname.trim(),
                                last4Digits = cleanLast4,
                                accountHolder = accountHolder,
                                nomineeName = nomineeName.trim(),
                                interestRate = interestRate.toDoubleOrNull() ?: 0.0,
                                startDateMillis = startDateMillis,
                                maturityDateMillis = maturityDateMillis,
                                notes = notes.trim(),
                                sampleAccount = existingAccount?.sampleAccount ?: false,
                                monthlyInstallment = if (accountType == AccountType.DPS) {
                                    monthlyInstallment.toDoubleOrNull() ?: 0.0
                                } else 0.0,
                                tenureMonths = tenureMonths.toIntOrNull() ?: 12,
                                installmentDay = (installmentDay.toIntOrNull() ?: 10).coerceIn(1, 31),
                                principalAmount = if (accountType == AccountType.FDR) {
                                    principalAmount.toDoubleOrNull() ?: 0.0
                                } else 0.0,
                                autoRenewal = autoRenewal,
                                taxExciseRate = taxExciseRate.toDoubleOrNull() ?: 10.0
                            )
                            onSave(entity)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("form_save_account_button")
            ) {
                Text(stringResource(R.string.form_save_account))
            }
        }
    }

    if (showStartPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = startDateMillis)
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { startDateMillis = it }
                    showStartPicker = false
                }) { Text(stringResource(R.string.detail_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showStartPicker = false }) {
                    Text(stringResource(R.string.detail_cancel))
                }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showMaturityPicker) {
        val initial = if (maturityDateMillis > 0L) maturityDateMillis else System.currentTimeMillis()
        val state = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { showMaturityPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { maturityDateMillis = it }
                    showMaturityPicker = false
                }) { Text(stringResource(R.string.detail_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showMaturityPicker = false }) {
                    Text(stringResource(R.string.detail_cancel))
                }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
