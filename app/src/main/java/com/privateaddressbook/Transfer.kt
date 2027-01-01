package com.privateaddressbook

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Row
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

private class Preview(val fresh: List<VCard>, val duplicates: Int, val noNumber: Int)

private const val MAX_BYTES = 20 * 1024 * 1024

@Composable
fun TransferBar(vm: ContactsViewModel) {
    val resolver = LocalContext.current.contentResolver
    var preview by remember { mutableStateOf<Preview?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var warn by remember { mutableStateOf(false) }

    fun run(block: suspend () -> Unit) = vm.viewModelScope.launch {
        runCatching { block() }.onFailure { message = "Failed: ${it.message}" }
    }

    val open = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) run {
            val cards = withContext(Dispatchers.IO) {
                resolver.openInputStream(uri)!!.use { input ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        out.write(buffer, 0, read)
                        require(out.size() <= MAX_BYTES) { "File is larger than 20 MB" }
                    }
                    parseVcf(out.toString("ISO-8859-1"))
                }
            }
            require(cards.isNotEmpty()) { "No contacts found. Is this a VCF file?" }
            val seen = vm.contacts.first().flatMap { it.phones }
                .map { matchKey(it.phoneNumber) }.toHashSet()
            val usable = cards.filter { it.numbers.isNotEmpty() }
            val fresh = usable.filter { card ->
                val keys = card.numbers.map(::matchKey)
                keys.none { it in seen }.also { seen.addAll(keys) }
            }
            preview = Preview(fresh, usable.size - fresh.size, cards.size - usable.size)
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

    Row {
        TextButton(onClick = { open.launch(arrayOf("*/*")) }) { Text("Import VCF") }
        TextButton(onClick = { warn = true }) { Text("Export VCF") }
    }
    if (warn) AlertDialog(onDismissRequest = { warn = false },
        title = { Text("Export is not encrypted") },
        text = { Text("Anyone who can open the file can read your contacts.") },
        confirmButton = { TextButton(onClick = { warn = false; create.launch("contacts.vcf") }) { Text("Export") } },
        dismissButton = { TextButton(onClick = { warn = false }) { Text("Cancel") } })
    preview?.let { p ->
        AlertDialog(onDismissRequest = { preview = null },
            title = { Text("Import preview") },
            text = {
                Text("New: ${p.fresh.size}\nPossible duplicates (skipped): ${p.duplicates}\n" +
                    "Without a number (skipped): ${p.noNumber}\n\n" +
                    p.fresh.take(5).joinToString("\n") { it.name } +
                    "\n\nOnly names, numbers and this app's relationship field are imported.")
            },
            confirmButton = {
                TextButton(enabled = p.fresh.isNotEmpty(), onClick = {
                    preview = null
                    run {
                        vm.dao.importAll(p.fresh)
                        message = "Imported ${p.fresh.size} contacts"
                    }
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { preview = null }) { Text("Cancel") } })
    }
    message?.let {
        AlertDialog(onDismissRequest = { message = null }, text = { Text(it) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } })
    }
}
