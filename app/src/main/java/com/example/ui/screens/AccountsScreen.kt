package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountType
import com.example.data.local.TransactionEntity
import com.example.ui.viewmodel.BankTrackerUiState
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator

@Composable
fun AccountsScreen(
    uiState: BankTrackerUiState,
    isBangla: Boolean,
    onAccountClick: (String) -> Unit,
    onClearSampleData: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedHolder by remember { mutableStateOf<AccountHolder?>(null) }
    var selectedBank by remember { mutableStateOf<String?>(null) }

    val distinctBanks = remember(uiState.accounts) {
        uiState.accounts.map { it.bankName }.distinct().sorted()
    }
    val txByAccount = remember(uiState.transactions) {
        uiState.transactions.groupBy { it.accountId }
    }

    val filteredAccounts = remember(uiState.accounts, searchQuery, selectedHolder, selectedBank) {
        val q = searchQuery.trim().lowercase()
        uiState.accounts.filter { acc ->
            val matchesQuery = q.isBlank() ||
                acc.bankName.lowercase().contains(q) ||
                acc.nickname.lowercase().contains(q) ||
                acc.last4Digits.contains(q) ||
                acc.branch.lowercase().contains(q)
            val matchesHolder = selectedHolder == null || acc.accountHolder == selectedHolder
            val matchesBank = selectedBank == null || acc.bankName == selectedBank
            matchesQuery && matchesHolder && matchesBank
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.nav_accounts),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                if (uiState.sampleAccountCount > 0) {
                    OutlinedButton(
                        onClick = onClearSampleData,
                        modifier = Modifier.testTag("clear_sample_data_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.accounts_clear_sample))
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("accounts_search_input"),
                placeholder = { Text(stringResource(R.string.accounts_search_hint)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
        }

        // Family Member Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.accounts_filter_member) + ":",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilterChip(
                    selected = selectedHolder == null,
                    onClick = { selectedHolder = null },
                    label = { Text(stringResource(R.string.accounts_filter_all)) }
                )
                AccountHolder.entries.forEach { holder ->
                    FilterChip(
                        selected = selectedHolder == holder,
                        onClick = { selectedHolder = if (selectedHolder == holder) null else holder },
                        label = { Text(holderLabel(holder)) }
                    )
                }
            }
        }

        // Bank Filter Chips
        if (distinctBanks.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.accounts_filter_bank) + ":",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilterChip(
                        selected = selectedBank == null,
                        onClick = { selectedBank = null },
                        label = { Text(stringResource(R.string.accounts_filter_all)) }
                    )
                    distinctBanks.forEach { bank ->
                        FilterChip(
                            selected = selectedBank == bank,
                            onClick = { selectedBank = if (selectedBank == bank) null else bank },
                            label = { Text(bank) }
                        )
                    }
                }
            }
        }

        if (filteredAccounts.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.accounts_no_results),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(filteredAccounts, key = { it.id }) { account ->
                val accTx = txByAccount[account.id].orEmpty()
                AccountListCard(
                    account = account,
                    transactions = accTx,
                    isBangla = isBangla,
                    onClick = { onAccountClick(account.id) }
                )
            }
        }
    }
}

@Composable
private fun AccountListCard(
    account: AccountEntity,
    transactions: List<TransactionEntity>,
    isBangla: Boolean,
    onClick: () -> Unit
) {
    val balanceOrPrincipal = FinancialCalculator.calculateAccountPrincipalOrBalance(account, transactions)
    val dpsProj = if (account.accountType == AccountType.DPS) {
        FinancialCalculator.calculateDps(account, transactions)
    } else null
    val fdrProj = if (account.accountType == AccountType.FDR) {
        FinancialCalculator.calculateFdr(account)
    } else null

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("account_card_${account.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(42.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AccountBalance,
                                contentDescription = account.bankName,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Column {
                        Text(
                            text = account.nickname,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${account.bankName} • ${
                                stringResource(
                                    R.string.accounts_last4_masked,
                                    BanglaFormatters.toLocalizedDigits(account.last4Digits, isBangla)
                                )
                            }",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = accountTypeLabel(account.accountType),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (account.sampleAccount) {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Text(
                                text = stringResource(R.string.accounts_sample_badge),
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = holderLabel(account.accountHolder),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (dpsProj != null) {
                        Text(
                            text = stringResource(
                                R.string.accounts_installment_progress,
                                BanglaFormatters.formatInt(dpsProj.paidInstallments, isBangla),
                                BanglaFormatters.formatInt(dpsProj.tenureMonths, isBangla)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (fdrProj != null) {
                        Text(
                            text = "${stringResource(R.string.accounts_maturity_value)}: ${
                                BanglaFormatters.formatTaka(fdrProj.netMaturityReceivable, isBangla)
                            }",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.accounts_current_balance),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = BanglaFormatters.formatTaka(balanceOrPrincipal, isBangla),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun accountTypeLabel(type: AccountType): String = when (type) {
    AccountType.DPS -> stringResource(R.string.type_dps)
    AccountType.FDR -> stringResource(R.string.type_fdr)
    AccountType.SAVINGS -> stringResource(R.string.type_savings)
    AccountType.CURRENT -> stringResource(R.string.type_current)
}

@Composable
fun holderLabel(holder: AccountHolder): String = when (holder) {
    AccountHolder.SELF -> stringResource(R.string.holder_self)
    AccountHolder.SPOUSE -> stringResource(R.string.holder_spouse)
    AccountHolder.CHILD -> stringResource(R.string.holder_child)
    AccountHolder.OTHER -> stringResource(R.string.holder_other)
}
