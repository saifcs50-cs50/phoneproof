package com.phoneproof.report.pdf

import com.phoneproof.diagnostics.model.Measurement
import com.phoneproof.diagnostics.model.MeasurementConfidence
import com.phoneproof.diagnostics.model.TestResult
import com.phoneproof.report.grading.Grade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportCopyTest {

    @Test
    fun `grade labels name the letter and make no sales claim`() {
        Grade.entries.forEach { assertEquals("Grade ${it.letter}", it.label) }
    }

    @Test
    fun `customer name and phone are separated`() {
        assertEquals("Customer: A Buyer · +1 555 0100", customerLine("A Buyer", "+1 555 0100"))
    }

    @Test
    fun `a missing customer field leaves no separator behind`() {
        assertEquals("Customer: A Buyer", customerLine("A Buyer", ""))
        assertEquals("Customer: +1 555 0100", customerLine(" ", "+1 555 0100"))
    }

    private fun battery(confidence: MeasurementConfidence) = TestResult.Warn(
        "summary",
        listOf(Measurement.number("battery.health_pct", "Battery health", 90.0).withConfidence(confidence)),
    )

    @Test
    fun `only a low confidence battery figure counts as an estimate`() {
        assertTrue(isBatteryEstimate(battery(MeasurementConfidence.LOW)))
        assertFalse(isBatteryEstimate(battery(MeasurementConfidence.HIGH)))
    }
}
