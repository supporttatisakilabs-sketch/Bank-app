package com.example.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.data.local.BankTrackerDatabase
import com.example.data.preferences.AppPreferences
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator
import kotlinx.coroutines.flow.first
import java.util.Locale

class BankTrackerWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = BankTrackerDatabase.getInstance(context)
        val prefs = AppPreferences(context)
        val settings = prefs.settingsFlow.first()
        val isBangla = settings.language.tag == "bn"
        val localizedContext = createLocalizedContext(context, settings.language.tag)

        val accounts = db.dao().getActiveAccountsOnce()
        val transactions = db.dao().getActiveTransactionsOnce()
        val summary = FinancialCalculator.buildPortfolioSummary(accounts, transactions)

        val totalSavingsText = BanglaFormatters.formatTaka(summary.totalSavings, isBangla)
        val titleText = localizedContext.getString(R.string.widget_title)
        val savingsLabel = localizedContext.getString(R.string.home_total_savings)

        val nowMillis = System.currentTimeMillis()
        val nextDps = summary.upcomingDps7Days.firstOrNull {
            !it.isPaidThisMonth && !settings.isReminderSnoozed(it.account.id, nowMillis)
        }
        val nextFdr = summary.upcomingFdr30Days.firstOrNull {
            !settings.isReminderSnoozed(it.account.id, nowMillis)
        }
        val milestoneText = when {
            nextDps != null -> localizedContext.getString(
                R.string.widget_next_milestone,
                "${nextDps.account.bankName} (${BanglaFormatters.formatShortDate(nextDps.dueDateMillis, isBangla)})"
            )
            nextFdr != null -> localizedContext.getString(
                R.string.widget_next_milestone,
                "${nextFdr.account.bankName} (${BanglaFormatters.formatShortDate(nextFdr.account.maturityDateMillis, isBangla)})"
            )
            else -> localizedContext.getString(R.string.widget_no_milestone)
        }

        provideContent {
            GlanceTheme {
                WidgetContent(
                    title = titleText,
                    savingsLabel = savingsLabel,
                    totalSavings = totalSavingsText,
                    milestoneText = milestoneText
                )
            }
        }
    }

    @Composable
    private fun WidgetContent(
        title: String,
        savingsLabel: String,
        totalSavings: String,
        milestoneText: String
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(Color(0xFF0B6E4F)))
                .cornerRadius(20.dp)
                .padding(16.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFD4AF37)),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Spacer(modifier = GlanceModifier.height(6.dp))
            Text(
                text = savingsLabel,
                style = TextStyle(
                    color = ColorProvider(Color(0xFFD6F5E8)),
                    fontSize = 12.sp
                )
            )
            Text(
                text = totalSavings,
                style = TextStyle(
                    color = ColorProvider(Color.White),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(modifier = GlanceModifier.height(8.dp))
            Text(
                text = milestoneText,
                style = TextStyle(
                    color = ColorProvider(Color(0xFFFFF1C7)),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            )
        }
    }

    private fun createLocalizedContext(base: Context, langTag: String): Context {
        val config = Configuration(base.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(langTag))
        }
        return base.createConfigurationContext(config)
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            runCatching { BankTrackerWidget().updateAll(context.applicationContext) }
        }
    }
}

class BankTrackerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BankTrackerWidget()
}
