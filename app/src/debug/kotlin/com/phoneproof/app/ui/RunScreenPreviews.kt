package com.phoneproof.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.phoneproof.app.run.CheckRow
import com.phoneproof.app.run.CheckStatus
import com.phoneproof.app.run.PermissionRequest
import com.phoneproof.app.run.ReadingLine
import com.phoneproof.app.run.RunNotice
import com.phoneproof.app.run.RunSummary
import com.phoneproof.app.run.RunUiState
import com.phoneproof.report.grading.Grade

// Made-up states for the ones that are hard to reach on a healthy phone.

private val everyStatus = listOf(
    CheckRow(
        "passed", "Storage speed", CheckStatus.PASSED, "Writes at 418 MB/s",
        readings = listOf(ReadingLine("Sequential write", "418 MB/s", "measured after a sync to flash")),
    ),
    CheckRow(
        "warning", "Battery health", CheckStatus.WARNING, "Worn: about 78% of factory capacity",
        readings = listOf(ReadingLine("Health", "78 %"), ReadingLine("Charge cycles", "612")),
    ),
    CheckRow(
        "failed", "Bootloader and root", CheckStatus.FAILED, "Bootloader is unlocked",
        readings = listOf(ReadingLine("Bootloader", "Unlocked")),
    ),
    CheckRow(
        "refused", "Mobile network", CheckStatus.SKIPPED,
        "You didn't allow phone access, so this wasn't checked.", wasRefused = true,
    ),
    CheckRow("unsupported", "Thermal throttling", CheckStatus.NOT_AVAILABLE, "This phone doesn't share its temperature."),
    CheckRow(
        "error", "Charging", CheckStatus.ERROR, "Something went wrong during this check. There is no result.",
        notes = listOf("Technical detail: IllegalStateException"),
    ),
)

private val capped = RunSummary(
    grade = Grade.F, score = 61, coveragePercent = 52, ranCount = 3, totalCount = 6,
    capReason = "An integrity check failed: the bootloader is unlocked, the phone is rooted, or the phone's " +
        "own startup check failed. This overrides every other result.",
    notCovered = listOf("Touchscreen", "Audio", "Cameras", "Connectivity"),
)

@Composable
private fun Sample(state: RunUiState, request: PermissionRequest? = null) = PhoneProofTheme {
    RunScreen(state, request, deviceName = "Example Phone 5", actions = RunActions())
}

@Preview
@Composable
fun EveryStatusPreview() = Sample(RunUiState.Done(everyStatus, capped, hasRefusedPermission = true))

@Preview
@Composable
fun ReportFailedPreview() =
    Sample(RunUiState.Done(everyStatus, capped, hasRefusedPermission = false, reportFailed = true))

@Preview
@Composable
fun PreparingReportPreview() =
    Sample(RunUiState.Done(everyStatus, capped, hasRefusedPermission = false, isPreparingReport = true))

@Preview
@Composable
fun NoGradePreview() =
    Sample(RunUiState.Done(everyStatus.takeLast(3), summary = null, hasRefusedPermission = true))

@Preview
@Composable
fun FailedNoticePreview() =
    Sample(RunUiState.Idle(everyStatus.map { CheckRow(it.id, it.title, CheckStatus.WAITING) }, notice = RunNotice.FAILED))

@Preview
@Composable
fun StoppingPreview() = Sample(
    RunUiState.Running(
        everyStatus.take(2) + CheckRow("now", "Charging", CheckStatus.RUNNING, "Sampling charge current"),
        currentTitle = "Charging", position = 3, total = 3, fraction = 0.8f, isStopping = true,
    ),
)
