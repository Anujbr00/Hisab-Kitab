package com.example.ui.sheets

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DefaultCategories
import com.example.data.ExpenseEntity
import com.example.data.GroupItemEntity
import com.example.data.formatInr
import com.example.data.profilePresetForName
import com.example.data.todayIso
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.HisabLabeledField
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.SegmentedControl
import com.example.ui.components.SettingSwitch
import com.example.ui.components.VerifiedTick
import com.example.ui.theme.HisabTheme
import com.example.data.personalNet
import com.example.data.shares
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewPersonSheet(
    initialVerified: Boolean = false,
    initialPublicId: String = "",
    isSignedIn: Boolean = false,
    onLookupUser: (suspend (String) -> Result<com.example.data.CloudUserLookup>)? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, verified: Boolean, avatarPreset: String, avatarPhotoPath: String, publicId: String) -> Unit
) {
    val colors = HisabTheme.colors
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var verified by remember(initialVerified) { mutableStateOf(initialVerified) }
    var publicId by remember(initialPublicId) { mutableStateOf(initialPublicId.trim().uppercase()) }
    var avatarPreset by remember { mutableStateOf("") }
    var avatarPhotoPath by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }

    var lookupBusy by remember { mutableStateOf(false) }
    var lookupSuccessName by remember { mutableStateOf<String?>(null) }
    var lookupError by remember { mutableStateOf<String?>(null) }

    fun runLookup(targetId: String) {
        val clean = targetId.trim()
        if (clean.isBlank() || onLookupUser == null) return
        lookupBusy = true
        lookupError = null
        lookupSuccessName = null
        scope.launch {
            onLookupUser(clean)
                .onSuccess { user ->
                    publicId = user.publicId.ifBlank { clean }.uppercase()
                    lookupSuccessName = user.displayName.ifBlank { user.publicId }
                    if (name.isBlank() && user.displayName.isNotBlank()) {
                        name = user.displayName
                    }
                    lookupError = null
                }
                .onFailure { err ->
                    lookupSuccessName = null
                    lookupError = err.message ?: "Account not found."
                }
            lookupBusy = false
        }
    }

    LaunchedEffect(initialPublicId) {
        if (initialPublicId.isNotBlank() && isSignedIn && onLookupUser != null) {
            runLookup(initialPublicId)
        }
    }

    val previewName = name.ifBlank { "?" }
    val previewPreset = if (verified) {
        if (name.isBlank()) "male_01" else profilePresetForName(name)
    } else {
        avatarPreset
    }
    val previewPhoto = if (verified) "" else avatarPhotoPath
    val canSave = name.isNotBlank() && (!verified || (isSignedIn && !lookupBusy && lookupSuccessName != null))

    if (showScanner) {
        QrScannerSheet(
            onDismiss = { showScanner = false },
            onScanned = { scannedId ->
                showScanner = false
                publicId = scannedId
                verified = true
                if (isSignedIn && onLookupUser != null) {
                    runLookup(scannedId)
                }
            }
        )
        return
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.elevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text("Add person", style = MaterialTheme.typography.titleLarge, color = colors.text)
            Spacer(modifier = Modifier.height(14.dp))

            // Live Avatar Preview
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                ProfileAvatar(
                    name = previewName,
                    avatarPreset = if (previewPhoto.isBlank()) previewPreset else "",
                    avatarPhotoPath = previewPhoto,
                    size = 76.dp,
                    showVerifiedRing = verified,
                    showVerifiedBadge = verified
                )
            }
            Spacer(modifier = Modifier.height(14.dp))

            HisabLabeledField(
                label = "Name",
                value = name,
                onValueChange = { name = it },
                placeholder = "e.g., Rohan",
                inputTestTag = "new_person_name_input"
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Verified app user", style = MaterialTheme.typography.titleSmall, color = colors.text)
                        VerifiedTick()
                    }
                    Text(
                        text = if (verified) {
                            "Enter their HK-ID or email, or scan their QR code"
                        } else {
                            "Not on app · pick a custom avatar below"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textMuted
                    )
                }
                SettingSwitch(
                    checked = verified,
                    onCheckedChange = {
                        verified = it
                        lookupError = null
                    },
                    testTag = "switch_verified_app_user"
                )
            }
            Spacer(modifier = Modifier.height(14.dp))

            AnimatedContent(
                targetState = verified,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "new_person_avatar_mode"
            ) { isAppUser ->
                if (isAppUser) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HisabLabeledField(
                            label = "HK-ID or email",
                            value = publicId,
                            enabled = !lookupBusy,
                            onValueChange = {
                                publicId = it
                                lookupSuccessName = null
                                lookupError = null
                            },
                            placeholder = "HK-7X4M9P",
                            inputTestTag = "new_person_public_id_input"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showScanner = true },
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, colors.borderStrong),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("new_person_scan_qr_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.QrCodeScanner,
                                    contentDescription = "Scan QR code",
                                    tint = colors.text,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Scan QR", color = colors.text, style = MaterialTheme.typography.labelLarge)
                            }
                            if (isSignedIn && onLookupUser != null) {
                                Button(
                                    onClick = { runLookup(publicId) },
                                    enabled = publicId.trim().length >= 4 && !lookupBusy,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.card2,
                                        contentColor = colors.text,
                                        disabledContainerColor = colors.card2.copy(alpha = 0.5f),
                                        disabledContentColor = colors.textMuted
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("new_person_verify_id_btn")
                                ) {
                                    if (lookupBusy) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = colors.text,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Text("Verify ID", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }

                        if (lookupSuccessName != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.greenSoft,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.green,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Verified account: $lookupSuccessName ($publicId)",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = colors.text
                                    )
                                }
                            }
                        } else if (lookupError != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.redSoft,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = lookupError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.red,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.blueSoft,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "A unique ID or QR code is required to mark someone as a verified app user. Their profile picture displays automatically.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.text,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                } else {
                    AvatarPickerControls(
                        name = previewName,
                        ownerKey = "new_person",
                        selectedPreset = avatarPreset,
                        selectedPhotoPath = avatarPhotoPath,
                        onSelectPreset = {
                            avatarPreset = it
                            avatarPhotoPath = ""
                        },
                        onPhotoPicked = {
                            avatarPhotoPath = it
                            avatarPreset = ""
                        },
                        onClearToInitials = {
                            avatarPreset = ""
                            avatarPhotoPath = ""
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = {
                    onSave(
                        name,
                        verified,
                        if (verified) "" else avatarPreset,
                        if (verified) "" else avatarPhotoPath,
                        if (verified) publicId.trim().uppercase() else ""
                    )
                    onDismiss()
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
                    .testTag("new_person_save_btn")
            ) {
                Text("Save person", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordReturnSheet(
    onDismiss: () -> Unit,
    onSave: (dir: String, amount: Double, note: String) -> Unit
) {
    val colors = HisabTheme.colors
    var dirIdx by remember { mutableStateOf(0) }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.elevated
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("Record return", style = MaterialTheme.typography.titleLarge, color = colors.text)
            Spacer(modifier = Modifier.height(14.dp))
            SegmentedControl(
                options = listOf("They returned", "I returned"),
                selectedIndex = dirIdx,
                onSelect = { dirIdx = it }
            )
            Spacer(modifier = Modifier.height(12.dp))
            HisabLabeledField(
                label = "Amount (${com.example.ui.theme.LocalAppCurrency.current.symbol})",
                value = amount,
                onValueChange = { amount = it },
                placeholder = "500",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                inputTestTag = "return_amount_input"
            )
            Spacer(modifier = Modifier.height(12.dp))
            HisabLabeledField(
                label = "Note",
                value = note,
                onValueChange = { note = it },
                placeholder = "Paid via UPI",
                inputTestTag = "return_note_input"
            )
            Spacer(modifier = Modifier.height(16.dp))
            val amt = amount.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    val dir = if (dirIdx == 0) "they_returned" else "i_returned"
                    onSave(dir, amt, note.ifBlank { "Return" })
                    onDismiss()
                },
                enabled = amt > 0.0,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primaryButtonBg,
                    contentColor = colors.primaryButtonFg,
                    disabledContainerColor = colors.card3,
                    disabledContentColor = colors.text.copy(alpha = 0.65f)
                ),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Save return", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpiIdSheet(
    currentUpiId: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onCopied: () -> Unit
) {
    val colors = HisabTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var upiInput by remember(currentUpiId) { mutableStateOf(currentUpiId) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.elevated
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(if (currentUpiId.isBlank()) "Add your UPI ID" else "Your UPI ID", style = MaterialTheme.typography.titleLarge, color = colors.text)
            Spacer(modifier = Modifier.height(8.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
            Spacer(modifier = Modifier.height(14.dp))
            HisabLabeledField(
                label = "Your UPI ID",
                value = upiInput,
                onValueChange = { upiInput = it },
                placeholder = "name@bank",
                inputTestTag = "upi_id_input"
            )
            if (currentUpiId.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            clipboard.setText(AnnotatedString(currentUpiId))
                            onCopied()
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.card2, contentColor = colors.text),
                        modifier = Modifier.weight(1f)
                    ) { Text("Copy UPI ID") }
                    Button(
                        onClick = {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("upi://pay?pa=${Uri.encode(currentUpiId)}&cu=INR"))
                                context.startActivity(intent)
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.blueSoft, contentColor = colors.blue),
                        modifier = Modifier.weight(1f)
                    ) { Text("Open UPI App") }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { onSave(""); onDismiss() },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.card2, contentColor = colors.text),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Remove") }
                Button(
                    onClick = { onSave(upiInput.trim()); onDismiss() },
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primaryButtonBg, contentColor = colors.primaryButtonFg),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text("Save UPI ID") }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupItemDetailSheet(
    item: GroupItemEntity,
    hideAmounts: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = HisabTheme.colors
    val lent = item.personalNet()
    val currency = com.example.data.AppCurrency.entries.firstOrNull { it.code == item.currencyCode }
        ?: com.example.data.CurrencyConfig.current
    fun money(value: Double) = formatInr(value, hideAmounts, cur = currency)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.elevated
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text(item.category.ifBlank { "Expense" }, style = MaterialTheme.typography.titleLarge, color = colors.text)
            Spacer(modifier = Modifier.height(6.dp))
            Text("${item.paidBy} paid ${money(item.amount)}, ${item.dateLabel}", style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
            Spacer(modifier = Modifier.height(12.dp))
            Text(if (lent >= 0) "You lent" else "You owe", style = MaterialTheme.typography.labelLarge, color = if (lent >= 0) colors.green else colors.red)
            Text(money(abs(lent)), style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"), color = colors.text)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (item.mode == "loan") "Direct loan with ${item.splitWith.joinToString(", ")}"
                else item.shares().entries.joinToString("\n") { (member, minor) -> "$member  ${money(minor / 100.0)}" },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted
            )
            Spacer(modifier = Modifier.height(20.dp))
            if (!item.id.startsWith("repayment/")) Button(
                onClick = { onDelete(); onDismiss() },
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.redSoft, contentColor = colors.red),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Delete expense", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesOverviewSheet(
    expenses: List<ExpenseEntity>,
    onDismiss: () -> Unit
) {
    val colors = HisabTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.elevated
    ) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("Categories", style = MaterialTheme.typography.titleLarge, color = colors.text)
            Spacer(modifier = Modifier.height(10.dp))
            DefaultCategories.forEachIndexed { idx, cat ->
                val count = expenses.count { it.categoryId == cat.id }
                val sum = expenses.filter { it.categoryId == cat.id }.sumOf { it.amount }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CategoryIconBadge(category = cat, size = 34.dp, iconSize = 18.dp)
                        Text(cat.name, style = MaterialTheme.typography.titleMedium, color = colors.text)
                    }
                    Text("$count · ${formatInr(sum)}", style = MaterialTheme.typography.labelLarge, color = colors.textMuted)
                }
                if (idx < DefaultCategories.lastIndex) HorizontalDivider(color = colors.border)
            }
        }
    }
}

