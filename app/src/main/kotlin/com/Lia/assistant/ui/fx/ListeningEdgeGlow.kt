package com.Lia.assistant.ui.fx

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.NovaOrbState
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion

@Composable
fun ListeningEdgeGlow(
    state: NovaOrbState,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    if (!active) return
    val reduced = LocalNovaReducedMotion.current
    val targetColor = when (state) {
        NovaOrbState.SPEAKING -> Color(0xFFFF6FAE)
        NovaOrbState.ERROR -> Color(0xFFFF7A85)
        else -> Color(0xFF8B5CF6)
    }
    val glowColor by animateColorAsState(targetValue = targetColor, label = "edgeGlowColor")
    val pulse = if (reduced) {
        0.7f
    } else {
        val inf = rememberInfiniteTransition(label = "edgePulse")
        val p by inf.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
            label = "edgeAlpha"
        )
        p
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val strokePx = 26.dp.toPx()
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    glowColor.copy(alpha = pulse * 0.55f),
                    glowColor.copy(alpha = pulse * 0.25f),
                    glowColor.copy(alpha = pulse * 0.55f)
                )
            ),
            cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
            style = Stroke(width = strokePx)
        )
    }
}
