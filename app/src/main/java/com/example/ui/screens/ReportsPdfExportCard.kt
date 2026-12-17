package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountHolder
import com.example.ui.theme.GoldAccent
import com.example.util.BanglaFormatters

@Composable
fun ExecutivePdfExportCard(
    selectedHolder: AccountHolder?,
    filteredCount: Int,
    totalPortfolioCount: Int,
    exportFilteredOnly: Boolean,
    onExportFilteredOnlyChange: (Boolean) -> Unit,
    isBangla: Boolean,
    onSavePdfClick: () -> Unit,
    onSharePdfClick: () -> Unit
) {
    val holderName = when (selectedHolder) {
        null -> stringResource(R.string.reports_filter_all_members)
        AccountHolder.SELF -> stringResource(R.string.holder_self)
        AccountHolder.SPOUSE -> stringResource(R.string.holder_spouse)
        AccountHolder.CHILD -> stringResource(R.string.holder_child)
        AccountHolder.OTHER -> stringResource(R.string.holder_other)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.reports_pdf_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = stringResource(R.string.reports_pdf_subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            )
            if (selectedHolder != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (exportFilteredOnly) {
                            stringResource(
                                R.string.reports_pdf_scope_filtered,
                                "$holderName (${BanglaFormatters.formatInt(filteredCount, isBangla)})"
                            )
                        } else {
                            stringResource(
                                R.string.reports_pdf_scope_all,
                                BanglaFormatters.formatInt(totalPortfolioCount, isBangla)
                            )
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = exportFilteredOnly,
                        onCheckedChange = onExportFilteredOnlyChange
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSavePdfClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reports_save_pdf_button")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.reports_export_pdf_save),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onSharePdfClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reports_share_pdf_button")
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.reports_export_pdf_share),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
