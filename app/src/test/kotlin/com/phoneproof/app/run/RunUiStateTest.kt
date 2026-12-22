package com.phoneproof.app.run

import com.phoneproof.diagnostics.model.Category
import com.phoneproof.diagnostics.model.Finding
import com.phoneproof.diagnostics.model.Measurement
import com.phoneproof.diagnostics.model.Severity
import com.phoneproof.diagnostics.model.SkipReason
import com.phoneproof.diagnostics.model.TestResult
import com.phoneproof.diagnostics.runner.RunProgress
import com.phoneproof.report.grading.Grade
import com.phoneproof.report.grading.GradingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunUiStateTest {

    private val phone = "android.permission.READ_PHONE_STATE"
    private val checks = listOf(FakeCheck("a"), FakeCheck("b", requiredPermissions = listOf(phone)), FakeCheck("c"))

    @Test
    fun `before a run every check waits and says which permission it will ask for`() {
        val rows = waitingRows(checks)

        assertTrue(rows.all { it.status == CheckStatus.WAITING })
        assertNull(rows[0].summary)
        assertEquals("Asks for phone access", rows[1].summary)
    }

    @Test
    fun `a running list shows finished, current and waiting checks`() {
        val state = runningState(
            checks,
            RunProgress(
                started = true, currentTestId = "b", currentTitle = "Check b", currentIndex = 1, total = 3,
                stepFraction = 0.5f, stepMessage = "Reading", records = listOf(record("a", pass("Healthy"))),
            ),
        )

        assertEquals(
            listOf(CheckStatus.PASSED, CheckStatus.RUNNING, CheckStatus.WAITING),
            state.checks.map { it.status },
        )
        assertEquals("Healthy", state.checks[0].summary)
        assertEquals("Reading", state.checks[1].summary)
        assertEquals(2, state.position)
        assertEquals(3, state.total)
        assertEquals(0.5f, state.fraction, 0.001f)
    }

    @Test
    fun `position never runs past the number of checks`() {
        val state = runningState(checks, RunProgress(started = true, finished = true, currentIndex = 3, total = 3))
        assertEquals(3, state.position)
    }

    @Test
    fun `a refused permission is a skip in plain words`() {
        val refused = TestResult.Skipped(SkipReason.PERMISSION_DENIED, "Needs READ_PHONE_STATE permission")
        val row = finishedRow(checks[1], record("b", refused))

        assertEquals(CheckStatus.SKIPPED, row.status)
        assertEquals("You didn't allow phone access, so this wasn't checked.", row.summary)
        assertTrue(row.wasRefused)
    }

    @Test
    fun `a crash is shown as unfinished with the technical reason kept in the details`() {
        val row = finishedRow(checks[0], record("a", TestResult.Skipped(SkipReason.ERROR, "NullPointerException")))

        assertEquals(CheckStatus.ERROR, row.status)
        assertFalse(row.summary!!.contains("NullPointerException"))
        assertTrue(row.notes.any { it.contains("NullPointerException") })
    }

    @Test
    fun `a timeout is shown as unfinished`() {
        val row = finishedRow(checks[0], record("a", TestResult.Skipped(SkipReason.TIMED_OUT, "Exceeded 20s budget")))
        assertEquals(CheckStatus.ERROR, row.status)
        assertEquals("This took too long, so it was stopped. There is no result.", row.summary)
    }

    @Test
    fun `other skips and unsupported checks give the reason the check gave`() {
        val skipped = finishedRow(
            checks[0], record("a", TestResult.Skipped(SkipReason.PRECONDITION_NOT_MET, "Not enough free space")),
        )
        assertEquals(CheckStatus.SKIPPED, skipped.status)
        assertEquals("Not enough free space", skipped.summary)
        assertFalse(skipped.wasRefused)

        val unsupported = finishedRow(checks[0], record("a", TestResult.Unsupported("No NFC chip")))
        assertEquals(CheckStatus.NOT_AVAILABLE, unsupported.status)
        assertEquals("No NFC chip", unsupported.summary)
    }

    @Test
    fun `measurements and findings are kept with the check`() {
        val result = TestResult.Warn(
            "Worn",
            listOf(Measurement.number("k", "Health", 71.0, unit = "%", note = "estimated")),
            listOf(Finding(Severity.MINOR, "Battery is worn")),
        )
        val row = finishedRow(checks[0], record("a", result))

        assertEquals(CheckStatus.WARNING, row.status)
        assertEquals(listOf(ReadingLine("Health", "71 %", "estimated")), row.readings)
        assertEquals(listOf("Battery is worn"), row.notes)
    }

    @Test
    fun `the summary explains a capped grade and names what was not covered`() {
        val run = diagnosticRun(
            record("a", pass()),
            record("b", TestResult.Skipped(SkipReason.PERMISSION_DENIED, null), Category.CONNECTIVITY),
        )
        val state = doneState(checks.take(2), run, GradingEngine().grade(run))
        val summary = state.summary!!

        assertEquals(1, summary.ranCount)
        assertEquals(2, summary.totalCount)
        assertEquals(Grade.D, summary.grade)
        assertEquals(100, summary.score)
        assertEquals(18, summary.coveragePercent)
        assertNotNull(summary.capReason)
        assertTrue("Cameras" in summary.notCovered)
        assertTrue("Connectivity" in summary.notCovered)
        assertFalse("Battery & Charging" in summary.notCovered)
        assertTrue(state.hasRefusedPermission)
    }

    @Test
    fun `a run where nothing worked has no grade to show`() {
        val run = diagnosticRun(record("a", TestResult.Unsupported("no")))
        assertNull(doneState(checks.take(1), run, GradingEngine().grade(run)).summary)
    }
}
