package com.privateaddressbook

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.privateaddressbook.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.text.DateFormat
import java.util.Date

val FILTERS = listOf("ALL", "FAVOURITES", "RECENTLY ADDED", "RECENTLY EDITED")

fun arrange(list: List<ContactWithPhones>, filter: Int, descending: Boolean): List<ContactWithPhones> {
    val byName = list.sortedBy { it.contact.name.lowercase() }.let { if (descending) it.reversed() else it }
    return when (filter) {
        1 -> byName.filter { it.contact.isFavourite }
        2 -> list.sortedByDescending { it.contact.createdAt }
        3 -> list.sortedByDescending { it.contact.updatedAt }
        else -> byName
    }
}

@Composable
fun FilterBar(filter: Int, descending: Boolean, onFilter: (Int) -> Unit, onSort: () -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        TextButton(onClick = onSort, enabled = filter < 2) { Text(if (descending) "Z–A" else "A–Z") }
        FILTERS.forEachIndexed { i, label ->
            TextButton(onClick = { onFilter(i) }) { Text(if (i == filter) "[ $label ]" else label) }
        }
    }
}

@Composable
fun DialPad(all: List<ContactWithPhones>, dial: (String) -> Unit, save: (String) -> Unit) {
    var number by remember { mutableStateOf("") }
    val matches = if (number.isEmpty()) emptyList() else all.flatMap { c ->
        c.phones.filter { it.normalizedPhoneNumber.contains(normalize(number)) }
            .map { c.contact.name to it.phoneNumber }
    }
    val keys = listOf("1\n ", "2\nABC", "3\nDEF", "4\nGHI", "5\nJKL", "6\nMNO",
        "7\nPQRS", "8\nTUV", "9\nWXYZ", "0\n ", "+\n ", "#\n ")
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(number.ifEmpty { "Enter a number" }, style = MaterialTheme.typography.headlineMedium)
        matches.take(3).forEach { (name, phone) ->
            TextButton(onClick = { dial(phone) }) { Text("$name  $phone") }
        }
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    OutlinedButton(onClick = { number += key.first() },
                        modifier = Modifier.size(96.dp, 64.dp),
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(0.dp)) { Text(key) }
                }
            }
        }
        Row {
            TextButton(onClick = { number = number.dropLast(1) }) { Text("Delete digit") }
            TextButton(onClick = { number = "" }) { Text("Clear") }
        }
        Button(onClick = { dial(number) }, enabled = number.any { it.isDigit() }) { Text("Call") }
        if (number.any { it.isDigit() } && matches.none { normalize(it.second) == normalize(number) })
            TextButton(onClick = { save(number) }) { Text("Save as contact") }
    }
}

private fun csvCell(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
private fun safeText(s: String) = csvCell(if (s.firstOrNull() in listOf('=', '+', '-', '@')) "'$s" else s)

private fun writeCsv(list: List<ContactWithPhones>, out: OutputStream) {
    val count = list.maxOfOrNull { it.phones.size } ?: 1
    val header = listOf("Name", "Relationship") + (1..count).map { "Phone $it" }
    val rows = list.map { c ->
        listOf(safeText(c.contact.name), safeText(c.contact.relationship)) +
            (0 until count).map { csvCell(c.phones.getOrNull(it)?.phoneNumber ?: "") }
    }
    out.write((listOf(header) + rows).joinToString("\r\n") { it.joinToString(",") }.toByteArray())
}

private fun writePdf(list: List<ContactWithPhones>, out: OutputStream) {
    val pdf = PdfDocument()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f }
    val bold = Paint(paint).apply { typeface = Typeface.DEFAULT_BOLD }
    val date = DateFormat.getDateInstance().format(Date())
    var pageNumber = 0
    var page: PdfDocument.Page? = null
    var y = 0f
    fun newPage() {
        page?.let { pdf.finishPage(it) }
        val p = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, ++pageNumber).create())
        page = p
        p.canvas.drawText("ADDRESS BOOK", 40f, 45f, Paint(bold).apply { textSize = 18f })
        p.canvas.drawText("Generated $date    Page $pageNumber", 40f, 65f, paint)
        listOf("No." to 40f, "Name" to 75f, "Phone Number" to 300f, "Relationship" to 445f)
            .forEach { p.canvas.drawText(it.first, it.second, 92f, bold) }
        p.canvas.drawLine(40f, 98f, 555f, 98f, paint)
        y = 116f
    }
    fun wrap(s: String, width: Float): List<String> {
        var rest = s.replace('\n', ' ')
        val lines = mutableListOf<String>()
        while (rest.isNotEmpty()) {
            val n = paint.breakText(rest, true, width, null).coerceAtLeast(1)
            lines.add(rest.take(n)); rest = rest.drop(n)
        }
        return lines
    }
    newPage()
    list.sortedBy { it.contact.name.lowercase() }.forEachIndexed { i, c ->
        val columns = listOf(
            listOf("${i + 1}") to 40f,
            wrap(c.contact.name, 215f) to 75f,
            c.phones.flatMap { wrap(it.phoneNumber, 135f) } to 300f,
            wrap(c.contact.relationship, 110f) to 445f)
        for (line in 0 until columns.maxOf { it.first.size }) {
            if (y > 800f) newPage()
            columns.forEach { (text, x) -> text.getOrNull(line)?.let { page!!.canvas.drawText(it, x, y, paint) } }
            y += 15f
        }
        y += 6f
    }
    pdf.finishPage(page!!)
    try { pdf.writeTo(out) } finally { pdf.close() }
}

@Composable
fun ExportBar(list: List<ContactWithPhones>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    fun export(uri: Uri?, write: (List<ContactWithPhones>, OutputStream) -> Unit) {
        if (uri != null) scope.launch {
            message = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { write(list, it) }
                }
                "Exported ${list.size} contacts. The file is not encrypted."
            }.getOrElse { "Export failed: ${it.message}" }
        }
    }
    val pdf = rememberLauncherForActivityResult(CreateDocument("application/pdf")) { export(it, ::writePdf) }
    val csv = rememberLauncherForActivityResult(CreateDocument("text/csv")) { export(it, ::writeCsv) }
    Row {
        TextButton(onClick = { pdf.launch("address-book.pdf") }, enabled = list.isNotEmpty()) { Text("Export PDF") }
        TextButton(onClick = { csv.launch("contacts.csv") }, enabled = list.isNotEmpty()) { Text("Export CSV") }
    }
    message?.let {
        AlertDialog(onDismissRequest = { message = null }, text = { Text(it) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("OK") } })
    }
}
