package com.example.ui.sheets

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.example.ui.components.PersonAvatar
import com.example.ui.components.SegmentedControl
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

    var mode by remember { mutableStateOf(initialMode) }
    var expr by remember { mutableStateOf("0") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(todayIso()) }
    var method by remember { mutableStateOf("UPI") }
    var categoryId by remember { mutableStateOf("food") }
    var selectedPersonId by remember(presetPersonId, people) {
        mutableStateOf(presetPersonId ?: people.firstOrNull()?.id ?: "")
    }
    var personMenuOpen by remember { mutableStateOf(false) }
    var methodMenuOpen by remember { mutableStateOf(false) }

    val amount = evalMathExpression(expr)
    val isDebt = mode != AddMode.EXPENSE
    val selectedPerson = people.find { it.id == selectedPersonId }
    val canSave = amount > 0.0 && (!isDebt || selectedPerson != null)

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        focusedBorderColor = colors.borderStrong,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text,
        focusedPlaceholderColor = colors.textMuted,
        unfocusedPlaceholderColor = colors.textMuted
    )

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
                onClick = onClose,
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
                onSelect = { mode = AddMode.entries[it] },
                modifier = Modifier.weight(1f),
                testTagPrefix = "add_mode"
            )
        }
        HorizontalDivider(color = colors.border, thickness = 1.dp)

        // Flexible middle section: amount centers vertically in all remaining space;
        // fields sit directly above the keypad and scroll safely on small screens or IME open.
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "₹$expr",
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
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 16.dp)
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
                                "Private note · updates immediately"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isVerified) Color(0xFF60A5FA) else colors.textMuted,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Person (blue tick = verified app user)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = colors.card,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .testTag("add_person_selector")
                                .clickable { personMenuOpen = true }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (selectedPerson != null) {
                                        PersonAvatar(
                                            person = selectedPerson,
                                            size = 28.dp,
                                            showVerifiedBadge = selectedPerson.verified
                                        )
                                    }
                                    Text(
                                        text = selectedPerson?.let { it.name + if (it.verified) " ✓" else "" }
                                            ?: "Select person",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (selectedPerson != null) colors.text else colors.textMuted
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Choose person",
                                    tint = colors.textMuted
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = personMenuOpen,
                            onDismissRequest = { personMenuOpen = false },
                            containerColor = colors.card2
                        ) {
                            people.forEach { p ->
                                DropdownMenuItem(
                                    leadingIcon = {
                                        PersonAvatar(
                                            person = p,
                                            size = 28.dp,
                                            showVerifiedBadge = p.verified
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = p.name + if (p.verified) " ✓" else "",
                                            color = colors.text
                                        )
                                    },
                                    onClick = {
                                        selectedPersonId = p.id
                                        personMenuOpen = false
                                    }
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.card2,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .testTag("add_person_inline_btn")
                            .clickable(onClick = onAddNewPersonInline)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+ New", style = MaterialTheme.typography.labelLarge, color = colors.text)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text("Add a note (e.g., Dinner, cab, tickets)") },
                singleLine = true,
                shape = RoundedCornerShape(13.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_note_input")
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Date", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        singleLine = true,
                        shape = RoundedCornerShape(13.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Method", style = MaterialTheme.typography.labelMedium, color = colors.textMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    Box {
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = colors.card,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .clickable { methodMenuOpen = true }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(method, color = colors.text, style = MaterialTheme.typography.bodyLarge)
                                Icon(Icons.Filled.KeyboardArrowDown, null, tint = colors.textMuted)
                            }
                        }
                        DropdownMenu(
                            expanded = methodMenuOpen,
                            onDismissRequest = { methodMenuOpen = false },
                            containerColor = colors.card2
                        ) {
                            PaymentMethods.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m, color = colors.text) },
                                    onClick = {
                                        method = m
                                        methodMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (!isDebt) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textMuted
                )
                Spacer(modifier = Modifier.height(6.dp))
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

        // Sticky keypad footer
        Surface(
            color = colors.card,
            border = BorderStroke(1.dp, colors.border)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                CalculatorKeypad(
                    onKeyPress = { k ->
                        expr = updateExpr(expr, k)
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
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
                        disabledContainerColor = colors.primaryButtonBg.copy(alpha = 0.3f),
                        disabledContentColor = colors.primaryButtonFg.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("add_save_button")
                ) {
                    Text(
                        text = "Save",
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
