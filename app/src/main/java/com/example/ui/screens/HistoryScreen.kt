package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.RunConclusion
import com.example.data.model.RunStatus
import com.example.data.model.WorkflowRun
import com.example.data.model.WorkflowStep
import com.example.ui.components.StatusBadge
import com.example.ui.components.TimeFormatters
import com.example.ui.components.WorkflowStepsList
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTailDeskStatusColors
import com.example.ui.viewmodel.TailDeskUiState
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    uiState: TailDeskUiState,
    onRefresh: () -> Unit,
    onToggleExpand: (Long) -> Unit,
    onRequestStop: (WorkflowRun) -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!uiState.config.isConfigured) {
        EmptyHistoryState(
            title = stringResource(R.string.history_empty_title),
            subtitle = stringResource(R.string.history_not_configured),
            showSettingsCta = true,
            onNavigateToSettings = onNavigateToSettings,
            modifier = modifier
        )
        return
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        if (uiState.runs.isEmpty() && !uiState.isRefreshing) {
            EmptyHistoryState(
                title = stringResource(R.string.history_empty_title),
                subtitle = stringResource(R.string.history_empty_subtitle),
                showSettingsCta = false,
                onNavigateToSettings = onNavigateToSettings
            )
        } else {
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                ) {
                    items(uiState.runs, key = { it.id }) { run ->
                        val isExpanded = uiState.expandedRunId == run.id
                        WorkflowRunItemCard(
                            run = run,
                            isExpanded = isExpanded,
                            isLoadingSteps = uiState.loadingStepsRunId == run.id,
                            steps = uiState.runStepsCache[run.id].orEmpty(),
                            isStopping = uiState.isStoppingVm,
                            onToggleExpand = { onToggleExpand(run.id) },
                            onRequestStop = { onRequestStop(run) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkflowRunItemCard(
    run: WorkflowRun,
    isExpanded: Boolean,
    isLoadingSteps: Boolean,
    steps: List<WorkflowStep>,
    isStopping: Boolean,
    onToggleExpand: () -> Unit,
    onRequestStop: () -> Unit
) {
    val statusColors = LocalTailDeskStatusColors.current

    val (badgeLabel, dotColor, bgColor, fgColor, pulsing) = when {
        run.status == RunStatus.QUEUED -> RunBadgeMeta(
            stringResource(R.string.status_queued),
            statusColors.booting,
            statusColors.bootingContainer,
            statusColors.onBootingContainer,
            true
        )
        run.status == RunStatus.IN_PROGRESS -> RunBadgeMeta(
            stringResource(R.string.status_ready),
            statusColors.online,
            statusColors.onlineContainer,
            statusColors.onOnlineContainer,
            true
        )
        run.conclusion == RunConclusion.SUCCESS -> RunBadgeMeta(
            stringResource(R.string.status_success),
            statusColors.online,
            statusColors.onlineContainer,
            statusColors.onOnlineContainer,
            false
        )
        run.conclusion == RunConclusion.CANCELLED -> RunBadgeMeta(
            stringResource(R.string.status_cancelled),
            statusColors.neutral,
            statusColors.neutralContainer,
            statusColors.onNeutralContainer,
            false
        )
        run.conclusion == RunConclusion.FAILURE -> RunBadgeMeta(
            stringResource(R.string.status_failure),
            statusColors.danger,
            statusColors.dangerContainer,
            statusColors.onDangerContainer,
            false
        )
        run.conclusion == RunConclusion.TIMED_OUT -> RunBadgeMeta(
            stringResource(R.string.status_timed_out),
            statusColors.warning,
            statusColors.warningContainer,
            statusColors.onWarningContainer,
            false
        )
        else -> RunBadgeMeta(
            stringResource(R.string.status_unknown),
            statusColors.neutral,
            statusColors.neutralContainer,
            statusColors.onNeutralContainer,
            false
        )
    }

    val endEpoch = if (run.status.isActive) Instant.now().epochSecond else run.updatedAtEpochSec
    val durationText = TimeFormatters.formatDuration(run.effectiveStartEpochSec, endEpoch)

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (run.status.isActive) 1.5.dp else 1.dp,
            color = if (run.status.isActive) statusColors.online.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_run_card_${run.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.history_run_number, run.runNumber),
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        StatusBadge(
                            label = badgeLabel,
                            dotColor = dotColor,
                            containerColor = bgColor,
                            contentColor = fgColor,
                            pulsing = pulsing
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = TimeFormatters.formatTimestamp(run.effectiveStartEpochSec),
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "•",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = durationText,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "•",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = run.branch,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                IconButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.testTag("history_expand_run_${run.id}")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = stringResource(
                            if (isExpanded) R.string.cd_collapse_steps else R.string.cd_expand_steps
                        )
                    )
                }
            }

            if (run.status.isActive) {
                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
                ) {
                    OutlinedButton(
                        onClick = onRequestStop,
                        enabled = !isStopping,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = statusColors.danger),
                        border = BorderStroke(1.dp, statusColors.danger.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("history_stop_run_${run.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Stop,
                            contentDescription = stringResource(R.string.cd_stop_run),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.dashboard_stop_vm))
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = stringResource(R.string.history_steps_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    when {
                        isLoadingSteps -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = stringResource(R.string.history_loading_steps),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        steps.isEmpty() -> {
                            Text(
                                text = stringResource(R.string.history_no_steps),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        else -> WorkflowStepsList(steps = steps)
                    }
                }
            }
        }
    }
}

private data class RunBadgeMeta(
    val label: String,
    val dot: androidx.compose.ui.graphics.Color,
    val bg: androidx.compose.ui.graphics.Color,
    val fg: androidx.compose.ui.graphics.Color,
    val pulsing: Boolean
)

@Composable
private fun EmptyHistoryState(
    title: String,
    subtitle: String,
    showSettingsCta: Boolean,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.widthIn(max = 360.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (showSettingsCta) {
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onNavigateToSettings,
                    modifier = Modifier.testTag("history_goto_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.dashboard_setup_cta))
                }
            }
        }
    }
}
