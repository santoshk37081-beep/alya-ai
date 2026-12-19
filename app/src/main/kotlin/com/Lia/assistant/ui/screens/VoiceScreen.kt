package com.Lia.assistant.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.data.NovaOrbState
import com.Lia.assistant.ui.components.NovaButton
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.fx.AlyaAvatar
import com.Lia.assistant.voice.EmotionDetector
import com.Lia.assistant.ui.fx.LiaOrb3D
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.ui.theme.VoiceSubtitleStyle
import com.Lia.assistant.voice.VoiceForegroundService
import com.Lia.assistant.voice.VoiceSessionManager

@Composable
fun VoiceScreen(
    appState: NovaAppState,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val c = LocalNovaColors.current

    val orbState by VoiceSessionManager.state.collectAsState()
    val amplitude by VoiceSessionManager.amplitude.collectAsState()
    val muted by VoiceSessionManager.muted.collectAsState()
    val statusText by VoiceSessionManager.statusText.collectAsState()
    val liveTranscript by VoiceSessionManager.liveTranscript.collectAsState()
    val lastError by VoiceSessionManager.lastError.collectAsState()
    val isActive by VoiceSessionManager.isActive.collectAsState()
    val emotion by EmotionDetector.current.collectAsState()

    var hasMic by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            VoiceSessionManager.sendCameraBitmap(bitmap)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            VoiceSessionManager.sendImage(ctx, uri)
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        startVoiceService(ctx)
    }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMic = granted
        if (granted) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                startVoiceService(ctx)
            }
        }
    }

    LaunchedEffect(Unit) {
        if (hasMic) {
            if (!isActive) {
                startVoiceService(ctx)
            }
        } else {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(NovaSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(appState.assistantName, style = MaterialTheme.typography.titleMedium, color = c.accent)
                Text(
                    "${appState.personality.displayName} • ${appState.language.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .background(c.surfaceRaised, CircleShape)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close Voice Screen", tint = c.textPrimary)
            }
        }

        Spacer(Modifier.weight(1f))

        if (!hasMic) {
            NovaGlassCard {
                Text("Microphone Permission Needed", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Allow microphone access so ${appState.assistantName} can hear and reply in real time.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(12.dp))
                NovaButton(
                    text = "Allow Microphone",
                    onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                )
            }
        } else {
            if (appState.useAnimeAvatar) {
                AlyaAvatar(
                    state = orbState,
                    character = appState.avatarCharacter,
                    customAvatarPath = appState.customAvatarPath,
                    size = 290.dp,
                    amplitude = amplitude,
                    assistantName = appState.assistantName
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = emotion.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.accent
                )
            } else {
                LiaOrb3D(
                    state = orbState,
                    style = appState.orbStyle,
                    size = 240.dp,
                    amplitude = amplitude,
                    assistantName = appState.assistantName
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = statusText,
                style = VoiceSubtitleStyle,
                color = if (orbState == NovaOrbState.ERROR) c.error else c.textPrimary,
                textAlign = TextAlign.Center
            )
            if (liveTranscript.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                NovaGlassCard {
                    Text(
                        text = liveTranscript,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            if (!lastError.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = lastError.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.error,
                    textAlign = TextAlign.Center
                )
            }
        }

        Spacer(Modifier.weight(1f))

        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { cameraLauncher.launch(null) },
                enabled = hasMic && isActive,
                modifier = Modifier
                    .size(52.dp)
                    .background(c.surfaceRaised, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = "Open Camera",
                    tint = if (hasMic && isActive) c.accent else c.textTertiary
                )
            }

            IconButton(
                onClick = { photoPickerLauncher.launch("image/*") },
                enabled = hasMic && isActive,
                modifier = Modifier
                    .size(58.dp)
                    .background(c.surfaceRaised, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Image,
                    contentDescription = "Share Photo",
                    tint = if (hasMic && isActive) c.accent else c.textTertiary
                )
            }

            IconButton(
                onClick = { VoiceSessionManager.toggleMute() },
                modifier = Modifier
                    .size(58.dp)
                    .background(if (muted) c.error.copy(alpha = 0.25f) else c.surfaceRaised, CircleShape)
            ) {
                Icon(
                    imageVector = if (muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = if (muted) "Unmute" else "Mute",
                    tint = if (muted) c.error else c.textPrimary
                )
            }

            IconButton(
                onClick = {
                    val stopIntent = Intent(ctx, VoiceForegroundService::class.java).apply {
                        action = VoiceForegroundService.ACTION_STOP
                    }
                    ctx.startService(stopIntent)
                    VoiceSessionManager.stop()
                    onClose()
                },
                modifier = Modifier
                    .size(64.dp)
                    .background(c.error, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = "Stop Voice Session",
                    tint = c.onAccent
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

private fun startVoiceService(ctx: android.content.Context) {
    val intent = Intent(ctx, VoiceForegroundService::class.java)
    ContextCompat.startForegroundService(ctx, intent)
}
