package com.phoneproof.diagnostics

import com.phoneproof.diagnostics.model.Measurement
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class MeasurementLocaleTest {

    @Test
    fun `decimals use western digits whatever the phone language is`() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            val shown = Measurement.number("k", "label", 12.5).value.display
            assertTrue(shown, shown.contains("12.5"))
        } finally {
            Locale.setDefault(before)
        }
    }
}
