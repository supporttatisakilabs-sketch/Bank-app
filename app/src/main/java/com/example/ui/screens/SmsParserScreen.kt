package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.TransactionType
import com.example.util.BanglaFormatters
import com.example.util.BankSmsParser
import com.example.util.ParsedSmsDraft

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsParserScreen(
    accounts: List<AccountEntity>,
    initialSmsText: String?,
    isBangla: Boolean,
    onBack: () -> Unit,
    onGoHome: () -> Unit,
    onOpenDraftTransaction: (ParsedSmsDraft) -> Unit
) {
    var smsText by remember(initialSmsText) { mutableStateOf(initialSmsText ?: "") }
    var parsedDraft by remember { mutableStateOf<ParsedSmsDraft?>(null) }
    var parseError by remember { mutableStateOf(false) }

    LaunchedEffect(initialSmsText, accounts) {
        if (!initialSmsText.isNullOrBlank() && smsText == initialSmsText) {
            val draft = BankSmsParser.parse(initialSmsText, accounts)
            parsedDraft = draft
            parseError = draft.amount == null
        }
    }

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

            OutlinedTextField(
                value = smsText,
                onValueChange = {
                    smsText = it
                    parseError = false
                },
                isError = parseError,
                label = { Text(stringResource(R.string.sms_input_label)) },
                placeholder = { Text(stringResource(R.string.sms_input_placeholder)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sms_text_input"),
                minLines = 4
            )

            Button(
                onClick = {
                    val draft = BankSmsParser.parse(smsText, accounts)
                    parsedDraft = draft
                    parseError = draft.amount == null
                },
                enabled = smsText.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sms_parse_button")
            ) {
                Icon(Icons.Default.Sms, contentDescription = null)
                Spacer(modifier = Modifier.padding(4.dp))
                Text(stringResource(R.string.sms_parse_button))
            }

            if (parseError) {
                Text(
                    text = stringResource(R.string.sms_parse_failed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            val draft = parsedDraft
            if (draft != null && draft.amount != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.sms_draft_ready),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(
                                R.string.sms_detected_amount,
                                BanglaFormatters.formatTaka(draft.amount, isBangla, showDecimals = true)
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(
                                R.string.sms_detected_type,
                                if (draft.transactionType == TransactionType.DEPOSIT) {
                                    stringResource(R.string.tx_deposit)
                                } else {
                                    stringResource(R.string.tx_withdrawal)
                                }
                            ),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (!draft.last4Digits.isNullOrBlank()) {
                            Text(
                                text = stringResource(
                                    R.string.sms_detected_last4,
                                    BanglaFormatters.toLocalizedDigits(draft.last4Digits, isBangla)
                                ),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Text(
                            text = if (draft.matchedAccount != null) {
                                stringResource(
                                    R.string.sms_matched_account,
                                    "${draft.matchedAccount.bankName} — ${draft.matchedAccount.nickname}"
                                )
                            } else {
                                stringResource(R.string.sms_no_match)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (draft.matchedAccount != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        Button(
                            onClick = { onOpenDraftTransaction(draft) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sms_create_draft_button")
                        ) {
                            Text(stringResource(R.string.sms_create_draft))
                        }
                    }
                }
            }
        }
    }
}