@Composable
fun EditNameDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val colors = HisabTheme.colors
    var input by remember(currentName) { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        title = { Text("Edit display name", color = colors.text) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.card2,
                    unfocusedContainerColor = colors.card2,
                    focusedTextColor = colors.text,
                    unfocusedTextColor = colors.text
                )
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(input); onDismiss() }) { Text("Save", color = colors.text) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textMuted) }
        }
    )
}

@Composable
fun MonthStartDialog(
    currentDay: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    val colors = HisabTheme.colors
    val days = listOf(1, 5, 10, 15, 20, 25)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        title = { Text("Month starts on", color = colors.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                days.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { d ->
                            val selected = d == currentDay
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) colors.primaryButtonBg else colors.card2,
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelect(d); onDismiss() }
                            ) {
                                Box(modifier = Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${d}${if (d == 1) "st" else if (d == 25) "th" else "th"}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) colors.primaryButtonFg else colors.text
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = colors.textMuted) }
        }
    )
}

@Composable
fun ResetConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = HisabTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        title = { Text("Reset demo data?", color = colors.text) },
        text = { Text("This clears all saved local entries and restores the starter HisabKitab dataset.", color = colors.textMuted) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) { Text("Reset", color = colors.red, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textMuted) }
        }
    )
}

@Composable
fun ImportBackupConfirmDialog(
    summaryText: String,
    onDismiss: () -> Unit,
    onConfirm: (Boolean) -> Unit
) {
    var replace by remember { mutableStateOf(false) }
    val colors = HisabTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
        title = { Text("Restore backup?", color = colors.text) },
        text = { Column {
            Text(summaryText, color = colors.textMuted)
            TextButton(onClick = { replace = !replace }) { Text(if (replace) "Use merge instead" else "Replace entire ledger instead") }
        } },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(replace); onDismiss() },
                modifier = Modifier.testTag("confirm_import_backup_btn")
            ) { Text(if (replace) "Confirm replacement" else "Merge backup", color = colors.green, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_import_backup_btn")
            ) { Text("Cancel", color = colors.textMuted) }
        }
    )
}
