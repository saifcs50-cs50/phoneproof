package com.phoneproof.app.run

import android.content.Context
import android.os.Build
import android.util.Log
import com.phoneproof.diagnostics.model.Artifact
import com.phoneproof.diagnostics.model.ArtifactStore
import com.phoneproof.diagnostics.model.DiagnosticRun
import com.phoneproof.diagnostics.model.DiagnosticTest
import com.phoneproof.diagnostics.model.GuidedOutcome
import com.phoneproof.diagnostics.model.GuidedStep
import com.phoneproof.diagnostics.model.InteractionHost
import com.phoneproof.diagnostics.model.PermissionGate
import com.phoneproof.diagnostics.model.RunDepth
import com.phoneproof.diagnostics.model.RunMode
import com.phoneproof.diagnostics.registry.TestCatalogue
import com.phoneproof.diagnostics.runner.DiagnosticRunner
import com.phoneproof.diagnostics.runner.RunProgress
import com.phoneproof.diagnostics.runner.TestOrdering
import com.phoneproof.report.grading.GradeResult
import com.phoneproof.report.grading.GradingEngine
import com.phoneproof.report.model.PhoneProofReport
import com.phoneproof.report.pdf.ReportPdfRenderer
import com.phoneproof.report.security.ReportSigner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.io.File

@Serializable
data class CompletedRun(val run: DiagnosticRun, val grade: GradeResult)

/** What the Run screen needs from the diagnostics and report modules. */
interface DiagnosticEngine {
    /** The checks for [depth], in the order they run. */
    fun checksFor(depth: RunDepth): List<DiagnosticTest>

    suspend fun run(depth: RunDepth, onProgress: (RunProgress) -> Unit): CompletedRun

    /** Signs the run and writes its PDF. */
    suspend fun writeReport(completed: CompletedRun): File
}

class AndroidDiagnosticEngine(
    private val app: Context,
    private val permissions: PermissionGate,
) : DiagnosticEngine {

    override fun checksFor(depth: RunDepth): List<DiagnosticTest> =
        TestOrdering.order(TestCatalogue.automaticTests(depth))

    override suspend fun run(depth: RunDepth, onProgress: (RunProgress) -> Unit): CompletedRun =
        logged("run the checks") {
            val runner = DiagnosticRunner(app, permissions, NoGuidedTests, CacheArtifactStore(app))
            coroutineScope {
                val updates = launch(start = CoroutineStart.UNDISPATCHED) { runner.progress.collect { onProgress(it) } }
                val run = runner.run(checksFor(depth), RunMode.SELLER, depth)
                updates.cancel()
                CompletedRun(run, GradingEngine().grade(run))
            }
        }

    override suspend fun writeReport(completed: CompletedRun): File = logged("write the report") {
        val attestation = ReportSigner(app)
            .attest(completed.run, completed.grade, generatedAtEpochMs = completed.run.finishedAtEpochMs)
        // No shop and no customer: the header falls back to "PhoneProof" and the customer line is left out.
        val report = PhoneProofReport(completed.run, completed.grade, attestation)

        val directory = File(app.filesDir, "reports")
        directory.listFiles()?.forEach { it.delete() }
        val model = Build.MODEL.replace(Regex("[^A-Za-z0-9]+"), "-").trim('-')
        ReportPdfRenderer(app).render(report, File(directory, "PhoneProof-$model.pdf"))
    }

    private suspend fun <T> logged(action: String, block: suspend () -> T): T = try {
        block()
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (error: Exception) {
        Log.e("PhoneProof", "Could not $action", error)
        throw error
    }
}

/** The app has no guided tests yet, and the automatic ones never ask for one. */
private object NoGuidedTests : InteractionHost {
    override suspend fun await(step: GuidedStep): GuidedOutcome =
        GuidedOutcome.Unsupported("Guided tests are not built yet")
}

private class CacheArtifactStore(private val app: Context) : ArtifactStore {
    private val artifacts = mutableListOf<Artifact>()

    override fun newFile(testId: String, extension: String): File =
        File.createTempFile(testId.replace('.', '_'), ".$extension", app.cacheDir)

    override fun register(artifact: Artifact) {
        artifacts += artifact
    }

    override fun all(): List<Artifact> = artifacts.toList()
}
