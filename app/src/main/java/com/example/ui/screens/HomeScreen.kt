package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.directory.BangladeshBankCatalog
import com.example.data.directory.CustomBranchRecord
import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.data.local.AccountStatus
import com.example.data.local.AccountType
import com.example.data.local.maskedLast4
import com.example.ui.components.BatchDpsPaymentBottomSheet
import com.example.ui.components.ChartSlice
import com.example.ui.components.GlobalBranchSearchBottomSheet
import com.example.ui.components.GlobalMemberSwitcherStrip
import com.example.ui.components.HomeMonthlyPulseCard
import com.example.ui.components.HomeTaxNomineeAlertCard
import com.example.ui.components.HomeWorkflowShortcutStrip
import com.example.ui.components.InteractiveDonutChart
import com.example.ui.components.RoutingLookupResultDialog
import com.example.ui.components.SyncStatusPill
import com.example.ui.theme.ChartColors
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright
import com.example.ui.viewmodel.BankTrackerUiState
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator
import com.example.util.SavingsGoalProgress
import kotlin.math.abs

@Composable
fun HomeScreen(
    uiState: BankTrackerUiState,
    isBangla: Boolean,
    onSyncPillClick: () -> Unit,
    onAccountClick: (String) -> Unit,
    onAddAccountClick: () -> Unit,
    onPasteSmsClick: () -> Unit,
    onOpenReportsCalendar: () -> Unit,
    onSetSavingsGoal: (Double) -> Unit,
    onSnoozeReminder: (String, Int) -> Unit,
    onQuickMarkDpsPaid: (AccountEntity) -> Unit,
    onToggleHideBalances: () -> Unit = {},
    onOpenLedger: () -> Unit = {},
    onOpenSanchaypatraGoal: () -> Unit = {},
    onOpenAccountFromRouting: (bankName: String, branchName: String) -> Unit = { _, _ -> },
    onSaveCustomBranch: (CustomBranchRecord) -> Unit = {},
    onDeleteCustomBranch: (String) -> Unit = {},
    onSelectMemberProfile: (AccountHolder?) -> Unit = {},
    onBatchPayDueDps: (List<Pair<AccountEntity, Double>>) -> Unit = {},
    onOpenTaxVaultTab: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val summary = uiState.summary
    val hideBalances = uiState.settings.hideBalances
    var searchQuery by remember { mutableStateOf("") }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showRoutingLookupSheet by remember { mutableStateOf(false) }
    var showBatchDpsSheet by remember { mutableStateOf(false) }
    var routingSelection by remember { mutableStateOf<Pair<String, String>?>(null) }
    var goalInput by remember { mutableStateOf("") }
    var goalError by remember { mutableStateOf(false) }

    val missingNomineeCount = remember(uiState.accounts) {
        uiState.accounts.count { !it.deleted && it.status == AccountStatus.ACTIVE && it.nomineeName.isBlank() }
    }

    val txByAccount = remember(uiState.transactions) {
        uiState.transactions.groupBy { it.accountId }
    }

    val dpsLabel = stringResource(R.string.type_dps)
    val fdrLabel = stringResource(R.string.type_fdr)
    val savingsLabel = stringResource(R.string.type_savings)
    val currentLabel = stringResource(R.string.type_current)

    val searchMatches = remember(uiState.accounts, searchQuery, dpsLabel, fdrLabel, savingsLabel, currentLabel) {
        val raw = searchQuery.trim().lowercase()
        val asciiDigits = BanglaFormatters.toAsciiDigits(raw)
        if (raw.isBlank()) {
            emptyList()
        } else {
            uiState.accounts.filter { acc ->
                val bankInfo = BangladeshBankCatalog.findBank(acc.bankName)
                val typeLocalized = when (acc.accountType) {
                    AccountType.DPS -> dpsLabel
                    AccountType.FDR -> fdrLabel
                    AccountType.SAVINGS -> savingsLabel
                    AccountType.CURRENT -> currentLabel
                }.lowercase()
                acc.bankName.lowercase().contains(raw) ||
                    acc.nickname.lowercase().contains(raw) ||
                    acc.last4Digits.contains(asciiDigits) ||
                    acc.branch.lowercase().contains(raw) ||
                    acc.accountType.name.lowercase().contains(raw) ||
                    typeLocalized.contains(raw) ||
                    (bankInfo != null && (
                        bankInfo.nameEn.lowercase().contains(raw) ||
                            bankInfo.nameBn.lowercase().contains(raw) ||
                            bankInfo.aliases.any { it.lowercase().contains(raw) }
                        ))
            }
        }
    }

    val pinnedAccounts = remember(uiState.accounts) {
        uiState.accounts.filter { !it.deleted && it.status == AccountStatus.ACTIVE && it.pinned }
    }

    val bankSlices = remember(summary.bankBreakdown) {
        summary.bankBreakdown.entries.mapIndexed { idx, entry ->
            ChartSlice(
                label = entry.key,
                value = entry.value,
                color = ChartColors[idx % ChartColors.size]
            )
        }
    }

    val typeSlices = remember(summary.typeBreakdown, dpsLabel, fdrLabel, savingsLabel, currentLabel) {
        summary.typeBreakdown.entries.mapIndexed { idx, entry ->
            val label = when (entry.key) {
                AccountType.DPS -> dpsLabel
                AccountType.FDR -> fdrLabel
                AccountType.SAVINGS -> savingsLabel
                AccountType.CURRENT -> currentLabel
            }
            ChartSlice(
                label = label,
                value = entry.value,
                color = ChartColors[idx % ChartColors.size]
            )
        }
    }

    val nowMillis = System.currentTimeMillis()
    val visibleDueDpsAlerts = summary.upcomingDps7Days.filter {
        !it.isPaidThisMonth && !uiState.settings.isReminderSnoozed(it.account.id, nowMillis)
    }
    val visibleFdrAlerts = summary.upcomingFdr30Days.filter {
        !uiState.settings.isReminderSnoozed(it.account.id, nowMillis)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Compact Header + Auto-Sync Status Pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.home_greeting),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SyncStatusPill(
                    state = uiState.syncIndicator,
                    isBangla = isBangla,
                    onClick = onSyncPillClick
                )
            }
        }

        // 1b. Global Member / Profile Switcher
        if (uiState.allAccounts.any { !it.deleted }) {
            item {
                GlobalMemberSwitcherStrip(
                    selectedHolder = uiState.settings.selectedMemberProfile,
                    onSelectHolder = onSelectMemberProfile
                )
            }
        }

        // 2. Slim Search Box AT THE TOP (no action buttons above Hero Card)
        if (uiState.accounts.isNotEmpty()) {
            item {
                SlimHomeSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = stringResource(R.string.home_quick_search_hint)
                )
            }

            if (searchQuery.isNotBlank()) {
                item {
                    Text(
                        text = stringResource(
                            R.string.home_search_results,
                            BanglaFormatters.formatInt(searchMatches.size, isBangla)
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (searchMatches.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.home_search_empty, searchQuery.trim()),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                } else {
                    items(searchMatches, key = { "search_${it.id}" }) { account ->
                        val accTx = txByAccount[account.id].orEmpty()
                        val bal = FinancialCalculator.calculateAccountPrincipalOrBalance(account, accTx)
                        Card(
                            onClick = { onAccountClick(account.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_search_result_${account.id}"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(12.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccountBalance,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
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
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(
                                    text = BanglaFormatters.formatTakaMaybeMasked(bal, isBangla, hideBalances),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (bal < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Emerald Hero Portfolio Card directly below Search Box, with Integrated Bottom-Border Action Strip
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                color = Color.Transparent
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(EmeraldPrimary, EmeraldDark)
                            )
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = GoldBright,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.home_total_savings),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White.copy(alpha = 0.92f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (summary.overdueDpsCount > 0) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.9f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.home_overdue_summary_badge,
                                                BanglaFormatters.formatInt(summary.overdueDpsCount, isBangla),
                                                BanglaFormatters.formatTakaMaybeMasked(
                                                    summary.overdueDpsTotalAmount,
                                                    isBangla,
                                                    hideBalances
                                                )
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            maxLines = 1
                                        )
                                    }
                                }
                                Surface(
                                    color = GoldBright.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.home_active_accounts,
                                            BanglaFormatters.formatInt(summary.activeAccountCount, isBangla)
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFFF1C7),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        maxLines = 1
                                    )
                                }
                                IconButton(
                                    onClick = onToggleHideBalances,
                                    modifier = Modifier.testTag("home_toggle_hide_balances")
                                ) {
                                    Icon(
                                        imageVector = if (hideBalances) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = stringResource(
                                            if (hideBalances) R.string.home_show_balances_cd else R.string.home_hide_balances_cd
                                        ),
                                        tint = Color.White.copy(alpha = 0.92f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Column {
                            Text(
                                text = BanglaFormatters.formatTakaMaybeMasked(
                                    summary.totalSavings,
                                    isBangla,
                                    hideBalances
                                ),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.testTag("home_total_savings_text")
                            )
                            Text(
                                text = stringResource(R.string.home_total_savings_sub),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            color = Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                        contentDescription = null,
                                        tint = GoldBright,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.home_expected_profit),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                }
                                Text(
                                    text = BanglaFormatters.formatTakaMaybeMasked(
                                        summary.totalExpectedProfit,
                                        isBangla,
                                        hideBalances
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = GoldBright
                                )
                            }
                        }
                    }

                    // Bottom-border integrated Action Strip
                    HorizontalDivider(thickness = 1.dp, color = Color.White.copy(alpha = 0.18f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.18f)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HeroBorderActionItem(
                            icon = Icons.Default.Add,
                            label = stringResource(R.string.home_action_add_short),
                            onClick = onAddAccountClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_add_account_button")
                        )
                        VerticalDivider(
                            modifier = Modifier.height(24.dp),
                            thickness = 1.dp,
                            color = Color.White.copy(alpha = 0.18f)
                        )
                        HeroBorderActionItem(
                            icon = Icons.Default.Sms,
                            label = stringResource(R.string.home_action_sms_short),
                            onClick = onPasteSmsClick,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_paste_sms_button")
                        )
                        VerticalDivider(
                            modifier = Modifier.height(24.dp),
                            thickness = 1.dp,
                            color = Color.White.copy(alpha = 0.18f)
                        )
                        HeroBorderActionItem(
                            icon = Icons.Default.CalendarMonth,
                            label = stringResource(R.string.home_action_calendar_short),
                            onClick = onOpenReportsCalendar,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_open_calendar_button")
                        )
                    }
                }
            }
        }

        // 3b. Monthly Deposit Pulse, Tax/Nominee Alert & Clean 4-Action Workflow Strip
        if (uiState.accounts.any { !it.deleted && it.status == AccountStatus.ACTIVE }) {
            item {
                HomeMonthlyPulseCard(
                    pulse = uiState.monthlyDepositPulse,
                    isBangla = isBangla,
                    hideBalances = hideBalances,
                    onOpenLedger = onOpenLedger,
                    onBatchPayDueClick = if (uiState.unpaidDpsCandidates.isNotEmpty()) {
                        { showBatchDpsSheet = true }
                    } else {
                        null
                    }
                )
            }
        }
        if (missingNomineeCount > 0) {
            item {
                HomeTaxNomineeAlertCard(
                    missingNomineeCount = missingNomineeCount,
                    isBangla = isBangla,
                    onOpenTaxVault = onOpenTaxVaultTab
                )
            }
        }
        item {
            HomeWorkflowShortcutStrip(
                onOpenLedger = onOpenLedger,
                onOpenRoutingLookup = { showRoutingLookupSheet = true },
                onOpenSanchaypatraGoal = onOpenSanchaypatraGoal,
                onOpenSmsParser = onPasteSmsClick
            )
        }

        // 4. Compact Pinned Accounts Strip (if user pinned any accounts)
        if (pinnedAccounts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = stringResource(R.string.home_pinned_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(pinnedAccounts, key = { "pinned_${it.id}" }) { acc ->
                            val accTx = txByAccount[acc.id].orEmpty()
                            val bal = FinancialCalculator.calculateAccountPrincipalOrBalance(acc, accTx)
                            Card(
                                onClick = { onAccountClick(acc.id) },
                                modifier = Modifier.widthIn(min = 148.dp, max = 186.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                                shape = RoundedCornerShape(12.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = acc.nickname,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${acc.bankName} • ${BanglaFormatters.toLocalizedDigits(acc.maskedLast4(), isBangla)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = BanglaFormatters.formatTakaMaybeMasked(bal, isBangla, hideBalances),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (bal < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Compact Savings Goal Card
        item {
            SavingsGoalCard(
                goalProgress = uiState.savingsGoalProgress,
                isBangla = isBangla,
                hideBalances = hideBalances,
                onEditGoalClick = {
                    val existingTarget = uiState.settings.savingsGoalTarget
                    goalInput = if (existingTarget > 0.0) existingTarget.toLong().toString() else ""
                    goalError = false
                    showGoalDialog = true
                }
            )
        }

        // 6. Compact In-App Alert Banners with Snooze Support
        if (visibleDueDpsAlerts.isNotEmpty()) {
            items(visibleDueDpsAlerts, key = { "alert_dps_${it.account.id}" }) { item ->
                val isOverdue = item.daysUntilDue < 0
                AlertBannerCard(
                    text = if (isOverdue) {
                        stringResource(
                            R.string.home_alert_dps_overdue,
                            item.account.bankName,
                            item.account.nickname,
                            BanglaFormatters.formatTakaMaybeMasked(item.account.monthlyInstallment, isBangla, hideBalances),
                            BanglaFormatters.formatInt(item.account.installmentDay, isBangla)
                        )
                    } else {
                        stringResource(
                            R.string.home_alert_dps_due,
                            item.account.bankName,
                            item.account.nickname,
                            BanglaFormatters.formatTakaMaybeMasked(item.account.monthlyInstallment, isBangla, hideBalances)
                        )
                    },
                    urgent = item.daysUntilDue <= 2,
                    onClick = { onAccountClick(item.account.id) },
                    onSnoozeDays = { days -> onSnoozeReminder(item.account.id, days) }
                )
            }
        }

        if (visibleFdrAlerts.isNotEmpty()) {
            items(visibleFdrAlerts, key = { "alert_fdr_${it.account.id}" }) { item ->
                val isMatured = item.daysUntilMaturity <= 0
                val isUrgent7d = item.daysUntilMaturity <= 7
                AlertBannerCard(
                    text = stringResource(
                        when {
                            isMatured -> R.string.home_alert_fdr_matured
                            isUrgent7d -> R.string.home_alert_fdr_7d
                            else -> R.string.home_alert_fdr_30d
                        },
                        "${item.account.bankName} (${item.account.nickname})",
                        BanglaFormatters.formatDate(item.account.maturityDateMillis, isBangla)
                    ),
                    urgent = isUrgent7d,
                    onClick = { onAccountClick(item.account.id) },
                    onSnoozeDays = { days -> onSnoozeReminder(item.account.id, days) }
                )
            }
        }

        if (uiState.accounts.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = stringResource(R.string.home_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.home_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onAddAccountClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("home_empty_add_account_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.home_add_account_cta))
                        }
                        OutlinedButton(
                            onClick = onPasteSmsClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("home_empty_paste_sms_button")
                        ) {
                            Icon(Icons.Default.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.home_paste_sms_cta))
                        }
                    }
                }
            }
        } else {
            // Upcoming Milestones Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.home_upcoming_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onOpenReportsCalendar) {
                        Text(stringResource(R.string.home_view_calendar))
                    }
                }
            }

            if (summary.upcomingDps7Days.isEmpty() && summary.upcomingFdr30Days.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EventAvailable,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.home_no_upcoming),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            } else {
                if (summary.upcomingDps7Days.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.home_upcoming_dps_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    items(summary.upcomingDps7Days, key = { "up_dps_${it.account.id}" }) { item ->
                        val isOverdue = !item.isPaidThisMonth && item.daysUntilDue < 0
                        val isDueToday = !item.isPaidThisMonth && item.daysUntilDue == 0
                        Card(
                            onClick = { onAccountClick(item.account.id) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = if (isOverdue) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null,
                            shape = RoundedCornerShape(13.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = "${item.account.bankName} — ${item.account.nickname}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = BanglaFormatters.formatTakaMaybeMasked(
                                            item.account.monthlyInstallment,
                                            isBangla,
                                            hideBalances
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = when {
                                            isOverdue -> stringResource(
                                                R.string.home_overdue_days,
                                                BanglaFormatters.formatInt(abs(item.daysUntilDue), isBangla)
                                            )
                                            isDueToday -> stringResource(R.string.home_due_today)
                                            else -> stringResource(
                                                R.string.home_due_in_days,
                                                BanglaFormatters.formatInt(item.daysUntilDue, isBangla),
                                                BanglaFormatters.formatInt(item.account.installmentDay, isBangla)
                                            )
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = if (isOverdue || isDueToday) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isOverdue || isDueToday) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Button(
                                        onClick = { onQuickMarkDpsPaid(item.account) },
                                        enabled = !item.isPaidThisMonth,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isOverdue) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            }
                                        ),
                                        modifier = Modifier.testTag("home_quick_mark_paid_${item.account.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (item.isPaidThisMonth) {
                                                stringResource(R.string.home_already_paid_month)
                                            } else {
                                                stringResource(R.string.home_quick_mark_paid)
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (summary.upcomingFdr30Days.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.home_upcoming_fdr_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    items(summary.upcomingFdr30Days, key = { "up_fdr_${it.account.id}" }) { item ->
                        val isMatured = item.daysUntilMaturity <= 0
                        val isUrgent7d = item.daysUntilMaturity <= 7
                        Card(
                            onClick = { onAccountClick(item.account.id) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = if (isMatured) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null,
                            shape = RoundedCornerShape(13.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${item.account.bankName} — ${item.account.nickname}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = BanglaFormatters.formatTakaMaybeMasked(
                                            item.account.principalAmount,
                                            isBangla,
                                            hideBalances
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    color = if (isUrgent7d) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    border = if (isMatured) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (isMatured) {
                                            stringResource(R.string.home_matured_badge)
                                        } else {
                                            stringResource(
                                                R.string.home_matures_in_days,
                                                BanglaFormatters.formatInt(item.daysUntilMaturity, isBangla)
                                            )
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isUrgent7d) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isUrgent7d) {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Compact Interactive Breakdown Charts
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_breakdown_bank),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        InteractiveDonutChart(
                            slices = bankSlices,
                            defaultCenterLabel = stringResource(R.string.home_total_savings),
                            isBangla = isBangla,
                            hideBalances = hideBalances
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_breakdown_type),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        InteractiveDonutChart(
                            slices = typeSlices,
                            defaultCenterLabel = stringResource(R.string.home_total_savings),
                            isBangla = isBangla,
                            hideBalances = hideBalances
                        )
                    }
                }
            }
        }
    }

    if (showRoutingLookupSheet) {
        GlobalBranchSearchBottomSheet(
            currentBankName = "",
            currentBranchName = "",
            customBranches = uiState.settings.customBranches,
            isBangla = isBangla,
            onSelectBankAndBranch = { bank, branch ->
                showRoutingLookupSheet = false
                routingSelection = bank to branch
            },
            onSaveCustomBranch = onSaveCustomBranch,
            onDeleteCustomBranch = onDeleteCustomBranch,
            onDismiss = { showRoutingLookupSheet = false }
        )
    }

    val pickedRouting = routingSelection
    if (pickedRouting != null) {
        RoutingLookupResultDialog(
            bankName = pickedRouting.first,
            branchName = pickedRouting.second,
            isBangla = isBangla,
            onCopiedMessage = onShowMessage,
            onOpenAccountForm = onOpenAccountFromRouting,
            onDismiss = { routingSelection = null }
        )
    }

    if (showGoalDialog) {
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text(stringResource(R.string.goal_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = goalInput,
                        onValueChange = {
                            goalInput = it
                            goalError = false
                        },
                        isError = goalError,
                        label = { Text(stringResource(R.string.goal_input_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.testTag("goal_amount_input")
                    )
                    if (goalError) {
                        Text(
                            text = stringResource(R.string.form_error_positive_amount),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = BanglaFormatters.toAsciiDigits(goalInput)
                            .replace(",", "")
                            .trim()
                            .toDoubleOrNull()
                        if (parsed == null || parsed <= 0.0) {
                            goalError = true
                        } else {
                            onSetSavingsGoal(parsed)
                            showGoalDialog = false
                        }
                    },
                    modifier = Modifier.testTag("goal_save_button")
                ) {
                    Text(stringResource(R.string.detail_confirm))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (uiState.settings.savingsGoalTarget > 0.0) {
                        TextButton(
                            onClick = {
                                onSetSavingsGoal(0.0)
                                showGoalDialog = false
                            },
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Text(stringResource(R.string.goal_clear_button))
                        }
                    }
                    TextButton(onClick = { showGoalDialog = false }) {
                        Text(stringResource(R.string.detail_cancel))
                    }
                }
            }
        )
    }

    if (showBatchDpsSheet && uiState.unpaidDpsCandidates.isNotEmpty()) {
        BatchDpsPaymentBottomSheet(
            candidates = uiState.unpaidDpsCandidates,
            isBangla = isBangla,
            onDismiss = { showBatchDpsSheet = false },
            onConfirmPay = { selectedItems ->
                showBatchDpsSheet = false
                onBatchPayDueDps(selectedItems)
            }
        )
    }
}

@Composable
private fun SlimHomeSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_quick_search_input")
                )
            }
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onQueryChange("") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = "Clear",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroBorderActionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = GoldBright,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SavingsGoalCard(
    goalProgress: SavingsGoalProgress?,
    isBangla: Boolean,
    hideBalances: Boolean,
    onEditGoalClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_savings_goal_card"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Flag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.goal_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(
                    onClick = onEditGoalClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("home_edit_goal_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (goalProgress == null) stringResource(R.string.goal_set_button)
                        else stringResource(R.string.goal_edit_button),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (goalProgress == null) {
                Text(
                    text = stringResource(R.string.goal_unset_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val animatedProgress by animateFloatAsState(
                    targetValue = goalProgress.progressFraction,
                    animationSpec = tween(durationMillis = 500),
                    label = "goal_progress"
                )
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${BanglaFormatters.formatTakaMaybeMasked(goalProgress.currentSavings, isBangla, hideBalances)} / ${
                            BanglaFormatters.formatTakaMaybeMasked(goalProgress.targetAmount, isBangla, hideBalances)
                        }",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(
                            R.string.goal_progress_percent,
                            BanglaFormatters.formatPercent(goalProgress.percentComplete, isBangla)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = if (goalProgress.remainingAmount <= 0.0) {
                        stringResource(R.string.goal_achieved)
                    } else {
                        stringResource(
                            R.string.goal_remaining,
                            BanglaFormatters.formatTakaMaybeMasked(goalProgress.remainingAmount, isBangla, hideBalances)
                        )
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (goalProgress.remainingAmount <= 0.0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
private fun AlertBannerCard(
    text: String,
    urgent: Boolean,
    onClick: () -> Unit,
    onSnoozeDays: (Int) -> Unit
) {
    var snoozeExpanded by remember { mutableStateOf(false) }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (urgent) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            }
        ),
        border = if (urgent) BorderStroke(1.dp, MaterialTheme.colorScheme.error) else null,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (urgent) Icons.Default.Warning else Icons.Default.NotificationsActive,
                contentDescription = null,
                tint = if (urgent) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (urgent) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                modifier = Modifier.weight(1f)
            )
            Box {
                IconButton(onClick = { snoozeExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.Snooze,
                        contentDescription = stringResource(R.string.home_snooze_button),
                        tint = if (urgent) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = snoozeExpanded,
                    onDismissRequest = { snoozeExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.home_snooze_3d)) },
                        onClick = {
                            snoozeExpanded = false
                            onSnoozeDays(3)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.home_snooze_7d)) },
                        onClick = {
                            snoozeExpanded = false
                            onSnoozeDays(7)
                        }
                    )
                }
            }
        }
    }
}
