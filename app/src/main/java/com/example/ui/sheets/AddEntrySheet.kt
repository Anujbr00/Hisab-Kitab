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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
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
    onClose: () -> Unit,
    onAddNewPersonInline: () -> Unit,
    onSaveExpense: (amount: Double, date: String, categoryId: String, note: String, method: String) -> Unit,
    onSaveDebt: (personId: String, dir: String, amount: Double, date: String, note: String, method: String) -> Unit
) {
    BackHandler(onBack = onClose)
    val colors = HisabTheme.colors
    val focusManager = LocalFocusManager.current

    var mode by remember { mutableStateOf(initialMode) }
    var expr by remember { mutableStateOf("0") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(todayIso()) }
    var method by remember { mutableStateOf("UPI") }
    var categoryId by remember { mutableStateOf("food") }
    var selectedPersonId by remember(presetPersonId, people) {
        mutableStateOf(presetPersonId ?: people.firstOrNull()?.id ?: "")
    }
    var noteFocused by remember { mutableStateOf(false) }

    val amount = evalMathExpression(expr)
    val isDebt = mode != AddMode.EXPENSE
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
        HorizontalDivider(color = colors.border, thickness = 1.dp)

        // Balanced scrollable middle section: compact amount hero + form fields right above keypad
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 76.dp, max = 140.dp)
                    .clickable(
                        indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    ) { focusManager.clearFocus() }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${com.example.ui.theme.LocalAppCurrency.current.symbol}$expr",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 46.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colors.text,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth()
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
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isDebt) {
                    val isVerified = selectedPerson?.verified == true
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isVerified) colors.blueSoft else colors.card2
                        ) {
                            Text(
                                text = if (isVerified) {
                                    "Awaits ${selectedPerson?.name}'s confirmation (grey)"
                                } else {
                                    "Saved on this device · updates balance right away"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isVerified) colors.blue else colors.textMuted,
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
                    Column {
                        Text(
                            text = "Category",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textMuted,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DefaultCategories.forEach { cat ->
                                val active = categoryId == cat.id
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) colors.primaryButtonBg else colors.card,
                                    border = BorderStroke(1.dp, if (active) Color.Transparent else colors.border),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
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
                                            tint = if (active) colors.primaryButtonFg else cat.color,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (active) colors.primaryButtonFg else colors.textMuted
                                        )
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
                        if (mode == AddMode.EXPENSE) {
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
                        text = if (noteFocused) "Done · Save" else "Save",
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
