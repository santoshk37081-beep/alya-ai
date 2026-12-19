package com.Lia.assistant.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalBottomBarInset = staticCompositionLocalOf { 0.dp }

@Composable
fun Modifier.nightSky(): Modifier {
    val c = LocalNovaColors.current
    val stars = rememberStarPositions()
    return this
        .background(
            Brush.verticalGradient(
                colors = listOf(c.backgroundGradientTop, c.background, c.background)
            )
        )
        .drawBehind {
            val w = size.width
            val h = size.height
            val alphaMult = if (c.isDark) 0.55f else 0.14f
            for (s in stars) {
                drawCircle(
                    color = c.textPrimary.copy(alpha = s.alpha * alphaMult),
                    radius = s.radiusDp.dp.toPx(),
                    center = Offset(s.x * w, s.y * h)
                )
            }
        }
}

@Composable
fun Modifier.depthSurface(
    shape: Shape = NovaShapes.medium,
    elevation: Dp = 8.dp
): Modifier {
    val c = LocalNovaColors.current
    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = c.depthShadow,
            spotColor = c.depthShadow
        )
        .background(c.surfaceGlass, shape)
        .border(1.dp, c.surfaceBorder, shape)
}

private data class StarDot(val x: Float, val y: Float, val radiusDp: Float, val alpha: Float)

private fun rememberStarPositions(): List<StarDot> {
    return listOf(
        StarDot(0.12f, 0.08f, 1.1f, 0.7f),
        StarDot(0.31f, 0.05f, 0.8f, 0.45f),
        StarDot(0.68f, 0.09f, 1.3f, 0.8f),
        StarDot(0.87f, 0.14f, 0.9f, 0.5f),
        StarDot(0.22f, 0.21f, 1.0f, 0.4f),
        StarDot(0.54f, 0.18f, 1.2f, 0.65f),
        StarDot(0.79f, 0.27f, 0.8f, 0.5f),
        StarDot(0.08f, 0.34f, 1.1f, 0.45f),
        StarDot(0.42f, 0.39f, 0.9f, 0.35f),
        StarDot(0.91f, 0.43f, 1.2f, 0.6f),
        StarDot(0.17f, 0.58f, 0.9f, 0.35f),
        StarDot(0.64f, 0.64f, 1.0f, 0.4f),
        StarDot(0.84f, 0.77f, 1.1f, 0.45f),
        StarDot(0.29f, 0.86f, 0.8f, 0.3f)
    )
}
