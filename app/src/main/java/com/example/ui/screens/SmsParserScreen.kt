package com.example.ui.screens

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.AccountStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.ui.theme.GoldAccent
import com.example.util.BanglaFormatters
import com.example.util.BankSmsParser
import com.example.util.BatchSmsItem
import com.example.util.ParsedSmsDraft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsParserScreen(
    accounts: List<AccountEntity>,
    existingTransactions: List<TransactionEntity> = emptyList(),
    initialSmsText: String?,
    isBangla: Boolean,
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    onOpenDraftTransaction: (ParsedSmsDraft) -> Unit,
    onSaveBatchSmsTransactions: (List<TransactionEntity>) -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val activeAccounts = remember(accounts) {
        accounts.filter { !it.deleted && it.status == AccountStatus.ACTIVE }
    }
    var smsText by remember(initialSmsText) { mutableStateOf(initialSmsText ?: "") }
    var batchItems by remember { mutableStateOf<List<BatchSmsItem>>(emptyList()) }
    var parseError by remember { mutableStateOf(false) }
    var clipboardSuggestion by remember { mutableStateOf<String?>(null) }

    val selectedMap = remember(batchItems) {
        mutableStateMapOf<Int, Boolean>().apply {
            batchItems.forEach { item ->
                put(item.index, !item.isPossibleDuplicate && item.draft.matchedAccount != null)
            }
        }
    }
    val accountOverrideMap = remember(batchItems) {
        mutableStateMapOf<Int, AccountEntity?>().apply {
            batchItems.forEach { item -> put(item.index, item.draft.matchedAccount) }
        }
    }

    // Play-Policy-safe foreground-only clipboard check when user explicitly opens SmsParserScreen
    LaunchedEffect(initialSmsText) {
        if (initialSmsText.isNullOrBlank()) {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val hasText = cm?.primaryClipDescription?.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) == true
            if (hasText) {
                val clipStr = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                if (BankSmsParser.looksLikeBankSms(clipStr)) {
                    clipboardSuggestion = clipStr
                }
            }
        } else {
            val items = BankSmsParser.parseBatch(initialSmsText, accounts, existingTransactions)
            batchItems = items
            parseError = items.isEmpty()
        }
    }

    val emptyClipMsg = stringResource(R.string.sms_clipboard_empty)
    val defaultSmsNote = stringResource(R.string.sms_default_note)

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sms_parser_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onGoHome, modifier = Modifier.testTag("sms_home_button")) {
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
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.sms_parser_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }

            if (!clipboardSuggestion.isNullOrBlank() && smsText.isBlank()) {
                Surface(
                    onClick = {
                        val filled = clipboardSuggestion.orEmpty()
                        smsText = filled
                        clipboardSuggestion = null
                        val items = BankSmsParser.parseBatch(filled, accounts, existingTransactions)
                        batchItems = items
                        parseError = items.isEmpty()
                    },
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sms_clipboard_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, tint = GoldAccent)
                        Text(
                            text = stringResource(R.string.sms_clipboard_detected),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = smsText,
                onValueChange = {
                    smsText = it
                    parseError = false
                },
                isError = parseError,
                label = { Text(stringResource(R.string.sms_input_label)) },
                placeholder = { Text(stringResource(R.string.sms_batch_hint)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sms_text_input"),
                minLines = 4
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clipStr = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (clipStr.isBlank()) {
                            onShowMessage(emptyClipMsg)
                        } else {
                            smsText = clipStr
                            val items = BankSmsParser.parseBatch(clipStr, accounts, existingTransactions)
                            batchItems = items
                            parseError = items.isEmpty()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("sms_paste_clipboard_button")
                ) {
                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.sms_paste_clipboard_btn), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Button(
                    onClick = {
                        val items = BankSmsParser.parseBatch(smsText, accounts, existingTransactions)
                        batchItems = items
                        parseError = items.isEmpty()
                    },
                    enabled = smsText.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("sms_parse_button")
                ) {
                    Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.sms_parse_button), maxLines = 1)
                }
            }

            if (parseError) {
                Text(
                    text = stringResource(R.string.sms_parse_failed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (batchItems.isNotEmpty()) {
                Text(
                    text = stringResource(
                        R.string.sms_batch_found,
                        BanglaFormatters.formatInt(batchItems.size, isBangla)
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                batchItems.forEach { item ->
                    val chosenAcc = accountOverrideMap[item.index]
                    val isChecked = selectedMap[item.index] == true
                    var accMenuExpanded by remember(item.index) { mutableStateOf(false) }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (item.isPossibleDuplicate) MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { selectedMap[item.index] = it }
                                    )
                                    Column {
                                        Text(
                                            text = BanglaFormatters.formatTaka(
                                                item.draft.amount ?: 0.0,
                                                isBangla,
                                                showDecimals = true
                                            ),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (item.draft.transactionType == TransactionType.DEPOSIT) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.error
                                            }
                                        )
                                        Text(
                                            text = if (item.draft.transactionType == TransactionType.DEPOSIT) {
                                                stringResource(R.string.tx_deposit)
                                            } else {
                                                stringResource(R.string.tx_withdrawal)
                                            } + (item.draft.last4Digits?.let { " • ****${BanglaFormatters.toLocalizedDigits(it, isBangla)}" } ?: ""),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Box {
                                    OutlinedButton(
                                        onClick = { accMenuExpanded = true },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = chosenAcc?.let { "${it.bankName} — ${it.nickname}" }
                                                ?: stringResource(R.string.sms_batch_select_acc),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    DropdownMenu(
                                        expanded = accMenuExpanded,
                                        onDismissRequest = { accMenuExpanded = false }
                                    ) {
                                        activeAccounts.forEach { acc ->
                                            DropdownMenuItem(
                                                text = { Text("${acc.bankName} — ${acc.nickname}") },
                                                onClick = {
                                                    accountOverrideMap[item.index] = acc
                                                    selectedMap[item.index] = true
                                                    accMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            if (item.isPossibleDuplicate) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.sms_batch_duplicate),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            if (batchItems.size == 1) {
                                OutlinedButton(
                                    onClick = {
                                        onOpenDraftTransaction(
                                            item.draft.copy(matchedAccount = chosenAcc)
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("sms_create_draft_button")
                                ) {
                                    Text(stringResource(R.string.sms_create_draft))
                                }
                            }
                        }
                    }
                }

                val selectedTransactions = batchItems.mapNotNull { item ->
                    val acc = accountOverrideMap[item.index]
                    val amt = item.draft.amount
                    if (selectedMap[item.index] == true && acc != null && amt != null && amt > 0.0) {
                        TransactionEntity(
                            id = "",
                            accountId = acc.id,
                            userId = acc.userId,
                            txType = item.draft.transactionType,
                            amount = amt,
                            transactionDateMillis = System.currentTimeMillis(),
                            notes = defaultSmsNote
                        )
                    } else {
                        null
                    }
                }

                if (selectedTransactions.isNotEmpty()) {
                    Button(
                        onClick = { onSaveBatchSmsTransactions(selectedTransactions) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("sms_batch_save_button")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            stringResource(
                                R.string.sms_batch_save_all,
                                BanglaFormatters.formatInt(selectedTransactions.size, isBangla)
                            )
                        )
                    }
                }
            }
        }
    }
}
