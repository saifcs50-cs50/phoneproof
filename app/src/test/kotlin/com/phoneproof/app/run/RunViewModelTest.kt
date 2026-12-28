package com.phoneproof.app.run

import com.phoneproof.diagnostics.model.DiagnosticTest
import com.phoneproof.diagnostics.model.RunDepth
import com.phoneproof.diagnostics.runner.RunProgress
import com.phoneproof.report.grading.GradingEngine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class RunViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val engine = FakeEngine()
    private lateinit var viewModel: RunViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        viewModel = RunViewModel(engine, PermissionGateway { false }, dispatcher)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @get:Rule
    val folder = TemporaryFolder()

    private fun storedViewModel() =
        RunViewModel(engine, PermissionGateway { false }, dispatcher, RunStore(File(folder.root, "last.json")))

    @Test
    fun `results survive the app being killed, until New check`() = runTest(dispatcher) {
        val first = storedViewModel()
        first.start()
        engine.gate.complete(Unit)
        runCurrent()
        val finished = first.state.value as RunUiState.Done

        val restarted = storedViewModel()
        assertEquals(finished, restarted.state.value)

        restarted.newCheck()
        assertTrue(storedViewModel().state.value is RunUiState.Idle)
    }

    @Test
    fun `starts idle with the quick checks listed`() {
        val state = viewModel.state.value as RunUiState.Idle
        assertEquals(1, state.checks.size)
        assertFalse(state.includeLongChecks)
        assertNull(state.notice)
    }

    @Test
    fun `including the long checks lists and runs them`() = runTest(dispatcher) {
        viewModel.setIncludeLongChecks(true)
        assertEquals(2, (viewModel.state.value as RunUiState.Idle).checks.size)

        viewModel.start()
        runCurrent()
        assertEquals(RunDepth.STANDARD, engine.lastDepth)
    }

    @Test
    fun `a finished run shows the results`() = runTest(dispatcher) {
        viewModel.start()
        runCurrent()
        assertTrue(viewModel.state.value is RunUiState.Running)

        engine.gate.complete(Unit)
        runCurrent()
        val done = viewModel.state.value as RunUiState.Done
        assertNotNull(done.summary)
        assertEquals(CheckStatus.PASSED, done.checks.single().status)
    }

    @Test
    fun `starting twice runs once`() = runTest(dispatcher) {
        viewModel.start()
        viewModel.start()
        runCurrent()
        assertEquals(1, engine.runs)
    }

    @Test
    fun `stopping waits for the current check and then says nothing was kept`() = runTest(dispatcher) {
        engine.ignoresCancellation = true
        viewModel.start()
        runCurrent()

        viewModel.stop()
        runCurrent()
        assertTrue((viewModel.state.value as RunUiState.Running).isStopping)

        engine.gate.complete(Unit)
        runCurrent()
        assertEquals(RunNotice.STOPPED, (viewModel.state.value as RunUiState.Idle).notice)
    }

    @Test
    fun `an engine failure returns to idle and says so`() = runTest(dispatcher) {
        engine.failure = IllegalStateException("boom")
        viewModel.start()
        runCurrent()
        assertEquals(RunNotice.FAILED, (viewModel.state.value as RunUiState.Idle).notice)
    }

    @Test
    fun `sharing writes the report once and hands it over once`() = runTest(dispatcher) {
        finishRun()
        viewModel.shareReport()
        assertTrue((viewModel.state.value as RunUiState.Done).isPreparingReport)
        viewModel.shareReport()
        runCurrent()

        assertFalse((viewModel.state.value as RunUiState.Done).isPreparingReport)
        assertEquals(engine.report, viewModel.reportToShare.value)
        viewModel.onReportShared()
        assertNull(viewModel.reportToShare.value)

        viewModel.shareReport()
        runCurrent()
        assertEquals(engine.report, viewModel.reportToShare.value)
        assertEquals(1, engine.reportsWritten)
    }

    @Test
    fun `a report that cannot be written keeps the results and says so`() = runTest(dispatcher) {
        finishRun()
        engine.failure = IllegalStateException("disk full")
        viewModel.shareReport()
        runCurrent()

        val done = viewModel.state.value as RunUiState.Done
        assertTrue(done.reportFailed)
        assertNotNull(done.summary)
        assertNull(viewModel.reportToShare.value)
    }

    @Test
    fun `a new check goes back to idle and forgets the old report`() = runTest(dispatcher) {
        finishRun()
        viewModel.shareReport()
        runCurrent()
        viewModel.newCheck()

        assertTrue(viewModel.state.value is RunUiState.Idle)
        assertNull(viewModel.reportToShare.value)
        finishRun()
        viewModel.shareReport()
        runCurrent()
        assertEquals(2, engine.reportsWritten)
    }

    private fun kotlinx.coroutines.test.TestScope.finishRun() {
        engine.gate.complete(Unit)
        viewModel.start()
        runCurrent()
    }

    private class FakeEngine : DiagnosticEngine {
        val gate = CompletableDeferred<Unit>()
        val report: File = File.createTempFile("report", ".pdf").apply { deleteOnExit() }
        var failure: Exception? = null
        var ignoresCancellation = false
        var runs = 0
        var reportsWritten = 0
        var lastDepth: RunDepth? = null

        override fun checksFor(depth: RunDepth): List<DiagnosticTest> =
            listOf(FakeCheck("a"), FakeCheck("long")).take(if (depth == RunDepth.QUICK) 1 else 2)

        override suspend fun run(depth: RunDepth, onProgress: (RunProgress) -> Unit): CompletedRun {
            runs++
            lastDepth = depth
            failure?.let { throw it }
            onProgress(RunProgress(started = true, currentTestId = "a", total = 1))
            if (ignoresCancellation) withContext(NonCancellable) { gate.await() } else gate.await()
            val run = diagnosticRun(record("a", pass()))
            return CompletedRun(run, GradingEngine().grade(run))
        }

        override suspend fun writeReport(completed: CompletedRun): File {
            failure?.let { throw it }
            reportsWritten++
            return report
        }
    }
}
