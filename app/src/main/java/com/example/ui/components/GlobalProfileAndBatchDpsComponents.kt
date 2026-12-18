package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.AccountHolder
import com.example.ui.theme.GoldAccent
import com.example.util.BanglaFormatters
import com.example.util.UnpaidDpsCandidate

@Composable
fun GlobalMemberSwitcherStrip(
    selectedHolder: AccountHolder?,
    onSelectHolder: (AccountHolder?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = selectedHolder == null,
            onClick = { onSelectHolder(null) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Group,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = {
                Text(
                    text = stringResource(R.string.profile_all),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selectedHolder == null) FontWeight.Bold else FontWeight.Medium
                )
            },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
            ),
            modifier = Modifier.testTag("member_switcher_all")
        )
        AccountHolder.entries.forEach { holder ->
            val labelRes = when (holder) {
                AccountHolder.SELF -> R.string.holder_self
                AccountHolder.SPOUSE -> R.string.holder_spouse
                AccountHolder.CHILD -> R.string.holder_child
                AccountHolder.OTHER -> R.string.holder_other
            }
            val selected = selectedHolder == holder
            FilterChip(
                selected = selected,
                onClick = { onSelectHolder(if (selected) null else holder) },
                leadingIcon = {
                    Icon(
                        imageVector = if (holder == AccountHolder.SELF) Icons.Default.Person else Icons.Default.AccountCircle,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                },
                label = {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.testTag("member_switcher_${holder.name.lowercase()}")
            )
        }
    }
}

@Composable
fun HomeTaxNomineeAlertCard(
    missingNomineeCount: Int,
    isBangla: Boolean,
    onOpenTaxVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (missingNomineeCount <= 0) return

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_tax_vault_alert_card"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.55f))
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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.home_tax_vault_alert_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(
                            R.string.home_tax_vault_nominee_missing,
                            BanglaFormatters.formatInt(missingNomineeCount, isBangla)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onOpenTaxVault,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("home_open_tax_vault_btn")
            ) {
                Text(
                    text = stringResource(R.string.home_tax_vault_open_btn),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchDpsPaymentBottomSheet(
    candidates: List<UnpaidDpsCandidate>,
    isBangla: Boolean,
    onDismiss: () -> Unit,
    onConfirmPay: (List<Pair<AccountEntity, Double>>) -> Unit
) {
    val selectedMap = remember(candidates) {
        mutableStateMapOf<String, Boolean>().apply {
            candidates.forEach { put(it.account.id, true) }
        }
    }
    val amountMap = remember(candidates) {
        mutableStateMapOf<String, String>().apply {
            candidates.forEach {
                val amt = it.defaultAmount
                put(it.account.id, if (amt % 1.0 == 0.0) amt.toLong().toString() else amt.toString())
            }
        }
    }

    val selectedItems = candidates.mapNotNull { candidate ->
        if (selectedMap[candidate.account.id] == true) {
            val raw = BanglaFormatters.toAsciiDigits(amountMap[candidate.account.id].orEmpty())
            val parsed = raw.toDoubleOrNull() ?: candidate.defaultAmount
            if (parsed > 0.0) candidate.account to parsed else null
        } else {
            null
        }
    }
    val totalSelectedAmount = selectedItems.sumOf { it.second }
    val monthLabel = remember { BanglaFormatters.formatMonthYear(System.currentTimeMillis(), isBangla) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.batch_dps_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(R.string.batch_dps_sheet_sub, monthLabel),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(candidates, key = { it.account.id }) { candidate ->
                    val acc = candidate.account
                    val isChecked = selectedMap[acc.id] == true
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isChecked) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (candidate.isOverdue) {
                                MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedMap[acc.id] = !isChecked }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { selectedMap[acc.id] = it }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${acc.bankName} • ${acc.nickname}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (candidate.isOverdue) {
                                        stringResource(R.string.batch_dps_overdue_tag)
                                    } else {
                                        stringResource(
                                            R.string.batch_dps_due_tag,
                                            BanglaFormatters.formatShortDate(candidate.dueDateMillis, isBangla)
                                        )
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (candidate.isOverdue) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            OutlinedTextField(
                                value = amountMap[acc.id].orEmpty(),
                                onValueChange = { amountMap[acc.id] = it },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                prefix = { Text("৳") },
                                modifier = Modifier.width(108.dp)
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { onConfirmPay(selectedItems) },
                enabled = selectedItems.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("batch_dps_confirm_button")
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${
                        stringResource(
                            R.string.batch_dps_confirm_btn,
                            BanglaFormatters.formatInt(selectedItems.size, isBangla)
                        )
                    } • ${BanglaFormatters.formatTaka(totalSelectedAmount, isBangla)}"
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
