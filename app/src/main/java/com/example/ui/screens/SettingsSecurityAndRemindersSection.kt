package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.preferences.UserSettingsState
import com.example.util.BanglaFormatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSecurityPrivacySection(
    settings: UserSettingsState,
    canUseBiometrics: Boolean,
    onHideBalancesChange: (Boolean) -> Unit,
    onScreenshotBlockedChange: (Boolean) -> Unit,
    onPinToggleClick: (Boolean) -> Unit,
    onChangePinClick: () -> Unit,
    onBiometricChange: (Boolean) -> Unit,
    onAutoLockTimeoutChange: (Int) -> Unit,
    onLockNowClick: () -> Unit
) {
    SettingsGroupCard {
        // 1. Balance Hide / Privacy Mode
        SettingsSwitchRow(
            title = stringResource(R.string.settings_hide_balances_title),
            subtitle = stringResource(R.string.settings_hide_balances_desc),
            checked = settings.hideBalances,
            onCheckedChange = onHideBalancesChange,
            testTag = "settings_hide_balances_switch"
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

        // 2. Screenshot & Recents Block (FLAG_SECURE)
        SettingsSwitchRow(
            title = stringResource(R.string.settings_screenshot_block_title),
            subtitle = stringResource(R.string.settings_screenshot_block_desc),
            checked = settings.screenshotBlocked,
            onCheckedChange = onScreenshotBlockedChange,
            testTag = "settings_screenshot_block_switch"
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

        // 3. 4-Digit PIN Lock (Verified Current PIN before Disable/Change)
        SettingsSwitchRow(
            title = stringResource(R.string.settings_pin_toggle),
            subtitle = null,
            checked = settings.isPinLockEnabled,
            onCheckedChange = onPinToggleClick,
            testTag = "settings_pin_lock_switch"
        )

        if (settings.isPinLockEnabled) {
            if (canUseBiometrics) {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_biometric_toggle),
                    subtitle = null,
                    checked = settings.biometricEnabled,
                    onCheckedChange = onBiometricChange,
                    testTag = "settings_biometric_switch"
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.settings_autolock_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        0 to R.string.settings_autolock_immediate,
                        1 to R.string.settings_autolock_1m,
                        5 to R.string.settings_autolock_5m
                    ).forEach { (mins, labelRes) ->
                        FilterChip(
                            selected = settings.autoLockTimeoutMinutes == mins,
                            onClick = { onAutoLockTimeoutChange(mins) },
                            label = { Text(stringResource(labelRes), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("settings_autolock_$mins")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onChangePinClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_change_pin_button")
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_change_pin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onLockNowClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_lock_now_button")
                ) {
                    Icon(Icons.Default.PhonelinkLock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.settings_lock_now), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsBankingRemindersSection(
    settings: UserSettingsState,
    accounts: List<AccountEntity>,
    isBangla: Boolean,
    onDefaultTaxRateChange: (Double) -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    onReminderHourChange: (Int) -> Unit,
    onClearSnooze: (String) -> Unit,
    onClearAllSnoozes: () -> Unit
) {
    val activeSnoozes = settings.activeSnoozedReminders()

    SettingsGroupCard {
        // 1. Default Source Tax Rate (TIN 10% vs Non-TIN 15%)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.settings_default_tax_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.settings_default_tax_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = settings.defaultSourceTaxRate <= 10.5,
                    onClick = { onDefaultTaxRateChange(10.0) },
                    label = { Text(stringResource(R.string.settings_tax_tin_10), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("settings_tax_tin_10")
                )
                FilterChip(
                    selected = settings.defaultSourceTaxRate > 10.5,
                    onClick = { onDefaultTaxRateChange(15.0) },
                    label = { Text(stringResource(R.string.settings_tax_nontin_15), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("settings_tax_nontin_15")
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

        // 2. Daily Reminder Switch + Configurable Reminder Hour
        SettingsSwitchRow(
            title = stringResource(R.string.settings_notifications_title),
            subtitle = stringResource(R.string.settings_notifications_desc),
            checked = settings.notificationsEnabled,
            onCheckedChange = onNotificationsToggle,
            testTag = "settings_notifications_switch"
        )

        if (settings.notificationsEnabled) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.settings_reminder_time_title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        8 to R.string.settings_reminder_8am,
                        9 to R.string.settings_reminder_9am,
                        10 to R.string.settings_reminder_10am,
                        20 to R.string.settings_reminder_8pm
                    ).forEach { (hour, labelRes) ->
                        FilterChip(
                            selected = settings.reminderHourOfDay == hour,
                            onClick = { onReminderHourChange(hour) },
                            label = { Text(stringResource(labelRes), style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("settings_reminder_hour_$hour")
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)

        // 3. Snoozed Reminders Manager
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Snooze,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = stringResource(R.string.settings_snooze_manager_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
            if (activeSnoozes.isNotEmpty()) {
                TextButton(
                    onClick = onClearAllSnoozes,
                    modifier = Modifier.testTag("settings_snooze_clear_all")
                ) {
                    Text(stringResource(R.string.settings_snooze_clear_all), style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        if (activeSnoozes.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.NotificationsOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = stringResource(R.string.settings_snooze_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val accountById = accounts.associateBy { it.id }
            activeSnoozes.entries.forEach { (accId, untilMillis) ->
                val acc = accountById[accId]
                val title = if (acc != null) "${acc.bankName} — ${acc.nickname}" else accId
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    R.string.settings_snooze_until,
                                    BanglaFormatters.formatDate(untilMillis, isBangla)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = { onClearSnooze(accId) },
                            modifier = Modifier.testTag("settings_resume_snooze_$accId")
                        ) {
                            Text(stringResource(R.string.settings_snooze_resume), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
