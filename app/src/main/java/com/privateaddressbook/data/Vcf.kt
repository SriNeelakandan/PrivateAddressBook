package com.privateaddressbook.data

import java.io.ByteArrayOutputStream

data class VCard(val name: String, val relationship: String, val numbers: List<String>)

fun matchKey(n: String) = n.filter { it.isDigit() }.takeLast(10)

/** Input must be the file bytes read as ISO-8859-1, so each value can be decoded with its own charset. */
fun parseVcf(text: String): List<VCard> {
    val lines = ArrayList<StringBuilder>()
    for (raw in text.removePrefix("\u00EF\u00BB\u00BF").split(Regex("\r\n|\r|\n"))) {
        val prev = lines.lastOrNull()
        if (prev != null && prev.endsWith("=") &&
            prev.substring(0, prev.indexOf(":").coerceAtLeast(0)).contains("QUOTED-PRINTABLE", true)) {
            prev.setLength(prev.length - 1); prev.append(raw)
        } else if (prev != null && (raw.startsWith(" ") || raw.startsWith("\t"))) {
            prev.append(raw, 1, raw.length)
        } else lines.add(StringBuilder(raw))
    }
    val cards = mutableListOf<VCard>()
    var inside = false
    var fn = ""; var n = ""; var rel = ""
    val tels = mutableListOf<String>()
    for (line in lines.map { it.toString() }) {
        val head = line.substringBefore(':', "").uppercase()
        val key = head.substringBefore(';').substringAfterLast('.')
        val value = line.substringAfter(':', "")
        when {
            key == "BEGIN" && value.trim().equals("VCARD", true) -> {
                inside = true; fn = ""; n = ""; rel = ""; tels.clear()
            }
            !inside -> {}
            key == "END" -> {
                val name = fn.ifBlank { n }.ifBlank { tels.firstOrNull() ?: "" }
                cards.add(VCard(name, rel, tels.distinct()))
                inside = false
            }
            key == "FN" -> fn = unescape(decode(head, value)).trim()
            key == "N" -> {
                val p = decode(head, value).split(Regex("(?<!\\\\);")).map { unescape(it) }
                n = listOf(3, 1, 2, 0, 4).mapNotNull { p.getOrNull(it) }
                    .filter { it.isNotBlank() }.joinToString(" ")
            }
            key == "TEL" -> value.trim().removePrefix("tel:")
                .takeIf { t -> t.any { it.isDigit() } }?.let { tels.add(it) }
            key == "X-RELATIONSHIP" -> rel = unescape(decode(head, value))
        }
    }
    return cards
}

private fun decode(head: String, value: String): String {
    var bytes = value.toByteArray(Charsets.ISO_8859_1)
    if ("QUOTED-PRINTABLE" in head) {
        val out = ByteArrayOutputStream()
        var i = 0
        while (i < value.length) {
            val hex = if (value[i] == '=' && i + 2 < value.length)
                value.substring(i + 1, i + 3).toIntOrNull(16) else null
            if (hex != null) { out.write(hex); i += 3 } else { out.write(value[i].code); i++ }
        }
        bytes = out.toByteArray()
    }
    val charset = head.substringAfter("CHARSET=", "UTF-8").substringBefore(';')
    return String(bytes, runCatching { charset(charset) }.getOrDefault(Charsets.UTF_8))
}

private fun unescape(s: String) = Regex("""\\(.)""").replace(s) {
    val c = it.groupValues[1]
    if (c == "n" || c == "N") "\n" else c
}

private fun escape(s: String) = s.replace("\\", "\\\\").replace("\r", "").replace("\n", "\\n")
    .replace(";", "\\;").replace(",", "\\,")

fun writeVcf(cards: List<VCard>): String = buildString {
    for (c in cards) {
        append("BEGIN:VCARD\r\nVERSION:3.0\r\n")
        append("N:;${escape(c.name)};;;\r\nFN:${escape(c.name)}\r\n")
        c.numbers.forEach { append("TEL;TYPE=CELL:$it\r\n") }
        if (c.relationship.isNotBlank()) append("X-RELATIONSHIP:${escape(c.relationship)}\r\n")
        append("END:VCARD\r\n")
    }
}
