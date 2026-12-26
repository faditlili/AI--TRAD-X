package com.aitradx.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class VitalLightState {
    HEALTHY, ACTIVE, DEGRADED, ERROR, OFFLINE, UNKNOWN
}

data class VitalLight(
    val id: String,
    val title: String,
    val state: VitalLightState,
    val detail: String
)

/**
 * Minimal PRO health strip: no permanent status labels or text badges.
 * Every light is backed by a caller-supplied runtime observation and opens
 * an explanation only when the user taps it.
 */
@Composable
fun ProVitalIndicatorsCard(
    indicators: List<VitalLight>,
    modifier: Modifier = Modifier
) {
    require(indicators.map { it.id }.distinct().size == indicators.size) {
        "Vital indicator ids must be unique"
    }
    var selected by remember { mutableStateOf<VitalLight?>(null) }

    GlassCard(modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            indicators.forEach { indicator ->
                VitalIndicatorLight(
                    indicator = indicator,
                    onClick = { selected = indicator }
                )
            }
        }
    }

    selected?.let { indicator ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(indicator.title) },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text(
                        when (indicator.state) {
                            VitalLightState.HEALTHY -> "Working normally"
                            VitalLightState.ACTIVE -> "Processing now"
                            VitalLightState.DEGRADED -> "Performance is degraded"
                            VitalLightState.ERROR -> "A fault was detected"
                            VitalLightState.OFFLINE -> "Not connected"
                            VitalLightState.UNKNOWN -> "No verified runtime state"
                        },
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(indicator.detail, style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = { selected = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun VitalIndicatorLight(
    indicator: VitalLight,
    onClick: () -> Unit
) {
    val color = when (indicator.state) {
        VitalLightState.HEALTHY -> Color(0xFF36F59A)
        VitalLightState.ACTIVE -> Color(0xFF43C7FF)
        VitalLightState.DEGRADED -> Color(0xFFFFC34D)
        VitalLightState.ERROR -> Color(0xFFFF5268)
        VitalLightState.OFFLINE -> Color(0xFF7C8798)
        VitalLightState.UNKNOWN -> Color(0xFF596579)
    }
    val animated = indicator.state == VitalLightState.HEALTHY ||
        indicator.state == VitalLightState.ACTIVE ||
        indicator.state == VitalLightState.DEGRADED ||
        indicator.state == VitalLightState.ERROR
    val pulse = if (animated) {
        val transition = rememberInfiniteTransition(label = "vital-pulse-${indicator.id}")
        val animatedPulse by transition.animateFloat(
            initialValue = 0.42f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (indicator.state) {
                        VitalLightState.ERROR -> 420
                        VitalLightState.DEGRADED -> 1_500
                        else -> 1_100
                    },
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse-${indicator.id}"
        )
        animatedPulse
    } else {
        0.42f
    }
    val rotation = if (indicator.state == VitalLightState.ACTIVE) {
        val transition = rememberInfiniteTransition(label = "vital-rotation-${indicator.id}")
        val animatedRotation by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1_800, easing = LinearEasing)
            ),
            label = "rotation-${indicator.id}"
        )
        animatedRotation
    } else {
        0f
    }

    Canvas(
        modifier = Modifier
            .padding(horizontal = 8.dp)
            .size(38.dp)
            .semantics {
                contentDescription = "${indicator.title}: ${indicator.state}"
                role = Role.Button
            }
            .clickable(onClick = onClick)
    ) {
        val centerX = size.width / 2f
        val centerY = size.height / 2f
        val baseRadius = size.minDimension * 0.19f
        val glow = if (animated) pulse else 0.22f
        drawCircle(
            color = color.copy(alpha = 0.10f + 0.17f * glow),
            radius = baseRadius * 2.25f,
            center = androidx.compose.ui.geometry.Offset(centerX, centerY)
        )
        if (indicator.state == VitalLightState.ACTIVE) {
            drawArc(
                color = color.copy(alpha = 0.95f),
                startAngle = rotation,
                sweepAngle = 245f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(
                    centerX - baseRadius * 1.8f,
                    centerY - baseRadius * 1.8f
                ),
                size = androidx.compose.ui.geometry.Size(baseRadius * 3.6f, baseRadius * 3.6f),
                style = Stroke(width = 2.dp.toPx())
            )
        } else {
            drawCircle(
                color = color.copy(alpha = if (animated) 0.24f + 0.42f * pulse else 0.18f),
                radius = baseRadius * 1.55f,
                center = androidx.compose.ui.geometry.Offset(centerX, centerY),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
        drawCircle(
            color = color.copy(alpha = if (animated) 0.72f + 0.28f * pulse else 0.72f),
            radius = baseRadius,
            center = androidx.compose.ui.geometry.Offset(centerX, centerY)
        )
        drawCircle(
            color = Color.White.copy(alpha = if (animated) 0.35f * pulse else 0.18f),
            radius = baseRadius * 0.30f,
            center = androidx.compose.ui.geometry.Offset(
                centerX - baseRadius * 0.28f,
                centerY - baseRadius * 0.28f
            )
        )
    }
}
