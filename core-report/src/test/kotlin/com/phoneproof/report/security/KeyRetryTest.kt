package com.phoneproof.report.security

import java.security.InvalidKeyException
import java.security.UnrecoverableKeyException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class KeyRetryTest {

    @Test
    fun `a key that cannot be loaded or used is replaced once`() {
        listOf(UnrecoverableKeyException(), InvalidKeyException()).forEach { damage ->
            var discarded = 0

            val result = retryingWithFreshKey({ discarded++ }) {
                if (discarded == 0) throw damage else "signed"
            }

            assertEquals("signed", result)
            assertEquals(1, discarded)
        }
    }

    @Test
    fun `a key that stays broken is reported, not retried for ever`() {
        var discarded = 0

        assertThrows(InvalidKeyException::class.java) {
            retryingWithFreshKey<String>({ discarded++ }) { throw InvalidKeyException() }
        }
        assertEquals(1, discarded)
    }

    @Test
    fun `other failures leave the key alone`() {
        var discarded = 0

        assertThrows(IllegalStateException::class.java) {
            retryingWithFreshKey<String>({ discarded++ }) { error("disk") }
        }
        assertEquals(0, discarded)
    }
}
