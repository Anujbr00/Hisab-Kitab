package com.example.ui.sheets

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.LoanEntity
import com.example.data.principalRemaining
import com.example.data.withLenderSchedule
import com.example.ui.components.AppBottomSheet
import com.example.ui.components.AppTextField
import com.example.ui.components.PrimaryPillButton
import com.example.ui.components.SecondaryPillButton
import com.example.ui.theme.HisabTheme

@Composable
fun LenderScheduleDialog(
    loan: LoanEntity,
    close: () -> Unit,
    save: (LoanEntity, Long, LoanEntity) -> Unit
) {
    val colors = HisabTheme.colors
    var amount by remember { mutableStateOf("") }
    var schedule by remember { mutableStateOf("") }
    val minor = runCatching { amount.toBigDecimal().movePointRight(2).longValueExact() }.getOrDefault(0L)
    val revised = remember(loan, amount, schedule) {
        runCatching { loan.withLenderSchedule(minor, schedule) }.getOrNull()
    }
    val remaining = loan.principalRemaining()

    AppBottomSheet(
        title = "Extra principal payment",
        onDismiss = close
    ) {
        Text(
            text = "Remaining principal: ${loan.currencyCode} ${remaining / 100.0}",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textMuted
        )
        AppTextField(
            value = amount,
            onValueChange = { if (it.matches(Regex("[0-9]{0,12}(\\.[0-9]{0,2})?"))) amount = it },
            label = "Principal paid (${loan.currencyCode})",
            placeholder = "50000",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            testTag = "extra_principal_amount"
        )
        AppTextField(
            value = schedule,
            onValueChange = { schedule = it },
            label = "Revised schedule",
            placeholder = "2027-01-15,4400,600",
            supportingText = "Enter the lender's remaining installments, one per line: date, principal, interest. Leave blank for full payoff.",
            singleLine = false,
            maxLines = 6,
            isError = minor > 0 && revised == null,
            testTag = "extra_principal_schedule"
        )
        if (minor > 0 && revised == null) {
            Text(
                text = "The revised principal must total ${(remaining - minor) / 100.0}.",
                style = MaterialTheme.typography.labelSmall,
                color = colors.red
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        PrimaryPillButton(
            text = "Record payment",
            enabled = revised != null,
            testTag = "extra_principal_save",
            onClick = {
                revised?.let { save(loan, minor, it) }
                close()
            }
        )
        SecondaryPillButton(
            text = "Cancel",
            onClick = close
        )
    }
}
