package com.phoneproof.diagnostics

import com.phoneproof.diagnostics.model.Severity
import com.phoneproof.diagnostics.tests.auto.ResolutionMatch
import com.phoneproof.diagnostics.tests.auto.compareResolution
import com.phoneproof.diagnostics.tests.auto.mismatchSeverity
import org.junit.Assert.assertEquals
import org.junit.Test

class SpecComparisonTest {

    @Test
    fun `the panel's own resolution matches in either orientation`() {
        assertEquals(ResolutionMatch.SAME, compareResolution(1440 to 3120, 1440 to 3120))
        assertEquals(ResolutionMatch.SAME, compareResolution(1440 to 3120, 3120 to 1440))
    }

    @Test
    fun `an S24 Ultra set to FHD+ or HD+ is not a mismatch`() {
        assertEquals(ResolutionMatch.LOWER_SETTING, compareResolution(1440 to 3120, 1080 to 2340))
        assertEquals(ResolutionMatch.LOWER_SETTING, compareResolution(1440 to 3120, 1560 to 720))
    }

    @Test
    fun `another shape or a higher resolution is a different panel`() {
        assertEquals(ResolutionMatch.DIFFERENT, compareResolution(1440 to 3120, 1080 to 1920))
        assertEquals(ResolutionMatch.DIFFERENT, compareResolution(1080 to 2340, 1440 to 3120))
    }

    @Test
    fun `an unverified row never raises more than a minor mismatch`() {
        assertEquals(Severity.MINOR, mismatchSeverity(Severity.CRITICAL, isRowVerified = false))
        assertEquals(Severity.MINOR, mismatchSeverity(Severity.MAJOR, isRowVerified = false))
        assertEquals(Severity.CRITICAL, mismatchSeverity(Severity.CRITICAL, isRowVerified = true))
    }
}
