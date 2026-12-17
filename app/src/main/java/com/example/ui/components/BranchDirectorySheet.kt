package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.data.directory.BangladeshDistrictInfo
import com.example.data.directory.BranchKind
import com.example.data.directory.CustomBranchRecord

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BranchDirectoryBottomSheet(
    bankName: String,
    currentBranch: String,
    isBangla: Boolean,
    customBranches: List<CustomBranchRecord> = emptyList(),
    onSelectBranch: (String) -> Unit,
    onSelectBankAndBranch: (bankName: String, branchName: String) -> Unit = { _, branch -> onSelectBranch(branch) },
    onSaveCustomBranch: (CustomBranchRecord) -> Unit = {},
    onDeleteCustomBranch: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedKind by remember { mutableStateOf<BranchKind?>(null) }
    var selectedDistrict by remember { mutableStateOf<BangladeshDistrictInfo?>(null) }
    var savedOnly by remember { mutableStateOf(false) }
    var searchAllBanks by remember(bankName) { mutableStateOf(bankName.isBlank()) }
    var showDistrictSheet by remember { mutableStateOf(false) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var editingCustom by remember { mutableStateOf<CustomBranchRecord?>(null) }

    val trimmedQuery = searchQuery.trim()
    val scopedBranches = remember(
        bankName,
        searchAllBanks,
        searchQuery,
        selectedKind,
        selectedDistrict,
        savedOnly,
        customBranches
    ) {
        if (!searchAllBanks && bankName.isNotBlank()) {
            BangladeshBankCatalog.branchesForBank(
                bankName = bankName,
                query = searchQuery,
                kindFilter = selectedKind,
                districtFilter = selectedDistrict?.code,
                savedOnly = savedOnly,
                customBranches = customBranches
            )
        } else {
            emptyList()
        }
    }

    val globalBranches = remember(
        searchAllBanks,
        bankName,
        searchQuery,
        selectedKind,
        selectedDistrict,
        savedOnly,
        customBranches
    ) {
        if (searchAllBanks || bankName.isBlank()) {
            BangladeshBankCatalog.searchBranchesGlobally(
                query = searchQuery,
                kindFilter = selectedKind,
                districtFilter = selectedDistrict?.code,
                savedOnly = savedOnly,
                customBranches = customBranches
            )
        } else {
            emptyList()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (searchAllBanks || bankName.isBlank()) {
                        stringResource(R.string.global_branch_finder_title)
                    } else {
                        stringResource(R.string.branch_picker_title, bankName)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (bankName.isNotBlank()) {
                    FilterChip(
                        selected = searchAllBanks,
                        onClick = { searchAllBanks = !searchAllBanks },
                        leadingIcon = { Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(stringResource(R.string.branch_scope_all_banks)) },
                        modifier = Modifier.testTag("branch_picker_all_banks_toggle")
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.branch_picker_search)) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.accounts_clear_search_cd))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("branch_picker_search_input")
            )

            BranchFilterChipStrip(
                selectedKind = selectedKind,
                onSelectKind = { selectedKind = it },
                selectedDistrict = selectedDistrict,
                onOpenDistrictPicker = { showDistrictSheet = true },
                onClearDistrict = { selectedDistrict = null },
                savedOnly = savedOnly,
                savedCount = customBranches.size,
                onToggleSavedOnly = { savedOnly = !savedOnly },
                isBangla = isBangla
            )

            OutlinedButton(
                onClick = {
                    editingCustom = null
                    showCustomDialog = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("branch_picker_custom_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (trimmedQuery.isNotBlank()) {
                        stringResource(R.string.branch_save_custom_with_query, trimmedQuery)
                    } else {
                        stringResource(R.string.branch_save_custom_cta)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val isEmpty = if (searchAllBanks || bankName.isBlank()) globalBranches.isEmpty() else scopedBranches.isEmpty()
            if (isEmpty) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.global_search_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (searchAllBanks || bankName.isBlank()) {
                        items(
                            globalBranches,
                            key = { "g_${it.bank.id}_${it.branch.nameEn}_${it.branch.kind}_${it.branch.customRecordId ?: ""}" }
                        ) { match ->
                            val matchingCustom = match.branch.customRecordId?.let { id ->
                                customBranches.firstOrNull { it.id == id }
                            }
                            BranchDirectoryRow(
                                branch = match.branch,
                                bank = match.bank,
                                showBankName = true,
                                isSelected = currentBranch.equals(match.branch.nameEn, ignoreCase = true) ||
                                    currentBranch.equals(match.branch.nameBn, ignoreCase = true),
                                isBangla = isBangla,
                                onClick = {
                                    onSelectBankAndBranch(
                                        match.bank.localizedName(isBangla),
                                        match.branch.localizedName(isBangla)
                                    )
                                },
                                onEditCustom = matchingCustom?.let { rec ->
                                    {
                                        editingCustom = rec
                                        showCustomDialog = true
                                    }
                                },
                                onDeleteCustom = matchingCustom?.let { rec ->
                                    { onDeleteCustomBranch(rec.id) }
                                }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                    } else {
                        items(
                            scopedBranches,
                            key = { "s_${it.nameEn}_${it.districtEn}_${it.kind}_${it.customRecordId ?: ""}" }
                        ) { branch ->
                            val matchingCustom = branch.customRecordId?.let { id ->
                                customBranches.firstOrNull { it.id == id }
                            }
                            BranchDirectoryRow(
                                branch = branch,
                                bank = null,
                                showBankName = false,
                                isSelected = currentBranch.equals(branch.nameEn, ignoreCase = true) ||
                                    currentBranch.equals(branch.nameBn, ignoreCase = true),
                                isBangla = isBangla,
                                onClick = { onSelectBranch(branch.localizedName(isBangla)) },
                                onEditCustom = matchingCustom?.let { rec ->
                                    {
                                        editingCustom = rec
                                        showCustomDialog = true
                                    }
                                },
                                onDeleteCustom = matchingCustom?.let { rec ->
                                    { onDeleteCustomBranch(rec.id) }
                                }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                    }
                }
            }
        }
    }

    if (showDistrictSheet) {
        DistrictPickerBottomSheet(
            selectedDistrictCode = selectedDistrict?.code,
            isBangla = isBangla,
            includeAllOption = true,
            onSelectDistrict = { dist ->
                selectedDistrict = dist
                showDistrictSheet = false
            },
            onDismiss = { showDistrictSheet = false }
        )
    }

    if (showCustomDialog) {
        SaveCustomBranchBottomSheet(
            initialBankName = bankName,
            initialBranchQuery = trimmedQuery,
            editingRecord = editingCustom,
            isBangla = isBangla,
            onSave = { saved ->
                onSaveCustomBranch(saved)
                showCustomDialog = false
                if (editingCustom == null) {
                    if (searchAllBanks || bankName.isBlank()) {
                        onSelectBankAndBranch(saved.bankName, saved.nameEn)
                    } else {
                        onSelectBranch(saved.nameEn)
                    }
                }
                editingCustom = null
            },
            onDismiss = {
                showCustomDialog = false
                editingCustom = null
            }
        )
    }
}
