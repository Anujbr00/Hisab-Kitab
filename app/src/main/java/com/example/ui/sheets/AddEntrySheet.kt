package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AddMode
import com.example.data.DebtEntity
import com.example.data.DefaultCategories
import com.example.data.PaymentMethods
import com.example.data.PersonEntity
import com.example.data.evalMathExpression
import com.example.data.formatInr
import com.example.data.hasOperator
import com.example.data.todayIso
import com.example.ui.components.CalculatorKeypad
import com.example.ui.components.HisabDateField
import com.example.ui.components.HisabDropdown
import com.example.ui.components.HisabLabeledField
import com.example.ui.components.PersonAvatar
import com.example.ui.components.SegmentedControl
import com.example.ui.components.VerifiedTick
import com.example.ui.theme.HisabTheme

@Composable
fun AddEntrySheet(
    people: List<PersonEntity>,
    initialMode: AddMode = AddMode.EXPENSE,
    presetPersonId: String? = null,
    editingDebt: DebtEntity? = null,
    onClose: () -> Unit,
    onAddNewPersonInline: () -> Unit,
    onSaveExpense: (amount: Double, date: String, categoryId: String, note: String, method: String) -> Unit,
    onSaveDebt: (personId: String, dir: String, amount: Double, date: String, note: String, method: String) -> Unit,
    onUpdateDebt: ((DebtEntity) -> Unit)? = null
) {
    BackHandler(onBack = onClose)
    val colors = HisabTheme.colors
    val focusManager = LocalFocusManager.current
    val isEditingDebt = editingDebt != null
    val isEditingRepayment = editingDebt?.dir == "they_returned" || editingDebt?.dir == "i_returned"
    val initialExpr = remember(editingDebt) {
        if (editingDebt == null) "0"
        else java.math.BigDecimal.valueOf(editingDebt.amount).stripTrailingZeros().toPlainString()
            .ifBlank { "0" }
    }

    var mode by remember(editingDebt, initialMode) {
        mutableStateOf(
            when (editingDebt?.dir) {
                "they_owe", "i_returned" -> AddMode.THEY_OWE
                "i_owe", "they_returned" -> AddMode.I_OWE
                else -> initialMode
            }
        )
    }
    var expr by remember(editingDebt) { mutableStateOf(initialExpr) }
    var note by remember(editingDebt) { mutableStateOf(editingDebt?.note.orEmpty()) }
    var date by remember(editingDebt) { mutableStateOf(editingDebt?.date?.ifBlank { todayIso() } ?: todayIso()) }
    var method by remember(editingDebt) { mutableStateOf(editingDebt?.method?.ifBlank { "UPI" } ?: "UPI") }
    var categoryId by remember { mutableStateOf("food") }
    var selectedPersonId by remember(presetPersonId, editingDebt, people) {
        mutableStateOf(editingDebt?.personId ?: presetPersonId ?: people.firstOrNull()?.id ?: "")
    }
    var noteFocused by remember { mutableStateOf(false) }

    val amount = evalMathExpression(expr)
    val isDebt = isEditingDebt || mode != AddMode.EXPENSE
    val selectedPerson = people.find { it.id == selectedPersonId }
    val canSave = amount > 0.0 && (!isDebt || selectedPerson != null)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.elevated)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = {
                    focusManager.clearFocus()
                    onClose()
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.card)
                    .border(1.dp, colors.border, CircleShape)
                    .testTag("add_sheet_close")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.action_close),
                    tint = colors.text
                )
            }
            if (isEditingDebt) {
                val debtModes = listOf(AddMode.THEY_OWE, AddMode.I_OWE)
                if (isEditingRepayment) {
                    Text(
                        text = stringResource(R.string.person_entry_update_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.text,
                        modifier = Modifier.weight(1f).padding(start = 4.dp)
                    )
                } else {
                    SegmentedControl(
                        options = debtModes.map { it.label },
                        selectedIndex = if (mode == AddMode.I_OWE) 1 else 0,
                        onSelect = {
                            focusManager.clearFocus()
                            mode = debtModes[it]
                        },
                        modifier = Modifier.weight(1f),
                        testTagPrefix = "add_mode_edit"
                    )
                }
            } else {
                SegmentedControl(
                    options = AddMode.entries.map { it.label },
                    selectedIndex = mode.ordinal,
                    onSelect = {
                        focusManager.clearFocus()
                        mode = AddMode.entries[it]
                    },
                    modifier = Modifier.weight(1f),
                    testTagPrefix = "add_mode"
                )
            }
        }
        HorizontalDivider(color = colors.border, thickness = 1.dp)

        // Middle section: amount hero centered in free space above bottom form fields, never collapsing below 104dp
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            val formMaxHeight = (maxHeight - 104.dp).coerceAtLeast(160.dp)
            Column(modifier = Modifier.fillMaxSize()) {
                val amountText = "${com.example.ui.theme.LocalAppCurrency.current.symbol}$expr"
                var amountFontSp by remember(amountText) { mutableFloatStateOf(56f) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 96.dp)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() }
                            ) { focusManager.clearFocus() }
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = amountText,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = amountFontSp.sp,
                                lineHeight = (amountFontSp * 1.12f).sp,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.text,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            onTextLayout = { result ->
                                if (result.didOverflowWidth && amountFontSp > 20f) {
                                    amountFontSp = (amountFontSp * 0.88f).coerceAtLeast(20f)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_amount_display")
                        )
                        if (hasOperator(expr)) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "= ${formatInr(amount)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.amber,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = formMaxHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                if (isDebt) {
                    val isVerified = selectedPerson?.verified == true
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isVerified) colors.blueSoft else colors.card2
                        ) {
                            Text(
                                text = when {
                                    isEditingRepayment -> stringResource(R.string.person_entry_repayment_note)
                                    isVerified -> "Awaits ${selectedPerson?.name}'s confirmation (grey)"
                                    else -> "Saved on this device · updates balance right away"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isVerified && !isEditingRepayment) colors.blue else colors.textMuted,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    HisabDropdown(
                        label = "Person",
                        items = people,
                        selectedItem = selectedPerson,
                        onSelect = { selectedPersonId = it.id },
                        placeholder = "Select person",
                        anchorTestTag = "add_person_selector",
                        isSelected = { item, sel -> item.id == sel?.id },
                        itemKey = { it.id },
                        anchorContent = { p ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (p != null) {
                                    PersonAvatar(
                                        person = p,
                                        size = 28.dp,
                                        showVerifiedBadge = p.verified
                                    )
                                }
                                Text(
                                    text = p?.name ?: "Select person",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (p != null) colors.text else colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (p?.verified == true) {
                                    VerifiedTick()
                                }
                            }
                        },
                        rowContent = { p, selected ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PersonAvatar(
                                    person = p,
                                    size = 30.dp,
                                    showVerifiedBadge = p.verified
                                )
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = colors.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (p.verified) {
                                    VerifiedTick()
                                }
                            }
                        },
                        footerLabel = "+ New person",
                        footerTestTag = "add_person_inline_btn",
                        onFooterClick = {
                            focusManager.clearFocus()
                            onAddNewPersonInline()
                        }
                    )
                }

                HisabLabeledField(
                    label = "Note",
                    value = note,
                    onValueChange = { note = it },
                    placeholder = "Dinner, cab, tickets…",
                    inputTestTag = "add_note_input",
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    onFocusChanged = { noteFocused = it.isFocused }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HisabDateField(
                        label = "Date",
                        dateIso = date,
                        onDateSelected = {
                            focusManager.clearFocus()
                            date = it
                        },
                        testTag = "add_date_field",
                        modifier = Modifier.weight(1f)
                    )
                    HisabDropdown(
                        label = "Method",
                        items = PaymentMethods,
                        selectedItem = method,
                        onSelect = {
                            focusManager.clearFocus()
                            method = it
                        },
                        anchorTestTag = "add_method_selector",
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!isDebt) {
                    val catListState = rememberLazyListState()
                    val selectedCatIdx = DefaultCategories.indexOfFirst { it.id == categoryId }.coerceAtLeast(0)
                    LaunchedEffect(selectedCatIdx) {
                        catListState.animateScrollToItem(selectedCatIdx)
                    }
                    Column {
                        Text(
                            text = "Category",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textMuted,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        LazyRow(
                            state = catListState,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(DefaultCategories, key = { _, cat -> cat.id }) { _, cat ->
                                val active = categoryId == cat.id
                                val chipBg = if (active) colors.primaryButtonBg else colors.card
                                val chipFg = if (active) colors.primaryButtonFg else colors.text
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = chipBg,
                                    contentColor = chipFg,
                                    border = BorderStroke(1.dp, if (active) Color.Transparent else colors.border),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .testTag("add_cat_${cat.id}")
                                        .clickable {
                                            focusManager.clearFocus()
                                            categoryId = cat.id
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = cat.icon,
                                            contentDescription = null,
                                            tint = if (active) chipFg else cat.color,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = chipFg,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        // Sticky keypad footer — hides calculator keypad automatically when Note field is focused
        Surface(
            color = colors.card,
            border = BorderStroke(1.dp, colors.border)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                AnimatedVisibility(
                    visible = !noteFocused,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        CalculatorKeypad(
                            onKeyPress = { k ->
                                expr = updateExpr(expr, k)
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        if (editingDebt != null && onUpdateDebt != null) {
                            val dir = if (isEditingRepayment) {
                                editingDebt.dir
                            } else {
                                if (mode == AddMode.THEY_OWE) "they_owe" else "i_owe"
                            }
                            onUpdateDebt(
                                editingDebt.copy(
                                    personId = selectedPersonId.ifBlank { editingDebt.personId },
                                    dir = dir,
                                    amount = amount,
                                    date = date.ifBlank { todayIso() },
                                    note = note.trim(),
                                    method = method
                                )
                            )
                        } else if (mode == AddMode.EXPENSE) {
                            onSaveExpense(amount, date, categoryId, note, method)
                        } else {
                            val dir = if (mode == AddMode.THEY_OWE) "they_owe" else "i_owe"
                            onSaveDebt(selectedPersonId, dir, amount, date, note, method)
                        }
                        onClose()
                    },
                    enabled = canSave,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryButtonBg,
                        contentColor = colors.primaryButtonFg,
                        disabledContainerColor = colors.card3,
                        disabledContentColor = colors.text.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("add_save_button")
                ) {
                    Text(
                        text = when {
                            isEditingDebt -> stringResource(R.string.person_entry_update_btn)
                            noteFocused -> "Done · Save"
                            else -> "Save"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

fun updateExpr(current: String, key: String): String {
    val ops = listOf("+", "−", "×", "÷")
    return when {
        key == "back" -> if (current.length <= 1) "0" else current.dropLast(1)
        key in ops -> if (current.lastOrNull()?.toString() in ops) current.dropLast(1) + key else current + key
        key == "." -> {
            val lastSeg = current.split("+", "−", "×", "÷").lastOrNull() ?: ""
            if (lastSeg.contains(".")) current else "$current."
        }
        else -> if (current == "0") key else current + key
    }
}
