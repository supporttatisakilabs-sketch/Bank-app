package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.AppLanguage
import com.example.data.local.SyncConflictEntity
import com.example.data.remote.GoogleAuthHelper
import com.example.ui.components.SyncStatusPill
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.BankTrackerUiState
import com.example.util.BanglaFormatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: BankTrackerUiState,
    isBangla: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onSetPin: (String) -> Unit,
    onDisablePin: () -> Unit,
    onBiometricChange: (Boolean) -> Unit,
    onBeforeSignOut: () -> Unit,
    onResolveConflictKeepLocal: (SyncConflictEntity) -> Unit,
    onResolveConflictKeepCloud: (SyncConflictEntity) -> Unit,
    onExportCsv: (Uri, (Result<Unit>) -> Unit) -> Unit,
    onExportJson: (Uri, (Result<Unit>) -> Unit) -> Unit,
    onImportJson: (Uri, (Result<Pair<Int, Int>>) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSigningIn by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }

    val notifPermMsg = stringResource(R.string.settings_notif_permission_needed)
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) onNotificationsChange(true)
            else {
                onNotificationsChange(false)
                onShowMessage(notifPermMsg)
            }
        }
    )

    val backupSuccessMsg = stringResource(R.string.settings_backup_success)
    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
        onResult = { uri ->
            if (uri != null) {
                onExportCsv(uri) { res ->
                    res.onSuccess { onShowMessage(backupSuccessMsg) }
                        .onFailure { e ->
                            onShowMessage(context.getString(R.string.settings_backup_error, e.localizedMessage ?: ""))
                        }
                }
            }
        }
    )

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            if (uri != null) {
                onExportJson(uri) { res ->
                    res.onSuccess { onShowMessage(backupSuccessMsg) }
                        .onFailure { e ->
                            onShowMessage(context.getString(R.string.settings_backup_error, e.localizedMessage ?: ""))
                        }
                }
            }
        }
    )

    val jsonImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                onImportJson(uri) { res ->
                    res.onSuccess { (accCount, txCount) ->
                        onShowMessage(
                            context.getString(
                                R.string.settings_restore_success,
                                BanglaFormatters.formatInt(accCount, isBangla),
                                BanglaFormatters.formatInt(txCount, isBangla)
                            )
                        )
                    }.onFailure { e ->
                        onShowMessage(context.getString(R.string.settings_backup_error, e.localizedMessage ?: ""))
                    }
                }
            }
        }
    )

    val canUseBiometrics = remember(context) {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // Language Switcher
        item {
            SettingsCard(
                icon = Icons.Default.Language,
                title = stringResource(R.string.settings_language_title)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = uiState.settings.language == AppLanguage.BN,
                        onClick = { onLanguageChange(AppLanguage.BN) },
                        label = { Text(stringResource(R.string.settings_lang_bn)) },
                        modifier = Modifier.testTag("settings_lang_bn")
                    )
                    FilterChip(
                        selected = uiState.settings.language == AppLanguage.EN,
                        onClick = { onLanguageChange(AppLanguage.EN) },
                        label = { Text(stringResource(R.string.settings_lang_en)) },
                        modifier = Modifier.testTag("settings_lang_en")
                    )
                }
            }
        }

        // Theme Switcher
        item {
            SettingsCard(
                icon = Icons.Default.Palette,
                title = stringResource(R.string.settings_theme_title)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = uiState.settings.themeMode == ThemeMode.LIGHT,
                        onClick = { onThemeModeChange(ThemeMode.LIGHT) },
                        label = { Text(stringResource(R.string.settings_theme_light)) }
                    )
                    FilterChip(
                        selected = uiState.settings.themeMode == ThemeMode.DARK,
                        onClick = { onThemeModeChange(ThemeMode.DARK) },
                        label = { Text(stringResource(R.string.settings_theme_dark)) }
                    )
                    FilterChip(
                        selected = uiState.settings.themeMode == ThemeMode.SYSTEM,
                        onClick = { onThemeModeChange(ThemeMode.SYSTEM) },
                        label = { Text(stringResource(R.string.settings_theme_system)) }
                    )
                }
            }
        }

        // Zero-Tap Google Cloud Sync
        item {
            SettingsCard(
                icon = Icons.Default.Cloud,
                title = stringResource(R.string.settings_cloud_title)
            ) {
                SyncStatusPill(state = uiState.syncIndicator, isBangla = isBangla)
                Text(
                    text = stringResource(R.string.settings_cloud_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!uiState.isSignedIn) {
                    Button(
                        onClick = {
                            isSigningIn = true
                            GoogleAuthHelper.signInWithGoogle(
                                context = context,
                                scope = scope,
                                onAuthSuccess = { isSigningIn = false },
                                onAuthError = { msg ->
                                    isSigningIn = false
                                    onShowMessage(msg)
                                },
                                onAuthCancelled = { isSigningIn = false }
                            )
                        },
                        enabled = !isSigningIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("google_sign_in_button")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(stringResource(R.string.settings_sign_in_google))
                        }
                    }
                } else {
                    Text(
                        text = stringResource(
                            R.string.settings_signed_in_as,
                            uiState.currentUserEmail ?: ""
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    OutlinedButton(
                        onClick = {
                            GoogleAuthHelper.signOut(
                                context = context,
                                scope = scope,
                                beforeSignOut = onBeforeSignOut
                            )
                        },
                        modifier = Modifier.testTag("google_sign_out_button")
                    ) {
                        Text(stringResource(R.string.settings_sign_out))
                    }
                }
            }
        }

        // Multi-Device Conflict Resolution Dashboard (This Device vs Cloud)
        item {
            Text(
                text = stringResource(R.string.settings_conflicts_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
        if (uiState.conflicts.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.settings_conflicts_empty),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(uiState.conflicts, key = { it.entityId }) { conflict ->
                ConflictResolutionCard(
                    conflict = conflict,
                    isBangla = isBangla,
                    onKeepDevice = { onResolveConflictKeepLocal(conflict) },
                    onKeepCloud = { onResolveConflictKeepCloud(conflict) }
                )
            }
        }

        // Morning Reminder Notifications (9:00 AM)
        item {
            SettingsCard(
                icon = Icons.Default.Notifications,
                title = stringResource(R.string.settings_notifications_title)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_notifications_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = uiState.settings.notificationsEnabled,
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onNotificationsChange(true)
                                }
                            } else {
                                onNotificationsChange(enable)
                            }
                        }
                    )
                }
            }
        }

        // Backup & Restore (UTF-8 BOM CSV + SAF JSON Export/Import)
        item {
            SettingsCard(
                icon = Icons.Default.Download,
                title = stringResource(R.string.settings_backup_title)
            ) {
                OutlinedButton(
                    onClick = { csvLauncher.launch("bank_tracker_export.csv") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_export_csv_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_export_csv))
                }
                OutlinedButton(
                    onClick = { jsonExportLauncher.launch("bank_tracker_backup.json") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_export_json_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_export_json))
                }
                Button(
                    onClick = { jsonImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_import_json_button")
                ) {
                    Icon(Icons.Default.Upload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_import_json))
                }
            }
        }

        // Security Lock (4-Digit Salted SHA-256 PIN + BiometricPrompt)
        item {
            SettingsCard(
                icon = Icons.Default.Lock,
                title = stringResource(R.string.settings_security_title)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.settings_pin_toggle), style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = uiState.settings.isPinLockEnabled,
                        onCheckedChange = { enable ->
                            if (enable) {
                                pinInput = ""
                                showPinDialog = true
                            } else {
                                onDisablePin()
                            }
                        }
                    )
                }
                if (uiState.settings.isPinLockEnabled && canUseBiometrics) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.settings_biometric_toggle),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = uiState.settings.biometricEnabled,
                            onCheckedChange = onBiometricChange
                        )
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(stringResource(R.string.settings_set_pin_title)) },
            text = {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = {
                        pinInput = BanglaFormatters.toAsciiDigits(it).filter { ch -> ch.isDigit() }.take(4)
                    },
                    label = { Text(stringResource(R.string.settings_enter_pin)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (pinInput.length == 4) {
                            onSetPin(pinInput)
                            showPinDialog = false
                        }
                    },
                    enabled = pinInput.length == 4
                ) {
                    Text(stringResource(R.string.detail_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text(stringResource(R.string.detail_cancel))
                }
            }
        )
    }
}

@Composable
private fun ConflictResolutionCard(
    conflict: SyncConflictEntity,
    isBangla: Boolean,
    onKeepDevice: () -> Unit,
    onKeepCloud: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = conflict.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.settings_conflict_device),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(conflict.localSummary, style = MaterialTheme.typography.bodySmall)
                        Text(
                            BanglaFormatters.formatDate(conflict.localUpdatedAt, isBangla),
                            style = MaterialTheme.typography.labelSmall
                        )
                        Button(onClick = onKeepDevice, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.settings_conflict_keep_device))
                        }
                    }
                }
                Surface(
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.settings_conflict_cloud),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(conflict.cloudSummary, style = MaterialTheme.typography.bodySmall)
                        Text(
                            BanglaFormatters.formatDate(conflict.cloudUpdatedAt, isBangla),
                            style = MaterialTheme.typography.labelSmall
                        )
                        OutlinedButton(onClick = onKeepCloud, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.settings_conflict_keep_cloud))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            content()
        }
    }
}
