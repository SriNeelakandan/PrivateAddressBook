package com.privateaddressbook.data

fun guessDelimiter(text: String): Char =
    listOf(',', ';', '\t', '|').maxByOrNull { d -> text.substringBefore('\n').count { it == d } }!!

fun parseCsv(text: String, delimiter: Char): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var i = 0
    fun endCell() { row.add(cell.toString()); cell.clear() }
    fun endRow() { endCell(); if (row.any { it.isNotBlank() }) rows.add(row); row = mutableListOf() }
    while (i < text.length) {
        val c = text[i]
        if (quoted) {
            if (c != '"') cell.append(c)
            else if (text.getOrNull(i + 1) == '"') { cell.append('"'); i++ }
            else quoted = false
        } else when {
            c == '"' && cell.isEmpty() -> quoted = true
            c == delimiter -> endCell()
            c == '\n' -> endRow()
            c != '\r' -> cell.append(c)
        }
        i++
    }
    require(!quoted) { "A quoted value is never closed" }
    endRow()
    return rows
}

/** roles per column: 0 ignore, 1 name, 2 phone, 3 relationship */
fun csvCards(rows: List<List<String>>, roles: List<Int>): List<VCard> = rows.map { row ->
    fun values(role: Int) = row.indices.filter { roles.getOrNull(it) == role }
        .map { row[it].trim() }.filter { it.isNotEmpty() }
    fun clean(s: String) = if (s.length > 1 && s[0] == '\'' && s[1] in "=+-@") s.drop(1) else s
    val numbers = values(2).flatMap { it.split(":::") }.map { it.trim() }
        .filter { n -> n.any { it.isDigit() } }.distinct()
    val name = values(1).joinToString(" ") { clean(it) }.ifBlank { numbers.firstOrNull() ?: "" }
    VCard(name, values(3).joinToString(", ") { clean(it) }, numbers)
}
