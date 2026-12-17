package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.directory.BangladeshBankCatalog
import com.example.data.directory.BangladeshDistrictInfo
import com.example.data.directory.BankDirectorySearchEngine
import com.example.data.directory.BranchKind
import com.example.data.directory.CustomBranchRecord
import com.example.util.BanglaFormatters
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DistrictPickerBottomSheet(
    selectedDistrictCode: String?,
    isBangla: Boolean,
    includeAllOption: Boolean,
    onSelectDistrict: (BangladeshDistrictInfo?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }

    val matchingDistricts = remember(searchQuery) {
        val norm = BankDirectorySearchEngine.normalizeQuery(searchQuery)
        BangladeshBankCatalog.districts.filter { d ->
            norm.isBlank() ||
                BankDirectorySearchEngine.normalizeQuery(d.nameEn).contains(norm) ||
                BankDirectorySearchEngine.normalizeQuery(d.nameBn).contains(norm) ||
                BankDirectorySearchEngine.normalizeQuery(d.divisionEn).contains(norm) ||
                BankDirectorySearchEngine.normalizeQuery(d.divisionBn).contains(norm) ||
                d.aliases.any { BankDirectorySearchEngine.normalizeQuery(it).contains(norm) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.82f)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.district_picker_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.district_picker_search)) },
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
                    .testTag("district_picker_search_input")
            )

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (includeAllOption && searchQuery.isBlank()) {
                    item(key = "all_districts") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { onSelectDistrict(null) }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.branch_filter_district_all),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (selectedDistrictCode.isNullOrBlank()) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
                items(matchingDistricts, key = { it.code }) { district ->
                    val selected = selectedDistrictCode == district.code
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSelectDistrict(district) }
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag("district_option_${district.code}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = district.localizedName(isBangla),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isBangla) {
                                        "${district.nameEn} • ${district.divisionBn} বিভাগ"
                                    } else {
                                        "${district.nameBn} • ${district.divisionEn} Division"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (selected) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SaveCustomBranchBottomSheet(
    initialBankName: String,
    initialBranchQuery: String = "",
    editingRecord: CustomBranchRecord? = null,
    isBangla: Boolean,
    onSave: (CustomBranchRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var bankName by remember(editingRecord?.id, initialBankName) {
        mutableStateOf(editingRecord?.bankName ?: initialBankName)
    }
    var branchName by remember(editingRecord?.id, initialBranchQuery) {
        mutableStateOf(editingRecord?.let { if (isBangla) it.nameBn.ifBlank { it.nameEn } else it.nameEn } ?: initialBranchQuery)
    }
    var selectedKind by remember(editingRecord?.id) {
        mutableStateOf(editingRecord?.kind ?: BranchKind.SUB_BRANCH)
    }
    val initialDistrict = remember(editingRecord?.id) {
        if (editingRecord != null) {
            BangladeshBankCatalog.districts.firstOrNull {
                it.nameEn.equals(editingRecord.districtEn, ignoreCase = true) ||
                    it.nameBn == editingRecord.districtBn
            }
        } else {
            BangladeshBankCatalog.districtsByCode["dhk"]
        }
    }
    var selectedDistrict by remember(editingRecord?.id) { mutableStateOf(initialDistrict) }
    var routingNumber by remember(editingRecord?.id) {
        mutableStateOf(editingRecord?.routingNumber ?: "")
    }

    var bankError by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }
    var routingError by remember { mutableStateOf(false) }
    var showBankPicker by remember { mutableStateOf(false) }
    var showDistrictPicker by remember { mutableStateOf(false) }

    val matchedBank = remember(bankName) { BangladeshBankCatalog.findBank(bankName) }
    val bankInteraction = remember { MutableInteractionSource() }
    val districtInteraction = remember { MutableInteractionSource() }

    LaunchedEffect(bankInteraction) {
        bankInteraction.interactions.collect { if (it is PressInteraction.Release) showBankPicker = true }
    }
    LaunchedEffect(districtInteraction) {
        districtInteraction.interactions.collect { if (it is PressInteraction.Release) showDistrictPicker = true }
    }

    val cleanRouting = BanglaFormatters.toAsciiDigits(routingNumber).filter { it.isDigit() }
    val prefixMismatch = matchedBank?.bankPrefix?.isNotBlank() == true &&
        cleanRouting.length == 9 &&
        !cleanRouting.startsWith(matchedBank.bankPrefix)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (editingRecord != null) {
                    stringResource(R.string.custom_branch_edit_title)
                } else {
                    stringResource(R.string.custom_branch_dialog_title)
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = bankName,
                onValueChange = {
                    bankName = it
                    bankError = false
                },
                readOnly = true,
                interactionSource = bankInteraction,
                isError = bankError,
                label = { Text(stringResource(R.string.custom_branch_bank_label)) },
                supportingText = if (bankError) {
                    { Text(stringResource(R.string.custom_branch_bank_error)) }
                } else null,
                trailingIcon = {
                    IconButton(onClick = { showBankPicker = true }) {
                        Icon(Icons.Default.ArrowDropDown, contentDescription = stringResource(R.string.form_select_bank_cd))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_branch_bank_input"),
                singleLine = true
            )

            Text(
                text = stringResource(R.string.custom_branch_kind_label),
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BranchKind.entries.forEach { kind ->
                    FilterChip(
                        selected = selectedKind == kind,
                        onClick = { selectedKind = kind },
                        label = { Text(branchKindLabel(kind)) }
                    )
                }
            }

            OutlinedTextField(
                value = branchName,
                onValueChange = {
                    branchName = it
                    nameError = false
                },
                isError = nameError,
                label = { Text(stringResource(R.string.custom_branch_name_label)) },
                supportingText = if (nameError) {
                    { Text(stringResource(R.string.custom_branch_name_error)) }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_branch_name_input"),
                singleLine = true
            )

            OutlinedTextField(
                value = selectedDistrict?.localizedName(isBangla) ?: "",
                onValueChange = {},
                readOnly = true,
                interactionSource = districtInteraction,
                label = { Text(stringResource(R.string.custom_branch_district_label)) },
                trailingIcon = {
                    IconButton(onClick = { showDistrictPicker = true }) {
                        Icon(Icons.Default.ArrowDropDown, contentDescription = stringResource(R.string.district_picker_title))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_branch_district_input"),
                singleLine = true
            )

            OutlinedTextField(
                value = routingNumber,
                onValueChange = { input ->
                    routingNumber = BanglaFormatters.toAsciiDigits(input)
                        .filter { it.isDigit() }
                        .take(9)
                    routingError = false
                },
                isError = routingError,
                label = { Text(stringResource(R.string.custom_branch_routing_label)) },
                supportingText = {
                    Text(
                        text = if (routingError) {
                            stringResource(R.string.custom_branch_routing_error)
                        } else {
                            stringResource(R.string.custom_branch_routing_helper)
                        }
                    )
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_branch_routing_input"),
                singleLine = true
            )

            if (prefixMismatch && matchedBank != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(
                            R.string.custom_branch_prefix_mismatch,
                            BanglaFormatters.toLocalizedDigits(matchedBank.bankPrefix, isBangla)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val trimmedBank = bankName.trim()
                    val trimmedName = branchName.trim()
                    val digits = BanglaFormatters.toAsciiDigits(routingNumber).filter { it.isDigit() }
                    bankError = trimmedBank.isBlank()
                    nameError = trimmedName.isBlank()
                    routingError = digits.isNotEmpty() && digits.length != 9

                    if (!bankError && !nameError && !routingError) {
                        val dist = selectedDistrict ?: BangladeshBankCatalog.districtsByCode["dhk"]
                        val record = CustomBranchRecord(
                            id = editingRecord?.id ?: UUID.randomUUID().toString(),
                            bankId = matchedBank?.id ?: "",
                            bankName = matchedBank?.localizedName(isBangla) ?: trimmedBank,
                            nameEn = trimmedName,
                            nameBn = trimmedName,
                            districtEn = dist?.nameEn ?: "Dhaka",
                            districtBn = dist?.nameBn ?: "ঢাকা",
                            kind = selectedKind,
                            routingNumber = digits,
                            createdAtMillis = editingRecord?.createdAtMillis ?: System.currentTimeMillis()
                        )
                        onSave(record)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("custom_branch_save_button")
            ) {
                Icon(Icons.Default.BookmarkAdded, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(stringResource(R.string.custom_branch_save_btn))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showBankPicker) {
        BankDirectoryBottomSheet(
            currentBankName = bankName,
            isBangla = isBangla,
            onSelectBank = { chosen ->
                bankName = chosen
                bankError = false
                showBankPicker = false
            },
            onDismiss = { showBankPicker = false }
        )
    }

    if (showDistrictPicker) {
        DistrictPickerBottomSheet(
            selectedDistrictCode = selectedDistrict?.code,
            isBangla = isBangla,
            includeAllOption = false,
            onSelectDistrict = { dist ->
                if (dist != null) selectedDistrict = dist
                showDistrictPicker = false
            },
            onDismiss = { showDistrictPicker = false }
        )
    }
}

@Composable
fun branchKindLabel(kind: BranchKind): String = when (kind) {
    BranchKind.BRANCH -> stringResource(R.string.branch_kind_branch)
    BranchKind.SUB_BRANCH -> stringResource(R.string.branch_kind_sub_branch)
    BranchKind.ISLAMIC_WINDOW -> stringResource(R.string.branch_kind_islamic)
}
