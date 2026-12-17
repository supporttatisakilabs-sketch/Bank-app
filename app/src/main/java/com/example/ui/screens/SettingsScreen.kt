package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.AppLanguage
import com.example.data.local.SyncConflictEntity
import com.example.data.remote.GoogleAuthHelper
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.BankTrackerUiState
import com.example.util.BanglaFormatters

@Composable
fun SettingsScreen(
    uiState: BankTrackerUiState,
    isBangla: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onReminderHourChange: (Int) -> Unit,
    onClearSnooze: (String) -> Unit,
    onClearAllSnoozes: () -> Unit,
    onHideBalancesChange: (Boolean) -> Unit,
    onScreenshotBlockedChange: (Boolean) -> Unit,
    onAutoLockTimeoutChange: (Int) -> Unit,
    onDefaultTaxRateChange: (Double) -> Unit,
    onVerifyCurrentPin: (String) -> Boolean,
    onSetPin: (String) -> Unit,
    onDisablePin: () -> Unit,
    onLockNow: () -> Unit,
    onBiometricChange: (Boolean) -> Unit,
    onManualSync: ((Result<Unit>) -> Unit) -> Unit,
    onBeforeSignOut: () -> Unit,
    onResolveConflictKeepLocal: (SyncConflictEntity) -> Unit,
    onResolveConflictKeepCloud: (SyncConflictEntity) -> Unit,
    onExportCsv: (Uri, (Result<Unit>) -> Unit) -> Unit,
    onExportJson: (Uri, (Result<Unit>) -> Unit) -> Unit,
    onImportJson: (Uri, (Result<Pair<Int, Int>>) -> Unit) -> Unit,
    onSuppressAutoLock: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isSigningIn by remember { mutableStateOf(false) }
    var isManualSyncing by remember { mutableStateOf(false) }
    var pinDialogMode by remember { mutableStateOf<PinDialogMode?>(null) }
    var showRestoreConfirm by remember { mutableStateOf(false) }

    val notifPermMsg = stringResource(R.string.settings_notif_permission_needed)
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                onNotificationsChange(true)
            } else {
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

    val syncSuccessMsg = stringResource(R.string.settings_sync_now_success)
    val pinUpdatedMsg = stringResource(R.string.settings_pin_updated)
    val pinDisabledMsg = stringResource(R.string.settings_pin_disabled)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // Top Emerald & Gold Executive Profile Summary Card
        item {
            SettingsExecutiveHeaderCard(
                uiState = uiState,
                isBangla = isBangla
            )
        }

        // Category 1: Profile, Cloud Sync & Conflicts
        item {
            SettingsSectionHeader(
                icon = Icons.Default.Cloud,
                title = stringResource(R.string.settings_cat_cloud_title),
                subtitle = stringResource(R.string.settings_cat_cloud_sub)
            )
        }
        item {
            SettingsCloudSyncSection(
                uiState = uiState,
                isBangla = isBangla,
                isSigningIn = isSigningIn,
                isManualSyncing = isManualSyncing,
                onSignInClick = {
                    isSigningIn = true
                    onSuppressAutoLock()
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
                onSignOutClick = {
                    GoogleAuthHelper.signOut(
                        context = context,
                        scope = scope,
                        beforeSignOut = onBeforeSignOut
                    )
                },
                onManualSyncClick = {
                    isManualSyncing = true
                    onManualSync { res ->
                        isManualSyncing = false
                        res.onSuccess { onShowMessage(syncSuccessMsg) }
                            .onFailure { e ->
                                onShowMessage(context.getString(R.string.settings_sync_error, e.localizedMessage ?: ""))
                            }
                    }
                }
            )
        }
        if (uiState.conflicts.isNotEmpty()) {
            items(uiState.conflicts, key = { it.entityId }) { conflict ->
                ConflictResolutionCard(
                    conflict = conflict,
                    isBangla = isBangla,
                    onKeepDevice = { onResolveConflictKeepLocal(conflict) },
                    onKeepCloud = { onResolveConflictKeepCloud(conflict) }
                )
            }
        }

        // Category 2: Security & Privacy
        item {
            SettingsSectionHeader(
                icon = Icons.Default.Security,
                title = stringResource(R.string.settings_cat_security_title),
                subtitle = stringResource(R.string.settings_cat_security_sub)
            )
        }
        item {
            SettingsSecurityPrivacySection(
                settings = uiState.settings,
                canUseBiometrics = canUseBiometrics,
                onHideBalancesChange = onHideBalancesChange,
                onScreenshotBlockedChange = onScreenshotBlockedChange,
                onPinToggleClick = { enable ->
                    pinDialogMode = if (enable) PinDialogMode.SET_NEW else PinDialogMode.VERIFY_TO_DISABLE
                },
                onChangePinClick = {
                    pinDialogMode = PinDialogMode.VERIFY_TO_CHANGE
                },
                onBiometricChange = onBiometricChange,
                onAutoLockTimeoutChange = onAutoLockTimeoutChange,
                onLockNowClick = onLockNow
            )
        }

        // Category 3: Banking Defaults & Reminders
        item {
            SettingsSectionHeader(
                icon = Icons.Default.Notifications,
                title = stringResource(R.string.settings_cat_banking_title),
                subtitle = stringResource(R.string.settings_cat_banking_sub)
            )
        }
        item {
            SettingsBankingRemindersSection(
                settings = uiState.settings,
                accounts = uiState.accounts,
                isBangla = isBangla,
                onDefaultTaxRateChange = onDefaultTaxRateChange,
                onNotificationsToggle = { enable ->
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
                },
                onReminderHourChange = onReminderHourChange,
                onClearSnooze = onClearSnooze,
                onClearAllSnoozes = onClearAllSnoozes
            )
        }

        // Category 4: Appearance, Backup & App Info
        item {
            SettingsSectionHeader(
                icon = Icons.Default.Tune,
                title = stringResource(R.string.settings_cat_app_title),
                subtitle = stringResource(R.string.settings_cat_app_sub)
            )
        }
        item {
            SettingsAppearanceBackupInfoSection(
                uiState = uiState,
                isBangla = isBangla,
                onLanguageChange = onLanguageChange,
                onThemeModeChange = onThemeModeChange,
                onExportCsvClick = {
                    onSuppressAutoLock()
                    csvLauncher.launch("bank_tracker_export.csv")
                },
                onExportJsonClick = {
                    onSuppressAutoLock()
                    jsonExportLauncher.launch("bank_tracker_backup.json")
                },
                onImportJsonClick = {
                    showRestoreConfirm = true
                }
            )
        }
    }

    if (pinDialogMode != null) {
        SettingsPinWorkflowDialog(
            initialMode = pinDialogMode!!,
            onDismiss = { pinDialogMode = null },
            onVerifyCurrentPin = onVerifyCurrentPin,
            onSaveNewPin = { pin ->
                onSetPin(pin)
                onShowMessage(pinUpdatedMsg)
            },
            onDisablePinConfirmed = {
                onDisablePin()
                onShowMessage(pinDisabledMsg)
            }
        )
    }

    if (showRestoreConfirm) {
        SettingsRestoreConfirmDialog(
            onDismiss = { showRestoreConfirm = false },
            onConfirmRestore = {
                onSuppressAutoLock()
                jsonImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
        )
    }
}
