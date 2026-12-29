package com.example.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.HisabTheme

@Composable
fun BackupPasswordDialog(export: Boolean, onDismiss: () -> Unit, onSubmit: (String?) -> Unit) {
    val colors = HisabTheme.colors
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var readable by remember { mutableStateOf(false) }
    val mismatch = export && confirm.isNotEmpty() && confirm != password
    val canSubmit = readable || (password.isNotEmpty() && (!export || (password.length >= 8 && password == confirm)))

    AppDialogCard(
        title = if (export) "Export backup" else "Unlock backup",
        subtitle = if (export) "Protect your exported ledger file with a password or export readable JSON." else "Enter the password used when this backup was created.",
        onDismiss = onDismiss
    ) {
        if (!readable) {
            HisabForm(verticalSpacing = 10.dp) {
                HisabPasswordField(
                    label = "Backup password",
                    value = password,
                    onValueChange = { password = it },
                    showStrengthBar = export,
                    helperText = if (export) "Keep this password. You will need it to restore the file." else null
                )
                if (export) {
                    HisabPasswordField(
                        label = "Confirm password",
                        value = confirm,
                        onValueChange = { confirm = it },
                        errorText = if (mismatch) "Passwords do not match" else null
                    )
                }
            }
        } else {
            Text(
                text = "Anyone with this file can read your ledger.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.amber
            )
        }
        if (export) {
            SecondaryPillButton(
                text = if (readable) "Use password protection" else "Export readable JSON instead",
                onClick = { readable = !readable }
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        PrimaryPillButton(
            text = if (export) "Choose file" else "Preview",
            enabled = canSubmit,
            onClick = { onSubmit(if (readable) null else password) }
        )
        SecondaryPillButton(
            text = "Cancel",
            onClick = onDismiss
        )
    }
}
