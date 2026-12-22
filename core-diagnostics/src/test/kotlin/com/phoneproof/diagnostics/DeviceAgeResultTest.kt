package com.phoneproof.diagnostics

import com.phoneproof.diagnostics.model.Severity
import com.phoneproof.diagnostics.model.TestResult
import com.phoneproof.diagnostics.tests.auto.AgeSignals
import com.phoneproof.diagnostics.tests.auto.DeviceAgeTest
import com.phoneproof.diagnostics.tests.auto.deviceAgeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class DeviceAgeResultTest {

    private val now = epoch(2026, 12, 22)

    private fun epoch(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun signals(
        firmwareBuilt: Long? = null,
        securityPatch: Long? = null,
        firstAppInstall: Long? = null,
        launchYear: Int? = null,
    ) = AgeSignals(now, firmwareBuilt, securityPatch, firstAppInstall, launchYear)

    @Test
    fun `update dates alone say nothing about age`() {
        val result = deviceAgeResult(
            signals(firmwareBuilt = epoch(2026, 11, 20), securityPatch = epoch(2026, 10, 20)),
        )

        assertTrue(result is TestResult.Unsupported)
        assertTrue(result.summary, result.summary.contains("Oct 2026"))
        assertFalse(result.summary, result.summary.contains("years old"))
    }

    @Test
    fun `no signals at all is unsupported`() {
        assertTrue(deviceAgeResult(signals()) is TestResult.Unsupported)
    }

    @Test
    fun `the oldest app install is a lower bound`() {
        val result = deviceAgeResult(
            signals(securityPatch = epoch(2020, 1, 1), firstAppInstall = epoch(2025, 10, 1)),
        ) as TestResult.Pass

        assertEquals("In use for at least 14 months", result.summary)
        assertTrue(result.measurements.any { it.key == DeviceAgeTest.KEY_MIN_MONTHS && it.display == "14 months" })
        assertTrue(result.measurements.none { it.key == DeviceAgeTest.KEY_MAX_MONTHS })
    }

    @Test
    fun `an app installed this month cannot separate a new phone from a reset one`() {
        val result = deviceAgeResult(signals(firstAppInstall = epoch(2026, 12, 20)))

        assertTrue(result is TestResult.Unsupported)
        assertTrue(result.summary, result.summary.contains("reset"))
    }

    @Test
    fun `the model launch year is only an upper bound`() {
        val result = deviceAgeResult(signals(launchYear = 2024)) as TestResult.Pass

        assertEquals("No older than 3 years, because this model came out in 2024", result.summary)
        assertTrue(result.measurements.none { it.key == DeviceAgeTest.KEY_MIN_MONTHS })
    }

    @Test
    fun `both bounds are reported together`() {
        val result = deviceAgeResult(
            signals(firstAppInstall = epoch(2025, 10, 1), launchYear = 2024),
        )
        assertEquals("In use for at least 14 months, and no older than 3 years", result.summary)
    }

    @Test
    fun `an install dated before the model existed is a wrong clock and is ignored`() {
        val result = deviceAgeResult(
            signals(firstAppInstall = epoch(2019, 1, 1), launchYear = 2024),
        ) as TestResult.Pass
        assertTrue(result.measurements.none { it.key == DeviceAgeTest.KEY_MIN_MONTHS })
    }

    @Test
    fun `dates in the future are ignored`() {
        assertTrue(
            deviceAgeResult(signals(firstAppInstall = epoch(2027, 3, 1), launchYear = 2028))
                is TestResult.Unsupported,
        )
    }

    @Test
    fun `only a proven long service life raises a finding`() {
        val oldModel = deviceAgeResult(signals(launchYear = 2018)) as TestResult.Pass
        assertTrue(oldModel.findings.none { it.severity == Severity.MINOR })

        val longUse = deviceAgeResult(signals(firstAppInstall = epoch(2021, 6, 1))) as TestResult.Pass
        assertTrue(longUse.findings.any { it.severity == Severity.MINOR })
    }
}
