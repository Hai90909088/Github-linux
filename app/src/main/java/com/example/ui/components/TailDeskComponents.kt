package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.RunConclusion
import com.example.data.model.RunStatus
import com.example.data.model.VmBootStage
import com.example.data.model.WorkflowStep
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalTailDeskStatusColors

@Composable
fun StatusBadge(
    label: String,
    dotColor: Color,
    containerColor: Color,
    contentColor: Color,
    pulsing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val pulseAlpha = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "status_pulse")
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "dot_alpha"
        ).value
    } else {
        1f
    }

    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = pulseAlpha))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun VmStageBadge(stage: VmBootStage, modifier: Modifier = Modifier) {
    val statusColors = LocalTailDeskStatusColors.current
    val (labelRes, dot, bg, fg, pulsing) = when (stage) {
        VmBootStage.OFFLINE -> BadgeStyle(
            R.string.status_offline,
            statusColors.neutral,
            statusColors.neutralContainer,
            statusColors.onNeutralContainer,
            false
        )
        VmBootStage.QUEUED -> BadgeStyle(
            R.string.status_queued,
            statusColors.booting,
            statusColors.bootingContainer,
            statusColors.onBootingContainer,
            true
        )
        VmBootStage.CONNECTING_VPN -> BadgeStyle(
            R.string.status_booting_vpn,
            statusColors.booting,
            statusColors.bootingContainer,
            statusColors.onBootingContainer,
            true
        )
        VmBootStage.STARTING_DESKTOP -> BadgeStyle(
            R.string.status_booting_desktop,
            statusColors.booting,
            statusColors.bootingContainer,
            statusColors.onBootingContainer,
            true
        )
        VmBootStage.READY -> BadgeStyle(
            R.string.status_ready,
            statusColors.online,
            statusColors.onlineContainer,
            statusColors.onOnlineContainer,
            true
        )
        VmBootStage.CANCELLING -> BadgeStyle(
            R.string.status_cancelling,
            statusColors.warning,
            statusColors.warningContainer,
            statusColors.onWarningContainer,
            true
        )
    }

    StatusBadge(
        label = stringResource(labelRes),
        dotColor = dot,
        containerColor = bg,
        contentColor = fg,
        pulsing = pulsing,
        modifier = modifier
    )
}

private data class BadgeStyle(
    val labelRes: Int,
    val dot: Color,
    val bg: Color,
    val fg: Color,
    val pulsing: Boolean
)

@Composable
fun CountdownDial(
    remainingSeconds: Long,
    progressFraction: Float,
    isWarning: Boolean,
    sessionLimitMinutes: Int,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalTailDeskStatusColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = if (isWarning) statusColors.warning else statusColors.online
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 220f),
        label = "countdown_arc"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(204.dp)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = 14.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = activeColor,
                startAngle = 135f,
                sweepAngle = 270f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.dashboard_remaining_time),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = TimeFormatters.formatCountdown(remainingSeconds),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                color = if (isWarning) statusColors.warning else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.dashboard_session_limit_caption, sessionLimitMinutes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun WorkflowStepsList(
    steps: List<WorkflowStep>,
    modifier: Modifier = Modifier
) {
    val statusColors = LocalTailDeskStatusColors.current
    val relevantSteps = steps.filterNot {
        it.name.startsWith("Set up job", ignoreCase = true) ||
            it.name.startsWith("Complete job", ignoreCase = true)
    }.ifEmpty { steps }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        relevantSteps.forEach { step ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                when {
                    step.status == RunStatus.IN_PROGRESS -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.2.dp,
                            color = statusColors.booting
                        )
                    }
                    step.status == RunStatus.COMPLETED && step.conclusion == RunConclusion.SUCCESS -> {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = statusColors.online,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    step.status == RunStatus.COMPLETED && step.conclusion == RunConclusion.FAILURE -> {
                        Icon(
                            imageVector = Icons.Filled.Error,
                            contentDescription = null,
                            tint = statusColors.danger,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    step.status == RunStatus.COMPLETED && step.conclusion == RunConclusion.CANCELLED -> {
                        Icon(
                            imageVector = Icons.Filled.Cancel,
                            contentDescription = null,
                            tint = statusColors.neutral,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    step.status == RunStatus.QUEUED -> {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = statusColors.neutral,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = statusColors.neutral,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = step.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (step.status == RunStatus.IN_PROGRESS) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = if (step.status == RunStatus.IN_PROGRESS) {
                        FontWeight.SemiBold
                    } else {
                        FontWeight.Normal
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
