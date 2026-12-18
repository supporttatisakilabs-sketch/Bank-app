package com.example.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.data.local.AccountHolder
import com.example.data.local.BankTrackerDatabase
import com.example.data.preferences.AppPreferences
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator
import com.example.util.MonthlyPulseAndPaymentCard
import kotlinx.coroutines.flow.first
import java.util.Locale

private val WidgetRouteParamKey = ActionParameters.Key<String>(MainActivity.EXTRA_WIDGET_ROUTE)

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        BankTrackerWidget.refreshAll(context)
    }
}

class BankTrackerWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val db = BankTrackerDatabase.getInstance(context)
        val prefs = AppPreferences(context)
        val settings = prefs.settingsFlow.first()
        val isBangla = settings.language.tag == "bn"
        val localizedContext = createLocalizedContext(context, settings.language.tag)

        val allAccounts = db.dao().getActiveAccountsOnce()
        val allTransactions = db.dao().getActiveTransactionsOnce()

        val selectedProfile = settings.selectedMemberProfile
        val scopedAccounts = if (selectedProfile != null) {
            allAccounts.filter { it.accountHolder == selectedProfile }
        } else {
            allAccounts
        }
        val scopedIds = scopedAccounts.map { it.id }.toSet()
        val scopedTransactions = if (selectedProfile != null) {
            allTransactions.filter { it.accountId in scopedIds }
        } else {
            allTransactions
        }

        val nowMillis = System.currentTimeMillis()
        val summary = FinancialCalculator.buildPortfolioSummary(scopedAccounts, scopedTransactions, nowMillis)
        val pulse = MonthlyPulseAndPaymentCard.computeMonthlyDepositPulse(
            scopedAccounts,
            scopedTransactions,
            nowMillis
        )

        val totalSavingsText = if (settings.hideBalances) {
            localizedContext.getString(R.string.widget_masked_balance)
        } else {
            BanglaFormatters.formatTaka(summary.totalSavings, isBangla)
        }

        val profileTag = selectedProfile?.let { holder ->
            when (holder) {
                AccountHolder.SELF -> localizedContext.getString(R.string.holder_self)
                AccountHolder.SPOUSE -> localizedContext.getString(R.string.holder_spouse)
                AccountHolder.CHILD -> localizedContext.getString(R.string.holder_child)
                AccountHolder.OTHER -> localizedContext.getString(R.string.holder_other)
            }
        }
        val baseTitle = localizedContext.getString(R.string.widget_title)
        val titleText = if (profileTag != null) "$baseTitle • $profileTag" else baseTitle
        val savingsLabel = localizedContext.getString(R.string.home_total_savings)

        val dpsProgressText = when {
            pulse.activeDpsCount <= 0 -> null
            pulse.unpaidDpsCount == 0 -> localizedContext.getString(
                R.string.widget_all_dps_done,
                BanglaFormatters.formatInt(pulse.activeDpsCount, isBangla)
            )
            else -> localizedContext.getString(
                R.string.widget_dps_progress,
                BanglaFormatters.formatInt(pulse.paidDpsCount, isBangla),
                BanglaFormatters.formatInt(pulse.activeDpsCount, isBangla)
            )
        }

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

        val quickTxLabel = localizedContext.getString(R.string.widget_quick_tx)
        val quickSmsLabel = localizedContext.getString(R.string.widget_quick_sms)
        val refreshCd = localizedContext.getString(R.string.widget_refresh_cd)

        provideContent {
            GlanceTheme {
                WidgetContent(
                    title = titleText,
                    savingsLabel = savingsLabel,
                    totalSavings = totalSavingsText,
                    dpsProgressText = dpsProgressText,
                    milestoneText = milestoneText,
                    quickTxLabel = quickTxLabel,
                    quickSmsLabel = quickSmsLabel,
                    refreshContentDescription = refreshCd
                )
            }
        }
    }

    @Composable
    private fun WidgetContent(
        title: String,
        savingsLabel: String,
        totalSavings: String,
        dpsProgressText: String?,
        milestoneText: String,
        quickTxLabel: String,
        quickSmsLabel: String,
        refreshContentDescription: String
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(Color(0xFF0B6E4F)))
                .cornerRadius(20.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp)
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
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight()
                )
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(10.dp)
                        .background(ColorProvider(Color(0xFF148562)))
                        .padding(6.dp)
                        .clickable(actionRunCallback<RefreshWidgetAction>()),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_refresh),
                        contentDescription = refreshContentDescription,
                        colorFilter = ColorFilter.tint(ColorProvider(Color.White)),
                        modifier = GlanceModifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(4.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = savingsLabel,
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFD6F5E8)),
                            fontSize = 11.sp
                        ),
                        maxLines = 1
                    )
                    Text(
                        text = totalSavings,
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
                if (dpsProgressText != null) {
                    Box(
                        modifier = GlanceModifier
                            .cornerRadius(10.dp)
                            .background(ColorProvider(Color(0xFF07543B)))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = dpsProgressText,
                            style = TextStyle(
                                color = ColorProvider(Color(0xFFD6F5E8)),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = milestoneText,
                style = TextStyle(
                    color = ColorProvider(Color(0xFFFFF1C7)),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )

            Spacer(modifier = GlanceModifier.height(8.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .cornerRadius(12.dp)
                        .background(ColorProvider(Color(0xFF148562)))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .clickable(
                            actionStartActivity<MainActivity>(
                                actionParametersOf(WidgetRouteParamKey to MainActivity.WIDGET_ROUTE_TX_FORM)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = quickTxLabel,
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .cornerRadius(12.dp)
                        .background(ColorProvider(Color(0xFF148562)))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .clickable(
                            actionStartActivity<MainActivity>(
                                actionParametersOf(WidgetRouteParamKey to MainActivity.WIDGET_ROUTE_SMS_PARSER)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = quickSmsLabel,
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFFFF1C7)),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }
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
