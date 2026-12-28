package com.phoneproof.app.run

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.phoneproof.diagnostics.model.RunDepth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Owns the run, so it carries on through a rotation. */
class RunViewModel(
    private val engine: DiagnosticEngine,
    val permissions: PermissionGateway,
    private val worker: CoroutineDispatcher = Dispatchers.Default,
    private val store: RunStore? = null,
) : ViewModel() {

    private val _state = MutableStateFlow<RunUiState>(idle(includeLongChecks = false))
    val state: StateFlow<RunUiState> = _state.asStateFlow()

    private val _reportToShare = MutableStateFlow<File?>(null)

    /** A finished PDF waiting for the share sheet. The screen calls [onReportShared] once it is open. */
    val reportToShare: StateFlow<File?> = _reportToShare.asStateFlow()

    private var runJob: Job? = null
    private var completed: CompletedRun? = null
    private var report: File? = null

    init {
        store?.load()?.let {
            completed = it
            _state.value = doneState(engine.checksFor(it.run.depth), it.run, it.grade)
        }
    }

    fun setIncludeLongChecks(include: Boolean) {
        if (_state.value is RunUiState.Idle) _state.value = idle(include)
    }

    fun start() {
        val current = _state.value as? RunUiState.Idle ?: return
        val includeLongChecks = current.includeLongChecks
        val depth = depthFor(includeLongChecks)
        val checks = engine.checksFor(depth)

        _state.value = RunUiState.Running(
            waitingRows(checks), currentTitle = null, position = 1, total = checks.size, fraction = 0f,
        )
        permissions.onRunStarted()
        runJob = viewModelScope.launch {
            _state.value = try {
                val result = withContext(worker) {
                    val finished = engine.run(depth) { progress ->
                        _state.update { shown ->
                            if (shown !is RunUiState.Running) shown
                            else runningState(checks, progress).copy(isStopping = shown.isStopping)
                        }
                    }
                    store?.save(finished)
                    finished
                }
                completed = result
                doneState(checks, result.run, result.grade)
            } catch (_: CancellationException) {
                idle(includeLongChecks, RunNotice.STOPPED)
            } catch (_: Exception) {
                idle(includeLongChecks, RunNotice.FAILED)
            }
        }
    }

    /** A check that is busy reading or writing finishes that step first, so this can take a moment. */
    fun stop() {
        _state.update { if (it is RunUiState.Running) it.copy(isStopping = true) else it }
        runJob?.cancel()
    }

    fun shareReport() {
        val done = _state.value as? RunUiState.Done ?: return
        val result = completed ?: return
        if (done.isPreparingReport) return

        report?.takeIf { it.exists() }?.let {
            _reportToShare.value = it
            return
        }
        _state.value = done.copy(isPreparingReport = true, reportFailed = false)
        viewModelScope.launch {
            val file = try {
                withContext(worker) { engine.writeReport(result) }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                null
            }
            report = file
            _reportToShare.value = file
            _state.update {
                if (it is RunUiState.Done) it.copy(isPreparingReport = false, reportFailed = file == null) else it
            }
        }
    }

    fun onReportShared() {
        _reportToShare.value = null
    }

    fun newCheck() {
        val done = _state.value as? RunUiState.Done ?: return
        if (done.isPreparingReport) return
        completed = null
        report = null
        store?.clear()
        _reportToShare.value = null
        _state.value = idle(includeLongChecks = false)
    }

    private fun idle(includeLongChecks: Boolean, notice: RunNotice? = null) = RunUiState.Idle(
        checks = waitingRows(engine.checksFor(depthFor(includeLongChecks))),
        includeLongChecks = includeLongChecks,
        notice = notice,
    )

    private fun depthFor(includeLongChecks: Boolean) =
        if (includeLongChecks) RunDepth.STANDARD else RunDepth.QUICK

    companion object {
        fun factory(context: Context) = viewModelFactory {
            val app = context.applicationContext
            initializer {
                val gateway = PermissionGateway { permission ->
                    app.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
                }
                // noBackupFilesDir: the results must never follow the person to another phone.
                val store = RunStore(File(app.noBackupFilesDir, "last-run.json")) {
                    Log.w("PhoneProof", "Could not keep or read the last run", it)
                }
                RunViewModel(AndroidDiagnosticEngine(app, gateway), gateway, store = store)
            }
        }
    }
}
