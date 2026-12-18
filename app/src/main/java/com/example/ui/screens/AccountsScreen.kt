package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.directory.BangladeshBankCatalog
import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountStatus
import com.example.data.local.AccountType
import com.example.ui.components.GlobalMemberSwitcherStrip
import com.example.ui.viewmodel.BankTrackerUiState
import com.example.util.AccountMetricsAndStatement
import com.example.util.FinancialCalculator

@Composable
fun AccountsScreen(
    uiState: BankTrackerUiState,
    isBangla: Boolean,
    onAccountClick: (String) -> Unit,
    onAddAccountClick: () -> Unit,
    onQuickAddTransaction: (String) -> Unit = {},
    onQuickMarkDpsPaid: (AccountEntity) -> Unit = {},
    onTogglePinned: (String) -> Unit = {},
    onSelectMemberProfile: (AccountHolder?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<AccountType?>(null) }
    var onlyAttentionNeeded by remember { mutableStateOf(false) }
    var showClosed by remember { mutableStateOf(false) }
    var selectedHolder by remember { mutableStateOf<AccountHolder?>(null) }
    var selectedBank by remember { mutableStateOf<String?>(null) }
    var sortOption by remember { mutableStateOf(AccountSortOption.PINNED_RECENT) }
    var filtersExpanded by remember { mutableStateOf(false) }

    val distinctBanks = remember(uiState.accounts) {
        uiState.accounts.map { it.bankName }.distinct().sorted()
    }
    val txByAccount = remember(uiState.transactions) {
        uiState.transactions.groupBy { it.accountId }
    }
    val totalAttentionCount = remember(uiState.accounts, txByAccount) {
        uiState.accounts.count { acc ->
            AccountMetricsAndStatement.needsAccountAttention(acc, txByAccount[acc.id].orEmpty())
        }
    }
    val closedCount = remember(uiState.accounts) {
        uiState.accounts.count { !it.deleted && it.status == AccountStatus.CLOSED }
    }

    val filteredAccounts = remember(
        uiState.accounts,
        txByAccount,
        searchQuery,
        selectedType,
        onlyAttentionNeeded,
        showClosed,
        selectedHolder,
        selectedBank,
        sortOption
    ) {
        val q = searchQuery.trim().lowercase()
        val matched = uiState.accounts.filter { acc ->
            val accTx = txByAccount[acc.id].orEmpty()
            val matchesStatus = if (showClosed) {
                acc.status == AccountStatus.CLOSED
            } else {
                acc.status == AccountStatus.ACTIVE
            }
            val catalogBank = if (q.isNotBlank()) BangladeshBankCatalog.findBank(acc.bankName) else null
            val matchesCatalog = catalogBank != null && (
                catalogBank.nameEn.lowercase().contains(q) ||
                    catalogBank.nameBn.lowercase().contains(q) ||
                    catalogBank.aliases.any { it.lowercase().contains(q) }
                )
            val matchesQuery = q.isBlank() ||
                acc.bankName.lowercase().contains(q) ||
                acc.nickname.lowercase().contains(q) ||
                acc.last4Digits.lowercase().contains(q) ||
                acc.branch.lowercase().contains(q) ||
                acc.accountType.name.lowercase().contains(q) ||
                matchesCatalog
            val matchesType = selectedType == null || acc.accountType == selectedType
            val matchesAttention = !onlyAttentionNeeded ||
                AccountMetricsAndStatement.needsAccountAttention(acc, accTx)
            val matchesHolder = selectedHolder == null || acc.accountHolder == selectedHolder
            val matchesBank = selectedBank == null || acc.bankName == selectedBank
            matchesStatus && matchesQuery && matchesType && matchesAttention && matchesHolder && matchesBank
        }

        when (sortOption) {
            AccountSortOption.PINNED_RECENT -> matched.sortedWith(
                compareByDescending<AccountEntity> { it.pinned }
                    .thenByDescending { it.updatedAt }
            )
            AccountSortOption.BALANCE_DESC -> matched.sortedWith(
                compareByDescending<AccountEntity> {
                    FinancialCalculator.calculateAccountPrincipalOrBalance(it, txByAccount[it.id].orEmpty())
                }.thenByDescending { it.pinned }
            )
            AccountSortOption.MATURITY_ASC -> matched.sortedWith(
                compareBy<AccountEntity> { it.maturityDateMillis <= 0L }
                    .thenBy { if (it.maturityDateMillis > 0L) it.maturityDateMillis else Long.MAX_VALUE }
                    .thenByDescending { it.pinned }
            )
            AccountSortOption.BANK_ASC -> matched.sortedWith(
                compareBy<AccountEntity> { it.bankName.lowercase() }
                    .thenBy { it.nickname.lowercase() }
            )
        }
    }

    val filteredSummary = remember(filteredAccounts, txByAccount) {
        AccountMetricsAndStatement.computeFilteredAccountsSummary(filteredAccounts, txByAccount)
    }

    val resetAllFilters = {
        searchQuery = ""
        selectedType = null
        onlyAttentionNeeded = false
        showClosed = false
        selectedHolder = null
        selectedBank = null
        sortOption = AccountSortOption.PINNED_RECENT
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.nav_accounts),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (uiState.allAccounts.any { !it.deleted }) {
            item {
                GlobalMemberSwitcherStrip(
                    selectedHolder = uiState.settings.selectedMemberProfile,
                    onSelectHolder = onSelectMemberProfile
                )
            }
        }

        if (uiState.accounts.isNotEmpty()) {
            item {
                AccountsMiniSummaryCard(
                    summary = filteredSummary,
                    overdueDpsCount = uiState.summary.overdueDpsCount,
                    overdueDpsTotalAmount = uiState.summary.overdueDpsTotalAmount,
                    isBangla = isBangla,
                    hideBalances = uiState.settings.hideBalances
                )
            }

            item {
                AccountsSearchAndFilterBar(
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    selectedType = selectedType,
                    onSelectType = { selectedType = it },
                    onlyAttentionNeeded = onlyAttentionNeeded,
                    onToggleAttentionNeeded = { onlyAttentionNeeded = !onlyAttentionNeeded },
                    attentionCount = totalAttentionCount,
                    showClosed = showClosed,
                    onToggleShowClosed = { showClosed = !showClosed },
                    closedCount = closedCount,
                    selectedHolder = selectedHolder,
                    onSelectHolder = { selectedHolder = it },
                    selectedBank = selectedBank,
                    onSelectBank = { selectedBank = it },
                    distinctBanks = distinctBanks,
                    sortOption = sortOption,
                    onSelectSort = { sortOption = it },
                    filtersExpanded = filtersExpanded,
                    onToggleFiltersExpanded = { filtersExpanded = !filtersExpanded },
                    onResetAllFilters = resetAllFilters,
                    isBangla = isBangla
                )
            }
        }

        if (filteredAccounts.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp, horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(38.dp)
                    )
                    Text(
                        text = if (uiState.accounts.isEmpty()) {
                            stringResource(R.string.home_empty_title)
                        } else {
                            stringResource(R.string.accounts_no_results)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (uiState.accounts.isEmpty()) {
                        Button(
                            onClick = onAddAccountClick,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("accounts_empty_add_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.add_menu_account_title))
                        }
                    } else {
                        OutlinedButton(
                            onClick = resetAllFilters,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.accounts_reset_filters))
                        }
                    }
                }
            }
        } else {
            items(filteredAccounts, key = { it.id }) { account ->
                val accTx = txByAccount[account.id].orEmpty()
                AccountListCard(
                    account = account,
                    transactions = accTx,
                    isBangla = isBangla,
                    hideBalances = uiState.settings.hideBalances,
                    onTogglePinned = { onTogglePinned(account.id) },
                    onQuickMarkDpsPaid = { onQuickMarkDpsPaid(account) },
                    onQuickAddTx = { onQuickAddTransaction(account.id) },
                    onClick = { onAccountClick(account.id) }
                )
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
