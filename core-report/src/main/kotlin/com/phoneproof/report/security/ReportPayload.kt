package com.phoneproof.report.security

import com.phoneproof.diagnostics.model.DiagnosticRun
import com.phoneproof.diagnostics.model.TestResult
import com.phoneproof.report.grading.GradeResult

/**
 * Deterministic serialisation of everything that must not change after signing.
 *
 * Per-test verdicts and the measurements behind the grade are all included, so changing a single
 * Fail to a Pass in the report data invalidates the signature. Finding texts, photos, shop
 * branding and customer details are not covered.
 */
internal fun canonicalPayload(
    reportId: String,
    generatedAtEpochMs: Long,
    fingerprint: String,
    run: DiagnosticRun,
    grade: GradeResult,
): String = buildString {
    append("phoneproof.v1\n")
    append("report=").append(reportId).append('\n')
    append("generated=").append(generatedAtEpochMs).append('\n')
    append("fingerprint=").append(fingerprint).append('\n')
    append("runId=").append(run.runId).append('\n')
    append("mode=").append(run.mode.name).append('\n')
    append("depth=").append(run.depth.name).append('\n')
    append("grade=").append(grade.grade.letter).append('\n')
    append("score=").append(Math.round(grade.score)).append('\n')
    append("confidence=").append(grade.confidencePercent).append('\n')

    run.records.sortedBy { it.testId }.forEach { record ->
        append("test:").append(record.testId).append('=')
        append(
            when (record.result) {
                is TestResult.Pass -> "PASS"
                is TestResult.Warn -> "WARN"
                is TestResult.Fail -> "FAIL"
                is TestResult.Skipped -> "SKIP"
                is TestResult.Unsupported -> "UNSUPPORTED"
            },
        )
        record.measurements.sortedBy { it.key }.forEach { measurement ->
            append(';').append(measurement.key).append(':').append(measurement.value.display)
        }
        append('\n')
    }
}
