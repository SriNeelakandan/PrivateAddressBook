package com.privateaddressbook

import com.privateaddressbook.data.*
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvTest {
    @Test fun quotedValues() = assertEquals(listOf(listOf("A, B", "say \"hi\"")),
        parseCsv("\"A, B\",\"say \"\"hi\"\"\"\r\n", ','))
    @Test fun mapping() = assertEquals(VCard("A B", "", listOf("1", "2")),
        csvCards(listOf(listOf("A", "B", "1 ::: 2")), listOf(1, 1, 2)).single())
}
