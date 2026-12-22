package com.phoneproof.diagnostics

import com.phoneproof.diagnostics.runner.withPausableTimeout
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PausableTimeoutTest {

    private val isPaused = MutableStateFlow(false)

    @Test
    fun `work inside the limit returns its value`() = runTest {
        assertEquals("ok", withPausableTimeout(1_000, isPaused) { delay(500); "ok" })
    }

    @Test
    fun `work past the limit gives null`() = runTest {
        assertNull(withPausableTimeout<String>(1_000, isPaused) { awaitCancellation() })
    }

    @Test
    fun `time spent waiting for a person does not count`() = runTest {
        val result = withPausableTimeout(1_000, isPaused) {
            isPaused.value = true
            delay(300_000) // someone reading a permission question
            isPaused.value = false
            delay(500)
            "ok"
        }
        assertEquals("ok", result)
    }

    @Test
    fun `the limit applies again after the question is answered`() = runTest {
        assertNull(
            withPausableTimeout<String>(1_000, isPaused) {
                isPaused.value = true
                delay(5_000)
                isPaused.value = false
                awaitCancellation()
            },
        )
    }

    @Test(expected = IllegalStateException::class)
    fun `a failure is passed on`() = runTest {
        withPausableTimeout<String>(1_000, isPaused) { error("boom") }
    }

    @Test
    fun `cancelling from outside is not mistaken for a timeout`() = runTest {
        val outer = async { withPausableTimeout<String>(1_000, isPaused) { awaitCancellation() } }
        runCurrent()
        outer.cancel()
        runCurrent()
        assertTrue(outer.isCancelled)
    }
}
