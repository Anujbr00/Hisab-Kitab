package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppCurrency
import com.example.data.UnassignedEntry
import com.example.ui.theme.HisabTheme

@Composable
fun CurrencyReview(
    entries: List<UnassignedEntry>,
    default: AppCurrency,
    onDismiss: () -> Unit,
    onAssign: (List<UnassignedEntry>, AppCurrency) -> Unit
) {
    val colors = HisabTheme.colors
    var currency by remember { mutableStateOf(default) }
    var selection by remember(entries) { mutableStateOf(entries.toSet()) }

    AppDialogCard(
        title = "Assign currency",
        subtitle = "Older entries have no saved currency. Choose which entries belong together.",
        onDismiss = onDismiss
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppCurrency.entries.forEach { c ->
                val selected = currency == c
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) colors.primaryButtonBg else colors.card,
                    border = BorderStroke(1.dp, if (selected) colors.primaryButtonBg else colors.border),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { currency = c }
                ) {
                    Text(
                        text = c.code,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) colors.primaryButtonFg else colors.text,
                        modifier = Modifier.padding(vertical = 10.dp),
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
        SecondaryPillButton(
            text = if (selection.isEmpty()) "Select all (${entries.size})" else "Clear selection",
            onClick = { selection = if (selection.isEmpty()) entries.toSet() else emptySet() }
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.card,
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                items(entries, key = { it.table + it.id }) { e ->
                    val checked = e in selection
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selection = if (checked) selection - e else selection + e }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { selection = if (it) selection + e else selection - e },
                            colors = CheckboxDefaults.colors(
                                checkedColor = colors.primaryButtonBg,
                                checkmarkColor = colors.primaryButtonFg,
                                uncheckedColor = colors.textMuted
                            )
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = e.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${e.amount}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.textMuted
                            )
                        }
                    }
                    HorizontalDivider(color = colors.border, thickness = 1.dp)
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        PrimaryPillButton(
            text = "Assign ${currency.code} to ${selection.size}",
            enabled = selection.isNotEmpty(),
            onClick = {
                onAssign(selection.toList(), currency)
                onDismiss()
            }
        )
        SecondaryPillButton(
            text = "Later",
            onClick = onDismiss
        )
    }
}
