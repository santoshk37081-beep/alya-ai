package com.Lia.assistant.ui.screens.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.data.NovaOrbState
import com.Lia.assistant.data.NovaOrbStyle
import com.Lia.assistant.ui.fx.AlyaAvatar
import com.Lia.assistant.ui.fx.LiaOrb3D
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.ui.theme.VoiceDisplayStyle
import com.Lia.assistant.ui.theme.nightSky
import kotlinx.coroutines.delay

object SplashSession {
    @Volatile
    var played: Boolean = false
}

@Composable
fun LiaSplash3D(
    assistantName: String = AssistantBrand.NAME,
    onFinished: () -> Unit
) {
    val c = LocalNovaColors.current
    val reduced = LocalNovaReducedMotion.current
    val alpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        delay(if (reduced) 450L else 1250L)
        alpha.animateTo(0f, tween(if (reduced) 150 else 380))
        SplashSession.played = true
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(alpha.value)
            .nightSky(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AlyaAvatar(
                state = NovaOrbState.IDLE,
                size = 240.dp,
                amplitude = 0.15f,
                assistantName = assistantName
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = AssistantBrand.FULL_NAME,
                style = VoiceDisplayStyle,
                color = c.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Personal Voice & Phone AI",
                style = MaterialTheme.typography.bodyMedium,
                color = c.textSecondary
            )
        }
    }
}
