package com.phoneproof.report.security

import com.phoneproof.diagnostics.model.Category
import com.phoneproof.diagnostics.model.DiagnosticRun
import com.phoneproof.diagnostics.model.Measurement
import com.phoneproof.diagnostics.model.RunDepth
import com.phoneproof.diagnostics.model.RunMode
import com.phoneproof.diagnostics.model.TestRecord
import com.phoneproof.diagnostics.model.TestResult
import com.phoneproof.report.grading.Grade
import com.phoneproof.report.grading.GradeResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ReportPayloadTest {

    private fun record(testId: String, result: TestResult) =
        TestRecord(testId, testId, Category.BATTERY, result, 0L, 1L, false)

    private val health = listOf(Measurement.number("battery.health_pct", "Health", 90.0, unit = "%"))

    private val records = listOf(
        record("battery.health", TestResult.Pass("fine", health)),
        record("a.skipped", TestResult.Unsupported("no sensor")),
    )

    private val grade = GradeResult(Grade.B, 84.6, 0.69, emptyList(), emptyList())

    private fun payload(records: List<TestRecord>) = canonicalPayload(
        reportId = "r1",
        generatedAtEpochMs = 1000L,
        fingerprint = "abc",
        run = DiagnosticRun("run1", RunMode.entries.first(), RunDepth.QUICK, 0L, 1L, records),
        grade = grade,
    )

    /** A change here breaks verification of every report signed before it. */
    @Test
    fun `the signed text is fixed`() {
        val display = health.single().value.display
        assertEquals(
            "phoneproof.v1\nreport=r1\ngenerated=1000\nfingerprint=abc\nrunId=run1\n" +
                "mode=${RunMode.entries.first().name}\ndepth=QUICK\ngrade=B\nscore=85\nconfidence=69\n" +
                "test:a.skipped=UNSUPPORTED\ntest:battery.health=PASS;battery.health_pct:$display\n",
            payload(records),
        )
    }

    @Test
    fun `record order does not matter`() {
        assertEquals(payload(records), payload(records.reversed()))
    }

    @Test
    fun `changing a verdict changes the signed text`() {
        val forged = listOf(record("battery.health", TestResult.Fail("worn", health)), records[1])

        assertNotEquals(payload(records), payload(forged))
    }
}
