package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountHolder
import com.example.data.local.AccountType
import com.example.ui.viewmodel.BankTrackerUiState
import com.example.util.ReportsAnalytics

private val ToolsFormSaver = listSaver<ReportsToolsFormState, Any>(
    save = { s ->
        listOf(
            s.typeA.name, s.amountA, s.tenureA, s.rateA, s.taxA,
            s.typeB.name, s.amountB, s.tenureB, s.rateB, s.taxB,
            s.applyExcise,
            s.reinvestPrincipal, s.reinvestTenure, s.reinvestRate, s.reinvestTax,
            s.reinvestCycles
        )
    },
    restore = { list ->
        ReportsToolsFormState(
            typeA = AccountType.valueOf(list[0] as String),
            amountA = list[1] as String,
            tenureA = list[2] as String,
            rateA = list[3] as String,
            taxA = list[4] as String,
            typeB = AccountType.valueOf(list[5] as String),
            amountB = list[6] as String,
            tenureB = list[7] as String,
            rateB = list[8] as String,
            taxB = list[9] as String,
            applyExcise = list[10] as Boolean,
            reinvestPrincipal = list[11] as String,
            reinvestTenure = list[12] as String,
            reinvestRate = list[13] as String,
            reinvestTax = list[14] as String,
            reinvestCycles = list[15] as Int
        )
    }
)

@Composable
fun ReportsScreen(
    uiState: BankTrackerUiState,
    isBangla: Boolean,
    onAccountClick: (String) -> Unit,
    onExportPdfToUri: (Uri, Boolean, AccountHolder?, (Result<Unit>) -> Unit) -> Unit,
    onGenerateSharePdfUri: (Boolean, AccountHolder?, (Result<Uri>) -> Unit) -> Unit,
    onSuppressAutoLock: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedHolderOrdinal by rememberSaveable { mutableIntStateOf(-1) }
    var cashflowMonths by rememberSaveable { mutableIntStateOf(6) }
    var exportFilteredOnly by rememberSaveable { mutableStateOf(true) }
    var inflationSlider by rememberSaveable { mutableFloatStateOf(9.0f) }

    val firstFdr = remember(uiState.accounts) {
        uiState.accounts.firstOrNull { !it.deleted && it.accountType == AccountType.FDR }
    }
    var toolsFormState by rememberSaveable(firstFdr?.id, stateSaver = ToolsFormSaver) {
        mutableStateOf(
            ReportsToolsFormState(
                reinvestPrincipal = firstFdr?.principalAmount?.takeIf { it > 0.0 }?.toLong()?.toString() ?: "100000",
                reinvestTenure = firstFdr?.tenureMonths?.takeIf { it > 0 }?.toString() ?: "12",
                reinvestRate = firstFdr?.interestRate?.takeIf { it > 0.0 }?.toString() ?: "9.0",
                reinvestTax = (firstFdr?.taxExciseRate ?: 10.0).toString()
            )
        )
    }

    val selectedHolder = remember(selectedHolderOrdinal) {
        AccountHolder.entries.getOrNull(selectedHolderOrdinal)
    }
    val activePdfScope: AccountHolder? = if (selectedHolder != null && exportFilteredOnly) selectedHolder else null

    val bundle = remember(
        uiState.accounts,
        uiState.transactions,
        selectedHolder,
        cashflowMonths,
        isBangla
    ) {
        ReportsAnalytics.buildFilteredReport(
            accounts = uiState.accounts,
            transactions = uiState.transactions,
            selectedHolder = selectedHolder,
            cashflowMonths = cashflowMonths,
            isBangla = isBangla
        )
    }

    val pdfSavedMsg = stringResource(R.string.reports_pdf_saved)
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
        onResult = { uri ->
            if (uri != null) {
                onExportPdfToUri(uri, isBangla, activePdfScope) { res ->
                    res.onSuccess { onShowMessage(pdfSavedMsg) }
                        .onFailure { err ->
                            onShowMessage(context.getString(R.string.reports_pdf_error, err.localizedMessage ?: ""))
                        }
                }
            }
        }
    )

    val sharePdfAction = {
        onGenerateSharePdfUri(isBangla, activePdfScope) { res ->
            res.onSuccess { uri ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                onSuppressAutoLock()
                context.startActivity(
                    Intent.createChooser(shareIntent, context.getString(R.string.reports_export_pdf_share))
                )
            }.onFailure { err ->
                onShowMessage(context.getString(R.string.reports_pdf_error, err.localizedMessage ?: ""))
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Title + Quick Export PDF Icon
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.reports_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = {
                        onSuppressAutoLock()
                        savePdfLauncher.launch("bank_tracker_portfolio.pdf")
                    },
                    modifier = Modifier.testTag("reports_quick_pdf_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = stringResource(R.string.reports_quick_pdf_cd),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Member Filter + Time Window Strip
        item {
            ReportsFilterStrip(
                selectedHolder = selectedHolder,
                onSelectHolder = { holder ->
                    selectedHolderOrdinal = holder?.ordinal ?: -1
                },
                cashflowMonths = cashflowMonths,
                onSelectMonths = { cashflowMonths = it }
            )
        }

        // Emerald & Gold Executive KPI Summary Banner
        item {
            ExecutiveKpiSummaryCard(
                bundle = bundle,
                isBangla = isBangla,
                hideBalances = uiState.settings.hideBalances
            )
        }

        // 3 Segmented Section Tabs
        item {
            ReportsSegmentedTabBar(
                selectedTabIndex = selectedTabIndex,
                onTabSelected = { selectedTabIndex = it }
            )
        }

        // Tab Body with Smooth Transition
        item {
            AnimatedContent(
                targetState = selectedTabIndex,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(160))
                },
                label = "reports_tab_transition"
            ) { tab ->
                when (tab) {
                    0 -> ReportsOverviewTab(
                        bundle = bundle,
                        inflationSlider = inflationSlider,
                        onInflationChange = { inflationSlider = it },
                        isBangla = isBangla,
                        hideBalances = uiState.settings.hideBalances,
                        onAccountClick = onAccountClick
                    )
                    1 -> ReportsCashflowTab(
                        bundle = bundle,
                        isBangla = isBangla,
                        hideBalances = uiState.settings.hideBalances,
                        onAccountClick = onAccountClick
                    )
                    else -> ReportsToolsTab(
                        accounts = bundle.filteredAccounts,
                        transactions = bundle.filteredTransactions,
                        totalPortfolioCount = uiState.summary.activeAccountCount,
                        selectedHolder = selectedHolder,
                        exportFilteredOnly = exportFilteredOnly,
                        onExportFilteredOnlyChange = { exportFilteredOnly = it },
                        formState = toolsFormState,
                        onFormStateChange = { toolsFormState = it },
                        isBangla = isBangla,
                        onSavePdfClick = {
                            onSuppressAutoLock()
                            savePdfLauncher.launch("bank_tracker_portfolio.pdf")
                        },
                        onSharePdfClick = sharePdfAction,
                        onShowMessage = onShowMessage
                    )
                }
            }
        }
    }
}
