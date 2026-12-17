package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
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
fun GlobalBranchSearchBottomSheet(
    currentBankName: String,
    currentBranchName: String,
    customBranches: List<CustomBranchRecord>,
    isBangla: Boolean,
    onSelectBankAndBranch: (bankName: String, branchName: String) -> Unit,
    onSaveCustomBranch: (CustomBranchRecord) -> Unit,
    onDeleteCustomBranch: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedKind by remember { mutableStateOf<BranchKind?>(null) }
    var selectedDistrict by remember { mutableStateOf<BangladeshDistrictInfo?>(null) }
    var savedOnly by remember { mutableStateOf(false) }
    var showDistrictSheet by remember { mutableStateOf(false) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var editingCustom by remember { mutableStateOf<CustomBranchRecord?>(null) }

    val results = remember(searchQuery, selectedKind, selectedDistrict, savedOnly, customBranches) {
        BangladeshBankCatalog.searchBranchesGlobally(
            query = searchQuery,
            kindFilter = selectedKind,
            districtFilter = selectedDistrict?.code,
            savedOnly = savedOnly,
            customBranches = customBranches
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.global_branch_finder_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.global_branch_finder_search)) },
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
                    .testTag("global_branch_search_input")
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
                    .testTag("global_save_custom_branch_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (searchQuery.isNotBlank()) {
                        stringResource(R.string.branch_save_custom_with_query, searchQuery.trim())
                    } else {
                        stringResource(R.string.branch_save_custom_cta)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (results.isEmpty()) {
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
                    items(
                        results,
                        key = { "${it.bank.id}_${it.branch.nameEn}_${it.branch.kind}_${it.branch.isCustom}_${it.branch.customRecordId ?: ""}" }
                    ) { match ->
                        val bankSelected = currentBankName.equals(match.bank.nameEn, ignoreCase = true) ||
                            currentBankName.equals(match.bank.nameBn, ignoreCase = true)
                        val branchSelected = bankSelected && (
                            currentBranchName.equals(match.branch.nameEn, ignoreCase = true) ||
                                currentBranchName.equals(match.branch.nameBn, ignoreCase = true)
                            )
                        val matchingCustom = match.branch.customRecordId?.let { id ->
                            customBranches.firstOrNull { it.id == id }
                        }
                        BranchDirectoryRow(
                            branch = match.branch,
                            bank = match.bank,
                            showBankName = true,
                            isSelected = branchSelected,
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
            initialBankName = currentBankName,
            initialBranchQuery = searchQuery.trim(),
            editingRecord = editingCustom,
            isBangla = isBangla,
            onSave = { saved ->
                onSaveCustomBranch(saved)
                showCustomDialog = false
                if (editingCustom == null) {
                    onSelectBankAndBranch(saved.bankName, saved.nameEn)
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
