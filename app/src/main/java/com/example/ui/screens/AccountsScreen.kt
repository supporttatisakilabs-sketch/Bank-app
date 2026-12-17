package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.data.directory.BangladeshBankCatalog
import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountType
import com.example.data.local.maskedLast4
import com.example.data.local.TransactionEntity
import com.example.ui.viewmodel.BankTrackerUiState
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator

private enum class AccountSortOption {
    PINNED_RECENT,
    BALANCE_DESC,
    MATURITY_ASC,
    BANK_ASC
}

@Composable
fun AccountsScreen(
    uiState: BankTrackerUiState,
    isBangla: Boolean,
    onAccountClick: (String) -> Unit,
    onAddAccountClick: () -> Unit,
    onTogglePinned: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedHolder by remember { mutableStateOf<AccountHolder?>(null) }
    var selectedBank by remember { mutableStateOf<String?>(null) }
    var sortOption by remember { mutableStateOf(AccountSortOption.PINNED_RECENT) }

    val distinctBanks = remember(uiState.accounts) {
        uiState.accounts.map { it.bankName }.distinct().sorted()
    }
    val txByAccount = remember(uiState.transactions) {
        uiState.transactions.groupBy { it.accountId }
    }

    val filteredAccounts = remember(
        uiState.accounts,
        txByAccount,
        searchQuery,
        selectedHolder,
        selectedBank,
        sortOption
    ) {
        val q = searchQuery.trim().lowercase()
        val matched = uiState.accounts.filter { acc ->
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
            val matchesHolder = selectedHolder == null || acc.accountHolder == selectedHolder
            val matchesBank = selectedBank == null || acc.bankName == selectedBank
            matchesQuery && matchesHolder && matchesBank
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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.nav_accounts),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                if (uiState.summary.overdueDpsCount > 0) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("accounts_overdue_summary_chip")
                    ) {
                        Text(
                            text = stringResource(
                                R.string.home_overdue_summary_badge,
                                BanglaFormatters.formatInt(uiState.summary.overdueDpsCount, isBangla),
                                BanglaFormatters.formatTakaMaybeMasked(
                                    uiState.summary.overdueDpsTotalAmount,
                                    isBangla,
                                    uiState.settings.hideBalances
                                )
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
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
                placeholder = {
                    Text(
                        stringResource(R.string.accounts_search_hint),
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium,
                shape = RoundedCornerShape(12.dp)
            )
        }

        // Sort Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = sortOption == AccountSortOption.PINNED_RECENT,
                    onClick = { sortOption = AccountSortOption.PINNED_RECENT },
                    label = { Text(stringResource(R.string.accounts_sort_pinned), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("accounts_sort_pinned")
                )
                FilterChip(
                    selected = sortOption == AccountSortOption.BALANCE_DESC,
                    onClick = { sortOption = AccountSortOption.BALANCE_DESC },
                    label = { Text(stringResource(R.string.accounts_sort_balance), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("accounts_sort_balance")
                )
                FilterChip(
                    selected = sortOption == AccountSortOption.MATURITY_ASC,
                    onClick = { sortOption = AccountSortOption.MATURITY_ASC },
                    label = { Text(stringResource(R.string.accounts_sort_maturity), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("accounts_sort_maturity")
                )
                FilterChip(
                    selected = sortOption == AccountSortOption.BANK_ASC,
                    onClick = { sortOption = AccountSortOption.BANK_ASC },
                    label = { Text(stringResource(R.string.accounts_sort_bank), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("accounts_sort_bank")
                )
            }
        }

        // Family Member Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.accounts_filter_member) + ":",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilterChip(
                    selected = selectedHolder == null,
                    onClick = { selectedHolder = null },
                    label = { Text(stringResource(R.string.accounts_filter_all), style = MaterialTheme.typography.labelSmall) }
                )
                AccountHolder.entries.forEach { holder ->
                    FilterChip(
                        selected = selectedHolder == holder,
                        onClick = { selectedHolder = if (selectedHolder == holder) null else holder },
                        label = { Text(holderLabel(holder), style = MaterialTheme.typography.labelSmall) }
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.accounts_filter_bank) + ":",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilterChip(
                        selected = selectedBank == null,
                        onClick = { selectedBank = null },
                        label = { Text(stringResource(R.string.accounts_filter_all), style = MaterialTheme.typography.labelSmall) }
                    )
                    distinctBanks.forEach { bank ->
                        FilterChip(
                            selected = selectedBank == bank,
                            onClick = { selectedBank = if (selectedBank == bank) null else bank },
                            label = { Text(bank, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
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
                            modifier = Modifier.testTag("accounts_empty_add_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.add_menu_account_title))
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
    hideBalances: Boolean,
    onTogglePinned: () -> Unit,
    onClick: () -> Unit
) {
    val balanceOrPrincipal = FinancialCalculator.calculateAccountPrincipalOrBalance(account, transactions)
    val dpsProj = if (account.accountType == AccountType.DPS) {
        FinancialCalculator.calculateDps(account, transactions)
    } else null
    val fdrProj = if (account.accountType == AccountType.FDR) {
        FinancialCalculator.calculateFdr(account)
    } else null
    val isDpsOverdue = account.accountType == AccountType.DPS &&
        FinancialCalculator.isDpsOverdueThisMonth(account, transactions)
    val isFdrMatured = account.accountType == AccountType.FDR &&
        account.maturityDateMillis > 0L &&
        FinancialCalculator.startOfDayMillis(account.maturityDateMillis) <=
        FinancialCalculator.startOfDayMillis(System.currentTimeMillis())
    val isNegativeBalance = balanceOrPrincipal < 0.0
    val hasAlert = isDpsOverdue || isFdrMatured || isNegativeBalance

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("account_card_${account.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = when {
            hasAlert -> BorderStroke(1.25.dp, MaterialTheme.colorScheme.error)
            account.pinned -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            else -> null
        },
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(36.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AccountBalance,
                                contentDescription = account.bankName,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = account.nickname,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${account.bankName} • ${
                                stringResource(
                                    R.string.accounts_last4_masked,
                                    BanglaFormatters.toLocalizedDigits(account.maskedLast4(), isBangla)
                                )
                            }",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = accountTypeLabel(account.accountType),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (isDpsOverdue) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ) {
                                Text(
                                    text = stringResource(R.string.accounts_overdue_badge),
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (isFdrMatured) {
                            Badge(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            ) {
                                Text(
                                    text = stringResource(R.string.home_matured_badge),
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onTogglePinned,
                        modifier = Modifier.testTag("account_pin_${account.id}")
                    ) {
                        Icon(
                            imageVector = if (account.pinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (account.pinned) {
                                stringResource(R.string.unpin_account_cd)
                            } else {
                                stringResource(R.string.pin_account_cd)
                            },
                            tint = if (account.pinned) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = holderLabel(account.accountHolder),
                        style = MaterialTheme.typography.labelSmall,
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
                                BanglaFormatters.formatTakaMaybeMasked(
                                    fdrProj.netMaturityReceivable,
                                    isBangla,
                                    hideBalances
                                )
                            }",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (isNegativeBalance) {
                            stringResource(R.string.accounts_negative_balance)
                        } else {
                            stringResource(R.string.accounts_current_balance)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isNegativeBalance) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Text(
                        text = BanglaFormatters.formatTakaMaybeMasked(
                            balanceOrPrincipal,
                            isBangla,
                            hideBalances
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isNegativeBalance) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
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
