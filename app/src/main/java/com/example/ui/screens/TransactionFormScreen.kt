package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
    onSave: (TransactionEntity) -> Unit
) {
    val context = LocalContext.current
    var selectedAccountId by remember(accounts, initialAccountId, existingTransaction) {
        mutableStateOf(
            existingTransaction?.accountId
                ?: initialAccountId
                ?: accounts.firstOrNull()?.id.orEmpty()
        )
    }
    var txType by remember(existingTransaction, initialType) {
        mutableStateOf(existingTransaction?.txType ?: initialType ?: TransactionType.DEPOSIT)
    }
    var amountText by remember(existingTransaction, initialAmount) {
        mutableStateOf(
            existingTransaction?.amount?.toString()
                ?: initialAmount?.toString()
                ?: ""
        )
    }
    var dateMillis by remember(existingTransaction) {
        mutableLongStateOf(existingTransaction?.transactionDateMillis ?: System.currentTimeMillis())
    }
    var notes by remember(existingTransaction, initialNotes) {
        mutableStateOf(existingTransaction?.notes ?: initialNotes ?: "")
    }
    var attachmentPath by remember(existingTransaction) {
        mutableStateOf(existingTransaction?.attachmentPath ?: "")
    }
    var accountDropdownExpanded by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                val copied = SecurityUtils.copyUriToPrivateStorage(context, uri)
                if (!copied.isNullOrBlank()) {
                    if (attachmentPath.isNotBlank() && attachmentPath != copied) {
                        SecurityUtils.deletePrivateAttachment(attachmentPath)
                    }
                    attachmentPath = copied
                }
            }
        }
    )

    val selectedAccount = accounts.firstOrNull { it.id == selectedAccountId }
    val requiredErr = stringResource(R.string.form_error_required)

    Scaffold(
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ExposedDropdownMenuBox(
                expanded = accountDropdownExpanded,
                onExpandedChange = { accountDropdownExpanded = !accountDropdownExpanded }
            ) {
                OutlinedTextField(
                    value = selectedAccount?.let { "${it.bankName} — ${it.nickname} (•••• ${it.last4Digits})" }
                        ?: "",
                    onValueChange = {},
                    readOnly = true,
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
                            text = { Text("${acc.bankName} — ${acc.nickname} (•••• ${acc.last4Digits})") },
                            onClick = {
                                selectedAccountId = acc.id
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
                onValueChange = { amountText = it },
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
                            SecurityUtils.deletePrivateAttachment(attachmentPath)
                            attachmentPath = ""
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.tx_remove_receipt))
                        }
                    }
                }
                if (attachmentPath.isNotBlank() && File(attachmentPath).exists()) {
                    AsyncImage(
                        model = File(attachmentPath),
                        contentDescription = stringResource(R.string.tx_attachment_saved),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(14.dp)),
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
                    val amountVal = BanglaFormatters.toAsciiDigits(amountText).replace(",", "").toDoubleOrNull()
                    if (selectedAccountId.isBlank() || amountVal == null || amountVal <= 0.0) {
                        errorMsg = requiredErr
                    } else {
                        errorMsg = null
                        val monthKey = if (selectedAccount?.accountType == AccountType.DPS && txType == TransactionType.DEPOSIT) {
                            BanglaFormatters.monthKey(dateMillis)
                        } else {
                            existingTransaction?.installmentMonthKey ?: ""
                        }
                        val tx = (existingTransaction ?: TransactionEntity(
                            id = "",
                            accountId = selectedAccountId,
                            txType = txType,
                            amount = amountVal,
                            transactionDateMillis = dateMillis
                        )).copy(
                            accountId = selectedAccountId,
                            txType = txType,
                            amount = amountVal,
                            transactionDateMillis = dateMillis,
                            installmentMonthKey = monthKey,
                            notes = notes.trim(),
                            attachmentPath = attachmentPath
                        )
                        onSave(tx)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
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
