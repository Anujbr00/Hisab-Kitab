package com.example.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.computeEmiSchedule
import com.example.data.formatInr
import com.example.data.todayIso
import com.example.ui.components.HisabCard
import com.example.ui.components.SegmentedControl
import com.example.ui.theme.HisabTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewSubscriptionSheet(
    onDismiss: () -> Unit,
    onSave: (name: String, amount: Double, cycle: String, nextDue: String) -> Unit
) {
    val colors = HisabTheme.colors
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var cycleIdx by remember { mutableStateOf(0) }
    val cycles = listOf("monthly", "quarterly", "yearly")
    var nextDue by remember { mutableStateOf(todayIso(30)) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        focusedBorderColor = colors.borderStrong,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.elevated
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("Add subscription", style = MaterialTheme.typography.titleLarge, color = colors.text)
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                placeholder = { Text("Netflix") },
                singleLine = true,
                shape = RoundedCornerShape(13.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Amount (₹)") },
                placeholder = { Text("199") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(13.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text("Cycle", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
            Spacer(modifier = Modifier.height(6.dp))
            SegmentedControl(
                options = listOf("Monthly", "Quarterly", "Yearly"),
                selectedIndex = cycleIdx,
                onSelect = { cycleIdx = it }
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = nextDue,
                onValueChange = { nextDue = it },
                label = { Text("Next due date (yyyy-MM-dd)") },
                singleLine = true,
                shape = RoundedCornerShape(13.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))
            val parsedAmt = amount.toDoubleOrNull() ?: 0.0
            Button(
                onClick = { onSave(name, parsedAmt, cycles[cycleIdx], nextDue); onDismiss() },
                enabled = name.isNotBlank() && parsedAmt > 0.0,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryButtonBg, contentColor = colors.primaryButtonFg),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Save subscription", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewEmiLoanSheet(
    onDismiss: () -> Unit,
    onSave: (name: String, principal: Double, rate: Double, tenure: Int, firstDate: String) -> Unit
) {
    val colors = HisabTheme.colors
    var name by remember { mutableStateOf("") }
    var principal by remember { mutableStateOf("80000") }
    var rate by remember { mutableStateOf("10.5") }
    var tenure by remember { mutableStateOf("12") }
    var firstDate by remember { mutableStateOf(todayIso(7)) }

    val pVal = principal.toDoubleOrNull() ?: 0.0
    val rVal = rate.toDoubleOrNull() ?: 0.0
    val tVal = (tenure.toIntOrNull() ?: 12).coerceIn(1, 360)
    val preview = computeEmiSchedule(pVal, rVal, tVal, firstDate)
    val totalInterest = preview.rows.sumOf { it.interest }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        focusedBorderColor = colors.borderStrong,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.elevated
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("Add EMI loan", style = MaterialTheme.typography.titleLarge, color = colors.text)
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Loan name") },
                placeholder = { Text("Bike loan") },
                singleLine = true,
                shape = RoundedCornerShape(13.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = principal,
                    onValueChange = { principal = it },
                    label = { Text("Principal (₹)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(13.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = rate,
                    onValueChange = { rate = it },
                    label = { Text("Rate (% p.a.)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(13.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = tenure,
                    onValueChange = { tenure = it },
                    label = { Text("Tenure (mo)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(13.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = firstDate,
                    onValueChange = { firstDate = it },
                    label = { Text("First EMI date") },
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp),
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            HisabCard(padding = 14.dp, cornerRadius = 18.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Monthly EMI", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                        Text(formatInr(preview.monthlyEmi), style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"), color = colors.text)
                    }
                    Column {
                        Text("Total interest", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                        Text(formatInr(totalInterest), style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"), color = colors.amber)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = colors.border)
                Spacer(modifier = Modifier.height(6.dp))
                preview.rows.take(3).forEach { r ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("#${r.index} · ${r.date}", style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
                        Text("Bal ${formatInr(r.balance)}", style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"), color = colors.text)
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = { onSave(name, pVal, rVal, tVal, firstDate); onDismiss() },
                enabled = name.isNotBlank() && pVal > 0.0,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primaryButtonBg, contentColor = colors.primaryButtonFg),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Save EMI loan", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}
