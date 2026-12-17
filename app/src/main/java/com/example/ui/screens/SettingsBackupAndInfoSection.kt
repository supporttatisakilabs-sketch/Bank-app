package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.directory.BangladeshBankCatalog
import com.example.data.local.AppLanguage
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.BankTrackerUiState
import com.example.util.BanglaFormatters

enum class PinDialogMode {
    SET_NEW,
    VERIFY_TO_CHANGE,
    VERIFY_TO_DISABLE
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsAppearanceBackupInfoSection(
    uiState: BankTrackerUiState,
    isBangla: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onExportCsvClick: () -> Unit,
    onExportJsonClick: () -> Unit,
    onImportJsonClick: () -> Unit
) {
    val settings = uiState.settings
    val nowMillis = System.currentTimeMillis()
    val thirtyDaysMillis = 30L * 86_400_000L
    val isBackupOverdue = settings.lastBackupMillis > 0L && (nowMillis - settings.lastBackupMillis) > thirtyDaysMillis

    // Card 1: Language & Appearance
    SettingsGroupCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
            Text(
                text = stringResource(R.string.settings_language_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = settings.language == AppLanguage.BN,
                onClick = { onLanguageChange(AppLanguage.BN) },
                label = { Text(stringResource(R.string.settings_lang_bn)) },
                modifier = Modifier.testTag("settings_lang_bn")
            )
            FilterChip(
                selected = settings.language == AppLanguage.EN,
                onClick = { onLanguageChange(AppLanguage.EN) },
                label = { Text(stringResource(R.string.settings_lang_en)) },
                modifier = Modifier.testTag("settings_lang_en")
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
            Text(
                text = stringResource(R.string.settings_theme_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = settings.themeMode == ThemeMode.LIGHT,
                onClick = { onThemeModeChange(ThemeMode.LIGHT) },
                label = { Text(stringResource(R.string.settings_theme_light)) }
            )
            FilterChip(
                selected = settings.themeMode == ThemeMode.DARK,
                onClick = { onThemeModeChange(ThemeMode.DARK) },
                label = { Text(stringResource(R.string.settings_theme_dark)) }
            )
            FilterChip(
                selected = settings.themeMode == ThemeMode.SYSTEM,
                onClick = { onThemeModeChange(ThemeMode.SYSTEM) },
                label = { Text(stringResource(R.string.settings_theme_system)) }
            )
        }
    }

    // Card 2: Smart Backup & Restore
    SettingsGroupCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
            Text(
                text = stringResource(R.string.settings_backup_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isBackupOverdue) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = if (isBackupOverdue) BorderStroke(1.dp, MaterialTheme.colorScheme.secondary) else null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isBackupOverdue) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column {
                    Text(
                        text = if (settings.lastBackupMillis > 0L) {
                            stringResource(
                                R.string.settings_backup_last_label,
                                BanglaFormatters.formatDateTime(settings.lastBackupMillis, isBangla)
                            )
                        } else {
                            stringResource(R.string.settings_backup_never)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium
                    )
                    if (isBackupOverdue) {
                        Text(
                            text = stringResource(R.string.settings_backup_overdue_warn),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onExportCsvClick,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_export_csv_button")
        ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.settings_export_csv))
        }
        OutlinedButton(
            onClick = onExportJsonClick,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_export_json_button")
        ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.settings_export_json))
        }
        Button(
            onClick = onImportJsonClick,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("settings_import_json_button")
        ) {
            Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.settings_import_json))
        }
    }

    // Card 3: App Info & Storage Footprint Dashboard
    SettingsGroupCard(modifier = Modifier.testTag("settings_app_info_card")) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
            Text(
                text = stringResource(R.string.settings_app_info_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
        }
        InfoStatRow(
            label = stringResource(R.string.settings_info_version),
            value = BanglaFormatters.toLocalizedDigits("v${BuildConfig.VERSION_NAME}", isBangla)
        )
        InfoStatRow(
            label = stringResource(R.string.settings_info_db_size),
            value = BanglaFormatters.formatByteSize(uiState.storageStats.databaseBytes, isBangla)
        )
        InfoStatRow(
            label = stringResource(
                R.string.settings_info_receipts_size,
                BanglaFormatters.formatInt(uiState.storageStats.attachmentFileCount, isBangla)
            ),
            value = BanglaFormatters.formatByteSize(uiState.storageStats.attachmentsBytes, isBangla)
        )
        InfoStatRow(
            label = stringResource(R.string.settings_info_records),
            value = stringResource(
                R.string.settings_info_records_val,
                BanglaFormatters.formatInt(uiState.accounts.size, isBangla),
                BanglaFormatters.formatInt(uiState.transactions.size, isBangla)
            )
        )
        InfoStatRow(
            label = stringResource(R.string.settings_info_bank_dir),
            value = stringResource(
                R.string.settings_info_bank_dir_val_rich,
                BanglaFormatters.formatInt(BangladeshBankCatalog.scheduledBanks.size, isBangla),
                BanglaFormatters.formatInt(uiState.settings.customBranches.size, isBangla)
            )
        )
    }
}

