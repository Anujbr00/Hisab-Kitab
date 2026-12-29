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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DefaultCategories
import com.example.data.ExpenseEntity
import com.example.data.LoanEntity
import com.example.data.PaymentMethods
import com.example.data.SubscriptionEntity
import com.example.data.todayIso
import com.example.ui.components.AppBottomSheet
import com.example.ui.components.AppConfirmDialog
import com.example.ui.components.AppTextField
import com.example.ui.components.DestructivePillButton
import com.example.ui.components.HisabDateField
import com.example.ui.components.HisabDropdown
import com.example.ui.components.PrimaryPillButton
import com.example.ui.components.SegmentedControl
import com.example.ui.theme.HisabTheme
import java.math.BigDecimal

@Composable
fun EditSubscriptionSheet(
    sub: SubscriptionEntity,
    onDismiss: () -> Unit,
    onSave: (SubscriptionEntity) -> Unit,
    onDelete: (String) -> Unit
) {
    var name by remember(sub.id) { mutableStateOf(sub.name) }
    var amount by remember(sub.id) { mutableStateOf(formatEditableNumber(sub.amount)) }
    val cycles = listOf("monthly", "quarterly", "yearly")
    var cycleIdx by remember(sub.id) { mutableStateOf(cycles.indexOf(sub.cycle).coerceAtLeast(0)) }
    var nextDue by remember(sub.id) { mutableStateOf(sub.nextDue.ifBlank { todayIso(30) }) }
    var confirmDelete by remember { mutableStateOf(false) }

    val parsedAmount = amount.trim().toDoubleOrNull() ?: 0.0
    val canSave = name.isNotBlank() && parsedAmount > 0.0

    AppBottomSheet(
        title = "Edit subscription",
        onDismiss = onDismiss
    ) {
        AppTextField(
            value = name,
            onValueChange = { name = it },
            label = "Name",
            placeholder = "Netflix, iCloud, Gym...",
            testTag = "edit_sub_name"
        )
        AppTextField(
            value = amount,
            onValueChange = { if (it.matches(Regex("[0-9]{0,10}(\\.[0-9]{0,2})?"))) amount = it },
            label = "Amount (${sub.currencyCode})",
            placeholder = "499",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            testTag = "edit_sub_amount"
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Billing cycle",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = HisabTheme.colors.textMuted
            )
            SegmentedControl(
                options = listOf("Monthly", "Quarterly", "Yearly"),
                selectedIndex = cycleIdx,
                onSelect = { cycleIdx = it },
                testTagPrefix = "edit_sub_cycle"
            )
        }
        HisabDateField(
            label = "Next renewal date",
            dateIso = nextDue,
            onDateSelected = { nextDue = it },
            testTag = "edit_sub_due"
        )
        Spacer(modifier = Modifier.height(6.dp))
        PrimaryPillButton(
            text = "Save changes",
            enabled = canSave,
            testTag = "edit_sub_save",
            onClick = {
                onSave(
                    sub.copy(
                        name = name.trim(),
                        amount = parsedAmount,
                        cycle = cycles[cycleIdx],
                        nextDue = nextDue.ifBlank { sub.nextDue }
                    )
                )
                onDismiss()
            }
        )
        DestructivePillButton(
            text = "Delete subscription",
            testTag = "edit_sub_delete",
            onClick = { confirmDelete = true }
        )
    }

    if (confirmDelete) {
        AppConfirmDialog(
            title = "Delete ${sub.name}?",
            message = "This removes the recurring subscription from your bills list. Past payments remain in your spending history.",
            confirmText = "Delete subscription",
            destructive = true,
            confirmTestTag = "confirm_delete_sub",
            onConfirm = {
                confirmDelete = false
                onDelete(sub.id)
                onDismiss()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
fun EditLoanSheet(
    loan: LoanEntity,
    onDismiss: () -> Unit,
    onSave: (LoanEntity) -> Unit,
    onDelete: (String) -> Unit
) {
    var name by remember(loan.id) { mutableStateOf(loan.name) }
    var principal by remember(loan.id) { mutableStateOf(formatEditableNumber(loan.principal)) }
    var rate by remember(loan.id) { mutableStateOf(formatEditableNumber(loan.rate)) }
    var tenure by remember(loan.id) { mutableStateOf(loan.tenure.toString()) }
    var firstEmiDate by remember(loan.id) { mutableStateOf(loan.firstEmiDate.ifBlank { todayIso(7) }) }
    var confirmDelete by remember { mutableStateOf(false) }

    val parsedPrincipal = principal.trim().toDoubleOrNull() ?: 0.0
    val parsedRate = rate.trim().toDoubleOrNull() ?: -1.0
    val parsedTenure = tenure.trim().toIntOrNull() ?: 0
    val canSave = name.isNotBlank() && parsedPrincipal > 0.0 && parsedRate >= 0.0 && parsedTenure >= 1

    AppBottomSheet(
        title = "Edit EMI loan",
        onDismiss = onDismiss
    ) {
        AppTextField(
            value = name,
            onValueChange = { name = it },
            label = "Loan name",
            placeholder = "Car loan, Home loan...",
            testTag = "edit_loan_name"
        )
        AppTextField(
            value = principal,
            onValueChange = { if (it.matches(Regex("[0-9]{0,12}(\\.[0-9]{0,2})?"))) principal = it },
            label = "Principal (${loan.currencyCode})",
            placeholder = "500000",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            testTag = "edit_loan_principal"
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppTextField(
                value = rate,
                onValueChange = { if (it.matches(Regex("[0-9]{0,3}(\\.[0-9]{0,2})?"))) rate = it },
                label = "Rate (% p.a.)",
                placeholder = "8.5",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
                testTag = "edit_loan_rate"
            )
            AppTextField(
                value = tenure,
                onValueChange = { if (it.matches(Regex("[0-9]{0,3}"))) tenure = it },
                label = "Tenure (months)",
                placeholder = "36",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                testTag = "edit_loan_tenure"
            )
        }
        HisabDateField(
            label = "First EMI date",
            dateIso = firstEmiDate,
            onDateSelected = { firstEmiDate = it },
            testTag = "edit_loan_date"
        )
        if (loan.lenderSchedule.isNotBlank()) {
            Text(
                text = "Note: saving changes keeps your recorded payment count (${loan.paidCount}/${loan.tenure}).",
                style = MaterialTheme.typography.labelSmall,
                color = HisabTheme.colors.textMuted
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        PrimaryPillButton(
            text = "Save changes",
            enabled = canSave,
            testTag = "edit_loan_save",
            onClick = {
                val safeTenure = parsedTenure.coerceAtLeast(1)
                onSave(
                    loan.copy(
                        name = name.trim(),
                        principal = parsedPrincipal,
                        rate = parsedRate,
                        tenure = safeTenure,
                        paidCount = loan.paidCount.coerceAtMost(safeTenure),
                        firstEmiDate = firstEmiDate.ifBlank { loan.firstEmiDate }
                    )
                )
                onDismiss()
            }
        )
        DestructivePillButton(
            text = "Delete loan",
            testTag = "edit_loan_delete",
            onClick = { confirmDelete = true }
        )
    }

    if (confirmDelete) {
        AppConfirmDialog(
            title = "Delete ${loan.name}?",
            message = "This removes the loan and its remaining schedule. Previously recorded EMI payments stay in your spending log.",
            confirmText = "Delete loan",
            destructive = true,
            confirmTestTag = "confirm_delete_loan",
            onConfirm = {
                confirmDelete = false
                onDelete(loan.id)
                onDismiss()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
fun EditExpenseSheet(
    expense: ExpenseEntity,
    onDismiss: () -> Unit,
    onSave: (ExpenseEntity) -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = HisabTheme.colors
    var amount by remember(expense.id) { mutableStateOf(formatEditableNumber(expense.amount)) }
    var note by remember(expense.id) { mutableStateOf(expense.note) }
    var date by remember(expense.id) { mutableStateOf(expense.date.ifBlank { todayIso() }) }
    var method by remember(expense.id) { mutableStateOf(if (expense.method in PaymentMethods) expense.method else PaymentMethods.first()) }
    var categoryId by remember(expense.id) { mutableStateOf(expense.categoryId) }
    var confirmDelete by remember { mutableStateOf(false) }

    val parsedAmount = amount.trim().toDoubleOrNull() ?: 0.0
    val canSave = parsedAmount > 0.0
    val catListState = rememberLazyListState()
    val selectedCatIdx = DefaultCategories.indexOfFirst { it.id == categoryId }.coerceAtLeast(0)
    LaunchedEffect(selectedCatIdx) {
        catListState.animateScrollToItem(selectedCatIdx)
    }

    AppBottomSheet(
        title = "Edit expense",
        onDismiss = onDismiss
    ) {
        AppTextField(
            value = amount,
            onValueChange = { if (it.matches(Regex("[0-9]{0,12}(\\.[0-9]{0,2})?"))) amount = it },
            label = "Amount (${expense.currencyCode})",
            placeholder = "0",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            testTag = "edit_expense_amount"
        )
        AppTextField(
            value = note,
            onValueChange = { note = it },
            label = "Note",
            placeholder = "What was this for?",
            testTag = "edit_expense_note"
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            HisabDateField(
                label = "Date",
                dateIso = date,
                onDateSelected = { date = it },
                modifier = Modifier.weight(1.2f),
                testTag = "edit_expense_date"
            )
            HisabDropdown(
                label = "Method",
                items = PaymentMethods,
                selectedItem = method,
                onSelect = { method = it },
                modifier = Modifier.weight(1f),
                anchorTestTag = "edit_expense_method"
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Category",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textMuted
            )
            LazyRow(
                state = catListState,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(DefaultCategories, key = { _, c -> c.id }) { _, cat ->
                    val selected = cat.id == categoryId
                    val bg = if (selected) colors.primaryButtonBg else colors.card
                    val fg = if (selected) colors.primaryButtonFg else colors.text
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = bg,
                        contentColor = fg,
                        border = BorderStroke(1.dp, if (selected) colors.primaryButtonBg else colors.border),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .testTag("edit_exp_cat_${cat.id}")
                            .clickable { categoryId = cat.id }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = cat.icon,
                                contentDescription = null,
                                tint = if (selected) fg else cat.color,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = fg,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        PrimaryPillButton(
            text = "Save changes",
            enabled = canSave,
            testTag = "edit_expense_save",
            onClick = {
                onSave(
                    expense.copy(
                        amount = parsedAmount,
                        note = note.trim(),
                        date = date.ifBlank { expense.date },
                        method = if (categoryId == "card_payment" && method == "Card") "Bank" else method,
                        categoryId = categoryId
                    )
                )
                onDismiss()
            }
        )
        DestructivePillButton(
            text = "Delete expense",
            testTag = "edit_expense_delete",
            onClick = { confirmDelete = true }
        )
    }

    if (confirmDelete) {
        AppConfirmDialog(
            title = "Delete expense?",
            message = "This removes \"${note.ifBlank { "this expense" }}\" from your spending log.",
            confirmText = "Delete expense",
            destructive = true,
            confirmTestTag = "confirm_delete_expense",
            onConfirm = {
                confirmDelete = false
                onDelete(expense.id)
                onDismiss()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

private fun formatEditableNumber(value: Double): String {
    return runCatching {
        BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
    }.getOrDefault(value.toString())
}
