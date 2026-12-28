package com.phoneproof.diagnostics

import com.phoneproof.diagnostics.model.Measurement
import com.phoneproof.diagnostics.model.TestResult
import com.phoneproof.diagnostics.tests.auto.batteryConditionFindings
import com.phoneproof.diagnostics.tests.auto.batteryWithoutCapacity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryWithoutCapacityTest {

    private val measurements = listOf(Measurement.text("battery.os_health", "OS health flag", "Dead"))

    private fun result(cycles: Int?, temperatureC: Double?, osHealth: String) = batteryWithoutCapacity(
        measurements,
        batteryConditionFindings(cycles, temperatureC, osHealth),
        reason = "This phone hides its charge counter",
    )

    @Test
    fun `a battery Android calls dead fails even with no capacity figure`() {
        val dead = result(cycles = null, temperatureC = 30.0, osHealth = "Dead")

        assertTrue(dead is TestResult.Fail)
        assertEquals(measurements, (dead as TestResult.Fail).measurements)
    }

    @Test
    fun `a high cycle count is still reported as a warning`() {
        assertTrue(result(cycles = 1200, temperatureC = null, osHealth = "Good") is TestResult.Warn)
    }

    @Test
    fun `nothing wrong and no capacity stays unavailable with the reason`() {
        val nothing = result(cycles = 200, temperatureC = 30.0, osHealth = "Unknown")

        assertTrue(nothing is TestResult.Unsupported)
        assertTrue(nothing.summary.contains("hides its charge counter"))
    }
}
