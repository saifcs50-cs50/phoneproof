package com.phoneproof.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.phoneproof.app.R
import com.phoneproof.app.run.RunNotice
import com.phoneproof.app.run.RunSummary
import com.phoneproof.app.run.RunUiState
import com.phoneproof.report.grading.Grade
import com.phoneproof.report.pdf.PdfTheme

@Composable
internal fun IdleHeader(state: RunUiState.Idle, deviceName: String, onIncludeLongChecks: (Boolean) -> Unit) {
    HeaderColumn {
        state.notice?.let { Notice(stringResource(it.message)) }
        ScreenTitle(stringResource(R.string.app_name), deviceName)
        Text(stringResource(R.string.intro), style = MaterialTheme.typography.bodyLarge)
        MutedText(stringResource(R.string.intro_limits))
    }
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(state.includeLongChecks, role = Role.Switch, onValueChange = onIncludeLongChecks)
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.long_checks_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            MutedText(stringResource(R.string.long_checks_text))
        }
        Switch(checked = state.includeLongChecks, onCheckedChange = null)
    }
    SectionHeading(stringResource(R.string.checks_heading))
}

@Composable
internal fun RunningHeader(deviceName: String) {
    HeaderColumn {
        ScreenTitle(stringResource(R.string.running_title), deviceName)
        MutedText(stringResource(R.string.running_hint))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DoneHeader(
    state: RunUiState.Done,
    deviceName: String,
    onShare: () -> Unit,
    onNewCheck: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    // TalkBack reads the pane title when it appears, which is how the end of the run is announced.
    val ended = state.summary?.let { stringResource(R.string.results_pane_title, it.grade.letter, it.score) }
        ?: stringResource(R.string.no_grade_title)
    HeaderColumn(Modifier.semantics { paneTitle = ended }) {
        val summary = state.summary
        if (summary == null) {
            ScreenTitle(stringResource(R.string.no_grade_title), deviceName)
            Text(stringResource(R.string.no_grade_text), style = MaterialTheme.typography.bodyLarge)
        } else {
            GradeSummary(summary, deviceName)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (summary != null) ShareButton(state.isPreparingReport, onShare)
            OutlinedButton(
                onClick = onNewCheck,
                enabled = !state.isPreparingReport,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.new_check)) }
        }
        if (state.reportFailed) {
            Text(
                stringResource(R.string.report_failed),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = LocalVerdictColors.current.failed,
            )
        }
        if (state.hasRefusedPermission) {
            Column {
                MutedText(stringResource(R.string.refused_text))
                TextButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(0.dp),
                ) { Text(stringResource(R.string.open_settings)) }
            }
        }
    }
    SectionHeading(stringResource(R.string.results_heading))
}

@Composable
private fun GradeSummary(summary: RunSummary, deviceName: String) {
    MutedText(deviceName)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        GradeTile(summary.grade)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(R.string.score, summary.score),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            MutedText(stringResource(R.string.ran_count, summary.ranCount, summary.totalCount))
            MutedText(stringResource(R.string.coverage, summary.coveragePercent))
        }
    }
    summary.capReason?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
    if (summary.notCovered.isNotEmpty()) {
        MutedText(stringResource(R.string.not_covered, summary.notCovered.joinToString(", ")))
    }
}

/** The same tile and colour as page 1 of the PDF. */
@Composable
private fun GradeTile(grade: Grade) {
    val background = Color(PdfTheme.gradeColor(grade))
    val description = stringResource(R.string.grade_description, grade.letter)
    Box(
        Modifier
            .size(88.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clearAndSetSemantics {
                contentDescription = description
                heading()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            grade.letter,
            // Sized in dp: the letter already fills the tile, so font scaling would only clip it.
            fontSize = with(LocalDensity.current) { 52.dp.toSp() },
            fontWeight = FontWeight.Bold,
            color = if (background.luminance() > 0.25f) Color(0xFF1A1A1A) else Color.White,
        )
    }
}

@Composable
private fun ShareButton(isPreparing: Boolean, onShare: () -> Unit) {
    Button(onClick = onShare, enabled = !isPreparing, modifier = Modifier.heightIn(min = 48.dp)) {
        if (isPreparing) {
            CircularProgressIndicator(Modifier.size(18.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
        } else {
            Icon(Icons.Filled.Share, contentDescription = null, Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(stringResource(if (isPreparing) R.string.preparing_pdf else R.string.share_pdf))
    }
}

@Composable
private fun HeaderColumn(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
private fun ScreenTitle(title: String, deviceName: String) {
    Column {
        Text(
            title,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
        )
        MutedText(deviceName)
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text,
        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun Notice(text: String) {
    Text(
        text,
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun MutedText(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

private val RunNotice.message: Int
    get() = when (this) {
        RunNotice.STOPPED -> R.string.notice_stopped
        RunNotice.FAILED -> R.string.notice_failed
    }
