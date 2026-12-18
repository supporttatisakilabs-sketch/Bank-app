package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.AppLanguage
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bank_tracker_prefs")

data class UserSettingsState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.BN,
    val notificationsEnabled: Boolean = true,
    val pinHash: String = "",
    val pinSalt: String = "",
    val biometricEnabled: Boolean = false,
    val demoPurged: Boolean = false,
    val lastSyncMillis: Long = 0L,
    val savingsGoalTarget: Double = 0.0,
    val snoozedReminders: Map<String, Long> = emptyMap(),
    val hideBalances: Boolean = false,
    val screenshotBlocked: Boolean = false,
    val autoLockTimeoutMinutes: Int = 0,
    val defaultSourceTaxRate: Double = 10.0,
    val reminderHourOfDay: Int = 9,
    val lastBackupMillis: Long = 0L,
    val customBranches: List<com.example.data.directory.CustomBranchRecord> = emptyList(),
    val selectedMemberProfile: com.example.data.local.AccountHolder? = null,
    val hasEtinCertificate: Boolean = true
) {
    val isPinLockEnabled: Boolean get() = pinHash.isNotBlank() && pinSalt.isNotBlank()

    fun isReminderSnoozed(accountId: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val until = snoozedReminders[accountId] ?: return false
        return until > nowMillis
    }

    fun activeSnoozedReminders(nowMillis: Long = System.currentTimeMillis()): Map<String, Long> {
        return snoozedReminders.filterValues { it > nowMillis }
    }
}

class AppPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("app_language")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val DEMO_PURGED = booleanPreferencesKey("demo_purged")
        val LAST_SYNC_MILLIS = longPreferencesKey("last_sync_millis")
        val SAVINGS_GOAL_TARGET = doublePreferencesKey("savings_goal_target")
        val SNOOZED_REMINDERS_JSON = stringPreferencesKey("snoozed_reminders_json")
        val HIDE_BALANCES = booleanPreferencesKey("hide_balances")
        val SCREENSHOT_BLOCKED = booleanPreferencesKey("screenshot_blocked")
        val AUTO_LOCK_TIMEOUT_MINUTES = intPreferencesKey("auto_lock_timeout_minutes")
        val DEFAULT_SOURCE_TAX_RATE = doublePreferencesKey("default_source_tax_rate")
        val REMINDER_HOUR_OF_DAY = intPreferencesKey("reminder_hour_of_day")
        val LAST_BACKUP_MILLIS = longPreferencesKey("last_backup_millis")
        val CUSTOM_BRANCHES_JSON = stringPreferencesKey("custom_branches_json")
        val SELECTED_MEMBER_PROFILE = stringPreferencesKey("selected_member_profile")
        val HAS_ETIN_CERTIFICATE = booleanPreferencesKey("has_etin_certificate")
    }

    private val json = Json { ignoreUnknownKeys = true }

    val settingsFlow: Flow<UserSettingsState> = context.dataStore.data.map { prefs ->
        val rawSnooze = prefs[Keys.SNOOZED_REMINDERS_JSON].orEmpty()
        val snoozedMap = if (rawSnooze.isBlank()) {
            emptyMap()
        } else {
            runCatching { json.decodeFromString<Map<String, Long>>(rawSnooze) }.getOrDefault(emptyMap())
        }
        val rawCustomBranches = prefs[Keys.CUSTOM_BRANCHES_JSON].orEmpty()
        val customBranchList = if (rawCustomBranches.isBlank()) {
            emptyList()
        } else {
            runCatching {
                json.decodeFromString<List<com.example.data.directory.CustomBranchRecord>>(rawCustomBranches)
            }.getOrDefault(emptyList())
        }
        val rawTax = prefs[Keys.DEFAULT_SOURCE_TAX_RATE] ?: 10.0
        val normalizedTax = if (rawTax in 0.0..100.0) rawTax else 10.0
        val rawTimeout = prefs[Keys.AUTO_LOCK_TIMEOUT_MINUTES] ?: 0
        val normalizedTimeout = if (rawTimeout in listOf(0, 1, 5)) rawTimeout else 0
        val rawReminderHour = prefs[Keys.REMINDER_HOUR_OF_DAY] ?: 9
        val normalizedHour = rawReminderHour.coerceIn(0, 23)

        UserSettingsState(
            themeMode = ThemeMode.entries.firstOrNull {
                it.name == prefs[Keys.THEME_MODE]
            } ?: ThemeMode.SYSTEM,
            language = AppLanguage.entries.firstOrNull {
                it.name == prefs[Keys.LANGUAGE]
            } ?: AppLanguage.BN,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            pinSalt = prefs[Keys.PIN_SALT] ?: "",
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            demoPurged = prefs[Keys.DEMO_PURGED] ?: false,
            lastSyncMillis = prefs[Keys.LAST_SYNC_MILLIS] ?: 0L,
            savingsGoalTarget = (prefs[Keys.SAVINGS_GOAL_TARGET] ?: 0.0).coerceAtLeast(0.0),
            snoozedReminders = snoozedMap,
            hideBalances = prefs[Keys.HIDE_BALANCES] ?: false,
            screenshotBlocked = prefs[Keys.SCREENSHOT_BLOCKED] ?: false,
            autoLockTimeoutMinutes = normalizedTimeout,
            defaultSourceTaxRate = normalizedTax,
            reminderHourOfDay = normalizedHour,
            lastBackupMillis = prefs[Keys.LAST_BACKUP_MILLIS] ?: 0L,
            customBranches = customBranchList,
            selectedMemberProfile = prefs[Keys.SELECTED_MEMBER_PROFILE]?.let { raw ->
                com.example.data.local.AccountHolder.entries.firstOrNull { it.name == raw }
            },
            hasEtinCertificate = prefs[Keys.HAS_ETIN_CERTIFICATE] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setPin(hash: String, salt: String) {
        context.dataStore.edit {
            it[Keys.PIN_HASH] = hash
            it[Keys.PIN_SALT] = salt
        }
    }

    suspend fun clearPin() {
        context.dataStore.edit {
            it[Keys.PIN_HASH] = ""
            it[Keys.PIN_SALT] = ""
            it[Keys.BIOMETRIC_ENABLED] = false
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun markDemoPurged() {
        context.dataStore.edit { it[Keys.DEMO_PURGED] = true }
    }

    suspend fun updateLastSyncMillis(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC_MILLIS] = millis }
    }

    suspend fun setSavingsGoalTarget(targetAmount: Double) {
        context.dataStore.edit { it[Keys.SAVINGS_GOAL_TARGET] = targetAmount.coerceAtLeast(0.0) }
    }

    suspend fun setHideBalances(hide: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_BALANCES] = hide }
    }

    suspend fun setScreenshotBlocked(blocked: Boolean) {
        context.dataStore.edit { it[Keys.SCREENSHOT_BLOCKED] = blocked }
    }

    suspend fun setAutoLockTimeoutMinutes(minutes: Int) {
        val safe = if (minutes in listOf(0, 1, 5)) minutes else 0
        context.dataStore.edit { it[Keys.AUTO_LOCK_TIMEOUT_MINUTES] = safe }
    }

    suspend fun setDefaultSourceTaxRate(ratePercent: Double) {
        val safe = ratePercent.coerceIn(0.0, 100.0)
        context.dataStore.edit { it[Keys.DEFAULT_SOURCE_TAX_RATE] = safe }
    }

    suspend fun setReminderHourOfDay(hour: Int) {
        val safe = hour.coerceIn(0, 23)
        context.dataStore.edit { it[Keys.REMINDER_HOUR_OF_DAY] = safe }
    }

    suspend fun updateLastBackupMillis(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_BACKUP_MILLIS] = millis }
    }

    suspend fun saveCustomBranch(record: com.example.data.directory.CustomBranchRecord) {
        context.dataStore.edit { prefs ->
            val current = decodeCustomBranches(prefs[Keys.CUSTOM_BRANCHES_JSON]).toMutableList()
            val normBank = record.bankName.trim().lowercase()
            val normName = record.nameEn.trim().lowercase()
            val existingIdx = current.indexOfFirst {
                it.id == record.id ||
                    (it.bankName.trim().lowercase() == normBank &&
                        it.nameEn.trim().lowercase() == normName &&
                        it.kind == record.kind)
            }
            if (existingIdx >= 0) {
                current[existingIdx] = record
            } else {
                current.add(0, record)
            }
            prefs[Keys.CUSTOM_BRANCHES_JSON] = json.encodeToString(current)
        }
    }

    suspend fun deleteCustomBranch(recordId: String) {
        context.dataStore.edit { prefs ->
            val current = decodeCustomBranches(prefs[Keys.CUSTOM_BRANCHES_JSON])
                .filterNot { it.id == recordId }
            prefs[Keys.CUSTOM_BRANCHES_JSON] = json.encodeToString(current)
        }
    }

    suspend fun mergeRestoredCustomBranches(records: List<com.example.data.directory.CustomBranchRecord>) {
        if (records.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = decodeCustomBranches(prefs[Keys.CUSTOM_BRANCHES_JSON]).toMutableList()
            for (rec in records) {
                val dupIdx = current.indexOfFirst {
                    it.id == rec.id ||
                        (it.bankName.equals(rec.bankName, ignoreCase = true) &&
                            it.nameEn.equals(rec.nameEn, ignoreCase = true) &&
                            it.kind == rec.kind)
                }
                if (dupIdx >= 0) {
                    current[dupIdx] = rec
                } else {
                    current.add(rec)
                }
            }
            prefs[Keys.CUSTOM_BRANCHES_JSON] = json.encodeToString(current)
        }
    }

    private fun decodeCustomBranches(raw: String?): List<com.example.data.directory.CustomBranchRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<com.example.data.directory.CustomBranchRecord>>(raw)
        }.getOrDefault(emptyList())
    }

    suspend fun snoozeReminder(accountId: String, snoozedUntilMillis: Long) {
        val now = System.currentTimeMillis()
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SNOOZED_REMINDERS_JSON]
                ?.takeIf { it.isNotBlank() }
                ?.let { raw -> runCatching { json.decodeFromString<Map<String, Long>>(raw) }.getOrNull() }
                .orEmpty()
                .filterValues { it > now }
                .toMutableMap()
            current[accountId] = snoozedUntilMillis
            prefs[Keys.SNOOZED_REMINDERS_JSON] = json.encodeToString(current)
        }
    }

    suspend fun clearReminderSnooze(accountId: String) {
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.SNOOZED_REMINDERS_JSON] ?: return@edit
            val current = runCatching { json.decodeFromString<Map<String, Long>>(raw) }
                .getOrNull()
                ?.toMutableMap()
                ?: return@edit
            if (current.remove(accountId) != null) {
                prefs[Keys.SNOOZED_REMINDERS_JSON] = json.encodeToString(current)
            }
        }
    }

    suspend fun clearAllReminderSnoozes() {
        context.dataStore.edit { prefs ->
            prefs[Keys.SNOOZED_REMINDERS_JSON] = "{}"
        }
    }

    suspend fun setSelectedMemberProfile(holder: com.example.data.local.AccountHolder?) {
        context.dataStore.edit { prefs ->
            if (holder == null) {
                prefs.remove(Keys.SELECTED_MEMBER_PROFILE)
            } else {
                prefs[Keys.SELECTED_MEMBER_PROFILE] = holder.name
            }
        }
    }

    suspend fun setHasEtinCertificate(hasEtin: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_ETIN_CERTIFICATE] = hasEtin
        }
    }
}
