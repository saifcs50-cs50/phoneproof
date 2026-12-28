package com.phoneproof.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.phoneproof.app.R
import com.phoneproof.app.run.PermissionRequest
import com.phoneproof.app.run.RunUiState

/** What the person can do on the Run screen. */
data class RunActions(
    val onIncludeLongChecks: (Boolean) -> Unit = {},
    val onStart: () -> Unit = {},
    val onStop: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onNewCheck: () -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onAllowPermission: () -> Unit = {},
    val onSkipPermission: () -> Unit = {},
)

/** The whole app: one list of checks that fills in as they run. Takes plain state, so it can be previewed. */
@Composable
fun RunScreen(
    state: RunUiState,
    permissionRequest: PermissionRequest?,
    deviceName: String,
    actions: RunActions,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { StatusBarBackground() },
        bottomBar = {
            when (state) {
                is RunUiState.Idle -> BottomBar { StartButton(actions.onStart) }
                is RunUiState.Running -> BottomBar { RunningControls(state, actions.onStop) }
                is RunUiState.Done -> Unit
            }
        },
    ) { innerPadding ->
        // Side insets go outside the width limit, as in the bottom bar, so both keep the same edges.
        val direction = LocalLayoutDirection.current
        Box(
            Modifier
                .fillMaxSize()
                .padding(
                    start = innerPadding.calculateStartPadding(direction),
                    end = innerPadding.calculateEndPadding(direction),
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            // A new phase starts at the top with its own scroll position and nothing expanded.
            key(state::class) {
                CheckList(
                    state,
                    deviceName,
                    actions,
                    Modifier.widthIn(max = MAX_CONTENT_WIDTH),
                    PaddingValues(
                        top = innerPadding.calculateTopPadding(),
                        bottom = innerPadding.calculateBottomPadding(),
                    ),
                )
            }
        }
    }

    if (permissionRequest != null && !permissionRequest.isSystemDialogOpen) {
        PermissionDialog(permissionRequest, actions)
    }
}

@Composable
private fun CheckList(
    state: RunUiState,
    deviceName: String,
    actions: RunActions,
    modifier: Modifier,
    contentPadding: PaddingValues,
) {
    val listState = rememberLazyListState()
    var expandedIds by rememberSaveable { mutableStateOf(emptyList<String>()) }

    if (state is RunUiState.Running) {
        // Where the list last put itself. Anywhere else means the person scrolled, by touch or with
        // TalkBack, and the list is theirs until they come back to it.
        var followedIndex by rememberSaveable { mutableIntStateOf(0) }
        var followedOffset by rememberSaveable { mutableIntStateOf(0) }
        LaunchedEffect(state.position) {
            val isWhereLeft = listState.firstVisibleItemIndex == followedIndex &&
                listState.firstVisibleItemScrollOffset == followedOffset
            if (isWhereLeft && expandedIds.isEmpty() && !listState.isScrollInProgress) {
                try {
                    listState.animateScrollToItem((state.position - ROWS_KEPT_ABOVE_CURRENT).coerceAtLeast(0))
                } finally {
                    // Also when the next check cuts the animation short.
                    followedIndex = listState.firstVisibleItemIndex
                    followedOffset = listState.firstVisibleItemScrollOffset
                }
            }
        }
    }

    LazyColumn(modifier.fillMaxSize(), listState, contentPadding) {
        item(key = "header") {
            Column {
                when (state) {
                    is RunUiState.Idle -> IdleHeader(state, deviceName, actions.onIncludeLongChecks)
                    is RunUiState.Running -> RunningHeader(deviceName)
                    is RunUiState.Done -> DoneHeader(
                        state, deviceName, actions.onShare, actions.onNewCheck, actions.onOpenSettings,
                    )
                }
            }
        }
        items(state.checks, key = { it.id }) { check ->
            CheckItem(
                check = check,
                isExpanded = check.id in expandedIds,
                onToggle = {
                    expandedIds = if (check.id in expandedIds) expandedIds - check.id else expandedIds + check.id
                },
            )
            HorizontalDivider(Modifier.padding(start = 60.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** Keeps scrolled rows from showing through the clock and status icons. */
@Composable
private fun StatusBarBackground() {
    Box(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsTopHeight(WindowInsets.safeDrawing),
    )
}

@Composable
private fun BottomBar(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(
            Modifier
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                )
                .widthIn(max = MAX_CONTENT_WIDTH)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) { content() }
    }
}

@Composable
private fun StartButton(onStart: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Button(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            onStart()
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) { Text(stringResource(R.string.run_checks)) }
}

@Composable
private fun RunningControls(state: RunUiState.Running, onStop: () -> Unit) {
    // Stacked, the controls would cover half of a phone held sideways.
    val isShort = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < SHORT_WINDOW
    if (isShort) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            RunningPosition(state, Modifier.weight(1f))
            StopButton(state.isStopping, onStop)
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RunningPosition(state)
            StopButton(state.isStopping, onStop, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun RunningPosition(state: RunUiState.Running, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
            Text(
                stringResource(R.string.running_position, state.position, state.total),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                state.currentTitle.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { state.fraction },
            modifier = Modifier.fillMaxWidth(),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }
}

@Composable
private fun StopButton(isStopping: Boolean, onStop: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = onStop, enabled = !isStopping, modifier = modifier.heightIn(min = 48.dp)) {
        Text(
            stringResource(if (isStopping) R.string.stopping else R.string.stop),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PermissionDialog(request: PermissionRequest, actions: RunActions) {
    AlertDialog(
        onDismissRequest = actions.onSkipPermission,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(stringResource(R.string.permission_title, request.accessName)) },
        text = {
            // At large text sizes the dialog is too short for this, so it has to scroll.
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                request.reason?.let { Text(it) }
                Text(stringResource(R.string.permission_skip_note))
            }
        },
        confirmButton = {
            TextButton(onClick = actions.onAllowPermission) { Text(stringResource(R.string.permission_continue)) }
        },
        dismissButton = {
            TextButton(onClick = actions.onSkipPermission) { Text(stringResource(R.string.permission_skip)) }
        },
    )
}

private val MAX_CONTENT_WIDTH = 600.dp
private val SHORT_WINDOW = 480.dp
private const val ROWS_KEPT_ABOVE_CURRENT = 2
