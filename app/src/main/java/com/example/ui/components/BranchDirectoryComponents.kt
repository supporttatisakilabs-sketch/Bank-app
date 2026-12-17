package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.directory.BangladeshDistrictInfo
import com.example.data.directory.BankBranchInfo
import com.example.data.directory.BranchKind
import com.example.data.directory.ScheduledBankInfo
import com.example.util.BanglaFormatters

@Composable
fun BranchFilterChipStrip(
    selectedKind: BranchKind?,
    onSelectKind: (BranchKind?) -> Unit,
    selectedDistrict: BangladeshDistrictInfo?,
    onOpenDistrictPicker: () -> Unit,
    onClearDistrict: () -> Unit,
    savedOnly: Boolean,
    savedCount: Int,
    onToggleSavedOnly: () -> Unit,
    isBangla: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = selectedDistrict != null,
            onClick = onOpenDistrictPicker,
            label = {
                Text(
                    text = if (selectedDistrict != null) {
                        stringResource(R.string.branch_filter_district_selected, selectedDistrict.localizedName(isBangla))
                    } else {
                        stringResource(R.string.branch_filter_district_all)
                    }
                )
            },
            trailingIcon = if (selectedDistrict != null) {
                {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = stringResource(R.string.accounts_clear_search_cd),
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(onClick = onClearDistrict)
                    )
                }
            } else null,
            modifier = Modifier.testTag("branch_filter_district_chip")
        )
        FilterChip(
            selected = selectedKind == null && !savedOnly,
            onClick = {
                onSelectKind(null)
                if (savedOnly) onToggleSavedOnly()
            },
            label = { Text(stringResource(R.string.branch_kind_all)) }
        )
        FilterChip(
            selected = selectedKind == BranchKind.BRANCH,
            onClick = {
                onSelectKind(if (selectedKind == BranchKind.BRANCH) null else BranchKind.BRANCH)
            },
            label = { Text(stringResource(R.string.branch_kind_branch)) },
            modifier = Modifier.testTag("branch_filter_kind_branch")
        )
        FilterChip(
            selected = selectedKind == BranchKind.SUB_BRANCH,
            onClick = {
                onSelectKind(if (selectedKind == BranchKind.SUB_BRANCH) null else BranchKind.SUB_BRANCH)
            },
            label = { Text(stringResource(R.string.branch_kind_sub_branch)) },
            modifier = Modifier.testTag("branch_filter_kind_sub")
        )
        FilterChip(
            selected = selectedKind == BranchKind.ISLAMIC_WINDOW,
            onClick = {
                onSelectKind(if (selectedKind == BranchKind.ISLAMIC_WINDOW) null else BranchKind.ISLAMIC_WINDOW)
            },
            label = { Text(stringResource(R.string.branch_kind_islamic)) }
        )
        if (savedCount > 0 || savedOnly) {
            FilterChip(
                selected = savedOnly,
                onClick = onToggleSavedOnly,
                label = {
                    Text(
                        stringResource(
                            R.string.branch_filter_saved_only,
                            BanglaFormatters.formatInt(savedCount, isBangla)
                        )
                    )
                },
                modifier = Modifier.testTag("branch_filter_saved_chip")
            )
        }
    }
}

@Composable
fun BranchDirectoryRow(
    branch: BankBranchInfo,
    bank: ScheduledBankInfo?,
    showBankName: Boolean,
    isSelected: Boolean,
    isBangla: Boolean,
    onClick: () -> Unit,
    onEditCustom: (() -> Unit)? = null,
    onDeleteCustom: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = null,
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = branch.localizedName(isBangla),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showBankName && bank != null) {
                    Text(
                        text = bank.localizedName(isBangla),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when (branch.kind) {
                            BranchKind.SUB_BRANCH -> MaterialTheme.colorScheme.tertiaryContainer
                            BranchKind.ISLAMIC_WINDOW -> MaterialTheme.colorScheme.secondaryContainer
                            BranchKind.BRANCH -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    ) {
                        Text(
                            text = branchKindLabel(branch.kind),
                            style = MaterialTheme.typography.labelSmall,
                            color = when (branch.kind) {
                                BranchKind.SUB_BRANCH -> MaterialTheme.colorScheme.onTertiaryContainer
                                BranchKind.ISLAMIC_WINDOW -> MaterialTheme.colorScheme.onSecondaryContainer
                                BranchKind.BRANCH -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (branch.isCustom) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.custom_branch_saved_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = branch.localizedDistrict(isBangla),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (branch.routingNumber.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = BanglaFormatters.toLocalizedDigits(branch.routingNumber, isBangla),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            } else if (showBankName && bank?.bankPrefix?.isNotBlank() == true) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = stringResource(
                            R.string.bank_picker_code_badge,
                            BanglaFormatters.toLocalizedDigits(bank.bankPrefix, isBangla)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                }
            }
            if (onEditCustom != null) {
                IconButton(onClick = onEditCustom) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = stringResource(R.string.custom_branch_edit_cd),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (onDeleteCustom != null) {
                IconButton(onClick = onDeleteCustom) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.custom_branch_delete_cd),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
