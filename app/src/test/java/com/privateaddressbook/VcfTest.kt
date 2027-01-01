package com.privateaddressbook

import com.privateaddressbook.data.*
import org.junit.Assert.assertEquals
import org.junit.Test

class VcfTest {
    @Test fun roundTrip() {
        val card = VCard("A; B, C", "Friend", listOf("+919876543210", "04412345678"))
        assertEquals(listOf(card), parseVcf(writeVcf(listOf(card))))
    }
    @Test fun quotedPrintable21() {
        val text = "BEGIN:VCARD\r\nVERSION:2.1\r\nFN;CHARSET=UTF-8;ENCODING=QUOTED-PRINTABLE:Jos=C3=\r\n=A9\r\nTEL;CELL:12345\r\nEND:VCARD\r\n"
        assertEquals("Jos\u00e9", parseVcf(text).single().name)
    }
    @Test fun garbageGivesNothing() = assertEquals(0, parseVcf("not a vcard").size)
}
