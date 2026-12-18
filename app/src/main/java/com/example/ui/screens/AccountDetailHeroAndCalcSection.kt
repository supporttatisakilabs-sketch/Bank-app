package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.directory.BangladeshBankCatalog
import com.example.data.local.AccountEntity
import com.example.data.local.AccountStatus
import com.example.data.local.TransactionEntity
import com.example.data.local.maskedLast4
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.GoldBright
import com.example.util.AccountMetricsAndStatement
import com.example.util.BanglaFormatters
import com.example.util.FinancialCalculator
import com.example.util.MonthlyPulseAndPaymentCard
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountDetailEmeraldHeroCard(
    account: AccountEntity,
    transactions: List<TransactionEntity>,
    isBangla: Boolean,
    hideBalances: Boolean,
    showFullAccountNumber: Boolean,
    onToggleShowAccountNumber: () -> Unit,
    onCopiedMessage: (String) -> Unit,
    onSharePaymentCard: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val routingInfo = remember(account.bankName, account.branch) {
        BangladeshBankCatalog.resolveRoutingInfo(account.bankName, account.branch)
    }
    val timeline = remember(account.startDateMillis, account.maturityDateMillis) {
        AccountMetricsAndStatement.computeMaturityTimeline(
            startDateMillis = account.startDateMillis,
            maturityDateMillis = account.maturityDateMillis
        )
    }
    val currentVal = remember(account, transactions) {
        FinancialCalculator.calculateAccountPrincipalOrBalance(account, transactions)
    }

    val copiedMsg = stringResource(R.string.detail_copied_account_number)
    val copiedPaymentMsg = stringResource(R.string.detail_copied_payment_card)
    val clipboardLabel = stringResource(R.string.detail_account_number_label)
    val last4 = account.maskedLast4()
    val displayedAccountNo = if (showFullAccountNumber) {
        BanglaFormatters.toLocalizedDigits(account.last4Digits, isBangla)
    } else {
        val localizedLast4 = BanglaFormatters.toLocalizedDigits(last4, isBangla)
        if (account.last4Digits.length > 4) "•••• •••• $localizedLast4" else "•••• $localizedLast4"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("detail_hero_card"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GoldBright.copy(alpha = 0.55f)),
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(colors = listOf(EmeraldDark, EmeraldPrimary)))
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(40.dp),
                            shape = RoundedCornerShape(11.dp),
                            color = GoldBright.copy(alpha = 0.2f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = account.bankName,
                                    tint = GoldBright,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = account.bankName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append("${accountTypeLabel(account.accountType)} • ${holderLabel(account.accountHolder)}")
                                    if (account.branch.isNotBlank()) append(" • ${account.branch}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(R.string.accounts_current_balance),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                        Text(
                            text = BanglaFormatters.formatTakaMaybeMasked(currentVal, isBangla, hideBalances),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = GoldBright
                        )
                    }
                }

                // Account Number Strip with Reveal & Copy
                Surface(
                    color = Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = clipboardLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.76f)
                            )
                            Text(
                                text = displayedAccountNo,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.testTag("detail_account_number_text")
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onToggleShowAccountNumber,
                                modifier = Modifier.testTag("detail_toggle_account_no_button")
                            ) {
                                Icon(
                                    imageVector = if (showFullAccountNumber) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = stringResource(
                                        if (showFullAccountNumber) R.string.detail_hide_account_number
                                        else R.string.detail_show_account_number
                                    ),
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText(clipboardLabel, account.last4Digits))
                                    onCopiedMessage(copiedMsg)
                                },
                                modifier = Modifier.testTag("detail_copy_account_no_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = stringResource(R.string.detail_copy_account_number),
                                    tint = GoldBright,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }

                // Safe Payment Card Copy / Share Row (balance excluded)
                val safeCardText = remember(account, isBangla) {
                    MonthlyPulseAndPaymentCard.buildSafePaymentShareCard(account, isBangla)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Payment Card", safeCardText))
                            onCopiedMessage(copiedPaymentMsg)
                        },
                        color = Color.White.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("detail_copy_payment_card_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                tint = GoldBright,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.detail_copy_payment_card),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        onClick = { onSharePaymentCard(safeCardText) },
                        color = GoldBright.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("detail_share_payment_card_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = GoldBright,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.detail_share_payment_card),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Badges Row: Status, Renewals, Interest Rate, Nominee, BEFTN Routing
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (account.status == AccountStatus.CLOSED) {
                        HeroInfoPill(text = stringResource(R.string.detail_closed_badge))
                    }
                    if (account.renewalCount > 0) {
                        HeroInfoPill(
                            text = stringResource(
                                R.string.detail_renewal_count_badge,
                                BanglaFormatters.formatInt(account.renewalCount, isBangla)
                            )
                        )
                    }
                    HeroInfoPill(
                        text = stringResource(
                            R.string.detail_interest_rate,
                            BanglaFormatters.formatPercent(account.interestRate, isBangla)
                        )
                    )
                    if (account.nomineeName.isNotBlank()) {
                        HeroInfoPill(text = stringResource(R.string.detail_nominee, account.nomineeName))
                    }
                    if (routingInfo.exactRoutingNumber != null) {
                        HeroInfoPill(
                            text = stringResource(
                                R.string.routing_verified_label,
                                BanglaFormatters.toLocalizedDigits(routingInfo.exactRoutingNumber, isBangla)
                            )
                        )
                    } else if (routingInfo.bankPrefix != null) {
                        HeroInfoPill(
                            text = stringResource(
                                R.string.routing_prefix_label,
                                BanglaFormatters.toLocalizedDigits(routingInfo.bankPrefix, isBangla)
                            )
                        )
                    }
                }

                // Maturity Countdown Timeline
                if (timeline.hasMaturityDate) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Default.Schedule, contentDescription = null, tint = GoldBright, modifier = Modifier.size(14.dp))
                                Text(
                                    text = if (timeline.daysRemaining == 0) {
                                        stringResource(R.string.reports_calendar_today)
                                    } else if (timeline.isMatured) {
                                        stringResource(
                                            R.string.accounts_matured_ago,
                                            BanglaFormatters.formatInt(abs(timeline.daysRemaining), isBangla)
                                        )
                                    } else {
                                        stringResource(
                                            R.string.accounts_days_left,
                                            BanglaFormatters.formatInt(timeline.daysRemaining, isBangla)
                                        )
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = GoldBright
                                )
                            }
                            if (account.tenureMonths > 0) {
                                Text(
                                    text = BanglaFormatters.formatTenureYearsMonths(account.tenureMonths, isBangla),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { timeline.elapsedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = GoldBright,
                            trackColor = Color.White.copy(alpha = 0.22f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.detail_start_date, BanglaFormatters.formatDate(account.startDateMillis, isBangla)),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = stringResource(R.string.detail_maturity_date, BanglaFormatters.formatDate(account.maturityDateMillis, isBangla)),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.detail_start_date, BanglaFormatters.formatDate(account.startDateMillis, isBangla)),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }

                if (account.notes.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(14.dp))
                        Text(
                            text = account.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroInfoPill(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}
