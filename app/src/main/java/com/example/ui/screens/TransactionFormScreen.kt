package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.local.maskedLast4
import com.example.util.BanglaFormatters
import com.example.util.SecurityUtils
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormScreen(
    accounts: List<AccountEntity>,
    initialAccountId: String?,
    existingTransaction: TransactionEntity?,
    initialAmount: Double? = null,
    initialType: TransactionType? = null,
    initialNotes: String? = null,
    isBangla: Boolean,
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    onCreateAccountFirst: () -> Unit,
    onSuppressAutoLock: () -> Unit,
    onSave: (TransactionEntity) -> Unit
) {
    val context = LocalContext.current
    var selectedAccountId by remember(existingTransaction?.id, initialAccountId) {
        mutableStateOf(
            existingTransaction?.accountId
                ?: initialAccountId
                ?: accounts.firstOrNull()?.id.orEmpty()
        )
    }
    var txType by remember(existingTransaction?.id, initialType) {
        mutableStateOf(existingTransaction?.txType ?: initialType ?: TransactionType.DEPOSIT)
    }
    var amountText by remember(existingTransaction?.id, initialAmount) {
        mutableStateOf(
            existingTransaction?.amount?.toString()
                ?: initialAmount?.toString()
                ?: ""
        )
    }
    var dateMillis by remember(existingTransaction?.id) {
        mutableLongStateOf(existingTransaction?.transactionDateMillis ?: System.currentTimeMillis())
    }
    var notes by remember(existingTransaction?.id, initialNotes) {
        mutableStateOf(existingTransaction?.notes ?: initialNotes ?: "")
    }
    val originalAttachmentPath = remember(existingTransaction?.id) {
        existingTransaction?.attachmentPath ?: ""
    }
    var attachmentPath by remember(existingTransaction?.id) {
        mutableStateOf(originalAttachmentPath)
    }
    val pendingDeletesOnSave = remember(existingTransaction?.id) { mutableStateListOf<String>() }

    var hydratedTxId by remember { mutableStateOf(existingTransaction?.id) }
    LaunchedEffect(existingTransaction) {
        if (existingTransaction != null && hydratedTxId != existingTransaction.id) {
            hydratedTxId = existingTransaction.id
            selectedAccountId = existingTransaction.accountId
            txType = existingTransaction.txType
            amountText = existingTransaction.amount.toString()
            dateMillis = existingTransaction.transactionDateMillis
            notes = existingTransaction.notes
            attachmentPath = existingTransaction.attachmentPath
        }
    }
    LaunchedEffect(accounts, initialAccountId) {
        if (selectedAccountId.isBlank()) {
            selectedAccountId = initialAccountId ?: accounts.firstOrNull()?.id.orEmpty()
        }
    }

    var accountDropdownExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var accountError by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                val copied = SecurityUtils.copyUriToPrivateStorage(context, uri)
                if (!copied.isNullOrBlank()) {
                    if (attachmentPath.isNotBlank() && attachmentPath != copied) {
                        if (attachmentPath == originalAttachmentPath) {
                            pendingDeletesOnSave.add(attachmentPath)
                        } else {
                            SecurityUtils.deletePrivateAttachment(attachmentPath)
                        }
                    }
                    attachmentPath = copied
                }
            }
        }
    )

    val selectedAccount = accounts.firstOrNull { it.id == selectedAccountId }
    val requiredErr = stringResource(R.string.form_error_required)
    val positiveErr = stringResource(R.string.form_error_positive_amount)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (existingTransaction == null) stringResource(R.string.tx_new_title)
                        else stringResource(R.string.tx_edit_title)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onGoHome, modifier = Modifier.testTag("tx_home_button")) {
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
            if (accounts.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.tx_no_accounts_msg),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Button(onClick = onCreateAccountFirst) {
                            Text(stringResource(R.string.tx_create_account_first))
                        }
                    }
                }
            }

            ExposedDropdownMenuBox(
                expanded = accountDropdownExpanded,
                onExpandedChange = {
                    if (accounts.isNotEmpty()) {
                        accountDropdownExpanded = !accountDropdownExpanded
                    }
                }
            ) {
                OutlinedTextField(
                    value = selectedAccount?.let {
                        "${it.bankName} — ${it.nickname} (•••• ${BanglaFormatters.toLocalizedDigits(it.maskedLast4(), isBangla)})"
                    } ?: "",
                    onValueChange = {},
                    readOnly = true,
                    isError = accountError,
                    label = { Text(stringResource(R.string.tx_select_account)) },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = accountDropdownExpanded)
                    },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = accountDropdownExpanded,
                    onDismissRequest = { accountDropdownExpanded = false }
                ) {
                    accounts.forEach { acc ->
                        DropdownMenuItem(
                            text = {
                                Text("${acc.bankName} — ${acc.nickname} (•••• ${BanglaFormatters.toLocalizedDigits(acc.maskedLast4(), isBangla)})")
                            },
                            onClick = {
                                selectedAccountId = acc.id
                                accountError = false
                                accountDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TransactionType.entries.forEach { type ->
                    FilterChip(
                        selected = txType == type,
                        onClick = { txType = type },
                        label = {
                            Text(
                                if (type == TransactionType.DEPOSIT) stringResource(R.string.tx_deposit)
                                else stringResource(R.string.tx_withdrawal)
                            )
                        }
                    )
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it
                    amountError = false
                },
                isError = amountError,
                label = { Text(stringResource(R.string.tx_amount_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_amount_input"),
                singleLine = true
            )

            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("${stringResource(R.string.tx_date_label)}: ${BanglaFormatters.formatDate(dateMillis, isBangla)}")
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.tx_notes_label)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )

            // Photo Picker Attachment
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = {
                            onSuppressAutoLock()
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("tx_attach_photo_button")
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (attachmentPath.isBlank()) stringResource(R.string.tx_attach_receipt)
                            else stringResource(R.string.tx_change_receipt)
                        )
                    }
                    if (attachmentPath.isNotBlank()) {
                        IconButton(onClick = {
                            if (attachmentPath == originalAttachmentPath) {
                                pendingDeletesOnSave.add(attachmentPath)
                            } else {
                                SecurityUtils.deletePrivateAttachment(attachmentPath)
                            }
                            attachmentPath = ""
                        }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.tx_remove_receipt),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                if (attachmentPath.isNotBlank() && File(attachmentPath).exists()) {
                    AsyncImage(
                        model = File(attachmentPath),
                        contentDescription = stringResource(R.string.tx_attachment_saved),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    val amountVal = BanglaFormatters.toAsciiDigits(amountText).replace(",", "").trim().toDoubleOrNull()
                    accountError = selectedAccountId.isBlank()
                    amountError = amountVal == null || amountVal <= 0.0
                    when {
                        accountError -> errorMsg = requiredErr
                        amountError -> errorMsg = positiveErr
                        else -> {
                            errorMsg = null
                            pendingDeletesOnSave.forEach { oldPath ->
                                if (oldPath != attachmentPath) {
                                    SecurityUtils.deletePrivateAttachment(oldPath)
                                }
                            }
                            pendingDeletesOnSave.clear()
                            val monthKey = if (selectedAccount?.accountType == AccountType.DPS && txType == TransactionType.DEPOSIT) {
                                BanglaFormatters.monthKey(dateMillis)
                            } else {
                                existingTransaction?.installmentMonthKey ?: ""
                            }
                            val tx = (existingTransaction ?: TransactionEntity(
                                id = "",
                                accountId = selectedAccountId,
                                txType = txType,
                                amount = amountVal!!,
                                transactionDateMillis = dateMillis
                            )).copy(
                                accountId = selectedAccountId,
                                txType = txType,
                                amount = amountVal!!,
                                transactionDateMillis = dateMillis,
                                installmentMonthKey = monthKey,
                                notes = notes.trim(),
                                attachmentPath = attachmentPath
                            )
                            onSave(tx)
                        }
                    }
                },
                enabled = accounts.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("tx_save_button")
            ) {
                Text(stringResource(R.string.tx_save))
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { dateMillis = it }
                    showDatePicker = false
                }) { Text(stringResource(R.string.detail_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.detail_cancel))
                }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
