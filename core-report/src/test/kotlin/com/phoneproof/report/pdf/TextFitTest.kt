package com.phoneproof.report.pdf

import org.junit.Assert.assertEquals
import org.junit.Test

class TextFitTest {

    /** Every character is 10 units wide. */
    private val measure = { text: String -> text.length * 10f }

    @Test
    fun `leaves text that fits alone`() {
        assertEquals("Bootloader locked", fitToWidth("Bootloader locked", 170f, measure))
    }

    @Test
    fun `cuts a long summary so it stays in its column`() {
        val fitted = fitToWidth("No reference specification for this model", 130f, measure)

        assertEquals("No reference…", fitted)
    }
}
