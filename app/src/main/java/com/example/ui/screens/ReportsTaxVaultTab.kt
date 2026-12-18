package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.local.FamilyVaultItemEntity
import com.example.data.local.VaultCategory
import com.example.ui.theme.GoldAccent
import com.example.util.BanglaFormatters
import com.example.util.FiscalYearOption
import com.example.util.FiscalYearTaxSummary
import com.example.util.PortfolioTaxAndRiskReport

@Composable
fun ReportsTaxVaultTab(
    fiscalYears: List<FiscalYearOption>,
    selectedFiscalYear: FiscalYearOption,
    onSelectFiscalYear: (FiscalYearOption) -> Unit,
    hasEtin: Boolean,
    onToggleEtin: (Boolean) -> Unit,
    taxSummary: FiscalYearTaxSummary,
    taxAndRisk: PortfolioTaxAndRiskReport,
    vaultItems: List<FamilyVaultItemEntity>,
    isBangla: Boolean,
    hideBalances: Boolean,
    onExportTaxPdfClick: () -> Unit,
    onExportTaxCsvClick: () -> Unit,
    onShareTaxPdfClick: () -> Unit,
    onQuickUpdateNominee: (accountId: String, nomineeName: String) -> Unit,
    onSaveVaultItem: (FamilyVaultItemEntity) -> Unit,
    onDeleteVaultItem: (String) -> Unit,
    onAccountClick: (String) -> Unit
) {
    var fyDropdownExpanded by remember { mutableStateOf(false) }
    var quickFixAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var quickFixNomineeInput by remember { mutableStateOf("") }
    var showAddVaultDialog by remember { mutableStateOf(false) }
    var vaultFilterCat by remember { mutableStateOf<VaultCategory?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. Bangladesh FY Tax, TDS & Excise Duty Card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reports_fy_tax_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.tax_fy_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box {
                        OutlinedButton(
                            onClick = { fyDropdownExpanded = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = selectedFiscalYear.label(isBangla),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                            Icon(Icons.Default.ExpandMore, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        DropdownMenu(
                            expanded = fyDropdownExpanded,
                            onDismissRequest = { fyDropdownExpanded = false }
                        ) {
                            fiscalYears.forEach { fy ->
                                DropdownMenuItem(
                                    text = { Text(fy.label(isBangla)) },
                                    onClick = {
                                        onSelectFiscalYear(fy)
                                        fyDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // e-TIN Toggle
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleEtin(!hasEtin) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(if (hasEtin) R.string.tax_etin_active else R.string.tax_etin_missing),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasEtin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = hasEtin,
                            onCheckedChange = onToggleEtin,
                            modifier = Modifier.testTag("tax_etin_switch")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TaxMiniTile(
                        label = stringResource(R.string.tax_gross_profit),
                        value = BanglaFormatters.formatTakaMaybeMasked(taxSummary.totalGrossProfit, isBangla, hideBalances),
                        modifier = Modifier.weight(1f)
                    )
                    TaxMiniTile(
                        label = stringResource(R.string.tax_tds_deducted),
                        value = BanglaFormatters.formatTakaMaybeMasked(taxSummary.totalTds, isBangla, hideBalances),
                        highlightGold = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TaxMiniTile(
                        label = stringResource(R.string.tax_excise_total),
                        value = BanglaFormatters.formatTakaMaybeMasked(taxSummary.totalExciseDuty, isBangla, hideBalances),
                        highlightGold = true,
                        modifier = Modifier.weight(1f)
                    )
                    TaxMiniTile(
                        label = stringResource(R.string.tax_net_profit),
                        value = BanglaFormatters.formatTakaMaybeMasked(taxSummary.totalNetProfit, isBangla, hideBalances),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (taxSummary.totalDpsRebateEligibleDeposit > 0.0) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(
                                R.string.tax_dps_rebate_note,
                                BanglaFormatters.formatTakaMaybeMasked(
                                    taxSummary.rebateQualifyingCapBdt,
                                    isBangla,
                                    hideBalances
                                )
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                }

                if (taxSummary.bankRows.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    Text(
                        text = stringResource(R.string.tax_bank_breakdown),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    taxSummary.bankRows.forEach { bank ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${bank.bankName} (${BanglaFormatters.formatInt(bank.accountCount, isBangla)})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "TDS: ${
                                    BanglaFormatters.formatTakaMaybeMasked(bank.estimatedTds, isBangla, hideBalances)
                                } • Net: ${
                                    BanglaFormatters.formatTakaMaybeMasked(bank.netProfitAfterDeductions, isBangla, hideBalances)
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.tax_fy_disclaimer),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportTaxPdfClick,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("tax_export_pdf_btn")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.tax_export_pdf), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onExportTaxCsvClick,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("tax_export_csv_btn")
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.tax_export_csv), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    Button(
                        onClick = onShareTaxPdfClick,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("tax_share_pdf_btn")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.tax_share_pdf), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }
        }

        // 2. Nominee Audit & 1-Tap Quick Fix
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reports_nominee_audit_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.vault_audit_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (taxAndRisk.nomineeMissingAccounts.isEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(
                                R.string.vault_audit_all_ok,
                                BanglaFormatters.formatInt(taxAndRisk.totalActiveAccounts, isBangla)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else {
                    taxAndRisk.nomineeMissingAccounts.forEach { acc ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onAccountClick(acc.id) }
                            ) {
                                Text(
                                    text = "${acc.bankName} — ${acc.nickname}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = holderLabel(acc.accountHolder),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            OutlinedButton(
                                onClick = {
                                    quickFixAccount = acc
                                    quickFixNomineeInput = ""
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.vault_quick_fix_btn), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // 3. Family Document & Reference Vault
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reports_family_vault_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderShared,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.vault_family_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = { showAddVaultDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("vault_add_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.vault_add_btn), style = MaterialTheme.typography.labelSmall)
                    }
                }

                Text(
                    text = stringResource(R.string.vault_family_privacy_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = vaultFilterCat == null,
                        onClick = { vaultFilterCat = null },
                        label = { Text(stringResource(R.string.ledger_type_all), style = MaterialTheme.typography.labelSmall) }
                    )
                    VaultCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = vaultFilterCat == cat,
                            onClick = { vaultFilterCat = if (vaultFilterCat == cat) null else cat },
                            label = { Text(vaultCategoryLabel(cat), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                val filteredVault = remember(vaultItems, vaultFilterCat) {
                    if (vaultFilterCat == null) vaultItems else vaultItems.filter { it.category == vaultFilterCat }
                }

                if (filteredVault.isEmpty()) {
                    Text(
                        text = stringResource(R.string.vault_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    filteredVault.forEachIndexed { idx, item ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val meta = listOf(
                                    vaultCategoryLabel(item.category),
                                    holderLabel(item.holder),
                                    item.referenceCode
                                ).filter { it.isNotBlank() }.joinToString(" • ")
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (item.note.isNotBlank()) {
                                    Text(
                                        text = item.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteVaultItem(item.id) },
                                modifier = Modifier.testTag("vault_delete_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = stringResource(R.string.detail_delete),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val targetFix = quickFixAccount
    if (targetFix != null) {
        AlertDialog(
            onDismissRequest = { quickFixAccount = null },
            title = {
                Text(stringResource(R.string.vault_quick_fix_title, targetFix.nickname))
            },
            text = {
                OutlinedTextField(
                    value = quickFixNomineeInput,
                    onValueChange = { quickFixNomineeInput = it },
                    label = { Text(stringResource(R.string.form_nominee)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (quickFixNomineeInput.isNotBlank()) {
                            onQuickUpdateNominee(targetFix.id, quickFixNomineeInput)
                            quickFixAccount = null
                        }
                    },
                    enabled = quickFixNomineeInput.isNotBlank()
                ) {
                    Text(stringResource(R.string.detail_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { quickFixAccount = null }) {
                    Text(stringResource(R.string.detail_cancel))
                }
            }
        )
    }

    if (showAddVaultDialog) {
        AddFamilyVaultDialog(
            onDismiss = { showAddVaultDialog = false },
            onSave = { item ->
                onSaveVaultItem(item)
                showAddVaultDialog = false
            }
        )
    }
}

@Composable
private fun AddFamilyVaultDialog(
    onDismiss: () -> Unit,
    onSave: (FamilyVaultItemEntity) -> Unit
) {
    var category by remember { mutableStateOf(VaultCategory.TAX_TIN) }
    var holder by remember { mutableStateOf(AccountHolder.SELF) }
    var title by remember { mutableStateOf("") }
    var refCode by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.vault_add_btn)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VaultCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(vaultCategoryLabel(cat), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AccountHolder.entries.forEach { h ->
                        FilterChip(
                            selected = holder == h,
                            onClick = { holder = h },
                            label = { Text(holderLabel(h), style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.vault_title_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = refCode,
                    onValueChange = { refCode = it },
                    label = { Text(stringResource(R.string.vault_ref_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.vault_note_label)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            FamilyVaultItemEntity(
                                id = "",
                                holder = holder,
                                category = category,
                                title = title.trim(),
                                referenceCode = refCode.trim(),
                                note = note.trim()
                            )
                        )
                    }
                },
                enabled = title.isNotBlank()
            ) {
                Text(stringResource(R.string.detail_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.detail_cancel))
            }
        }
    )
}

@Composable
private fun vaultCategoryLabel(category: VaultCategory): String = when (category) {
    VaultCategory.NOMINEE_DOC -> stringResource(R.string.vault_cat_nominee)
    VaultCategory.TAX_TIN -> stringResource(R.string.vault_cat_tin)
    VaultCategory.SANCHAYPATRA_FOLIO -> stringResource(R.string.vault_cat_sanchay)
    VaultCategory.BANK_RM -> stringResource(R.string.vault_cat_rm)
    VaultCategory.EMERGENCY_NOTE -> stringResource(R.string.vault_cat_emergency)
}

@Composable
private fun TaxMiniTile(
    label: String,
    value: String,
    highlightGold: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = if (highlightGold) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (highlightGold) GoldAccent else MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
