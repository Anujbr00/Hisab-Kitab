package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.R
import com.example.data.formatDisplayDate
import com.example.data.isoToUtcMillis
import com.example.data.utcMillisToIso
import com.example.ui.theme.HisabTheme

val HisabFieldShape = RoundedCornerShape(13.dp)

@Composable
fun hisabFieldColors(): TextFieldColors {
    val colors = HisabTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        disabledContainerColor = colors.card,
        focusedBorderColor = colors.borderStrong,
        unfocusedBorderColor = colors.border,
        disabledBorderColor = colors.border,
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text,
        disabledTextColor = colors.text,
        focusedPlaceholderColor = colors.textMuted,
        unfocusedPlaceholderColor = colors.textMuted,
        focusedLeadingIconColor = colors.text,
        unfocusedLeadingIconColor = colors.textMuted,
        focusedTrailingIconColor = colors.text,
        unfocusedTrailingIconColor = colors.textMuted,
        cursorColor = colors.text
    )
}

/**
 * Shared input component with its label placed cleanly above the field on a transparent
 * background (never floating on top of the border).
 */
@Composable
fun HisabLabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    inputTestTag: String? = null,
    placeholder: String = "",
    singleLine: Boolean = true,
    enabled: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    errorText: String? = null,
    onFocusChanged: ((FocusState) -> Unit)? = null
) {
    val colors = HisabTheme.colors
    Column(modifier = modifier) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (!errorText.isNullOrBlank()) colors.red else colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = if (placeholder.isNotBlank()) {
                { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            } else null,
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            singleLine = singleLine,
            enabled = enabled,
            isError = !errorText.isNullOrBlank(),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            shape = HisabFieldShape,
            colors = hisabFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onFocusChanged != null) Modifier.onFocusChanged(onFocusChanged) else Modifier)
                .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier)
        )
        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = colors.red,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }
    }
}

/**
 * Shared themed date field that displays dates like "28 Dec 2026" while keeping
 * ISO "yyyy-MM-dd" as the stored value, opening a themed Material 3 DatePickerDialog on tap.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HisabDateField(
    label: String,
    dateIso: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val colors = HisabTheme.colors
    var showPicker by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Surface(
            shape = HisabFieldShape,
            color = colors.card,
            border = BorderStroke(1.dp, colors.border),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(HisabFieldShape)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .clickable { showPicker = true }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = label.ifBlank { "Pick date" },
                    tint = colors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = formatDisplayDate(dateIso),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showPicker) {
        val initialMillis = remember(dateIso) { isoToUtcMillis(dateIso) }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        val pickerColors = DatePickerDefaults.colors(
            containerColor = colors.card,
            titleContentColor = colors.textMuted,
            headlineContentColor = colors.text,
            weekdayContentColor = colors.textMuted,
            subheadContentColor = colors.text,
            navigationContentColor = colors.text,
            yearContentColor = colors.text,
            currentYearContentColor = colors.blue,
            selectedYearContentColor = colors.primaryButtonFg,
            selectedYearContainerColor = colors.primaryButtonBg,
            dayContentColor = colors.text,
            selectedDayContentColor = colors.primaryButtonFg,
            selectedDayContainerColor = colors.primaryButtonBg,
            todayContentColor = colors.blue,
            todayDateBorderColor = colors.blue,
            dividerColor = colors.border
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            colors = pickerColors,
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onDateSelected(utcMillisToIso(millis))
                        }
                        showPicker = false
                    }
                ) {
                    Text("OK", color = colors.text, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text(stringResource(R.string.action_cancel), color = colors.textMuted)
                }
            }
        ) {
            Column {
                Row(Modifier.padding(horizontal = 16.dp)) {
                    listOf(R.string.quick_yesterday to -1, R.string.quick_today to 0).forEach { (label, offset) ->
                        TextButton(onClick = {
                            onDateSelected(com.example.data.todayIso(offset))
                            showPicker = false
                        }) { Text(stringResource(label)) }
                    }
                }
                DatePicker(state = pickerState, colors = pickerColors)
            }
        }
    }
}

/**
 * Shared themed dropdown matching the width and look of input fields, aligned cleanly
 * with a small gap, >=48dp rows, selected checkmark, optional leading/trailing row content,
 * optional footer action row (e.g., "+ New person"), and automatic upward flip when space
 * below is insufficient.
 */
