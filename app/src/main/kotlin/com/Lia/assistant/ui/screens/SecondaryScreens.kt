package com.Lia.assistant.ui.screens

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.Lia.assistant.BuildConfig
import com.Lia.assistant.data.ApiKeyStore
import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.data.NovaOrbState
import com.Lia.assistant.data.NovaOrbStyle
import com.Lia.assistant.data.Personality
import com.Lia.assistant.flavor.FlavorInfo
import com.Lia.assistant.forge.ForgeController
import com.Lia.assistant.ui.components.NovaButton
import com.Lia.assistant.ui.components.NovaEmptyState
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaSectionHeader
import com.Lia.assistant.ui.components.NovaSettingsRow
import com.Lia.assistant.ui.components.NovaTextField
import com.Lia.assistant.ui.components.NovaTopBar
import com.Lia.assistant.ui.fx.LiaOrb3D
import com.Lia.assistant.ui.theme.LocalBottomBarInset
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.voice.VoiceLatencyTracker
import com.Lia.assistant.voice.VoiceSessionManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(appState: NovaAppState) {
    val ctx = LocalContext.current
    val c = LocalNovaColors.current
    val bottomInset = LocalBottomBarInset.current
    val savedSites = remember(appState.conversations.size) { ForgeController.listSavedWebsites(ctx) }
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxSize()) {
        NovaTopBar(title = "History & Websites")
        if (appState.conversations.isEmpty() && savedSites.isEmpty()) {
            NovaEmptyState(
                icon = Icons.Rounded.History,
                title = "Nothing saved yet",
                subtitle = "Your chats and Forge websites will appear here."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = NovaSpacing.md,
                    end = NovaSpacing.md,
                    bottom = bottomInset + NovaSpacing.lg
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (savedSites.isNotEmpty()) {
                    item { NovaSectionHeader("Saved Websites") }
                    items(savedSites, key = { it.absolutePath }) { file ->
                        NovaGlassCard(onClick = { ForgeController.openSaved(file) }) {
                            Text(file.nameWithoutExtension, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${file.length() / 1024} KB • ${fmt.format(Date(file.lastModified()))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textSecondary
                            )
                        }
                    }
                }
                if (appState.conversations.isNotEmpty()) {
                    item { NovaSectionHeader("Recent Chats") }
                    items(appState.conversations, key = { it.id }) { item ->
                        NovaGlassCard {
                            Text(item.title, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(item.preview, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PersonalityScreen(appState: NovaAppState, onBack: () -> Unit) {
    val c = LocalNovaColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        NovaTopBar(title = "Personality", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(NovaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(Personality.entries) { p ->
                val selected = appState.personality == p
                NovaGlassCard(onClick = { appState.applyPersonality(p) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = p.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) c.accent else c.textPrimary
                            )
                            Text(p.description, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (selected) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = c.accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OrbStyleScreen(appState: NovaAppState, onBack: () -> Unit) {
    val c = LocalNovaColors.current
    Column(modifier = Modifier.fillMaxSize()) {
        NovaTopBar(title = "Orb Style", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(NovaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(NovaOrbStyle.entries) { style ->
                val selected = appState.orbStyle == style
                NovaGlassCard(onClick = { appState.applyOrbStyle(style) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LiaOrb3D(
                            state = NovaOrbState.IDLE,
                            style = style,
                            size = 64.dp,
                            assistantName = appState.assistantName
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = style.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) c.accent else c.textPrimary
                            )
                            Text(style.subtitle, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (selected) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = c.accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val micOk = ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    val contactsOk = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    val callOk = ContextCompat.checkSelfPermission(ctx, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    val notifOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    val overlayOk = Settings.canDrawOverlays(ctx)
    val a11yOk = isAccessibilityEnabled(ctx)

    Column(modifier = Modifier.fillMaxSize()) {
        NovaTopBar(title = "Permissions", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(NovaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                NovaGlassCard {
                    NovaSettingsRow(
                        icon = Icons.Rounded.Mic,
                        title = "Microphone",
                        subtitle = "Required for live voice",
                        value = if (micOk) "Granted" else "Tap to grant",
                        onClick = { openAppSettings(ctx) }
                    )
                    NovaSettingsRow(
                        icon = Icons.Rounded.Contacts,
                        title = "Contacts",
                        subtitle = "Call and message by name",
                        value = if (contactsOk) "Granted" else "Tap to grant",
                        onClick = { openAppSettings(ctx) }
                    )
                    NovaSettingsRow(
                        icon = Icons.Rounded.Call,
                        title = "Phone Call",
                        subtitle = "Place calls directly",
                        value = if (callOk) "Granted" else "Tap to grant",
                        onClick = { openAppSettings(ctx) }
                    )
                    NovaSettingsRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Notifications",
                        subtitle = "Voice background & Forge alerts",
                        value = if (notifOk) "Granted" else "Tap to grant",
                        onClick = { openAppSettings(ctx) }
                    )
                    if (FlavorInfo.IS_DIRECT) {
                        NovaSettingsRow(
                            icon = Icons.Rounded.AccessibilityNew,
                            title = "Accessibility Control",
                            subtitle = "Tap, type, scroll & auto-Send",
                            value = if (a11yOk) "Enabled" else "Enable",
                            onClick = {
                                ctx.startActivity(
                                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        )
                        NovaSettingsRow(
                            icon = Icons.Rounded.Layers,
                            title = "Display Over Other Apps",
                            subtitle = "Edge glow while talking",
                            value = if (overlayOk) "Enabled" else "Enable",
                            onClick = {
                                ctx.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${ctx.packageName}")
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(appState: NovaAppState, onBack: () -> Unit) {
    var userDraft by remember { mutableStateOf(appState.userName) }
    var assistantDraft by remember { mutableStateOf(appState.assistantName) }

    Column(modifier = Modifier.fillMaxSize()) {
        NovaTopBar(title = "Profile", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(NovaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            NovaGlassCard {
                Text("Your Name", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                NovaTextField(
                    value = userDraft,
                    onValueChange = { userDraft = it },
                    placeholder = "Your name"
                )
                Spacer(Modifier.height(14.dp))
                Text("Assistant Name", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                NovaTextField(
                    value = assistantDraft,
                    onValueChange = { assistantDraft = it },
                    placeholder = AssistantBrand.NAME
                )
                Spacer(Modifier.height(16.dp))
                NovaButton(
                    text = "Save Profile",
                    onClick = {
                        appState.applyUserName(userDraft)
                        appState.applyAssistantName(assistantDraft)
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        NovaTopBar(title = "Privacy", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(NovaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NovaGlassCard {
                Text("On-Device Storage", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Your Gemini API key is encrypted on your phone and never sent anywhere except Google's Gemini API.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            NovaGlassCard {
                Text("Microphone & Accessibility", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Audio streams only while Voice Mode is active. Accessibility actions run only when you ask ${AssistantBrand.NAME} to control the screen.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
fun AboutScreen(appState: NovaAppState, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        NovaTopBar(title = "About ${appState.assistantName}", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(NovaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NovaGlassCard {
                Text(AssistantBrand.FULL_NAME, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Version ${BuildConfig.VERSION_NAME} (${FlavorInfo.NAME})",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Native Android voice, phone control, text chat, and live 3D Website Forge powered by Gemini.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
fun DebugScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val lastTurnLatencyMs by VoiceLatencyTracker.lastTurnLatencyMs.collectAsState()
    val reconnectCount by VoiceLatencyTracker.reconnectCount.collectAsState()
    val state by VoiceSessionManager.state.collectAsState()
    val detected by VoiceSessionManager.detectedLanguage.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        NovaTopBar(title = "Debug & Latency", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(NovaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            NovaGlassCard {
                Text("Session State: ${state.name}", style = MaterialTheme.typography.titleMedium)
                Text("Detected Language: ${detected.name}", style = MaterialTheme.typography.bodyMedium)
                Text("API Key Present: ${ApiKeyStore.hasKey(ctx)}", style = MaterialTheme.typography.bodyMedium)
                Text("Last Turn Latency: ${lastTurnLatencyMs} ms", style = MaterialTheme.typography.bodyMedium)
                Text("Reconnect Count: ${reconnectCount}", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun openAppSettings(ctx: Context) {
    ctx.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

private fun isAccessibilityEnabled(ctx: Context): Boolean {
    val am = ctx.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager ?: return false
    val enabled = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
    return enabled.any { it.resolveInfo?.serviceInfo?.packageName == ctx.packageName }
}
