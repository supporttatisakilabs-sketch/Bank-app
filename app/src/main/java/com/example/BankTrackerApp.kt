package com.example

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.example.data.local.BankTrackerDatabase
import com.example.data.preferences.AppPreferences
import com.example.data.remote.BankSyncEngine
import com.example.data.repository.BankRepository
import com.example.worker.ReminderNotificationWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BankTrackerApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: BankTrackerDatabase by lazy { BankTrackerDatabase.getInstance(this) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }
    val syncEngine: BankSyncEngine by lazy {
        BankSyncEngine(
            context = this,
            dao = database.dao(),
            preferences = preferences
        )
    }
    val repository: BankRepository by lazy {
        BankRepository(
            context = this,
            dao = database.dao(),
            preferences = preferences,
            syncEngine = syncEngine
        )
    }

    override fun onCreate() {
        super.onCreate()
        syncEngine.startMonitoring()
        appScope.launch {
            repository.purgeDemoDataOnStartup()
            val settings = preferences.settingsFlow.first()
            com.example.data.directory.BangladeshBankCatalog.updateCustomBranches(settings.customBranches)
            val currentLocales = AppCompatDelegate.getApplicationLocales()
            if (currentLocales.isEmpty) {
                withContext(Dispatchers.Main) {
                    AppCompatDelegate.setApplicationLocales(
                        LocaleListCompat.forLanguageTags(settings.language.tag)
                    )
                }
            } else {
                val activeTag = currentLocales[0]?.language
                val matchedLang = com.example.data.local.AppLanguage.entries.firstOrNull { it.tag == activeTag }
                if (matchedLang != null && matchedLang != settings.language) {
                    preferences.setLanguage(matchedLang)
                }
            }
            if (settings.notificationsEnabled) {
                ReminderNotificationWorker.scheduleDailyMorning(
                    context = this@BankTrackerApp,
                    hourOfDay = settings.reminderHourOfDay
                )
            }
        }
    }
}
