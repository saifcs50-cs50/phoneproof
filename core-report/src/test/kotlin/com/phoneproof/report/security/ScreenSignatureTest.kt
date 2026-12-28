package com.phoneproof.report.security

import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenSignatureTest {

    @Test
    fun `rotation and a lower resolution setting do not change the screen signature`() {
        val portrait = DeviceFingerprint.screenSignature(listOf(1080 to 2340, 1440 to 3120))
        val landscape = DeviceFingerprint.screenSignature(listOf(3120 to 1440, 2340 to 1080))

        assertEquals("1440x3120", portrait)
        assertEquals(portrait, landscape)
    }

    @Test
    fun `no modes reads as unknown`() {
        assertEquals("unknown", DeviceFingerprint.screenSignature(emptyList()))
    }
}
