package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.UpiSmsCandidate
import com.example.data.formatDisplayDate
import com.example.data.formatInr
import com.example.ui.components.AppDialogCard
import com.example.ui.components.PrimaryPillButton
import com.example.ui.components.SecondaryPillButton
import com.example.ui.theme.HisabTheme

@Composable
fun SmsImportSheet(
    candidates: List<UpiSmsCandidate>,
    onClose: () -> Unit,
    onImport: (List<UpiSmsCandidate>, Map<String, String>) -> Unit
) {
    val colors = HisabTheme.colors
    var selectedIds by remember(candidates) {
        mutableStateOf(candidates.map { it.id }.toSet())
    }
    var kinds by remember(candidates) {
        mutableStateOf(candidates.associate { it.id to if (it.direction == "credit") "they_owe" else "expense" })
    }
    val kindsList = listOf(
        "expense" to R.string.sms_import_kind_expense,
        "they_owe" to R.string.sms_import_kind_they_owe,
        "i_owe" to R.string.sms_import_kind_i_owe
    )

    AppDialogCard(
        title = stringResource(R.string.sms_import_title),
        subtitle = stringResource(R.string.sms_import_subtitle),
        onDismiss = onClose
    ) {
        if (candidates.isEmpty()) {
            Text(
                text = stringResource(R.string.sms_import_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            SecondaryPillButton(text = stringResource(R.string.action_close), onClick = onClose)
            return@AppDialogCard
        }
        candidates.forEach { candidate ->
            val selected = candidate.id in selectedIds
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.card,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = selected,
                            onCheckedChange = { checked ->
                                selectedIds = if (checked) selectedIds + candidate.id else selectedIds - candidate.id
                            }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = candidate.merchant,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.text
                            )
                            Text(
                                text = "${formatDisplayDate(candidate.date)}${
                                    if (candidate.reference.isNotBlank()) " · ${candidate.reference}" else ""
                                }",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                        }
                        Text(
                            text = formatInr(candidate.amount),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.text
                        )
                    }
                    if (selected) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            kindsList.forEach { (key, labelId) ->
                                val active = (kinds[candidate.id] ?: "expense") == key
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) colors.primaryButtonBg else colors.card2,
                                    modifier = Modifier
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { kinds = kinds + (candidate.id to key) }
                                ) {
                                    Text(
                                        text = stringResource(labelId),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 10.sp
                                        ),
                                        color = if (active) colors.primaryButtonFg else colors.textMuted,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = colors.border)
        PrimaryPillButton(
            text = stringResource(
                R.string.sms_import_action
            ) + if (selectedIds.isNotEmpty()) " (${selectedIds.size})" else "",
            enabled = selectedIds.isNotEmpty(),
            onClick = {
                val chosen = candidates.filter { it.id in selectedIds }
                onImport(chosen, kinds)
            }
        )
        SecondaryPillButton(text = stringResource(R.string.action_cancel), onClick = onClose)
    }
}
