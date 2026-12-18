package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountMaturityWizardSheet(
    account: AccountEntity,
    transactions: List<TransactionEntity>,
    isBangla: Boolean,
    initialTab: Int = 0,
    onDismiss: () -> Unit,
    onConfirmRenew: (
        targetType: AccountType,
        newPrincipalOrInstallment: Double,
        newInterestRate: Double,
        newTenureMonths: Int,
        newStartDateMillis: Long,
        newAutoRenewal: Boolean,
        renewalNote: String
    ) -> Unit,
    onConfirmEncashClose: (
        finalPayoutAmount: Double,
        closingDateMillis: Long,
        noteText: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    val basePrincipal = remember(account, transactions) {
        FinancialCalculator.calculateAccountPrincipalOrBalance(account, transactions).coerceAtLeast(0.0)
    }
    val maturityWithProfit = remember(account, transactions) {
        when (account.accountType) {
            AccountType.FDR -> FinancialCalculator.calculateFdr(account).netMaturityReceivable
            AccountType.DPS -> {
                val proj = FinancialCalculator.calculateDps(account, transactions)
                if (proj.actualDeposited > 0.0) proj.maturityReceivable else proj.projectedTotalDeposited
            }
            AccountType.SAVINGS, AccountType.CURRENT -> basePrincipal
        }
    }

    // Renew state
    val defaultTargetType = remember(account.accountType) {
        if (account.accountType == AccountType.FDR) AccountType.FDR else AccountType.DPS
    }
    var targetType by remember { mutableStateOf(defaultTargetType) }
    var amountInput by remember {
        val initialVal = if (defaultTargetType == AccountType.FDR) maturityWithProfit else account.monthlyInstallment
        mutableStateOf(initialVal.roundToLong().coerceAtLeast(0L).toString())
    }
    var rateInput by remember { mutableStateOf(account.interestRate.toString()) }
    var tenureInput by remember {
        mutableStateOf(account.tenureMonths.takeIf { it > 0 }?.toString() ?: "12")
    }
    var newStartDateMillis by remember {
        mutableLongStateOf(
            if (account.maturityDateMillis > 0L) account.maturityDateMillis else System.currentTimeMillis()
        )
    }
    var autoRenewal by remember { mutableStateOf(account.autoRenewal) }
    var renewNoteInput by remember { mutableStateOf("") }
    var showRenewDatePicker by remember { mutableStateOf(false) }

    // Encash / Close state
    var closePayoutInput by remember {
        mutableStateOf(maturityWithProfit.roundToLong().coerceAtLeast(0L).toString())
    }
    var closeDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val defaultCloseNote = stringResource(R.string.wizard_close_default_note)
    var closeNoteInput by remember { mutableStateOf(defaultCloseNote) }
    var showCloseDatePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.wizard_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            SecondaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(stringResource(R.string.wizard_tab_renew)) },
                    icon = { Icon(Icons.Default.Autorenew, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("wizard_tab_renew")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(stringResource(R.string.wizard_tab_close)) },
                    icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("wizard_tab_close")
                )
            }

            if (selectedTab == 0) {
                Text(
                    text = stringResource(R.string.wizard_renew_target_type),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = targetType == AccountType.FDR,
                        onClick = {
                            targetType = AccountType.FDR
                            amountInput = maturityWithProfit.roundToLong().coerceAtLeast(0L).toString()
                        },
                        label = { Text(stringResource(R.string.type_fdr)) }
                    )
                    FilterChip(
                        selected = targetType == AccountType.DPS,
                        onClick = {
                            targetType = AccountType.DPS
                            val dpsAmt = account.monthlyInstallment.takeIf { it > 0.0 } ?: 5000.0
                            amountInput = dpsAmt.roundToLong().toString()
                        },
                        label = { Text(stringResource(R.string.type_dps)) }
                    )
                }

                if (targetType == AccountType.FDR) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = amountInput == basePrincipal.roundToLong().toString(),
                            onClick = { amountInput = basePrincipal.roundToLong().toString() },
                            label = {
                                Text(
                                    stringResource(
                                        R.string.wizard_renew_mode_principal,
                                        BanglaFormatters.formatTaka(basePrincipal, isBangla)
                                    ),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                        FilterChip(
                            selected = amountInput == maturityWithProfit.roundToLong().toString(),
                            onClick = { amountInput = maturityWithProfit.roundToLong().toString() },
                            label = {
                                Text(
                                    stringResource(
                                        R.string.wizard_renew_mode_with_profit,
                                        BanglaFormatters.formatTaka(maturityWithProfit, isBangla)
                                    ),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = {
                        Text(
                            if (targetType == AccountType.FDR) {
                                stringResource(R.string.wizard_renew_amount_fdr)
                            } else {
                                stringResource(R.string.wizard_renew_amount_dps)
                            }
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_renew_amount_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = rateInput,
                        onValueChange = { rateInput = it },
                        label = { Text(stringResource(R.string.form_interest_rate)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = tenureInput,
                        onValueChange = { tenureInput = it },
                        label = { Text(stringResource(R.string.form_tenure_months)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { showRenewDatePicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                R.string.detail_start_date,
                                BanglaFormatters.formatDate(newStartDateMillis, isBangla)
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.form_auto_renewal), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = autoRenewal, onCheckedChange = { autoRenewal = it })
                }

                OutlinedTextField(
                    value = renewNoteInput,
                    onValueChange = { renewNoteInput = it },
                    label = { Text(stringResource(R.string.form_notes)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(
                            R.string.wizard_renew_preview,
                            BanglaFormatters.formatInt(account.renewalCount + 1, isBangla)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                val parsedAmt = BanglaFormatters.toAsciiDigits(amountInput).replace(",", "").trim().toDoubleOrNull() ?: 0.0
                val parsedRate = BanglaFormatters.toAsciiDigits(rateInput).replace(",", "").trim().toDoubleOrNull() ?: account.interestRate
                val parsedTenure = (BanglaFormatters.toAsciiDigits(tenureInput).trim().toIntOrNull() ?: 12).coerceIn(1, 600)

                Button(
                    onClick = {
                        onConfirmRenew(
                            targetType,
                            parsedAmt,
                            parsedRate,
                            parsedTenure,
                            newStartDateMillis,
                            autoRenewal,
                            renewNoteInput
                        )
                    },
                    enabled = parsedAmt > 0.0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("wizard_renew_confirm_button")
                ) {
                    Icon(Icons.Default.Autorenew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.wizard_renew_confirm))
                }
            } else {
                OutlinedTextField(
                    value = closePayoutInput,
                    onValueChange = { closePayoutInput = it },
                    label = { Text(stringResource(R.string.wizard_close_payout_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wizard_close_payout_input")
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { showCloseDatePicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stringResource(R.string.wizard_close_date_label)}: ${
                                BanglaFormatters.formatDate(closeDateMillis, isBangla)
                            }",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }

                OutlinedTextField(
                    value = closeNoteInput,
                    onValueChange = { closeNoteInput = it },
                    label = { Text(stringResource(R.string.wizard_close_note_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.wizard_close_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                val parsedClosePayout = BanglaFormatters.toAsciiDigits(closePayoutInput)
                    .replace(",", "").trim().toDoubleOrNull() ?: 0.0

                Button(
                    onClick = {
                        onConfirmEncashClose(parsedClosePayout, closeDateMillis, closeNoteInput)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("wizard_close_confirm_button")
                ) {
                    Text(stringResource(R.string.wizard_close_confirm))
                }
            }
        }
    }

    if (showRenewDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = newStartDateMillis)
        DatePickerDialog(
            onDismissRequest = { showRenewDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { newStartDateMillis = it }
                    showRenewDatePicker = false
                }) { Text(stringResource(R.string.detail_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showRenewDatePicker = false }) {
                    Text(stringResource(R.string.detail_cancel))
                }
            }
        ) { DatePicker(state = state) }
    }

    if (showCloseDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = closeDateMillis)
        DatePickerDialog(
            onDismissRequest = { showCloseDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { closeDateMillis = it }
                    showCloseDatePicker = false
                }) { Text(stringResource(R.string.detail_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showCloseDatePicker = false }) {
                    Text(stringResource(R.string.detail_cancel))
                }
            }
        ) { DatePicker(state = state) }
    }
}
