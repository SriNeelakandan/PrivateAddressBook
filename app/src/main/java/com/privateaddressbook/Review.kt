package com.privateaddressbook

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.privateaddressbook.data.*

private class Entry(val card: VCard, val match: ContactWithPhones?) {
    var choice by mutableStateOf(if (match == null) 2 else 0) // 0 skip, 1 merge, 2 new
    var details by mutableStateOf(false)
    var useName by mutableStateOf(false)
    var useRelation by mutableStateOf(match != null && match.contact.relationship.isEmpty())
    val extra = card.numbers.distinctBy(::matchKey).filter { n ->
        match?.phones?.none { matchKey(it.phoneNumber) == matchKey(n) } ?: true
    }
    val dropped = mutableStateListOf<String>()
}

@Composable
private fun Check(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, onChange); Text(label)
    }
}

@Composable
fun Review(cards: List<VCard>, existing: List<ContactWithPhones>, cancel: () -> Unit,
           confirm: (List<Pair<Contact, List<String>>>) -> Unit) {
    val entries = remember {
        cards.filter { it.numbers.isNotEmpty() }.distinct().map { card ->
            val keys = card.numbers.map(::matchKey).toSet()
            val match = existing.firstOrNull { c -> c.phones.any { matchKey(it.phoneNumber) in keys } }
                ?: existing.firstOrNull { it.contact.name.equals(card.name, true) }
            Entry(card, match)
        }.sortedBy { it.match == null }
    }
    val duplicates = entries.count { it.match != null }
    FullScreen(cancel) {
        Text("Import review", style = MaterialTheme.typography.headlineSmall)
        Text("New: ${entries.size - duplicates}   Possible duplicates: $duplicates   " +
            "Without a number: ${cards.count { it.numbers.isEmpty() }}")
        Text("Only names, numbers and relationship are imported.")
        LazyColumn(Modifier.weight(1f)) {
            itemsIndexed(entries) { _, e ->
                Column {
                    Text(e.card.name, style = MaterialTheme.typography.titleMedium)
                    Text(e.card.numbers.joinToString())
                    val m = e.match
                    if (m != null) {
                        Text("May match: ${m.contact.name}")
                        Row {
                            listOf("Skip", "Merge", "As new").forEachIndexed { i, label ->
                                TextButton(onClick = { e.choice = i }) { Text(if (e.choice == i) "[ $label ]" else label) }
                            }
                            TextButton(onClick = { e.details = !e.details }) { Text("Details") }
                        }
                        if (e.details || e.choice == 1) {
                            Text("Existing: ${m.contact.name} | ${m.contact.relationship.ifEmpty { "-" }} | " +
                                m.phones.joinToString { it.phoneNumber })
                            Text("Imported: ${e.card.name} | ${e.card.relationship.ifEmpty { "-" }} | " +
                                e.card.numbers.joinToString())
                        }
                        if (e.choice == 1) {
                            e.extra.forEach { n ->
                                Check("Add $n", n !in e.dropped) { if (it) e.dropped.remove(n) else e.dropped.add(n) }
                            }
                            if (e.card.name != m.contact.name) Check("Use imported name", e.useName) { e.useName = it }
                            if (e.card.relationship.isNotEmpty() && e.card.relationship != m.contact.relationship)
                                Check("Use imported relationship", e.useRelation) { e.useRelation = it }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
        Row {
            TextButton(onClick = cancel) { Text("Cancel") }
            Button(enabled = entries.any { it.choice != 0 }, onClick = {
                // Two imported entries may merge into the same contact, so changes accumulate.
                val merged = linkedMapOf<Long, Pair<Contact, List<String>>>()
                val added = mutableListOf<Pair<Contact, List<String>>>()
                entries.forEach { e ->
                    val m = e.match
                    if (e.choice == 2) added.add(Contact(name = e.card.name, relationship = e.card.relationship) to e.card.numbers)
                    else if (e.choice == 1 && m != null) {
                        val (old, numbers) = merged[m.contact.contactId]
                            ?: (m.contact to m.phones.map { it.phoneNumber })
                        merged[m.contact.contactId] = old.copy(
                            name = if (e.useName) e.card.name else old.name,
                            relationship = if (e.useRelation && e.card.relationship.isNotEmpty()) e.card.relationship else old.relationship,
                            updatedAt = System.currentTimeMillis()
                        ) to (numbers + e.extra.filter { it !in e.dropped }).distinctBy(::matchKey)
                    }
                }
                confirm(merged.values.toList() + added)
            }) { Text("Import") }
        }
    }
}
