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
import androidx.compose.foundation.lazy.itemsIndexed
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
    fun star(c: Contact) = viewModelScope.launch { dao.update(c.copy(isFavourite = !c.isFavourite)) }
    fun delete(c: Contact) = viewModelScope.launch { dao.delete(c) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            val prefs = remember { getSharedPreferences("settings", MODE_PRIVATE) }
            var theme by remember { mutableStateOf(prefs.getInt("theme", 0)) }
            RetroTheme(theme) {
                Home(viewModel(), theme) { theme = it; prefs.edit().putInt("theme", it).apply() }
            }
        }
    }
}

@Composable
fun Home(vm: ContactsViewModel, theme: Int, onTheme: (Int) -> Unit) {
    val flow = remember { vm.contacts }
    val all by flow.collectAsState(emptyList())
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<ContactWithPhones?>(null) }
    var calling by remember { mutableStateOf<ContactWithPhones?>(null) }
    var tab by remember { mutableStateOf(0) }
    var filter by remember { mutableStateOf(0) }
    var descending by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<Long?>(null) }
    val context = LocalContext.current
    fun dial(n: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", n, null))) }
    }
    val found = all.filter { c ->
        c.contact.name.contains(query.trim(), true) || c.phones.any {
            normalize(query).isNotEmpty() && it.normalizedPhoneNumber.contains(normalize(query))
        }
    }
    val shown = arrange(found, filter, descending)

    Scaffold(bottomBar = {
        Row(Modifier.fillMaxWidth().navigationBarsPadding(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = { tab = 0 }) { Text("CONTACTS") }
            TextButton(onClick = { tab = 1 }) { Text("DIAL PAD") }
            TextButton(onClick = { tab = 2 }) { Text("SETTINGS") }
        }
    }, floatingActionButton = {
        if (tab == 0) ExtendedFloatingActionButton(onClick = {
            editing = ContactWithPhones(Contact(name = ""), emptyList())
        }) { Text("ADD CONTACT") }
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp)) {
            Masthead()
            if (tab == 1) DialPad(all, ::dial) { n ->
                editing = ContactWithPhones(Contact(name = ""),
                    listOf(ContactPhoneNumber(contactId = 0, phoneNumber = n, normalizedPhoneNumber = n)))
            } else if (tab == 2) {
                Settings(vm, all, theme, onTheme)
            } else {
            FilterBar(filter, descending, { filter = it }, { descending = !descending })
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Search contacts") }, singleLine = true)
            LazyColumn {
                itemsIndexed(shown, key = { _, c -> c.contact.contactId }) { i, c ->
                    Column {
                    if (filter < 2 && (i == 0 || initial(shown[i - 1]) != initial(c))) LetterHeader(initial(c))
                    ListItem(
                        headlineContent = { Text(c.contact.name, fontFamily = FontFamily.Serif) },
                        supportingContent = { Text(c.contact.relationship) },
                        trailingContent = { Row {
                            TextButton(onClick = { vm.star(c.contact) }) { Text(if (c.contact.isFavourite) "★" else "☆") }
                            TextButton(onClick = {
                                if (c.phones.size == 1) dial(c.phones[0].phoneNumber) else calling = c
                            }) { Text("Call") }
                        } },
                        modifier = Modifier.clickable { viewing = c.contact.contactId }
                    )
                    HorizontalDivider()
                    }
                }
            }
            }
        }
    }
    all.find { it.contact.contactId == viewing }?.let { c ->
        Details(c, { viewing = null }, { editing = c }, { vm.star(c.contact) }, ::dial)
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
                RelationshipPicker(relation) { relation = it }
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
