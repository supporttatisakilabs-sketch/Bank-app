package com.example.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BankTrackerApp
import com.example.MainActivity
import com.example.R
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

class ReminderNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? BankTrackerApp ?: return Result.success()
        val settings = app.preferences.settingsFlow.first()
        if (!settings.notificationsEnabled) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val isBangla = settings.language.tag == "bn"
        val localizedContext = createLocalizedContext(applicationContext, settings.language.tag)
        createNotificationChannel(localizedContext)

        val accounts = app.database.dao().getActiveAccountsOnce()
        val transactions = app.database.dao().getActiveTransactionsOnce()
        val summary = FinancialCalculator.buildPortfolioSummary(accounts, transactions)

        val notificationManager = NotificationManagerCompat.from(localizedContext)
        val launchIntent = Intent(localizedContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            localizedContext,
            1001,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nowMillis = System.currentTimeMillis()
        var notifId = 2001
        for (dps in summary.upcomingDps7Days) {
            if (!dps.isPaidThisMonth && !settings.isReminderSnoozed(dps.account.id, nowMillis)) {
                val isOverdue = dps.daysUntilDue < 0
                val title = localizedContext.getString(R.string.notif_dps_title)
                val body = if (isOverdue) {
                    localizedContext.getString(
                        R.string.home_alert_dps_overdue,
                        dps.account.bankName,
                        dps.account.nickname,
                        BanglaFormatters.formatTaka(dps.account.monthlyInstallment, isBangla),
                        BanglaFormatters.formatInt(dps.account.installmentDay, isBangla)
                    )
                } else {
                    localizedContext.getString(
                        R.string.notif_dps_body,
                        dps.account.bankName,
                        dps.account.nickname,
                        BanglaFormatters.formatTaka(dps.account.monthlyInstallment, isBangla),
                        BanglaFormatters.formatInt(dps.daysUntilDue, isBangla)
                    )
                }
                val notif = NotificationCompat.Builder(localizedContext, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notification_bank)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(if (isOverdue) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .build()
                safeNotify(notificationManager, notifId++, notif)
            }
        }

        for (fdr in summary.upcomingFdr30Days) {
            if ((fdr.daysUntilMaturity == 30 || fdr.daysUntilMaturity == 15 || fdr.daysUntilMaturity <= 7) &&
                !settings.isReminderSnoozed(fdr.account.id, nowMillis)
            ) {
                val isMatured = fdr.daysUntilMaturity <= 0
                val title = localizedContext.getString(R.string.notif_fdr_title)
                val body = if (isMatured) {
                    localizedContext.getString(
                        R.string.home_alert_fdr_matured,
                        "${fdr.account.bankName} (${fdr.account.nickname})",
                        BanglaFormatters.formatDate(fdr.account.maturityDateMillis, isBangla)
                    )
                } else {
                    localizedContext.getString(
                        R.string.notif_fdr_body,
                        fdr.account.bankName,
                        fdr.account.nickname,
                        BanglaFormatters.formatInt(fdr.daysUntilMaturity, isBangla)
                    )
                }
                val notif = NotificationCompat.Builder(localizedContext, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notification_bank)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .build()
                safeNotify(notificationManager, notifId++, notif)
            }
        }

        return Result.success()
    }

    private fun safeNotify(
        manager: NotificationManagerCompat,
        id: Int,
        notification: android.app.Notification
    ) {
        if (!manager.areNotificationsEnabled()) return
        try {
            manager.notify(id, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently at runtime.
        }
    }

    private fun createLocalizedContext(base: Context, langTag: String): Context {
        val locale = Locale.forLanguageTag(langTag)
        val config = Configuration(base.resources.configuration).apply {
            setLocale(locale)
        }
        return base.createConfigurationContext(config)
    }

    private fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_desc)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "bank_tracker_reminders"
        private const val UNIQUE_REMINDER_WORK = "bank_tracker_daily_9am_reminders"

        fun scheduleDailyMorning(context: Context, hourOfDay: Int = 9) {
            val safeHour = hourOfDay.coerceIn(0, 23)
            val now = Calendar.getInstance()
            val nextReminder = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, safeHour)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= now.timeInMillis) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            val initialDelayMillis = (nextReminder.timeInMillis - now.timeInMillis).coerceAtLeast(0L)

            val request = PeriodicWorkRequestBuilder<ReminderNotificationWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_REMINDER_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(UNIQUE_REMINDER_WORK)
        }
    }
}
