package com.phoneproof.app.run

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PermissionGatewayTest {

    private val location = "android.permission.ACCESS_FINE_LOCATION"
    private val granted = mutableSetOf<String>()
    private val gateway = PermissionGateway { it in granted }

    @Test
    fun `asks with a reason and requests coarse location alongside precise`() = runTest {
        val answer = async { gateway.request(location, "To find satellites") }
        runCurrent()

        val pending = gateway.pending.value!!
        assertEquals("location", pending.accessName)
        assertEquals("To find satellites", pending.reason)
        assertEquals(listOf(location, "android.permission.ACCESS_COARSE_LOCATION"), pending.permissions)

        granted += location
        gateway.onSystemDialogClosed()
        assertTrue(answer.await())
        assertNull(gateway.pending.value)
    }

    /** A second launch while Android's dialog is opening comes back at once as a refusal. */
    @Test
    fun `a double tap on Continue opens the system dialog once`() = runTest {
        assertFalse(gateway.onSystemDialogOpened())
        val answer = async { gateway.request(location, null) }
        runCurrent()

        assertTrue(gateway.onSystemDialogOpened())
        assertFalse(gateway.onSystemDialogOpened())
        gateway.decline()
        answer.await()
    }

    @Test
    fun `declining before the system dialog is a refusal`() = runTest {
        val answer = async { gateway.request(location, null) }
        runCurrent()
        gateway.decline()
        assertFalse(answer.await())
    }

    @Test
    fun `approximate location only is still a refusal`() = runTest {
        val answer = async { gateway.request(location, null) }
        runCurrent()
        granted += "android.permission.ACCESS_COARSE_LOCATION"
        gateway.onSystemDialogClosed()
        assertFalse(answer.await())
    }

    @Test
    fun `our explanation hides once the system dialog is up`() = runTest {
        val answer = async { gateway.request(location, null) }
        runCurrent()
        assertFalse(gateway.pending.value!!.isSystemDialogOpen)
        gateway.onSystemDialogOpened()
        assertTrue(gateway.pending.value!!.isSystemDialogOpen)
        gateway.decline()
        answer.await()
    }

    @Test
    fun `a refusal is remembered until the next run`() = runTest {
        val first = async { gateway.request(location, null) }
        runCurrent()
        gateway.decline()
        assertFalse(first.await())

        assertFalse(gateway.request(location, null)) // answered without asking again
        assertNull(gateway.pending.value)

        gateway.onRunStarted()
        val nextRun = async { gateway.request(location, null) }
        runCurrent()
        assertTrue(gateway.pending.value != null)
        gateway.decline()
        nextRun.await()
    }

    @Test
    fun `cancelling the run clears the question`() = runTest {
        val answer = async { gateway.request(location, null) }
        runCurrent()
        answer.cancel()
        runCurrent()
        assertNull(gateway.pending.value)
        gateway.onSystemDialogClosed() // a late answer must not crash
    }
}
