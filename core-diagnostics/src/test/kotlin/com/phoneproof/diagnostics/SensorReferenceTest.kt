package com.phoneproof.diagnostics

import com.phoneproof.diagnostics.catalog.DeviceSpec
import com.phoneproof.diagnostics.model.Severity
import com.phoneproof.diagnostics.tests.auto.missingSensorSeverity
import org.junit.Assert.assertEquals
import org.junit.Test

class SensorReferenceTest {

    private val row = DeviceSpec(model = "X", marketingName = "Budget phone", brand = "b")

    @Test
    fun `a catalogue row that says nothing about sensors proves nothing`() {
        assertEquals(Severity.INFO, missingSensorSeverity(row, "gyroscope", Severity.MAJOR))
        assertEquals(Severity.INFO, missingSensorSeverity(null, "gyroscope", Severity.MAJOR))
    }

    @Test
    fun `a sensor the verified row lists is expected`() {
        val listed = row.copy(sensors = listOf("gyroscope"))

        assertEquals(Severity.MAJOR, missingSensorSeverity(listed, "gyroscope", Severity.MAJOR))
        assertEquals(Severity.INFO, missingSensorSeverity(listed, "proximity", Severity.MINOR))
        assertEquals(Severity.MINOR, missingSensorSeverity(listed.copy(verified = false), "gyroscope", Severity.MAJOR))
    }
}
