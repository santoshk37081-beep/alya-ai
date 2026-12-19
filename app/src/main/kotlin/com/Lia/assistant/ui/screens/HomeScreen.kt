package com.Lia.assistant.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.ApiKeyStore
import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.data.NovaOrbState
import com.Lia.assistant.forge.ForgeController
import com.Lia.assistant.ui.components.NovaButton
import com.Lia.assistant.ui.components.NovaButtonVariant
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaSectionHeader
import com.Lia.assistant.ui.components.NovaTextField
import com.Lia.assistant.ui.components.NovaTopBar
import com.Lia.assistant.ui.fx.AlyaAvatar
import com.Lia.assistant.ui.fx.LiaOrb3D
import com.Lia.assistant.ui.theme.LocalBottomBarInset
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaShapes
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.ui.theme.VoiceDisplayStyle
import com.Lia.assistant.ui.theme.VoiceSubtitleStyle
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
fun OnboardingScreen(
    appState: NovaAppState,
    onDone: () -> Unit
) {
    val c = LocalNovaColors.current
    val ctx = LocalContext.current
    val pager = rememberPagerState(pageCount = { 4 })
    val scope = rememberCoroutineScope()
    var apiKeyInput by remember { mutableStateOf(ApiKeyStore.getKey(ctx)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(NovaSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f)
        ) { page ->
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                LiaOrb3D(
                    state = when (page) {
                        1 -> NovaOrbState.LISTENING
                        2 -> NovaOrbState.THINKING
                        3 -> NovaOrbState.SPEAKING
                        else -> NovaOrbState.IDLE
                    },
                    style = appState.orbStyle,
                    size = 170.dp,
                    amplitude = 0.25f,
                    assistantName = appState.assistantName
                )
                Spacer(Modifier.height(28.dp))
                when (page) {
                    0 -> {
                        Text(
                            text = "Meet ${AssistantBrand.FULL_NAME}",
                            style = VoiceDisplayStyle,
                            color = c.textPrimary
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Real-time Hindi, Hinglish & English voice AI with full phone control and live website creation.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.textSecondary
                        )
                    }
                    1 -> {
                        Text(
                            text = "Talk Naturally",
                            style = VoiceDisplayStyle,
                            color = c.textPrimary
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Interrupt anytime, switch between Hindi & English mid-sentence, and choose from 10 personalities.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.textSecondary
                        )
                    }
                    2 -> {
                        Text(
                            text = "Phone Actions & Forge",
                            style = VoiceDisplayStyle,
                            color = c.textPrimary
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Ask ${appState.assistantName} to open apps, call or message contacts, tap on screen, or build a 3D website live.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.textSecondary
                        )
                    }
                    3 -> {
                        Text(
                            text = "Add Gemini API Key",
                            style = VoiceDisplayStyle,
                            color = c.textPrimary
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Stored encrypted on your phone only. You can also add or change it later in Settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary
                        )
                        Spacer(Modifier.height(18.dp))
                        NovaTextField(
                            value = apiKeyInput,
                            onValueChange = { apiKeyInput = it },
                            placeholder = "AIzaSy..."
                        )
                        Spacer(Modifier.height(10.dp))
                        NovaButton(
                            text = "Get Free API Key",
                            variant = NovaButtonVariant.SECONDARY,
                            onClick = {
                                runCatching {
                                    ctx.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(4) { i ->
                Box(
                    modifier = Modifier
                        .size(if (pager.currentPage == i) 22.dp else 8.dp, 8.dp)
                        .background(
                            if (pager.currentPage == i) c.accent else c.surfaceBorder,
                            NovaShapes.pill
                        )
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            NovaButton(
                text = "Skip",
                variant = NovaButtonVariant.TEXT,
                onClick = {
                    if (apiKeyInput.isNotBlank()) ApiKeyStore.saveKey(ctx, apiKeyInput)
                    appState.applyHasOnboarded(true)
                    onDone()
                }
            )
            NovaButton(
                text = if (pager.currentPage < 3) "Next" else "Get Started",
                onClick = {
                    if (pager.currentPage < 3) {
                        scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    } else {
                        if (apiKeyInput.isNotBlank()) ApiKeyStore.saveKey(ctx, apiKeyInput)
                        appState.applyHasOnboarded(true)
                        onDone()
                    }
                }
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun HomeScreen(
    appState: NovaAppState,
    onOpenVoice: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenQuickActions: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val c = LocalNovaColors.current
    val ctx = LocalContext.current
    val bottomInset = LocalBottomBarInset.current
    val hasKey = remember(ctx) { ApiKeyStore.hasKey(ctx) }

    val greeting = remember {
        val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hr < 12 -> "Good morning"
            hr < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = NovaSpacing.md,
            end = NovaSpacing.md,
            top = NovaSpacing.md,
            bottom = bottomInset + NovaSpacing.lg
        ),
        verticalArrangement = Arrangement.spacedBy(NovaSpacing.md)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = AssistantBrand.FULL_NAME,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.accent
                    )
                    Text(
                        text = "${appState.personality.displayName} • ${appState.language.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textSecondary
                    )
                }
                IconButton(
                    onClick = onOpenProfile,
                    modifier = Modifier
                        .size(48.dp)
                        .background(c.surfaceRaised, CircleShape)
                ) {
                    Icon(
                        Icons.Rounded.Person,
                        contentDescription = "Profile",
                        tint = c.textPrimary
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (appState.userName.isNotBlank()) "$greeting, ${appState.userName}" else greeting,
                    style = VoiceDisplayStyle,
                    color = c.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${appState.assistantName} is ready when you are",
                    style = VoiceSubtitleStyle,
                    color = c.textSecondary
                )
                Spacer(Modifier.height(14.dp))
                Box(
                    modifier = Modifier.clickable(onClick = onOpenVoice),
                    contentAlignment = Alignment.Center
                ) {
                    if (appState.useAnimeAvatar) {
                        AlyaAvatar(
                            state = NovaOrbState.IDLE,
                            character = appState.avatarCharacter,
                            customAvatarPath = appState.customAvatarPath,
                            size = 240.dp,
                            amplitude = 0.10f,
                            assistantName = appState.assistantName
                        )
                    } else {
                        LiaOrb3D(
                            state = NovaOrbState.IDLE,
                            style = appState.orbStyle,
                            size = 190.dp,
                            amplitude = 0.12f,
                            assistantName = appState.assistantName
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NovaButton(
                        text = "Talk",
                        icon = Icons.Rounded.Mic,
                        onClick = onOpenVoice,
                        modifier = Modifier.weight(1f)
                    )
                    NovaButton(
                        text = "Type",
                        icon = Icons.AutoMirrored.Rounded.Chat,
                        variant = NovaButtonVariant.SECONDARY,
                        onClick = onOpenChat,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (!hasKey) {
            item {
                NovaGlassCard(onClick = onOpenSettings) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = c.accent)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Add your Gemini API Key",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary
                            )
                            Text(
                                "Tap to paste your key in Settings and unlock Voice, Chat & Forge.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textSecondary
                            )
                        }
                    }
                }
            }
        }

        item {
            NovaGlassCard(onClick = onOpenQuickActions) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = c.accent)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Quick Actions & Forge", style = MaterialTheme.typography.titleMedium)
                            Text("Launch Voice, Website Forge, or Chat", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Text("Open", color = c.accent, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            NovaSectionHeader("Try saying")
            val prompts = listOf(
                "\"${appState.assistantName}, ek cafe ki website banao\"",
                "\"WhatsApp kholo\"",
                "\"Mummy ko call lagao\"",
                "\"Aaj ka weather kaisa rahega?\""
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                prompts.forEach { sample ->
                    NovaGlassCard(onClick = onOpenVoice) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = c.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(sample, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickActionsScreen(
    onBack: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenPermissions: () -> Unit
) {
    val ctx = LocalContext.current
    val c = LocalNovaColors.current
    var sitePrompt by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        NovaTopBar(title = "Quick Actions", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(NovaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(NovaSpacing.md)
        ) {
            item {
                NovaGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Public, contentDescription = null, tint = c.accent)
                        Spacer(Modifier.width(8.dp))
                        Text("Website Forge", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Describe any website in Hindi, Hinglish, or English and watch the 3D Forge build it live.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(10.dp))
                    NovaTextField(
                        value = sitePrompt,
                        onValueChange = { sitePrompt = it },
                        placeholder = "e.g., Modern coffee shop landing page"
                    )
                    Spacer(Modifier.height(10.dp))
                    NovaButton(
                        text = "Build Website",
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = {
                            ForgeController.start(
                                ctx,
                                sitePrompt.ifBlank { "Modern coffee shop landing page" },
                                isEdit = false
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            item {
                NovaGlassCard(onClick = onOpenVoice) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, tint = c.accent)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Start Voice Session", style = MaterialTheme.typography.titleMedium)
                            Text("Hands-free Hindi/Hinglish/English live talk", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            item {
                NovaGlassCard(onClick = onOpenChat) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, tint = c.accent)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Open Text Chat", style = MaterialTheme.typography.titleMedium)
                            Text("Type messages or website commands", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            item {
                NovaGlassCard(onClick = onOpenPermissions) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = c.accent)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Check Permissions", style = MaterialTheme.typography.titleMedium)
                            Text("Mic, Contacts, Phone, Accessibility & Overlay", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
