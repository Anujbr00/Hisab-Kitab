package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.example.data.*

@Composable
fun GroupMembership(group: GroupEntity, people: List<PersonEntity>, onSave: (GroupEntity) -> Unit, onClose: () -> Unit) {
    var members by remember(group.id) { mutableStateOf(group.members) }
    var inactive by remember(group.id) { mutableStateOf(group.inactiveMembersCsv.split("||").filter(String::isNotBlank).toSet()) }
    var links by remember(group.id) { mutableStateOf(group.links()) }
    var newName by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onClose, title = { Text("Group members") },
        text = {
            LazyColumn {
                members.filter { it != "You" }.forEach { member ->
                    item(key = member) {
                        Text(member)
                        val options = people.filter { p -> p.id !in links.values || p.id == links[member] }
                        val byLabel = options.associateBy { "${it.name} · ${it.id.takeLast(6)}" }
                        HisabDropdown(label = "Ledger contact", items = listOf("Unlinked") + byLabel.keys,
                            selectedItem = byLabel.entries.firstOrNull { it.value.id == links[member] }?.key ?: "Unlinked",
                            onSelect = { label -> links = byLabel[label]?.let { links + (member to it.id) } ?: (links - member) })
                        TextButton(onClick = { inactive = if (member in inactive) inactive - member else inactive + member }) {
                            Text(if (member in inactive) "Include in new splits" else "Remove from new splits")
                        }
                    }
                }
                item {
                    OutlinedTextField(newName, { newName = it }, label = { Text("New member") }, singleLine = true)
                    TextButton(enabled = newName.isNotBlank() && !newName.contains("||"), onClick = {
                        val name = newName.trim()
                        val key = generateSequence(1) { it + 1 }.map { if (it == 1) name else "$name ($it)" }.first { it !in members }
                        members = members + key
                        newName = ""
                    }) { Text("Add member") }
                }
            }
        },
        confirmButton = { TextButton(onClick = {
            onSave(group.copy(membersCsv = members.joinToString("||"), inactiveMembersCsv = inactive.joinToString("||"),
                contactLinks = org.json.JSONObject(links).toString())); onClose()
        }) { Text("Save") } }, dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } })
}
