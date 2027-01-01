package com.privateaddressbook

import com.privateaddressbook.data.normalize
import org.junit.Assert.assertEquals
import org.junit.Test

class NormalizeTest {
    @Test fun keepsPlusAndDigits() = assertEquals("+919876543210", normalize(" +91 98765-43210"))
    @Test fun stripsPunctuation() = assertEquals("04412345678", normalize("(044) 1234 5678"))
}
