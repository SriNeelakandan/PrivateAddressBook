package com.privateaddressbook

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewModelScope
import com.privateaddressbook.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private const val MAX_BYTES = 20 * 1024 * 1024

@Composable
fun TransferBar(vm: ContactsViewModel) {
    val resolver = LocalContext.current.contentResolver
    var review by remember { mutableStateOf<Pair<List<VCard>, List<ContactWithPhones>>?>(null) }
    var csv by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var warn by remember { mutableStateOf(false) }

    fun run(block: suspend () -> Unit) = vm.viewModelScope.launch {
        runCatching { block() }.onFailure { message = "Failed: ${it.message}" }
    }

    suspend fun read(uri: Uri, charset: String): String = withContext(Dispatchers.IO) {
        resolver.openInputStream(uri)!!.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                out.write(buffer, 0, count)
                require(out.size() <= MAX_BYTES) { "File is larger than 20 MB" }
            }
            out.toString(charset)
        }
    }
    suspend fun startReview(cards: List<VCard>) {
        require(cards.any { it.numbers.isNotEmpty() }) { "No contacts with numbers found. Check the file and columns." }
        review = cards to vm.contacts.first()
    }
    val open = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) run { startReview(parseVcf(read(uri, "ISO-8859-1"))) }
    }
    val openCsv = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) run {
            val text = read(uri, "UTF-8").removePrefix("\uFEFF")
            require(text.isNotBlank()) { "The file is empty" }
            csv = text
        }
    }
    val create = rememberLauncherForActivityResult(CreateDocument("text/x-vcard")) { uri ->
        if (uri != null) run {
            val cards = vm.contacts.first().map { c ->
                VCard(c.contact.name, c.contact.relationship, c.phones.map { it.phoneNumber })
            }
            withContext(Dispatchers.IO) {
                resolver.openOutputStream(uri, "wt")!!.use { it.write(writeVcf(cards).toByteArray()) }
            }
            message = "Exported ${cards.size} contacts"
        }
    }

    Row(Modifier.horizontalScroll(rememberScrollState())) {
        TextButton(onClick = { open.launch(arrayOf("*/*")) }) { Text("Import VCF") }
        TextButton(onClick = { openCsv.launch(arrayOf("*/*")) }) { Text("Import CSV") }
        TextButton(onClick = { warn = true }) { Text("Export VCF") }
    }
    if (warn) AlertDialog(onDismissRequest = { warn = false },
        title = { Text("Export is not encrypted") },
        text = { Text("Anyone who can open the file can read your contacts.") },
        confirmButton = { TextButton(onClick = { warn = false; create.launch("contacts.vcf") }) { Text("Export") } },
        dismissButton = { TextButton(onClick = { warn = false }) { Text("Cancel") } })
    csv?.let { text -> Mapping(text, { csv = null }) { cards -> csv = null; run { startReview(cards) } } }
    review?.let { (cards, existing) ->
        Review(cards, existing, { review = null }) { changes ->
            review = null
            run {
                vm.dao.applyImport(changes)
                message = "Added or updated ${changes.size} contacts"
            }
        }
    }
    message?.let {
        AlertDialog(onDismissRequest = { message = null }, text = { Text(it) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } })
    }
}

@Composable
private fun Mapping(text: String, cancel: () -> Unit, done: (List<VCard>) -> Unit) {
    var delimiter by remember { mutableStateOf(guessDelimiter(text)) }
    var header by remember { mutableStateOf(true) }
    val rows = remember(delimiter) { runCatching { parseCsv(text, delimiter) }.getOrDefault(emptyList()) }
    val first = rows.firstOrNull() ?: emptyList()
    val width = rows.maxOfOrNull { it.size } ?: 0
    val roles = remember(delimiter) {
        mutableStateListOf<Int>().apply {
            repeat(width) { i ->
                val h = first.getOrElse(i) { "" }.lowercase()
                add(when {
                    listOf("type", "label", "phonetic", "nick", "file", "organi").any { it in h } -> 0
                    listOf("phone", "mobile", "number", "tel").any { it in h } -> 2
                    "relation" in h -> 3
                    "name" in h -> 1
                    else -> 0
                })
            }
        }
    }
    FullScreen(cancel) {
        Text("Match the columns", style = MaterialTheme.typography.headlineSmall)
        Row {
            TextButton(onClick = {
                val all = listOf(',', ';', '\t', '|')
                delimiter = all[(all.indexOf(delimiter) + 1) % all.size]
            }) { Text("Delimiter: " + if (delimiter == '\t') "Tab" else delimiter.toString()) }
            TextButton(onClick = { header = !header }) { Text(if (header) "Header row: yes" else "Header row: no") }
        }
        if (rows.isEmpty()) Text("Cannot read the file with this delimiter.")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            roles.forEachIndexed { i, role ->
                val sample = rows.getOrNull(if (header) 1 else 0)?.getOrNull(i) ?: ""
                Text((if (header) first.getOrElse(i) { "" } else "Column ${i + 1}") + ": " + sample)
                OutlinedButton(onClick = { roles[i] = (role + 1) % 4 }) {
                    Text(listOf("Ignore", "Name", "Phone", "Relationship")[role])
                }
            }
        }
        Text("Ignored columns are not imported.")
        Row {
            TextButton(onClick = cancel) { Text("Cancel") }
            Button(enabled = 2 in roles, onClick = { done(csvCards(rows.drop(if (header) 1 else 0), roles)) }) { Text("Preview") }
        }
    }
}
