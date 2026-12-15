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
        // Default to Bangla on first launch if no locale is set yet
        if (AppCompatDelegate.getApplicationLocales().isEmpty) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("bn"))
        }
        syncEngine.startMonitoring()
        appScope.launch {
            repository.ensureSampleDataSeeded()
            val settings = preferences.settingsFlow.first()
            if (settings.notificationsEnabled) {
                ReminderNotificationWorker.scheduleDailyMorning(this@BankTrackerApp)
            }
        }
    }
}