@Composable
private fun InfoStatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun SettingsPinWorkflowDialog(
    initialMode: PinDialogMode,
    onDismiss: () -> Unit,
    onVerifyCurrentPin: (String) -> Boolean,
    onSaveNewPin: (String) -> Unit,
    onDisablePinConfirmed: () -> Unit
) {
    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    var currentPinInput by remember { mutableStateOf("") }
    var newPinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    val isVerifying = mode == PinDialogMode.VERIFY_TO_CHANGE || mode == PinDialogMode.VERIFY_TO_DISABLE

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (isVerifying) R.string.settings_verify_pin_title
                    else R.string.settings_set_pin_title
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isVerifying) {
                    Text(
                        text = stringResource(R.string.settings_verify_pin_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = currentPinInput,
                        onValueChange = {
                            currentPinInput = BanglaFormatters.toAsciiDigits(it).filter { ch -> ch.isDigit() }.take(4)
                            errorRes = null
                        },
                        label = { Text(stringResource(R.string.settings_enter_pin)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.testTag("settings_verify_pin_input")
                    )
                } else {
                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = {
                            newPinInput = BanglaFormatters.toAsciiDigits(it).filter { ch -> ch.isDigit() }.take(4)
                            errorRes = null
                        },
                        label = { Text(stringResource(R.string.settings_enter_pin)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.testTag("settings_new_pin_input")
                    )
                    OutlinedTextField(
                        value = confirmPinInput,
                        onValueChange = {
                            confirmPinInput = BanglaFormatters.toAsciiDigits(it).filter { ch -> ch.isDigit() }.take(4)
                            errorRes = null
                        },
                        label = { Text(stringResource(R.string.settings_set_pin_confirm)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.testTag("settings_confirm_pin_input")
                    )
                }

                if (errorRes != null) {
                    Text(
                        text = stringResource(errorRes!!),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (isVerifying) {
                        if (currentPinInput.length == 4 && onVerifyCurrentPin(currentPinInput)) {
                            if (mode == PinDialogMode.VERIFY_TO_DISABLE) {
                                onDisablePinConfirmed()
                                onDismiss()
                            } else {
                                mode = PinDialogMode.SET_NEW
                                currentPinInput = ""
                                newPinInput = ""
                                confirmPinInput = ""
                                errorRes = null
                            }
                        } else {
                            currentPinInput = ""
                            errorRes = R.string.settings_pin_wrong
                        }
                    } else {
                        when {
                            newPinInput.length != 4 -> errorRes = R.string.settings_enter_pin
                            newPinInput != confirmPinInput -> errorRes = R.string.settings_pin_mismatch
                            else -> {
                                onSaveNewPin(newPinInput)
                                onDismiss()
                            }
                        }
                    }
                },
                enabled = if (isVerifying) currentPinInput.length == 4 else (newPinInput.length == 4 && confirmPinInput.length == 4),
                modifier = Modifier.testTag("settings_pin_dialog_confirm")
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
fun SettingsRestoreConfirmDialog(
    onDismiss: () -> Unit,
    onConfirmRestore: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_restore_confirm_title)) },
        text = { Text(stringResource(R.string.settings_restore_confirm_msg)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onConfirmRestore()
                },
                modifier = Modifier.testTag("settings_restore_confirm_button")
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
