package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.PasswordVisualTransformation

@Composable
fun BackupPasswordDialog(export: Boolean, onDismiss: () -> Unit, onSubmit: (String?) -> Unit) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var readable by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(if (export) "Export backup" else "Unlock backup") },
        text = { Column {
            if (!readable) {
                OutlinedTextField(password, { password = it }, label = { Text("Backup password") },
                    singleLine = true, visualTransformation = PasswordVisualTransformation())
                if (export) {
                    OutlinedTextField(confirm, { confirm = it }, label = { Text("Confirm password") },
                        singleLine = true, visualTransformation = PasswordVisualTransformation())
                    Text("Keep this password. You will need it to restore the file.")
                }
            } else Text("Anyone with this file can read your ledger.")
            if (export) TextButton(onClick = { readable = !readable }) {
                Text(if (readable) "Use password protection" else "Export readable JSON instead")
            }
        } },
        confirmButton = { TextButton(enabled = readable || (password.isNotEmpty() && (!export || (password.length >= 8 && password == confirm))),
            onClick = { onSubmit(if (readable) null else password) }) { Text(if (export) "Choose file" else "Preview") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}
