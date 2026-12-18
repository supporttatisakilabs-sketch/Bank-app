package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountHolder
import com.example.data.local.AccountType
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright
import com.example.util.BanglaFormatters
import com.example.util.FilteredAccountsSummary

enum class AccountSortOption {
    PINNED_RECENT,
    BALANCE_DESC,
    MATURITY_ASC,
    BANK_ASC
}

@Composable
fun AccountsMiniSummaryCard(
    summary: FilteredAccountsSummary,
    overdueDpsCount: Int,
    overdueDpsTotalAmount: Double,
    isBangla: Boolean,
    hideBalances: Boolean
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("accounts_mini_summary_card"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GoldBright.copy(alpha = 0.55f)),
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(colors = listOf(EmeraldDark, EmeraldPrimary)))
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.size(38.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = GoldBright.copy(alpha = 0.22f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = GoldBright,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.accounts_summary_total_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Text(
                            text = BanglaFormatters.formatTakaMaybeMasked(
                                summary.totalBalance,
                                isBangla,
                                hideBalances
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.accounts_summary_showing,
                                BanglaFormatters.formatInt(summary.count, isBangla)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (overdueDpsCount > 0 || summary.attentionCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.testTag("accounts_overdue_summary_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = if (overdueDpsCount > 0) {
                                        stringResource(
                                            R.string.home_overdue_summary_badge,
                                            BanglaFormatters.formatInt(overdueDpsCount, isBangla),
                                            BanglaFormatters.formatTakaMaybeMasked(
                                                overdueDpsTotalAmount,
                                                isBangla,
                                                hideBalances
                                            )
                                        )
                                    } else {
                                        stringResource(
                                            R.string.accounts_attention_count,
                                            BanglaFormatters.formatInt(summary.attentionCount, isBangla)
                                        )
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountsSearchAndFilterBar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedType: AccountType?,
    onSelectType: (AccountType?) -> Unit,
    onlyAttentionNeeded: Boolean,
    onToggleAttentionNeeded: () -> Unit,
    attentionCount: Int,
    showClosed: Boolean,
    onToggleShowClosed: () -> Unit,
    closedCount: Int,
    selectedHolder: AccountHolder?,
    onSelectHolder: (AccountHolder?) -> Unit,
    selectedBank: String?,
    onSelectBank: (String?) -> Unit,
    distinctBanks: List<String>,
    sortOption: AccountSortOption,
    onSelectSort: (AccountSortOption) -> Unit,
    filtersExpanded: Boolean,
    onToggleFiltersExpanded: () -> Unit,
    onResetAllFilters: () -> Unit,
    isBangla: Boolean
) {
    val extraFilterCount = (if (selectedHolder != null) 1 else 0) +
        (if (selectedBank != null) 1 else 0) +
        (if (sortOption != AccountSortOption.PINNED_RECENT) 1 else 0)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("accounts_search_input"),
            placeholder = {
                Text(
                    stringResource(R.string.accounts_search_hint),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            Icons.Default.Clear,
                            contentDescription = stringResource(R.string.accounts_clear_search_cd),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium,
            shape = RoundedCornerShape(12.dp)
        )

        // Single primary row: Account Type + Attention filter + Expandable Sort/Member/Bank toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = selectedType == null && !onlyAttentionNeeded && !showClosed,
                onClick = {
                    onSelectType(null)
                    if (onlyAttentionNeeded) onToggleAttentionNeeded()
                    if (showClosed) onToggleShowClosed()
                },
                label = { Text(stringResource(R.string.accounts_filter_all), style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag("accounts_type_all")
            )
            AccountType.entries.forEach { type ->
                FilterChip(
                    selected = selectedType == type,
                    onClick = { onSelectType(if (selectedType == type) null else type) },
                    label = { Text(accountTypeLabel(type), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("accounts_type_${type.name.lowercase()}")
                )
            }
            FilterChip(
                selected = onlyAttentionNeeded,
                onClick = onToggleAttentionNeeded,
                label = {
                    Text(
                        text = if (attentionCount > 0) {
                            "${stringResource(R.string.accounts_filter_due)} (${BanglaFormatters.formatInt(attentionCount, isBangla)})"
                        } else {
                            stringResource(R.string.accounts_filter_due)
                        },
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                modifier = Modifier.testTag("accounts_filter_due")
            )
            if (closedCount > 0 || showClosed) {
                FilterChip(
                    selected = showClosed,
                    onClick = onToggleShowClosed,
                    label = {
                        Text(
                            text = stringResource(
                                R.string.accounts_filter_closed,
                                BanglaFormatters.formatInt(closedCount, isBangla)
                            ),
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    modifier = Modifier.testTag("accounts_filter_closed")
                )
            }
            FilterChip(
                selected = filtersExpanded || extraFilterCount > 0,
                onClick = onToggleFiltersExpanded,
                leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp)) },
                label = {
                    Text(
                        text = if (extraFilterCount > 0) {
                            "${stringResource(R.string.accounts_filters_more)} (${BanglaFormatters.formatInt(extraFilterCount, isBangla)})"
                        } else {
                            stringResource(R.string.accounts_filters_more)
                        },
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                modifier = Modifier.testTag("accounts_toggle_more_filters")
            )
        }

        AnimatedVisibility(visible = filtersExpanded) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.accounts_sort_title),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (extraFilterCount > 0 || selectedType != null || onlyAttentionNeeded || searchQuery.isNotBlank()) {
                            TextButton(
                                onClick = onResetAllFilters,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("accounts_reset_filters_button")
                            ) {
                                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.accounts_reset_filters), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = sortOption == AccountSortOption.PINNED_RECENT,
                            onClick = { onSelectSort(AccountSortOption.PINNED_RECENT) },
                            label = { Text(stringResource(R.string.accounts_sort_pinned), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("accounts_sort_pinned")
                        )
                        FilterChip(
                            selected = sortOption == AccountSortOption.BALANCE_DESC,
                            onClick = { onSelectSort(AccountSortOption.BALANCE_DESC) },
                            label = { Text(stringResource(R.string.accounts_sort_balance), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("accounts_sort_balance")
                        )
                        FilterChip(
                            selected = sortOption == AccountSortOption.MATURITY_ASC,
                            onClick = { onSelectSort(AccountSortOption.MATURITY_ASC) },
                            label = { Text(stringResource(R.string.accounts_sort_maturity), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("accounts_sort_maturity")
                        )
                        FilterChip(
                            selected = sortOption == AccountSortOption.BANK_ASC,
                            onClick = { onSelectSort(AccountSortOption.BANK_ASC) },
                            label = { Text(stringResource(R.string.accounts_sort_bank), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("accounts_sort_bank")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

                    Text(
                        text = stringResource(R.string.accounts_filter_member),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = selectedHolder == null,
                            onClick = { onSelectHolder(null) },
                            label = { Text(stringResource(R.string.accounts_filter_all), style = MaterialTheme.typography.labelSmall) }
                        )
                        AccountHolder.entries.forEach { holder ->
                            FilterChip(
                                selected = selectedHolder == holder,
                                onClick = { onSelectHolder(if (selectedHolder == holder) null else holder) },
                                label = { Text(holderLabel(holder), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    if (distinctBanks.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        Text(
                            text = stringResource(R.string.accounts_filter_bank),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = selectedBank == null,
                                onClick = { onSelectBank(null) },
                                label = { Text(stringResource(R.string.accounts_filter_all), style = MaterialTheme.typography.labelSmall) }
                            )
                            distinctBanks.forEach { bank ->
                                FilterChip(
                                    selected = selectedBank == bank,
                                    onClick = { onSelectBank(if (selectedBank == bank) null else bank) },
                                    label = { Text(bank, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
