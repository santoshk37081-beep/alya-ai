package com.Lia.assistant.ui.fx

import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.Lia.assistant.R
import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.data.NovaOrbState
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.voice.AvatarEmotion
import com.Lia.assistant.voice.EmotionDetector
import kotlinx.coroutines.delay
import java.io.File

enum class AvatarCharacter(val displayName: String, val subtitle: String) {
    ALYA("Alya", "Silver hair • Full emotions & smooth hands"),
    MASHA("Masha", "Warm smile • Animated blinking & talking"),
    YUKI("Yuki", "Casual style • Animated blinking & talking"),
    AYANO("Ayano", "Elegant • Animated blinking & talking"),
    CUSTOM("Custom Photo", "Any photo you pick gently animates")
}

@Composable
fun AlyaAvatar(
    state: NovaOrbState,
    character: AvatarCharacter = AvatarCharacter.ALYA,
    customAvatarPath: String = "",
    size: Dp = 240.dp,
    amplitude: Float = 0f,
    assistantName: String = AssistantBrand.NAME,
    modifier: Modifier = Modifier
) {
    val c = LocalNovaColors.current
    val reduced = LocalNovaReducedMotion.current
    val emotion by EmotionDetector.current.collectAsState()

    val targetAura = when {
        state == NovaOrbState.ERROR -> c.error.copy(alpha = 0.42f)
        state == NovaOrbState.CONNECTING -> c.warning.copy(alpha = 0.36f)
        emotion == AvatarEmotion.SHY -> Color(0xFFFF6FAE).copy(alpha = 0.44f)
        emotion == AvatarEmotion.HAPPY -> c.accent.copy(alpha = 0.44f)
        emotion == AvatarEmotion.SURPRISED -> c.lagoon.copy(alpha = 0.46f)
        emotion == AvatarEmotion.SAD -> Color(0xFF7B8CDE).copy(alpha = 0.40f)
        emotion == AvatarEmotion.POUT -> Color(0xFFFF8A5B).copy(alpha = 0.42f)
        state == NovaOrbState.LISTENING -> c.lagoon.copy(alpha = 0.40f)
        state == NovaOrbState.SPEAKING -> c.accentSecondary.copy(alpha = 0.44f)
        state == NovaOrbState.THINKING -> c.accent.copy(alpha = 0.32f)
        else -> c.lotus.copy(alpha = 0.26f)
    }
    val auraColor by animateColorAsState(
        targetValue = targetAura,
        animationSpec = tween(500),
        label = "alyaAura"
    )

    // Natural calm blinking every ~3.8s
    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(reduced, state) {
        if (reduced) {
            isBlinking = false
            return@LaunchedEffect
        }
        while (true) {
            delay(if (state == NovaOrbState.THINKING) 2800L else 3900L)
            if (state != NovaOrbState.SPEAKING) {
                isBlinking = true
                delay(170L)
                isBlinking = false
            }
        }
    }

    // Calm, human-paced gesture cycle ONLY while speaking (~1s per pose, smooth crossfade)
    var talkPhase by remember { mutableIntStateOf(0) }
    LaunchedEffect(state, reduced) {
        if (state != NovaOrbState.SPEAKING || reduced) {
            talkPhase = 0
            return@LaunchedEffect
        }
        // Start with a natural talking gesture right away
        talkPhase = 1
        while (true) {
            delay(1050L)
            talkPhase = when (talkPhase) {
                1 -> 2
                2 -> 0
                else -> 1
            }
        }
    }

    val breathScale: Float
    val floatY: Float
    val swayDeg: Float

    if (reduced) {
        breathScale = 1f
        floatY = 0f
        swayDeg = 0f
    } else {
        val inf = rememberInfiniteTransition(label = "avatarMotion")
        val breath by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing), RepeatMode.Reverse),
            label = "breath"
        )
        val bob by inf.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(if (state == NovaOrbState.SPEAKING) 2400 else 3600, easing = LinearEasing),
                RepeatMode.Reverse
            ),
            label = "bob"
        )
        val sway by inf.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(if (state == NovaOrbState.SPEAKING) 2800 else 5200, easing = LinearEasing),
                RepeatMode.Reverse
            ),
            label = "sway"
        )
        val smoothAmp = amplitude.coerceIn(0f, 1f)
        breathScale = 1f + breath * 0.014f + (if (state == NovaOrbState.SPEAKING) smoothAmp * 0.014f else 0f)
        floatY = bob * (if (state == NovaOrbState.SPEAKING) 3.8f else 2.2f)
        swayDeg = sway * when {
            state == NovaOrbState.SPEAKING -> 1.15f
            emotion == AvatarEmotion.HAPPY -> 1.3f
            state == NovaOrbState.LISTENING -> 1.0f
            else -> 0.55f
        }
    }

    val tiltTarget = when {
        reduced -> 0f
        emotion == AvatarEmotion.SHY -> -1.6f
        emotion == AvatarEmotion.POUT -> 1.5f
        state == NovaOrbState.LISTENING -> -1.1f
        state == NovaOrbState.THINKING -> 1.2f
        else -> 0f
    }
    val tiltDeg by animateFloatAsState(
        targetValue = tiltTarget,
        animationSpec = tween(550),
        label = "avatarTilt"
    )

    // Pick the right animated frame for EVERY built-in character
    val activeDrawable: Int = when (character) {
        AvatarCharacter.MASHA -> when {
            state == NovaOrbState.SPEAKING && talkPhase != 0 -> R.drawable.char_masha_speaking
            isBlinking -> R.drawable.char_masha_blink
            else -> R.drawable.char_masha
        }
        AvatarCharacter.YUKI -> when {
            state == NovaOrbState.SPEAKING && talkPhase != 0 -> R.drawable.char_yuki_speaking
            isBlinking -> R.drawable.char_yuki_blink
            else -> R.drawable.char_yuki
        }
        AvatarCharacter.AYANO -> when {
            state == NovaOrbState.SPEAKING && talkPhase != 0 -> R.drawable.char_ayano_speaking
            isBlinking -> R.drawable.char_ayano_blink
            else -> R.drawable.char_ayano
        }
        else -> when {
            state == NovaOrbState.SPEAKING -> when (talkPhase) {
                1 -> R.drawable.alya_speaking_both
                2 -> R.drawable.alya_speaking
                else -> R.drawable.alya_idle
            }
            emotion == AvatarEmotion.SHY -> R.drawable.alya_shy
            emotion == AvatarEmotion.POUT -> R.drawable.alya_pout
            emotion == AvatarEmotion.SURPRISED -> R.drawable.alya_surprised
            emotion == AvatarEmotion.SAD -> R.drawable.alya_sad
            emotion == AvatarEmotion.HAPPY -> R.drawable.alya_happy
            state == NovaOrbState.LISTENING && !isBlinking -> R.drawable.alya_listening
            isBlinking -> R.drawable.alya_blink
            else -> R.drawable.alya_idle
        }
    }

    val customBitmap = remember(customAvatarPath) {
        if (customAvatarPath.isNotBlank() && File(customAvatarPath).exists()) {
            runCatching { BitmapFactory.decodeFile(customAvatarPath)?.asImageBitmap() }.getOrNull()
        } else null
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "$assistantName avatar: ${state.name.lowercase()}, ${emotion.label.lowercase()}" },
        contentAlignment = Alignment.BottomCenter
    ) {
        // Gentle glowing aura behind the character
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height * 0.44f)
            val radius = minOf(this.size.width, this.size.height) * (0.48f + amplitude.coerceIn(0f, 1f) * 0.10f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(auraColor, auraColor.copy(alpha = 0.12f), Color.Transparent),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }

        val motionModifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = breathScale
                scaleY = breathScale
                translationY = floatY
                rotationZ = swayDeg + tiltDeg
                transformOrigin = TransformOrigin(0.5f, 0.92f)
            }

        if (character == AvatarCharacter.CUSTOM && customBitmap != null) {
            Image(
                bitmap = customBitmap,
                contentDescription = assistantName,
                contentScale = ContentScale.Crop,
                modifier = motionModifier.clip(RoundedCornerShape(28.dp))
            )
        } else {
            Crossfade(
                targetState = activeDrawable,
                animationSpec = tween(durationMillis = 260),
                label = "avatarPoseCrossfade"
            ) { resId ->
                Image(
                    painter = painterResource(id = resId),
                    contentDescription = assistantName,
                    contentScale = ContentScale.Fit,
                    modifier = motionModifier
                )
            }
        }
    }
}
