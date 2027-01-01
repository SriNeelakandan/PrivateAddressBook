package com.privateaddressbook

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.privateaddressbook.data.*
import kotlinx.coroutines.launch

class ContactsViewModel(app: Application) : AndroidViewModel(app) {
    val dao = openDatabase(app).contacts()
    val contacts = dao.observeAll()
    fun save(c: Contact, numbers: List<String>) = viewModelScope.launch { dao.save(c, numbers) }
    fun delete(c: Contact) = viewModelScope.launch { dao.delete(c) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Home(viewModel())
            }
        }
    }
}

@Composable
fun Home(vm: ContactsViewModel) {
    val flow = remember { vm.contacts }
    val all by flow.collectAsState(emptyList())
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<ContactWithPhones?>(null) }
    var calling by remember { mutableStateOf<ContactWithPhones?>(null) }
    val context = LocalContext.current
    fun dial(n: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", n, null))) }
    }
    val shown = all.filter { c ->
        c.contact.name.contains(query.trim(), true) || c.phones.any {
            normalize(query).isNotEmpty() && it.normalizedPhoneNumber.contains(normalize(query))
        }
    }.sortedBy { it.contact.name.lowercase() }

    Scaffold(floatingActionButton = {
        ExtendedFloatingActionButton(onClick = {
            editing = ContactWithPhones(Contact(name = ""), emptyList())
        }) { Text("ADD CONTACT") }
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp)) {
            Text("ADDRESS BOOK", style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif)
            TransferBar(vm)
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Search contacts") }, singleLine = true)
            LazyColumn {
                items(shown, key = { it.contact.contactId }) { c ->
                    ListItem(
                        headlineContent = { Text(c.contact.name, fontFamily = FontFamily.Serif) },
                        supportingContent = { Text(c.contact.relationship) },
                        trailingContent = {
                            TextButton(onClick = {
                                if (c.phones.size == 1) dial(c.phones[0].phoneNumber) else calling = c
                            }) { Text("Call") }
                        },
                        modifier = Modifier.clickable { editing = c }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
    calling?.let { c ->
        AlertDialog(onDismissRequest = { calling = null },
            title = { Text("Choose a number") },
            text = { Column { c.phones.forEach { p ->
                TextButton(onClick = { calling = null; dial(p.phoneNumber) }) { Text(p.phoneNumber) }
            } } },
            confirmButton = { TextButton(onClick = { calling = null }) { Text("Cancel") } })
    }
    editing?.let { e -> Editor(e, vm) { editing = null } }
}

@Composable
fun Editor(e: ContactWithPhones, vm: ContactsViewModel, close: () -> Unit) {
    var name by remember { mutableStateOf(e.contact.name) }
    var relation by remember { mutableStateOf(e.contact.relationship) }
    val numbers = remember {
        mutableStateListOf<String>().apply { addAll(e.phones.map { it.phoneNumber }.ifEmpty { listOf("") }) }
    }
    var confirm by remember { mutableStateOf(false) }
    val valid = numbers.filter { it.any(Char::isDigit) }.map { it.trim() }
    AlertDialog(onDismissRequest = close,
        title = { Text(if (e.contact.contactId == 0L) "New contact" else "Edit contact") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") })
                numbers.forEachIndexed { i, n ->
                    OutlinedTextField(n, { numbers[i] = it }, label = { Text("Phone number") })
                    if (numbers.size > 1) TextButton(onClick = { numbers.removeAt(i) }) { Text("Remove number") }
                }
                TextButton(onClick = { numbers.add("") }) { Text("Add Another Number") }
                OutlinedTextField(relation, { relation = it }, label = { Text("Relationship (optional)") })
                if (e.contact.contactId != 0L) TextButton(onClick = {
                    if (confirm) { vm.delete(e.contact); close() } else confirm = true
                }) { Text(if (confirm) "Tap again to delete" else "Delete") }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && valid.isNotEmpty(), onClick = {
                vm.save(e.contact.copy(name = name.trim(), relationship = relation.trim(),
                    updatedAt = System.currentTimeMillis()), valid)
                close()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Cancel") } })
}
