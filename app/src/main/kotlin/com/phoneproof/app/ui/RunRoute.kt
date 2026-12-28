package com.phoneproof.app.ui

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.phoneproof.app.run.RunUiState
import com.phoneproof.app.run.RunViewModel
import java.io.File

/** Connects [RunScreen] to the view model, the permission dialog, the share sheet and the screen lock. */
@Composable
fun RunRoute() {
    val context = LocalContext.current
    val viewModel: RunViewModel = viewModel(factory = RunViewModel.factory(context))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val permissionRequest by viewModel.permissions.pending.collectAsStateWithLifecycle()
    val reportToShare by viewModel.reportToShare.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.permissions.onSystemDialogClosed() }

    LaunchedEffect(reportToShare) {
        reportToShare?.let {
            context.shareReport(it)
            viewModel.onReportShared()
        }
    }

    // Off while a question waits for its answer, or an unattended phone would stay lit until flat.
    KeepScreenOn(isOn = state is RunUiState.Running && permissionRequest == null)

    // Before Android 12, Back closes the Activity and takes a run in progress with it.
    BackHandler(enabled = state !is RunUiState.Idle) { (context as? Activity)?.moveTaskToBack(true) }

    RunScreen(
        state = state,
        permissionRequest = permissionRequest,
        deviceName = deviceName(),
        actions = RunActions(
            onIncludeLongChecks = viewModel::setIncludeLongChecks,
            onStart = viewModel::start,
            onStop = viewModel::stop,
            onShare = viewModel::shareReport,
            onNewCheck = viewModel::newCheck,
            onOpenSettings = context::openAppSettings,
            onAllowPermission = {
                permissionRequest?.let {
                    if (viewModel.permissions.onSystemDialogOpened()) permissionLauncher.launch(it.permissions.toTypedArray())
                }
            },
            onSkipPermission = viewModel.permissions::decline,
        ),
    )
}

/** Some readings, such as the Wi-Fi list, come back empty once the screen turns off. */
@Composable
private fun KeepScreenOn(isOn: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, isOn) {
        view.keepScreenOn = isOn
        onDispose { view.keepScreenOn = false }
    }
}

private fun Context.shareReport(report: File) {
    val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", report)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/pdf")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(report.name, uri)
    startActivity(Intent.createChooser(send, null))
}

private fun Context.openAppSettings() = startActivity(
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
)

private fun deviceName(): String {
    val maker = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
    return if (Build.MODEL.startsWith(maker, ignoreCase = true)) Build.MODEL else "$maker ${Build.MODEL}"
}
