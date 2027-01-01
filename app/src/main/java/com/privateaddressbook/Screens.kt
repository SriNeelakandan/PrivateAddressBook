package com.privateaddressbook

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.privateaddressbook.data.ContactWithPhones
import java.text.DateFormat
import java.util.Date

private val RELATIONS = listOf("Family", "Friend", "Colleague", "Business", "Relative", "Other")

@Composable
fun FullScreen(close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) { Column(Modifier.padding(16.dp), content = content) }
    }
}

@Composable
fun RelationshipPicker(value: String, onChange: (String) -> Unit) {
    var custom by remember { mutableStateOf(value.isNotEmpty() && value !in RELATIONS) }
    Text("Relationship (optional)")
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        (listOf("None") + RELATIONS + "Custom").forEach { option ->
            val selected = when (option) {
                "Custom" -> custom
                "None" -> !custom && value.isEmpty()
                else -> !custom && value == option
            }
            TextButton(onClick = {
                custom = option == "Custom"
                onChange(if (option == "Custom" || option == "None") "" else option)
            }) { Text(if (selected) "[ $option ]" else option) }
        }
    }
    if (custom) OutlinedTextField(value, onChange, label = { Text("Custom relationship") })
}

@Composable
fun Details(c: ContactWithPhones, close: () -> Unit, edit: () -> Unit, star: () -> Unit, dial: (String) -> Unit) {
    val format = remember { DateFormat.getDateTimeInstance() }
    FullScreen(close) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            TextButton(onClick = close) { Text("‹ Back") }
            Text(c.contact.name, style = MaterialTheme.typography.headlineMedium)
            if (c.contact.relationship.isNotEmpty()) Text(c.contact.relationship)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            c.phones.forEach { p ->
                ListItem(headlineContent = { Text(p.phoneNumber) },
                    trailingContent = { TextButton(onClick = { dial(p.phoneNumber) }) { Text("Call") } })
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Text("Added: " + format.format(Date(c.contact.createdAt)))
            Text("Modified: " + format.format(Date(c.contact.updatedAt)))
            Row {
                TextButton(onClick = edit) { Text("Edit or delete") }
                TextButton(onClick = star) { Text(if (c.contact.isFavourite) "★ Favourite" else "☆ Favourite") }
            }
        }
    }
}
