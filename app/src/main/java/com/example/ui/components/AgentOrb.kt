package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SkyBright
import com.example.ui.theme.SkyDeep
import com.example.ui.theme.SkyPrimary
import com.example.viewmodel.AgentOrbState
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AgentOrb(
    state: AgentOrbState,
    voiceRms: Float,
    contentDescriptionText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 196.dp
) {
    val transition = rememberInfiniteTransition(label = "agent_orb")

    val breath by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AgentOrbState.LISTENING -> 650
                    AgentOrbState.THINKING -> 900
                    AgentOrbState.EXECUTING -> 750
                    AgentOrbState.IDLE -> 2400
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )

    val orbitAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (state) {
                    AgentOrbState.EXECUTING -> 2600
                    AgentOrbState.THINKING -> 3800
                    AgentOrbState.LISTENING -> 4200
                    AgentOrbState.IDLE -> 11000
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit"
    )

    val primary = MaterialTheme.colorScheme.primary
    val accent = if (state == AgentOrbState.EXECUTING) Color(0xFF22D3EE) else SkyBright
    val coreDark = Color(0xFF0A1D36)
    val dynamicBoost = if (state == AgentOrbState.LISTENING) 1f + (voiceRms * 0.22f) else 1f

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = contentDescriptionText },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = this.size.minDimension / 2f

            // Outer ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = 0.28f),
                        accent.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * breath * dynamicBoost
                ),
                radius = maxR * 0.98f,
                center = center
            )

            // Outer dashed orbital ring
            drawCircle(
                color = primary.copy(alpha = 0.28f),
                radius = maxR * 0.80f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Sweeping intelligence arc
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color.Transparent,
                        primary.copy(alpha = 0.85f),
                        Color.White.copy(alpha = 0.95f),
                        Color.Transparent
                    ),
                    center = center
                ),
                startAngle = orbitAngle,
                sweepAngle = if (state == AgentOrbState.IDLE) 115f else 220f,
                useCenter = false,
                topLeft = Offset(center.x - maxR * 0.72f, center.y - maxR * 0.72f),
                size = androidx.compose.ui.geometry.Size(maxR * 1.44f, maxR * 1.44f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            // Reverse inner arc
            drawArc(
                color = accent.copy(alpha = 0.55f),
                startAngle = -orbitAngle * 1.3f,
                sweepAngle = 95f,
                useCenter = false,
                topLeft = Offset(center.x - maxR * 0.58f, center.y - maxR * 0.58f),
                size = androidx.compose.ui.geometry.Size(maxR * 1.16f, maxR * 1.16f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )

            // Orbiting nodes
            for (i in 0 until 3) {
                val rad = Math.toRadians((orbitAngle + i * 120.0))
                val r = maxR * 0.80f
                val nodePos = Offset(
                    x = center.x + (cos(rad) * r).toFloat(),
                    y = center.y + (sin(rad) * r).toFloat()
                )
                drawCircle(color = Color.White.copy(alpha = 0.9f), radius = 3.5.dp.toPx(), center = nodePos)
                drawCircle(color = primary.copy(alpha = 0.45f), radius = 7.dp.toPx(), center = nodePos)
            }

            // Glass core sphere
            val coreRadius = maxR * 0.46f * (0.97f + (breath - 0.92f) * 0.35f) * dynamicBoost
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        SkyPrimary,
                        SkyDeep,
                        coreDark
                    ),
                    center = Offset(center.x - coreRadius * 0.25f, center.y - coreRadius * 0.28f),
                    radius = coreRadius * 1.35f
                ),
                radius = coreRadius,
                center = center
            )

            // Core rim highlight
            drawCircle(
                color = Color.White.copy(alpha = 0.42f),
                radius = coreRadius,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )
        }

        val icon = when (state) {
            AgentOrbState.LISTENING -> Icons.Rounded.GraphicEq
            AgentOrbState.EXECUTING -> Icons.Rounded.Bolt
            AgentOrbState.THINKING -> Icons.Rounded.AutoAwesome
            AgentOrbState.IDLE -> Icons.Rounded.AutoAwesome
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(34.dp)
        )
    }
}
