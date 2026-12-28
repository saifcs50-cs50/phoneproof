package com.phoneproof.app.run

import com.phoneproof.diagnostics.model.DiagnosticRun
import com.phoneproof.diagnostics.model.DiagnosticTest
import com.phoneproof.diagnostics.model.SkipReason
import com.phoneproof.diagnostics.model.TestRecord
import com.phoneproof.diagnostics.model.TestResult
import com.phoneproof.diagnostics.runner.RunProgress
import com.phoneproof.report.grading.Grade
import com.phoneproof.report.grading.GradeResult

/** Everything the Run screen can show. The list of checks stays; what is known about them grows. */
sealed interface RunUiState {
    val checks: List<CheckRow>

    data class Idle(
        override val checks: List<CheckRow>,
        val includeLongChecks: Boolean = false,
        val notice: RunNotice? = null,
    ) : RunUiState

    data class Running(
        override val checks: List<CheckRow>,
        val currentTitle: String?,
        val position: Int,
        val total: Int,
        val fraction: Float,
        val isStopping: Boolean = false,
    ) : RunUiState

    data class Done(
        override val checks: List<CheckRow>,
        /** Null when no check produced a reading, so there is nothing to grade. */
        val summary: RunSummary?,
        val hasRefusedPermission: Boolean,
        val isPreparingReport: Boolean = false,
        val reportFailed: Boolean = false,
    ) : RunUiState
}

enum class RunNotice { STOPPED, FAILED }

enum class CheckStatus { WAITING, RUNNING, PASSED, WARNING, FAILED, SKIPPED, NOT_AVAILABLE, ERROR }

data class ReadingLine(val label: String, val value: String, val note: String? = null)

data class CheckRow(
    val id: String,
    val title: String,
    val status: CheckStatus,
    val summary: String? = null,
    val readings: List<ReadingLine> = emptyList(),
    val notes: List<String> = emptyList(),
    val wasRefused: Boolean = false,
) {
    val hasDetails: Boolean get() = readings.isNotEmpty() || notes.isNotEmpty()
}

data class RunSummary(
    val grade: Grade,
    val score: Int,
    val coveragePercent: Int,
    val ranCount: Int,
    val totalCount: Int,
    val capReason: String?,
    val notCovered: List<String>,
)

internal fun waitingRows(checks: List<DiagnosticTest>): List<CheckRow> = checks.map { check ->
    CheckRow(
        id = check.id,
        title = check.title,
        status = CheckStatus.WAITING,
        summary = check.accessName()?.let { "Asks for $it" },
    )
}

internal fun runningState(checks: List<DiagnosticTest>, progress: RunProgress): RunUiState.Running {
    val records = progress.records.associateBy { it.testId }
    val rows = checks.map { check ->
        val record = records[check.id]
        when {
            record != null -> finishedRow(check, record)
            check.id == progress.currentTestId -> CheckRow(
                check.id, check.title, CheckStatus.RUNNING,
                summary = progress.stepMessage.ifBlank { null },
            )
            else -> CheckRow(check.id, check.title, CheckStatus.WAITING)
        }
    }
    return RunUiState.Running(
        checks = rows,
        currentTitle = progress.currentTitle,
        position = (progress.currentIndex + 1).coerceAtMost(checks.size),
        total = checks.size,
        fraction = progress.overallFraction,
    )
}

internal fun finishedRow(check: DiagnosticTest, record: TestRecord): CheckRow {
    val result = record.result
    val row = CheckRow(check.id, check.title, CheckStatus.WAITING, result.summary)
    return when (result) {
        is TestResult.Executed -> row.copy(
            status = when (result) {
                is TestResult.Pass -> CheckStatus.PASSED
                is TestResult.Warn -> CheckStatus.WARNING
                is TestResult.Fail -> CheckStatus.FAILED
            },
            readings = result.measurements.map { ReadingLine(it.label, it.display, it.note) },
            notes = result.findings.map { it.message },
        )
        is TestResult.Unsupported -> row.copy(status = CheckStatus.NOT_AVAILABLE)
        is TestResult.Skipped -> when (result.reason) {
            SkipReason.PERMISSION_DENIED -> row.copy(
                status = CheckStatus.SKIPPED,
                summary = "You didn't allow ${check.accessName() ?: "the permission it needs"}, " +
                    "so this wasn't checked.",
                wasRefused = true,
            )
            SkipReason.TIMED_OUT -> row.copy(
                status = CheckStatus.ERROR,
                summary = "This took too long, so it was stopped. There is no result.",
            )
            SkipReason.ERROR -> row.copy(
                status = CheckStatus.ERROR,
                summary = "Something went wrong during this check. There is no result.",
                notes = listOfNotNull(result.detail?.let { "Technical detail: $it" }),
            )
            SkipReason.USER_SKIPPED, SkipReason.PRECONDITION_NOT_MET, SkipReason.ABORTED ->
                row.copy(status = CheckStatus.SKIPPED)
        }
    }
}

internal fun doneState(
    checks: List<DiagnosticTest>,
    run: DiagnosticRun,
    grade: GradeResult,
): RunUiState.Done {
    val rows = checks.mapNotNull { check -> run.record(check.id)?.let { finishedRow(check, it) } }
    return RunUiState.Done(
        checks = rows,
        summary = if (run.executedCount == 0) null else summaryOf(run, grade),
        hasRefusedPermission = rows.any { it.wasRefused },
    )
}

private fun summaryOf(run: DiagnosticRun, grade: GradeResult) = RunSummary(
    grade = grade.grade,
    score = grade.scoreRounded,
    coveragePercent = grade.confidencePercent,
    ranCount = run.executedCount,
    totalCount = run.records.size,
    capReason = grade.cappedBy,
    notCovered = grade.categoryScores
        .filter { it.weight > 0 && it.coverage < 1.0 }
        .map { if (it.hasEvidence) "${it.category.displayName} (partly)" else it.category.displayName },
)

private fun DiagnosticTest.accessName(): String? =
    requiredPermissions.firstOrNull()?.let(PermissionGateway::accessNameFor)
