package com.phoneproof.diagnostics

import com.phoneproof.diagnostics.tests.auto.chargeHoldReason
import com.phoneproof.diagnostics.tests.auto.toMilliamps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ChargingReadingTest {

    @Test
    fun `a nearly full or full battery is not judged on charging speed`() {
        assertNotNull(chargeHoldReason(isCharging = true, isFull = false, levelPercent = 80))
        assertNotNull(chargeHoldReason(isCharging = true, isFull = false, levelPercent = 97))
        assertNotNull(chargeHoldReason(isCharging = false, isFull = true, levelPercent = 60))
    }

    @Test
    fun `a phone holding its charge is not judged on charging speed`() {
        assertNotNull(chargeHoldReason(isCharging = false, isFull = false, levelPercent = 50))
    }

    @Test
    fun `a charging phone with room in the battery is judged`() {
        assertNull(chargeHoldReason(isCharging = true, isFull = false, levelPercent = 79))
    }

    @Test
    fun `one large reading shows that every reading is in microamps`() {
        assertEquals(listOf(2000.0, 12.0), toMilliamps(listOf(2_000_000, -12_000)))
    }

    @Test
    fun `small readings are milliamps whatever their sign`() {
        assertEquals(listOf(1800.0, 2100.0), toMilliamps(listOf(-1800, 2100)))
    }

    @Test
    fun `readings that could be either unit are not turned into watts`() {
        assertNull(toMilliamps(listOf(12_000, 11_500)))
    }
}
