package com.Lia.assistant.ui.fx

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.data.NovaOrbState
import com.Lia.assistant.data.NovaOrbStyle
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun NovaOrb(
    state: NovaOrbState,
    style: NovaOrbStyle = NovaOrbStyle.NOVA,
    size: Dp = 180.dp,
    amplitude: Float = 0f,
    assistantName: String = AssistantBrand.NAME,
    modifier: Modifier = Modifier
) {
    val c = LocalNovaColors.current
    val reduced = LocalNovaReducedMotion.current

    val (coreColor, rimColor, haloColor) = when (state) {
        NovaOrbState.IDLE -> Triple(c.lotus, Color(0xFF8B5CF6), c.lotus.copy(alpha = 0.25f))
        NovaOrbState.LISTENING -> Triple(c.lagoon, Color(0xFF8B5CF6), c.lagoon.copy(alpha = 0.35f))
        NovaOrbState.THINKING -> Triple(c.accent, c.lotus, c.accent.copy(alpha = 0.32f))
        NovaOrbState.SPEAKING -> Triple(c.accent, c.lotus, c.accentSecondary.copy(alpha = 0.42f))
        NovaOrbState.CONNECTING -> Triple(c.warning, c.accentSecondary, c.warning.copy(alpha = 0.28f))
        NovaOrbState.ERROR -> Triple(c.error, c.error.copy(alpha = 0.6f), c.error.copy(alpha = 0.22f))
    }

    val rotDuration = when (state) {
        NovaOrbState.THINKING -> 2600
        NovaOrbState.CONNECTING -> 1100
        else -> 9000
    }

    val breath: Float
    val rotDeg: Float
    val ringPhase: Float

    if (reduced) {
        breath = 1f
        rotDeg = 0f
        ringPhase = 0.35f
    } else {
        val inf = rememberInfiniteTransition(label = "novaOrb")
        val b by inf.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse),
            label = "breath"
        )
        val r by inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(rotDuration, easing = LinearEasing), RepeatMode.Restart),
            label = "rot"
        )
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
            label = "ring"
        )
        breath = 1f + b * 0.035f
        rotDeg = r
        ringPhase = p
    }

    val archerPts = remember {
        val n = 400
        val goldenAngle = PI * (3.0 - sqrt(5.0))
        List(n) { i ->
            val y = 1.0 - (i / (n - 1.0)) * 2.0
            val radius = sqrt((1.0 - y * y).coerceAtLeast(0.0))
            val theta = goldenAngle * i
            Triple(cos(theta) * radius, y, sin(theta) * radius)
        }
    }

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "$assistantName status: ${state.name.lowercase()}" }
    ) {
        val w = this.size.width
        val h = this.size.height
        val center = Offset(w / 2f, h / 2f)
        val ampBoost = (amplitude.coerceIn(0f, 1f) * 0.14f)
        val baseR = (minOf(w, h) * 0.34f) * breath * (1f + ampBoost)

        // Outer halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(haloColor, Color.Transparent),
                center = center,
                radius = baseR * 1.65f
            ),
            radius = baseR * 1.65f,
            center = center
        )

        // Listening expanding rings
        if (state == NovaOrbState.LISTENING) {
            for (k in 0..1) {
                val t = (ringPhase + k * 0.5f) % 1f
                val ringR = baseR * (1.05f + t * 0.55f)
                drawCircle(
                    color = c.lagoon.copy(alpha = (1f - t) * 0.55f),
                    radius = ringR,
                    center = center,
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }

        // Error pulse ring
        if (state == NovaOrbState.ERROR) {
            drawCircle(
                color = c.error.copy(alpha = 0.65f),
                radius = baseR * 1.18f,
                center = center,
                style = Stroke(width = 3.dp.toPx())
            )
        }

        // Connecting rotating 100-degree arc
        if (state == NovaOrbState.CONNECTING) {
            drawArc(
                color = c.accent,
                startAngle = rotDeg,
                sweepAngle = 100f,
                useCenter = false,
                topLeft = Offset(center.x - baseR * 1.25f, center.y - baseR * 1.25f),
                size = androidx.compose.ui.geometry.Size(baseR * 2.5f, baseR * 2.5f),
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        if (style == NovaOrbStyle.ARCHER) {
            val angleRad = rotDeg * PI / 180.0
            val cosA = cos(angleRad)
            val sinA = sin(angleRad)
            val jitter = amplitude * 0.08f
            for ((px, py, pz) in archerPts) {
                val rx = px * cosA - pz * sinA
                val rz = px * sinA + pz * cosA
                val depth = ((rz + 1.0) / 2.0).toFloat().coerceIn(0.1f, 1f)
                val sx = center.x + (rx.toFloat() * baseR * (1f + jitter))
                val sy = center.y + (py.toFloat() * baseR * (1f + jitter))
                drawCircle(
                    color = coreColor.copy(alpha = depth * 0.9f),
                    radius = (1.2f + depth * 2.0f).dp.toPx(),
                    center = Offset(sx, sy)
                )
            }
        } else {
            // Core sphere
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.9f), coreColor, rimColor),
                    center = Offset(center.x - baseR * 0.28f, center.y - baseR * 0.28f),
                    radius = baseR * 1.2f
                ),
                radius = baseR,
                center = center
            )

            // Aurora flowing ring
            if (style == NovaOrbStyle.AURORA) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(c.lagoon, c.lotus, c.accent, c.lagoon)),
                    startAngle = rotDeg,
                    sweepAngle = 240f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseR * 1.18f, center.y - baseR * 1.18f),
                    size = androidx.compose.ui.geometry.Size(baseR * 2.36f, baseR * 2.36f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Glass highlight arc
            if (style == NovaOrbStyle.GLASS) {
                drawArc(
                    color = Color.White.copy(alpha = 0.65f),
                    startAngle = 200f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseR * 0.78f, center.y - baseR * 0.78f),
                    size = androidx.compose.ui.geometry.Size(baseR * 1.56f, baseR * 1.56f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Orbiting particles
            val particleCount = when {
                style == NovaOrbStyle.MINIMAL || state == NovaOrbState.ERROR -> 0
                style == NovaOrbStyle.ENERGY -> 8
                style == NovaOrbStyle.PLASMA -> 6
                style == NovaOrbStyle.GLASS -> 3
                else -> 5
            }
            for (i in 0 until particleCount) {
                val theta = ((rotDeg + i * (360f / particleCount)) * PI / 180.0)
                val orbitR = baseR * (1.22f + 0.08f * sin(theta * 2).toFloat())
                val px = center.x + cos(theta).toFloat() * orbitR
                val py = center.y + sin(theta).toFloat() * orbitR * 0.62f
                drawCircle(
                    color = if (i % 2 == 0) coreColor else rimColor,
                    radius = 3.dp.toPx(),
                    center = Offset(px, py)
                )
            }
        }
    }
}
