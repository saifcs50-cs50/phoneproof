package com.phoneproof.app.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.phoneproof.app.R
import com.phoneproof.app.run.CheckRow
import com.phoneproof.app.run.CheckStatus
import com.phoneproof.app.run.ReadingLine

/** One check. The same row is used before, during and after a run; only what it knows changes. */
@Composable
internal fun CheckItem(
    check: CheckRow,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val toggleLabel = stringResource(if (isExpanded) R.string.hide_details else R.string.show_details)
    val rowModifier = if (check.hasDetails) {
        Modifier.clickable(onClickLabel = toggleLabel, role = Role.Button, onClick = onToggle)
    } else {
        Modifier.semantics(mergeDescendants = true) {}
    }

    Column(modifier.fillMaxWidth()) {
        Row(
            rowModifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StatusIcon(check.status)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(check.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                if (check.status != CheckStatus.WAITING && check.status != CheckStatus.RUNNING) {
                    Text(
                        stringResource(check.status.label),
                        style = MaterialTheme.typography.labelLarge,
                        color = check.status.color(),
                    )
                }
                check.summary?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (check.hasDetails) {
                Icon(
                    if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.height(titleLineHeight()),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        AnimatedVisibility(visible = isExpanded && check.hasDetails) {
            CheckDetails(check)
        }
    }
}

@Composable
private fun CheckDetails(check: CheckRow) {
    Column(
        Modifier.fillMaxWidth().padding(start = 60.dp, end = 20.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        check.readings.forEach { Reading(it) }
        check.notes.forEach {
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Reading(reading: ReadingLine) {
    val isStacked = LocalDensity.current.fontScale > 1.3f || reading.value.length > 22
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
        if (isStacked) {
            ReadingLabel(reading.label)
            ReadingValue(reading.value)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ReadingLabel(reading.label, Modifier.weight(1f))
                ReadingValue(reading.value, TextAlign.End)
            }
        }
        reading.note?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReadingLabel(label: String, modifier: Modifier = Modifier) = Text(
    label,
    modifier,
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun ReadingValue(value: String, align: TextAlign = TextAlign.Start) = Text(
    value,
    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
    fontWeight = FontWeight.Medium,
    textAlign = align,
)

@Composable
private fun titleLineHeight(): Dp =
    with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() }

@Composable
private fun StatusIcon(status: CheckStatus) {
    // As tall as the title's first line, so the icon stays level with it at any font size.
    Box(Modifier.width(24.dp).height(titleLineHeight()), contentAlignment = Alignment.Center) {
        if (status == CheckStatus.RUNNING) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.5.dp)
        } else {
            val description = stringResource(status.label)
            Icon(
                status.icon,
                contentDescription = description.takeIf { status == CheckStatus.WAITING },
                tint = if (status == CheckStatus.WAITING) MaterialTheme.colorScheme.outline else status.color(),
            )
        }
    }
}

private val CheckStatus.icon: ImageVector
    get() = when (this) {
        CheckStatus.WAITING, CheckStatus.RUNNING -> Icons.Outlined.Circle
        CheckStatus.PASSED -> Icons.Outlined.CheckCircle
        CheckStatus.WARNING -> Icons.Outlined.ErrorOutline
        CheckStatus.FAILED -> Icons.Outlined.HighlightOff
        CheckStatus.SKIPPED -> Icons.Outlined.RemoveCircleOutline
        CheckStatus.NOT_AVAILABLE -> Icons.Outlined.Block
        CheckStatus.ERROR -> Icons.AutoMirrored.Outlined.HelpOutline
    }

@get:StringRes
private val CheckStatus.label: Int
    get() = when (this) {
        CheckStatus.WAITING -> R.string.status_waiting
        CheckStatus.RUNNING -> R.string.status_running
        CheckStatus.PASSED -> R.string.status_passed
        CheckStatus.WARNING -> R.string.status_warning
        CheckStatus.FAILED -> R.string.status_failed
        CheckStatus.SKIPPED -> R.string.status_skipped
        CheckStatus.NOT_AVAILABLE -> R.string.status_not_available
        CheckStatus.ERROR -> R.string.status_error
    }

@Composable
private fun CheckStatus.color(): Color {
    val colors = LocalVerdictColors.current
    return when (this) {
        CheckStatus.PASSED -> colors.passed
        CheckStatus.WARNING -> colors.warning
        CheckStatus.FAILED -> colors.failed
        CheckStatus.WAITING, CheckStatus.RUNNING, CheckStatus.SKIPPED,
        CheckStatus.NOT_AVAILABLE, CheckStatus.ERROR,
        -> colors.neutral
    }
}
