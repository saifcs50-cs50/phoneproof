package com.phoneproof.diagnostics

import com.phoneproof.diagnostics.model.MeasurementConfidence
import com.phoneproof.diagnostics.tests.auto.batteryHealthSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class BatterySummaryTest {

    @Test
    fun `a low confidence figure reads as an estimate`() {
        assertEquals("about 100% (estimate)", batteryHealthSummary(100.0, MeasurementConfidence.LOW))
    }

    @Test
    fun `a trusted figure states its confidence`() {
        assertEquals(
            "87% of factory capacity (high confidence)",
            batteryHealthSummary(87.6, MeasurementConfidence.HIGH),
        )
    }

    @Test
    fun `a disproved figure is not shown`() {
        assertEquals(
            "Not reliably measurable on this device",
            batteryHealthSummary(41.0, MeasurementConfidence.CONTRADICTED),
        )
    }
}
