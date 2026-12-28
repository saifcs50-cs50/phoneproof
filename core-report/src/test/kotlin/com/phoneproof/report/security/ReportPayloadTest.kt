package com.phoneproof.report.security

import com.phoneproof.diagnostics.model.Category
import com.phoneproof.diagnostics.model.DiagnosticRun
import com.phoneproof.diagnostics.model.Measurement
import com.phoneproof.diagnostics.model.MeasurementConfidence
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
        val signed = "{\"key\":\"battery.health_pct\",\"label\":\"Health\",\"value\":" +
            "{\"type\":\"com.phoneproof.diagnostics.model.MeasuredValue.Num\",\"value\":90.0},\"unit\":\"%\"}"
        assertEquals(
            "phoneproof.v2\nreport=r1\ngenerated=1000\nfingerprint=abc\nrunId=run1\n" +
                "mode=${RunMode.entries.first().name}\ndepth=QUICK\ngrade=B\nscore=85\nconfidence=69\n" +
                "test:a.skipped=UNSUPPORTED\ntest:battery.health=PASS;$signed\n",
            payload(records),
        )
    }

    @Test
    fun `record order does not matter`() {
        assertEquals(payload(records), payload(records.reversed()))
    }

    private fun payloadOf(measurement: Measurement) =
        payload(listOf(record("thermal", TestResult.Pass("fine", listOf(measurement)))))

    @Test
    fun `changing a chart sample that keeps the count, minimum and maximum changes the signed text`() {
        val signed = Measurement.series("thermal.curve", "Curve", listOf(10.0, 30.0, 20.0, 40.0))
        val edited = Measurement.series("thermal.curve", "Curve", listOf(10.0, 20.0, 30.0, 40.0))

        assertNotEquals(payloadOf(signed), payloadOf(edited))
    }

    @Test
    fun `changing a unit, a confidence or a digit past the second decimal changes the signed text`() {
        val signed = health.single()

        assertNotEquals(payloadOf(signed), payloadOf(signed.copy(unit = "mAh")))
        assertNotEquals(payloadOf(signed), payloadOf(signed.withConfidence(MeasurementConfidence.LOW)))
        assertNotEquals(payloadOf(signed), payloadOf(Measurement.number("battery.health_pct", "Health", 90.001, unit = "%")))
    }

    @Test
    fun `a value that is not a number can still be signed`() {
        payloadOf(Measurement.number("battery.health_pct", "Health", Double.NaN))
    }

    @Test
    fun `changing a verdict changes the signed text`() {
        val forged = listOf(record("battery.health", TestResult.Fail("worn", health)), records[1])

        assertNotEquals(payload(records), payload(forged))
    }
}
