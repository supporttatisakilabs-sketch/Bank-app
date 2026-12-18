package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.example.data.directory.BangladeshBankCatalog
import com.example.data.directory.CustomBranchRecord
import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountType
import com.example.ui.components.BankDirectoryBottomSheet
import com.example.ui.components.BranchDirectoryBottomSheet
import com.example.ui.components.GlobalBranchSearchBottomSheet
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator

private enum class TenureCalcMode {
    TENURE_DRIVES_MATURITY,
    DATES_DRIVE_TENURE
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountFormScreen(
    existingAccount: AccountEntity?,
    isBangla: Boolean,
    defaultTaxRate: Double = 10.0,
    draftBank: String? = null,
    draftBranch: String? = null,
    draftType: AccountType? = null,
    draftAmount: Double? = null,
    draftTenureMonths: Int? = null,
    draftRate: Double? = null,
    draftNickname: String? = null,
    customBranches: List<CustomBranchRecord> = emptyList(),
    onSaveCustomBranch: (CustomBranchRecord) -> Unit = {},
    onDeleteCustomBranch: (String) -> Unit = {},
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    onSave: (AccountEntity) -> Unit
) {
    var bankName by remember(existingAccount?.id, draftBank) {
        mutableStateOf(existingAccount?.bankName ?: draftBank ?: "")
    }
    var branch by remember(existingAccount?.id, draftBranch) {
        mutableStateOf(existingAccount?.branch ?: draftBranch ?: "")
    }
    var accountType by remember(existingAccount?.id, draftType) {
        mutableStateOf(existingAccount?.accountType ?: draftType ?: AccountType.DPS)
    }
    var nickname by remember(existingAccount?.id, draftNickname) {
        mutableStateOf(existingAccount?.nickname ?: draftNickname ?: "")
    }
    var accountNumber by remember(existingAccount?.id) { mutableStateOf(existingAccount?.last4Digits ?: "") }
    var accountHolder by remember(existingAccount?.id) {
        mutableStateOf(existingAccount?.accountHolder ?: AccountHolder.SELF)
    }
    var nomineeName by remember(existingAccount?.id) { mutableStateOf(existingAccount?.nomineeName ?: "") }
    var interestRate by remember(existingAccount?.id, draftRate) {
        mutableStateOf(existingAccount?.interestRate?.toString() ?: draftRate?.toString() ?: "8.5")
    }

    val initialStartMillis = remember(existingAccount?.id) {
        existingAccount?.startDateMillis ?: System.currentTimeMillis()
    }
    val initialTenureInt = remember(existingAccount?.id, draftTenureMonths) {
        existingAccount?.tenureMonths?.takeIf { it > 0 }
            ?: draftTenureMonths?.takeIf { it > 0 }
            ?: 60
    }
    val initialCalcMode = remember(existingAccount?.id) {
        if (existingAccount != null && existingAccount.maturityDateMillis > 0L) {
            val autoExpected = FinancialCalculator.calculateAutoMaturityDateMillis(
                existingAccount.startDateMillis,
                initialTenureInt
            )
            val sameDay = FinancialCalculator.startOfDayMillis(autoExpected) ==
                FinancialCalculator.startOfDayMillis(existingAccount.maturityDateMillis)
            if (sameDay) TenureCalcMode.TENURE_DRIVES_MATURITY else TenureCalcMode.DATES_DRIVE_TENURE
        } else {
            TenureCalcMode.TENURE_DRIVES_MATURITY
        }
    }
    val initialMaturityMillis = remember(existingAccount?.id) {
        when {
            existingAccount != null && existingAccount.maturityDateMillis > 0L -> existingAccount.maturityDateMillis
            existingAccount == null ||
                existingAccount.accountType == AccountType.DPS ||
                existingAccount.accountType == AccountType.FDR ->
                FinancialCalculator.calculateAutoMaturityDateMillis(initialStartMillis, initialTenureInt)
            else -> 0L
        }
    }

    var startDateMillis by remember(existingAccount?.id) { mutableLongStateOf(initialStartMillis) }
    var maturityDateMillis by remember(existingAccount?.id) { mutableLongStateOf(initialMaturityMillis) }
    var calcMode by remember(existingAccount?.id) { mutableStateOf(initialCalcMode) }
    var tenureMonths by remember(existingAccount?.id) { mutableStateOf(initialTenureInt.toString()) }

    var monthlyInstallment by remember(existingAccount?.id, draftAmount, draftType) {
        val prefillDps = if ((draftType ?: AccountType.DPS) == AccountType.DPS && draftAmount != null && draftAmount > 0.0) {
            draftAmount.toLong().toString()
        } else null
        mutableStateOf(existingAccount?.monthlyInstallment?.takeIf { it > 0 }?.toString() ?: prefillDps ?: "5000")
    }
    var installmentDay by remember(existingAccount?.id) {
        mutableStateOf((existingAccount?.installmentDay ?: 10).toString())
    }
    var principalAmount by remember(existingAccount?.id, draftAmount, draftType) {
        val prefillFdr = if (draftType == AccountType.FDR && draftAmount != null && draftAmount > 0.0) {
            draftAmount.toLong().toString()
        } else null
        mutableStateOf(existingAccount?.principalAmount?.takeIf { it > 0 }?.toString() ?: prefillFdr ?: "100000")
    }
    var autoRenewal by remember(existingAccount?.id) { mutableStateOf(existingAccount?.autoRenewal ?: false) }
    var taxExciseRate by remember(existingAccount?.id, defaultTaxRate) {
        mutableStateOf((existingAccount?.taxExciseRate ?: defaultTaxRate).toString())
    }
    var notes by remember(existingAccount?.id) { mutableStateOf(existingAccount?.notes ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Safe one-shot hydration if an existing account arrives after initial frame, without wiping live edits
    var hydratedId by remember { mutableStateOf(existingAccount?.id) }
    LaunchedEffect(existingAccount) {
        if (existingAccount != null && hydratedId != existingAccount.id) {
            hydratedId = existingAccount.id
            bankName = existingAccount.bankName
            branch = existingAccount.branch
            accountType = existingAccount.accountType
            nickname = existingAccount.nickname
            accountNumber = existingAccount.last4Digits
            accountHolder = existingAccount.accountHolder
            nomineeName = existingAccount.nomineeName
            interestRate = existingAccount.interestRate.toString()
            startDateMillis = existingAccount.startDateMillis
            val t = existingAccount.tenureMonths.takeIf { it > 0 } ?: 60
            tenureMonths = t.toString()
            maturityDateMillis = if (existingAccount.maturityDateMillis > 0L) {
                existingAccount.maturityDateMillis
            } else {
                FinancialCalculator.calculateAutoMaturityDateMillis(existingAccount.startDateMillis, t)
            }
            monthlyInstallment = existingAccount.monthlyInstallment.takeIf { it > 0 }?.toString() ?: "5000"
            installmentDay = existingAccount.installmentDay.toString()
            principalAmount = existingAccount.principalAmount.takeIf { it > 0 }?.toString() ?: "100000"
            autoRenewal = existingAccount.autoRenewal
            taxExciseRate = existingAccount.taxExciseRate.toString()
            notes = existingAccount.notes
        }
    }

    var bankError by remember { mutableStateOf(false) }
    var nicknameError by remember { mutableStateOf(false) }
    var accountNoError by remember { mutableStateOf(false) }
    var rateError by remember { mutableStateOf(false) }
    var installmentError by remember { mutableStateOf(false) }
    var tenureError by remember { mutableStateOf(false) }
    var dayError by remember { mutableStateOf(false) }
    var principalError by remember { mutableStateOf(false) }
    var taxError by remember { mutableStateOf(false) }
    var dateError by remember { mutableStateOf(false) }

    var showStartPicker by remember { mutableStateOf(false) }
    var showMaturityPicker by remember { mutableStateOf(false) }
    var showBankSheet by remember { mutableStateOf(false) }
    var showBranchSheet by remember { mutableStateOf(false) }
    var showGlobalBranchSheet by remember { mutableStateOf(false) }

    val bankInteractionSource = remember { MutableInteractionSource() }
    val branchInteractionSource = remember { MutableInteractionSource() }
    LaunchedEffect(bankInteractionSource) {
        bankInteractionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release) showBankSheet = true
        }
    }
    LaunchedEffect(branchInteractionSource) {
        branchInteractionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release) showBranchSheet = true
        }
    }

    val routingResolution = remember(bankName, branch, customBranches) {
        BangladeshBankCatalog.resolveRoutingInfo(bankName, branch, customBranches)
    }

    // Event-driven bidirectional calculation handlers (zero circular LaunchedEffect loops)
    fun onTenureInputChanged(input: String) {
        val cleaned = BanglaFormatters.toAsciiDigits(input).filter { it.isDigit() }.take(3)
        tenureMonths = cleaned
        tenureError = false
        val parsed = cleaned.toIntOrNull()
        if (parsed != null && parsed in 1..600) {
            calcMode = TenureCalcMode.TENURE_DRIVES_MATURITY
            maturityDateMillis = FinancialCalculator.calculateAutoMaturityDateMillis(startDateMillis, parsed)
            dateError = false
        }
    }

    fun onStartDatePicked(newStartMillis: Long) {
        startDateMillis = newStartMillis
        if (calcMode == TenureCalcMode.TENURE_DRIVES_MATURITY) {
            val parsed = BanglaFormatters.toAsciiDigits(tenureMonths).trim().toIntOrNull()
            if (parsed != null && parsed in 1..600 &&
                (accountType == AccountType.DPS || accountType == AccountType.FDR || maturityDateMillis > 0L)
            ) {
                maturityDateMillis = FinancialCalculator.calculateAutoMaturityDateMillis(newStartMillis, parsed)
                dateError = false
            }
        } else if (maturityDateMillis > 0L) {
            if (maturityDateMillis < newStartMillis) {
                dateError = true
            } else {
                dateError = false
                val computedMonths = FinancialCalculator.calculateTenureMonthsBetween(newStartMillis, maturityDateMillis)
                if (computedMonths > 0) {
                    tenureMonths = computedMonths.toString()
                    tenureError = false
                }
            }
        }
    }

    fun onMaturityDatePicked(newMaturityMillis: Long) {
        maturityDateMillis = newMaturityMillis
        if (newMaturityMillis < startDateMillis) {
            dateError = true
        } else {
            dateError = false
            calcMode = TenureCalcMode.DATES_DRIVE_TENURE
            val computedMonths = FinancialCalculator.calculateTenureMonthsBetween(startDateMillis, newMaturityMillis)
            if (computedMonths > 0) {
                tenureMonths = computedMonths.toString()
                tenureError = false
            }
        }
    }

    val requiredErr = stringResource(R.string.form_error_required)
    val accountNoErr = stringResource(R.string.form_error_last4)
    val positiveErr = stringResource(R.string.form_error_positive_amount)
    val rateErr = stringResource(R.string.form_error_rate_range)
    val taxErr = stringResource(R.string.form_error_tax_range)
    val dateErr = stringResource(R.string.form_error_maturity_before_start)

    val parsedTenureDisplay = BanglaFormatters.toAsciiDigits(tenureMonths).trim().toIntOrNull() ?: 0
    val dateDerivedMonths = if (maturityDateMillis > startDateMillis) {
        FinancialCalculator.calculateTenureMonthsBetween(startDateMillis, maturityDateMillis)
    } else 0

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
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
                },
                actions = {
                    IconButton(onClick = onGoHome, modifier = Modifier.testTag("form_home_button")) {
                        Icon(Icons.Default.Home, contentDescription = stringResource(R.string.nav_go_home))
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
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.form_account_type),
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountType.entries.forEach { type ->
                    FilterChip(
                        selected = accountType == type,
                        onClick = {
                            accountType = type
                            if ((type == AccountType.DPS || type == AccountType.FDR) &&
                                maturityDateMillis == 0L &&
                                parsedTenureDisplay > 0
                            ) {
                                maturityDateMillis = FinancialCalculator.calculateAutoMaturityDateMillis(
                                    startDateMillis,
                                    parsedTenureDisplay
                                )
                            }
                        },
                        label = { Text(accountTypeLabel(type)) }
                    )
                }
            }

            // Global Cross-Bank Branch, Uposhakha & Routing Quick Finder
            Surface(
                onClick = { showGlobalBranchSheet = true },
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_global_branch_finder_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .padding(7.dp)
                                .size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.form_global_branch_finder_cta),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = stringResource(R.string.form_global_branch_finder_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Scheduled Bank Selector (tap anywhere or arrow to open searchable Bangladesh Bank sheet)
            OutlinedTextField(
                value = bankName,
                onValueChange = {
                    bankName = it
                    bankError = false
                },
                readOnly = true,
                interactionSource = bankInteractionSource,
                isError = bankError,
                label = { Text(stringResource(R.string.form_bank_name)) },
                leadingIcon = { Icon(Icons.Default.AccountBalance, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = { showBankSheet = true },
                        modifier = Modifier.testTag("form_bank_dropdown_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = stringResource(R.string.form_select_bank_cd)
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_bank_name"),
                singleLine = true
            )

            // Bank-Specific Branch Selector (tap anywhere or arrow to open bank-filtered branch sheet)
            OutlinedTextField(
                value = branch,
                onValueChange = { branch = it },
                readOnly = true,
                interactionSource = branchInteractionSource,
                label = { Text(stringResource(R.string.form_branch)) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (branch.isNotBlank()) {
                            IconButton(
                                onClick = { branch = "" },
                                modifier = Modifier.testTag("form_branch_clear_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = stringResource(R.string.accounts_clear_branch),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { showBranchSheet = true },
                            modifier = Modifier.testTag("form_branch_dropdown_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = stringResource(R.string.form_select_branch_cd)
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_branch_name"),
                singleLine = true
            )

            // Routing Number / Bank BEFTN Prefix Info Badge
            if (routingResolution.exactRoutingNumber != null || routingResolution.bankPrefix != null) {
                Surface(
                    color = if (routingResolution.exactRoutingNumber != null) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("form_routing_info_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = if (routingResolution.exactRoutingNumber != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when {
                                routingResolution.exactRoutingNumber != null && routingResolution.isCustomRouting ->
                                    stringResource(
                                        R.string.routing_custom_saved_label,
                                        BanglaFormatters.toLocalizedDigits(routingResolution.exactRoutingNumber, isBangla)
                                    )
                                routingResolution.exactRoutingNumber != null ->
                                    stringResource(
                                        R.string.routing_verified_label,
                                        BanglaFormatters.toLocalizedDigits(routingResolution.exactRoutingNumber, isBangla)
                                    )
                                else ->
                                    stringResource(
                                        R.string.routing_prefix_label,
                                        BanglaFormatters.toLocalizedDigits(routingResolution.bankPrefix!!, isBangla)
                                    )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (routingResolution.exactRoutingNumber != null) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = nickname,
                onValueChange = {
                    nickname = it
                    nicknameError = false
                },
                isError = nicknameError,
                label = { Text(stringResource(R.string.form_nickname)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("form_nickname"),
                singleLine = true
            )

            // Unrestricted Account Number (4..32 digits/letters/hyphens)
            OutlinedTextField(
                value = accountNumber,
                onValueChange = { input ->
                    accountNumber = BanglaFormatters.toAsciiDigits(input)
                        .filter { it.isDigit() || it in 'A'..'Z' || it in 'a'..'z' || it == '-' }
                        .take(32)
                    accountNoError = false
                },
                isError = accountNoError,
                label = { Text(stringResource(R.string.form_last4)) },
                supportingText = { Text(stringResource(R.string.form_last4_helper)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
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
                onValueChange = {
                    interestRate = it
                    rateError = false
                },
                isError = rateError,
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
                    modifier = Modifier
                        .weight(1f)
                        .testTag("form_start_date_button")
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
                    border = if (dateError) {
                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
                    } else {
                        ButtonDefaults.outlinedButtonBorder(true)
                    },
                    colors = if (dateError) {
                        ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    } else {
                        ButtonDefaults.outlinedButtonColors()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("form_maturity_date_button")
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

            // Live Bidirectional Duration Banner (Years + Months)
            val displayMonthsForBanner = when {
                calcMode == TenureCalcMode.DATES_DRIVE_TENURE && maturityDateMillis > startDateMillis -> dateDerivedMonths
                accountType == AccountType.DPS || accountType == AccountType.FDR -> parsedTenureDisplay
                maturityDateMillis > startDateMillis -> dateDerivedMonths
                else -> 0
            }
            if (displayMonthsForBanner > 0 || (maturityDateMillis > startDateMillis && dateDerivedMonths == 0)) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("form_tenure_summary_badge")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = if (displayMonthsForBanner > 0) {
                                        stringResource(
                                            R.string.form_tenure_years_months,
                                            BanglaFormatters.formatTenureYearsMonths(displayMonthsForBanner, isBangla)
                                        )
                                    } else {
                                        stringResource(R.string.form_tenure_less_than_month)
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = if (calcMode == TenureCalcMode.TENURE_DRIVES_MATURITY) {
                                        stringResource(R.string.form_auto_maturity_active)
                                    } else {
                                        stringResource(R.string.form_tenure_from_dates)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                        if (calcMode == TenureCalcMode.DATES_DRIVE_TENURE &&
                            (accountType == AccountType.DPS || accountType == AccountType.FDR)
                        ) {
                            TextButton(
                                onClick = {
                                    calcMode = TenureCalcMode.TENURE_DRIVES_MATURITY
                                    val months = parsedTenureDisplay.coerceAtLeast(1)
                                    maturityDateMillis = FinancialCalculator.calculateAutoMaturityDateMillis(
                                        startDateMillis,
                                        months
                                    )
                                    dateError = false
                                },
                                modifier = Modifier.testTag("form_auto_maturity_reset")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.form_auto_maturity_reset))
                            }
                        }
                    }
                }
            }

            if (accountType == AccountType.DPS) {
                OutlinedTextField(
                    value = monthlyInstallment,
                    onValueChange = {
                        monthlyInstallment = it
                        installmentError = false
                    },
                    isError = installmentError,
                    label = { Text(stringResource(R.string.form_monthly_installment)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = tenureMonths,
                    onValueChange = ::onTenureInputChanged,
                    isError = tenureError,
                    label = { Text(stringResource(R.string.form_tenure_months)) },
                    supportingText = {
                        if (parsedTenureDisplay > 0) {
                            Text(BanglaFormatters.formatTenureYearsMonths(parsedTenureDisplay, isBangla))
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("form_tenure_months"),
                    singleLine = true
                )
                OutlinedTextField(
                    value = installmentDay,
                    onValueChange = {
                        installmentDay = BanglaFormatters.toAsciiDigits(it).filter { ch -> ch.isDigit() }.take(2)
                        dayError = false
                    },
                    isError = dayError,
                    label = { Text(stringResource(R.string.form_installment_day)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                val previewDpsMonthly = BanglaFormatters.toAsciiDigits(monthlyInstallment)
                    .replace(",", "")
                    .trim()
                    .toDoubleOrNull() ?: 0.0
                if (previewDpsMonthly > 0.0 && parsedTenureDisplay > 0) {
                    val estMaturityDeposits = previewDpsMonthly * parsedTenureDisplay
                    val estAnnualDuty = FinancialCalculator.calculateBangladeshExciseDuty(estMaturityDeposits)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.dps_bd_excise_est),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (estAnnualDuty == 0.0) {
                                    stringResource(R.string.bd_excise_duty_free)
                                } else {
                                    BanglaFormatters.formatTaka(estAnnualDuty, isBangla)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (accountType == AccountType.FDR) {
                OutlinedTextField(
                    value = principalAmount,
                    onValueChange = {
                        principalAmount = it
                        principalError = false
                    },
                    isError = principalError,
                    label = { Text(stringResource(R.string.form_principal_amount)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = tenureMonths,
                    onValueChange = ::onTenureInputChanged,
                    isError = tenureError,
                    label = { Text(stringResource(R.string.form_tenure_months)) },
                    supportingText = {
                        if (parsedTenureDisplay > 0) {
                            Text(BanglaFormatters.formatTenureYearsMonths(parsedTenureDisplay, isBangla))
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("form_tenure_months"),
                    singleLine = true
                )
                OutlinedTextField(
                    value = taxExciseRate,
                    onValueChange = {
                        taxExciseRate = it
                        taxError = false
                    },
                    isError = taxError,
                    label = { Text(stringResource(R.string.form_tax_rate)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                val previewFdrPrincipal = BanglaFormatters.toAsciiDigits(principalAmount)
                    .replace(",", "")
                    .trim()
                    .toDoubleOrNull() ?: 0.0
                if (previewFdrPrincipal > 0.0) {
                    val annualExcise = FinancialCalculator.calculateBangladeshExciseDuty(previewFdrPrincipal)
                    val yearsCount = ((parsedTenureDisplay.coerceAtLeast(1) + 11) / 12).coerceAtLeast(1)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.fdr_bd_excise_duty),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (annualExcise == 0.0) {
                                    stringResource(R.string.bd_excise_duty_free)
                                } else {
                                    stringResource(
                                        R.string.fdr_bd_excise_duty_annual,
                                        BanglaFormatters.formatTaka(annualExcise, isBangla),
                                        BanglaFormatters.formatInt(yearsCount, isBangla)
                                    )
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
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
                    val cleanAccountNo = BanglaFormatters.toAsciiDigits(accountNumber)
                        .trim()
                        .filter { it.isDigit() || it in 'A'..'Z' || it in 'a'..'z' || it == '-' }
                    val parsedRate = BanglaFormatters.toAsciiDigits(interestRate).replace(",", "").trim().toDoubleOrNull()
                    val parsedInstallment = BanglaFormatters.toAsciiDigits(monthlyInstallment).replace(",", "").trim().toDoubleOrNull()
                    val parsedTenure = BanglaFormatters.toAsciiDigits(tenureMonths).trim().toIntOrNull()
                    val parsedDay = BanglaFormatters.toAsciiDigits(installmentDay).trim().toIntOrNull()
                    val parsedPrincipal = BanglaFormatters.toAsciiDigits(principalAmount).replace(",", "").trim().toDoubleOrNull()
                    val parsedTax = BanglaFormatters.toAsciiDigits(taxExciseRate).replace(",", "").trim().toDoubleOrNull()

                    bankError = bankName.isBlank()
                    nicknameError = nickname.isBlank()
                    accountNoError = cleanAccountNo.length !in 4..32
                    rateError = parsedRate == null || parsedRate < 0.0 || parsedRate > 50.0
                    dateError = maturityDateMillis > 0L && maturityDateMillis < startDateMillis
                    installmentError = accountType == AccountType.DPS && (parsedInstallment == null || parsedInstallment <= 0.0)
                    tenureError = (accountType == AccountType.DPS || accountType == AccountType.FDR) &&
                        (parsedTenure == null || parsedTenure <= 0)
                    dayError = accountType == AccountType.DPS && (parsedDay == null || parsedDay !in 1..31)
                    principalError = accountType == AccountType.FDR && (parsedPrincipal == null || parsedPrincipal <= 0.0)
                    taxError = accountType == AccountType.FDR && (parsedTax == null || parsedTax < 0.0 || parsedTax > 100.0)

                    errorMsg = when {
                        bankError || nicknameError -> requiredErr
                        accountNoError -> accountNoErr
                        rateError -> rateErr
                        dateError -> dateErr
                        installmentError || tenureError || principalError || dayError -> positiveErr
                        taxError -> taxErr
                        else -> null
                    }

                    if (errorMsg == null) {
                        val effectiveTenure = when {
                            accountType == AccountType.DPS || accountType == AccountType.FDR -> (parsedTenure ?: 12)
                            dateDerivedMonths > 0 -> dateDerivedMonths
                            else -> existingAccount?.tenureMonths ?: 12
                        }
                        val entity = (existingAccount ?: AccountEntity(
                            id = "",
                            bankName = bankName.trim(),
                            accountType = accountType,
                            nickname = nickname.trim(),
                            last4Digits = cleanAccountNo
                        )).copy(
                            bankName = bankName.trim(),
                            branch = branch.trim(),
                            accountType = accountType,
                            nickname = nickname.trim(),
                            last4Digits = cleanAccountNo,
                            accountHolder = accountHolder,
                            nomineeName = nomineeName.trim(),
                            interestRate = parsedRate ?: 0.0,
                            startDateMillis = startDateMillis,
                            maturityDateMillis = maturityDateMillis,
                            notes = notes.trim(),
                            sampleAccount = false,
                            monthlyInstallment = if (accountType == AccountType.DPS) (parsedInstallment ?: 0.0) else 0.0,
                            tenureMonths = effectiveTenure,
                            installmentDay = (parsedDay ?: 10).coerceIn(1, 31),
                            principalAmount = if (accountType == AccountType.FDR) (parsedPrincipal ?: 0.0) else 0.0,
                            autoRenewal = autoRenewal,
                            taxExciseRate = parsedTax ?: 10.0
                        )
                        onSave(entity)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("form_save_account_button")
            ) {
                Text(stringResource(R.string.form_save_account))
            }
        }
    }

    if (showBankSheet) {
        BankDirectoryBottomSheet(
            currentBankName = bankName,
            isBangla = isBangla,
            onSelectBank = { chosenBank ->
                val changedBank = !chosenBank.equals(bankName.trim(), ignoreCase = true)
                bankName = chosenBank
                bankError = false
                if (changedBank && branch.isNotBlank()) {
                    val matchesNewBank = BangladeshBankCatalog.branchesForBank(
                        bankName = chosenBank,
                        customBranches = customBranches
                    ).any {
                        it.nameEn.equals(branch.trim(), ignoreCase = true) ||
                            it.nameBn.equals(branch.trim(), ignoreCase = true)
                    }
                    if (!matchesNewBank) branch = ""
                }
                showBankSheet = false
            },
            onDismiss = { showBankSheet = false }
        )
    }

    if (showBranchSheet) {
        BranchDirectoryBottomSheet(
            bankName = bankName,
            currentBranch = branch,
            isBangla = isBangla,
            customBranches = customBranches,
            onSelectBranch = { chosenBranch ->
                branch = chosenBranch
                showBranchSheet = false
            },
            onSelectBankAndBranch = { chosenBank, chosenBranch ->
                bankName = chosenBank
                branch = chosenBranch
                bankError = false
                showBranchSheet = false
            },
            onSaveCustomBranch = onSaveCustomBranch,
            onDeleteCustomBranch = onDeleteCustomBranch,
            onDismiss = { showBranchSheet = false }
        )
    }

    if (showGlobalBranchSheet) {
        GlobalBranchSearchBottomSheet(
            currentBankName = bankName,
            currentBranchName = branch,
            customBranches = customBranches,
            isBangla = isBangla,
            onSelectBankAndBranch = { chosenBank, chosenBranch ->
                bankName = chosenBank
                branch = chosenBranch
                bankError = false
                showGlobalBranchSheet = false
            },
            onSaveCustomBranch = onSaveCustomBranch,
            onDeleteCustomBranch = onDeleteCustomBranch,
            onDismiss = { showGlobalBranchSheet = false }
        )
    }

    if (showStartPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = startDateMillis)
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onStartDatePicked(it) }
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
                    state.selectedDateMillis?.let { onMaturityDatePicked(it) }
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
