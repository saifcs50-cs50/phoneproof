package com.phoneproof.app.run

import com.phoneproof.diagnostics.model.Category
import com.phoneproof.diagnostics.model.DiagnosticRun
import com.phoneproof.diagnostics.model.DiagnosticTest
import com.phoneproof.diagnostics.model.Measurement
import com.phoneproof.diagnostics.model.RunDepth
import com.phoneproof.diagnostics.model.RunMode
import com.phoneproof.diagnostics.model.TestContext
import com.phoneproof.diagnostics.model.TestRecord
import com.phoneproof.diagnostics.model.TestResult

internal class FakeCheck(
    override val id: String,
    override val category: Category = Category.BATTERY,
    override val requiredPermissions: List<String> = emptyList(),
) : DiagnosticTest {
    override val title = "Check $id"
    override suspend fun run(ctx: TestContext): TestResult = error("not used")
}

internal fun pass(summary: String = "Fine") =
    TestResult.Pass(summary, listOf(Measurement.number("k", "Capacity", 4000.0, unit = "mAh")))

internal fun record(id: String, result: TestResult, category: Category = Category.BATTERY) =
    TestRecord(id, "Check $id", category, result, startedAtEpochMs = 0, durationMs = 1, guided = false)

internal fun diagnosticRun(vararg records: TestRecord) =
    DiagnosticRun("run", RunMode.SELLER, RunDepth.QUICK, 0, 1, records.toList())