@Composable
fun <T> HisabDropdown(
    label: String,
    items: List<T>,
    selectedItem: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    fieldHeightMinDp: Int = 52,
    placeholder: String = "Select",
    anchorTestTag: String? = null,
    isSelected: (T, T?) -> Boolean = { item, sel -> item == sel },
    itemKey: ((T) -> Any)? = null,
    anchorContent: @Composable (T?) -> Unit = { item ->
        Text(
            text = item?.toString() ?: placeholder,
            style = MaterialTheme.typography.bodyLarge,
            color = if (item != null) HisabTheme.colors.text else HisabTheme.colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    },
    rowContent: @Composable (T, Boolean) -> Unit = { item, selected ->
        Text(
            text = item.toString(),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = HisabTheme.colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    },
    footerLabel: String? = null,
    footerTestTag: String? = null,
    onFooterClick: (() -> Unit)? = null
) {
    val colors = HisabTheme.colors
    val density = LocalDensity.current
    var expanded by remember { mutableStateOf(false) }
    var anchorWidthPx by remember { mutableIntStateOf(0) }
    val gapPx = with(density) { 6.dp.roundToPx() }
    val anchorWidthDp = with(density) { anchorWidthPx.toDp() }

    val positionProvider = remember(gapPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ): IntOffset {
                val spaceBelow = windowSize.height - anchorBounds.bottom
                val spaceAbove = anchorBounds.top
                val openBelow = spaceBelow >= popupContentSize.height + gapPx || spaceBelow >= spaceAbove
                val y = if (openBelow) {
                    (anchorBounds.bottom + gapPx).coerceAtMost(
                        (windowSize.height - popupContentSize.height).coerceAtLeast(0)
                    )
                } else {
                    (anchorBounds.top - popupContentSize.height - gapPx).coerceAtLeast(0)
                }
                val x = anchorBounds.left.coerceIn(
                    0,
                    (windowSize.width - popupContentSize.width).coerceAtLeast(0)
                )
                return IntOffset(x, y)
            }
        }
    }

    Column(modifier = modifier) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                shape = HisabFieldShape,
                color = colors.card,
                border = BorderStroke(1.dp, if (expanded) colors.borderStrong else colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = fieldHeightMinDp.dp)
                    .onGloballyPositioned { coords ->
                        anchorWidthPx = coords.size.width
                    }
                    .clip(HisabFieldShape)
                    .then(if (anchorTestTag != null) Modifier.testTag(anchorTestTag) else Modifier)
                    .clickable(role = androidx.compose.ui.semantics.Role.DropdownList) { expanded = !expanded }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        anchorContent(selectedItem)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = label.ifBlank { placeholder },
                        tint = colors.textMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (expanded && anchorWidthPx > 0) {
                Popup(
                    popupPositionProvider = positionProvider,
                    onDismissRequest = { expanded = false },
                    properties = PopupProperties(focusable = true)
                ) {
                    Surface(
                        shape = HisabFieldShape,
                        color = colors.card2,
                        border = BorderStroke(1.dp, colors.borderStrong),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .width(anchorWidthDp)
                            .heightIn(max = 280.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 4.dp)
                        ) {
                            items.forEachIndexed { idx, item ->
                                val selected = isSelected(item, selectedItem)
                                val rowMod = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .background(if (selected) colors.card3 else colors.card2)
                                    .clickable {
                                        onSelect(item)
                                        expanded = false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                Row(
                                    modifier = rowMod,
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        rowContent(item, selected)
                                    }
                                    if (selected) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "Selected",
                                            tint = colors.text,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (idx < items.lastIndex && itemKey != null) {
                                    HorizontalDivider(color = colors.border.copy(alpha = 0.5f), thickness = 0.5.dp)
                                }
                            }
                            if (footerLabel != null && onFooterClick != null) {
                                if (items.isNotEmpty()) {
                                    HorizontalDivider(color = colors.border, thickness = 1.dp)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .then(if (footerTestTag != null) Modifier.testTag(footerTestTag) else Modifier)
                                        .clickable {
                                            expanded = false
                                            onFooterClick()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = footerLabel,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.blue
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
