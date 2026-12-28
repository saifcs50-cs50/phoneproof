package com.phoneproof.diagnostics

import com.phoneproof.diagnostics.tests.auto.LockState
import com.phoneproof.diagnostics.tests.auto.classifyStorage
import com.phoneproof.diagnostics.tests.auto.lockStateOf
import com.phoneproof.diagnostics.tests.auto.patchAgeNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class JudgementsTest {

    @Test
    fun `storage tier follows the write speed only`() {
        assertEquals("Fast storage", classifyStorage(301.0))
        assertEquals("Slow storage", classifyStorage(40.0))
    }

    @Test
    fun `patch age counts calendar months`() {
        val today = LocalDate.of(2026, 12, 28)
        assertEquals("Current: patched within the last 6 months", patchAgeNote("2026-06-28", today))
        assertEquals("6 months old", patchAgeNote("2026-06-27", today))
    }

    @Test
    fun `a patch date in the future or unreadable says nothing`() {
        assertNull(patchAgeNote("2027-01-01", LocalDate.of(2026, 12, 28)))
        assertNull(patchAgeNote("soon", LocalDate.of(2026, 12, 28)))
    }

    @Test
    fun `an unlocked property beats a locked one`() {
        assertEquals(LockState.UNLOCKED, lockStateOf("1", "unlocked", "green"))
        assertEquals(LockState.LOCKED, lockStateOf("1", null, null))
        assertEquals(LockState.UNKNOWN, lockStateOf(null, null, null))
    }
}
