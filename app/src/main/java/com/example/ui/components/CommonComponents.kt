package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ExecutionPlan
import com.example.domain.LocalAppStrings
import com.example.domain.PlanState
import com.example.domain.StepStatus
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber

@Composable
fun FirebaseRequiredBanner(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val s = LocalAppStrings.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = s.firebaseNoticeTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!compact) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = s.firebaseNoticeBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun SamplePreviewBadge(modifier: Modifier = Modifier) {
    val s = LocalAppStrings.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = SuccessMint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, SuccessMint.copy(alpha = 0.42f))
    ) {
        Text(
            text = s.firebaseSampleBadge,
            style = MaterialTheme.typography.labelSmall,
            color = SuccessMint,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun ExecutionPlanCard(
    plan: ExecutionPlan,
    onApprove: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val totalSteps = plan.steps.size.coerceAtLeast(1)
    val doneSteps = plan.steps.count {
        it.status == StepStatus.SUCCEEDED ||
            it.status == StepStatus.NEEDS_USER_ACTION ||
            it.status == StepStatus.FAILED ||
            it.status == StepStatus.SKIPPED
    }

    val stateColor = when (plan.state) {
        PlanState.COMPLETED -> SuccessMint
        PlanState.PARTIAL_OR_NEEDS_ACTION -> WarningAmber
        PlanState.FAILED -> ErrorCoral
        PlanState.CANCELLED -> MaterialTheme.colorScheme.onSurfaceVariant
        PlanState.EXECUTING, PlanState.AWAITING_APPROVAL -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, stateColor.copy(alpha = 0.42f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = plan.goalTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                StatusPill(
                    label = when (plan.state) {
                        PlanState.AWAITING_APPROVAL -> if (s.isArabic) "بانتظار موافقتك" else "Needs approval"
                        PlanState.EXECUTING -> if (s.isArabic) "جاري التنفيذ" else "Executing"
                        PlanState.COMPLETED -> s.filterCompleted
                        PlanState.PARTIAL_OR_NEEDS_ACTION -> s.filterNeedsAction
                        PlanState.CANCELLED -> s.filterCancelled
                        PlanState.FAILED -> s.filterFailed
                    },
                    color = stateColor
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = plan.intentSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (plan.state == PlanState.EXECUTING) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { doneSteps.toFloat() / totalSteps.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(10.dp))

            plan.steps.forEachIndexed { idx, step ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when (step.status) {
                            StepStatus.RUNNING -> CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            StepStatus.SUCCEEDED -> Icon(Icons.Rounded.CheckCircle, null, tint = SuccessMint, modifier = Modifier.size(20.dp))
                            StepStatus.NEEDS_USER_ACTION -> Icon(Icons.Rounded.WarningAmber, null, tint = WarningAmber, modifier = Modifier.size(20.dp))
                            StepStatus.FAILED -> Icon(Icons.Rounded.ErrorOutline, null, tint = ErrorCoral, modifier = Modifier.size(20.dp))
                            StepStatus.SKIPPED -> Icon(Icons.Rounded.Close, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            StepStatus.PENDING -> Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = step.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = step.resultMessage ?: step.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = when (step.status) {
                                StepStatus.FAILED -> ErrorCoral
                                StepStatus.NEEDS_USER_ACTION -> WarningAmber
                                StepStatus.SUCCEEDED -> SuccessMint
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            if (plan.state == PlanState.AWAITING_APPROVAL) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = s.planApprovalNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("cancel_plan_button")
                    ) {
                        Text(s.cancelPlan)
                    }
                    Button(
                        onClick = onApprove,
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = 48.dp)
                            .testTag("approve_plan_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.approveAndRun)
                    }
                }
            } else if (!plan.finalOutcome.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = stateColor.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = plan.finalOutcome,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.15f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.size(64.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

fun taskStatusColor(status: String, fallback: Color): Color = when (status) {
    "COMPLETED" -> SuccessMint
    "NEEDS_ACTION" -> WarningAmber
    "FAILED" -> ErrorCoral
    "CANCELLED" -> fallback
    else -> fallback
}

fun taskStatusIcon(status: String): ImageVector = when (status) {
    "COMPLETED" -> Icons.Rounded.CheckCircle
    "NEEDS_ACTION" -> Icons.Rounded.WarningAmber
    "FAILED" -> Icons.Rounded.ErrorOutline
    "CANCELLED" -> Icons.Rounded.Close
    "PENDING_APPROVAL" -> Icons.Rounded.HourglassTop
    else -> Icons.Rounded.Schedule
}
