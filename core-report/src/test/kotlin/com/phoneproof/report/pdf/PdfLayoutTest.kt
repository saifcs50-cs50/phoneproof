package com.phoneproof.report.pdf

import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfLayoutTest {

    @Test
    fun `a value goes beside its label only when both fit with a gap`() {
        assertTrue(fitsBeside(labelWidth = 100f, valueWidth = 100f, rowWidth = 210f))
        assertFalse(fitsBeside(labelWidth = 100f, valueWidth = 105f, rowWidth = 210f))
    }

    @Test
    fun `points are stated against their category, not the score`() {
        assertEquals("−35 of 100 in Battery & Charging", deductionHeading(35.0, "Battery & Charging"))
    }

    @Test
    fun `small text colours reach 4 point 5 to 1 on white and on the panel`() {
        listOf(PdfTheme.PASS, PdfTheme.WARN, PdfTheme.SKIP, PdfTheme.INK_FAINT).forEach { colour ->
            listOf(0xFFFFFFFF.toInt(), PdfTheme.PANEL).forEach { background ->
                assertTrue(Integer.toHexString(colour), contrast(colour, background) >= 4.5)
            }
        }
    }

    private fun contrast(a: Int, b: Int): Double {
        val (dark, light) = listOf(luminance(a), luminance(b)).sorted()
        return (light + 0.05) / (dark + 0.05)
    }

    private fun luminance(argb: Int): Double {
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }
}
