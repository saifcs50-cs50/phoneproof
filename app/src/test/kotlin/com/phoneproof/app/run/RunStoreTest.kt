package com.phoneproof.app.run

import com.phoneproof.diagnostics.model.Category
import com.phoneproof.diagnostics.model.Finding
import com.phoneproof.diagnostics.model.MeasuredValue
import com.phoneproof.diagnostics.model.Measurement
import com.phoneproof.diagnostics.model.Severity
import com.phoneproof.diagnostics.model.SkipReason
import com.phoneproof.diagnostics.model.TestResult
import com.phoneproof.report.grading.GradingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RunStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val store by lazy { RunStore(File(folder.root, "run/last.json")) }

    @Test
    fun `every kind of result comes back as it was saved`() {
        val readings = listOf(
            Measurement.series("s", "Series", listOf(1.0, Double.NaN)),
            Measurement.grid("g", "Grid", 1, 2, listOf(0, 1)),
            Measurement.table("t", "Table", listOf(MeasuredValue.Table.Row("a", "b"))),
            Measurement.flag("f", "Flag", true),
        )
        val run = diagnosticRun(
            record("pass", pass()),
            record("warn", TestResult.Warn("worn", readings, listOf(Finding(Severity.MINOR, "note", "f")))),
            record("fail", TestResult.Fail("bad", readings, listOf(Finding(Severity.MAJOR, "broken"))), Category.INTEGRITY),
            record("skip", TestResult.Skipped(SkipReason.PERMISSION_DENIED)),
            record("none", TestResult.Unsupported("no sensor")),
        )
        val completed = CompletedRun(run, GradingEngine().grade(run))

        store.save(completed)

        assertEquals(completed, store.load())
    }

    @Test
    fun `a damaged or missing file is no run`() {
        assertNull(store.load())
        File(folder.root, "run").mkdirs()
        File(folder.root, "run/last.json").writeText("{\"run\":")
        assertNull(store.load())
    }
}
