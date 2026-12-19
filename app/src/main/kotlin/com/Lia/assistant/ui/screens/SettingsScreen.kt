package com.Lia.assistant.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.unit.dp
import com.Lia.assistant.ui.fx.AvatarCharacter
import java.io.File
import com.Lia.assistant.data.ApiKeyStore
import com.Lia.assistant.data.LanguagePreference
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.data.ThemeMode
import com.Lia.assistant.ui.components.NovaButton
import com.Lia.assistant.ui.components.NovaButtonVariant
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaSectionHeader
import com.Lia.assistant.ui.components.NovaSettingsRow
import com.Lia.assistant.ui.components.NovaTextField
import com.Lia.assistant.ui.components.NovaTopBar
import com.Lia.assistant.ui.theme.LocalBottomBarInset
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaSpacing

@Composable
fun SettingsScreen(
    appState: NovaAppState,
    onOpenPersonality: () -> Unit,
    onOpenOrbStyle: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenDebug: () -> Unit
) {
    val ctx = LocalContext.current
    val c = LocalNovaColors.current
    val bottomInset = LocalBottomBarInset.current

    var hasKey by remember { mutableStateOf(ApiKeyStore.hasKey(ctx)) }
    var showKeyDialog by remember { mutableStateOf(false) }
    var keyDraft by remember { mutableStateOf("") }
    var showLangDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showVoiceDialog by remember { mutableStateOf(false) }
    var showCharacterDialog by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val outFile = File(ctx.filesDir, "custom_avatar.png")
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
                appState.applyCustomAvatarPath(outFile.absolutePath)
                appState.applyAvatarCharacter(AvatarCharacter.CUSTOM)
                appState.applyUseAnimeAvatar(true)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        NovaTopBar(title = "Settings")
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = NovaSpacing.md,
                end = NovaSpacing.md,
                bottom = bottomInset + NovaSpacing.lg
            ),
            verticalArrangement = Arrangement.spacedBy(NovaSpacing.sm)
        ) {
            item {
                NovaSectionHeader("Gemini API Key")
                NovaGlassCard {
                    NovaSettingsRow(
                        icon = Icons.Rounded.Key,
                        title = "Gemini API Key",
                        subtitle = if (hasKey) "Encrypted key saved on device" else "Required for Voice, Chat & Forge",
                        value = if (hasKey) "Saved" else "Add",
                        onClick = {
                            keyDraft = ApiKeyStore.getKey(ctx)
                            showKeyDialog = true
                        }
                    )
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp)
                    )
                }
            }

            item {
                NovaSectionHeader("Assistant")
                NovaGlassCard {
                    NovaSettingsRow(
                        icon = Icons.Rounded.Psychology,
                        title = "Personality",
                        subtitle = appState.personality.description,
                        value = appState.personality.displayName,
                        onClick = onOpenPersonality
                    )
                    NovaSettingsRow(
                        icon = Icons.Rounded.Person,
                        title = "Anime Character Mode",
                        subtitle = if (appState.useAnimeAvatar) "Showing animated Alya avatar" else "Showing 3D Orb",
                        checked = appState.useAnimeAvatar,
                        onCheckedChange = { appState.applyUseAnimeAvatar(it) }
                    )
                    NovaSettingsRow(
                        icon = Icons.Rounded.Person,
                        title = "Character & Custom Photo",
                        subtitle = appState.avatarCharacter.subtitle,
                        value = appState.avatarCharacter.displayName,
                        onClick = { showCharacterDialog = true }
                    )
                    NovaSettingsRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Orb Style",
                        subtitle = appState.orbStyle.subtitle,
                        value = appState.orbStyle.displayName,
                        onClick = onOpenOrbStyle
                    )
                    NovaSettingsRow(
                        icon = Icons.Rounded.Language,
                        title = "Language",
                        subtitle = appState.language.description,
                        value = appState.language.displayName,
                        onClick = { showLangDialog = true }
                    )
                    NovaSettingsRow(
                        icon = Icons.Rounded.RecordVoiceOver,
                        title = "Voice & Speed",
                        subtitle = "Voice: ${appState.voiceName} • ${String.format("%.1fx", appState.speechSpeed)}",
                        onClick = { showVoiceDialog = true }
                    )
                }
            }

            item {
                NovaSectionHeader("Appearance")
                NovaGlassCard {
                    NovaSettingsRow(
                        icon = Icons.Rounded.DarkMode,
                        title = "Theme",
                        value = appState.themeMode.displayName,
                        onClick = { showThemeDialog = true }
                    )
                    NovaSettingsRow(
                        icon = Icons.Rounded.Animation,
                        title = "Reduce Motion",
                        subtitle = "Freeze looping animations",
                        checked = appState.reducedMotion,
                        onCheckedChange = { appState.applyReducedMotion(it) }
                    )
                }
            }

            item {
                NovaSectionHeader("Account & System")
                NovaGlassCard {
                    NovaSettingsRow(
                        icon = Icons.Rounded.Person,
                        title = "Profile & Name",
                        value = appState.userName.ifBlank { "Set" },
                        onClick = onOpenProfile
                    )
                    NovaSettingsRow(
                        icon = Icons.Rounded.Security,
                        title = "Permissions",
                        subtitle = "Mic, Contacts, Phone, Accessibility, Overlay",
                        onClick = onOpenPermissions
                    )
                    NovaSettingsRow(
                        icon = Icons.Rounded.Lock,
                        title = "Privacy",
                        onClick = onOpenPrivacy
                    )
                    NovaSettingsRow(
                        icon = Icons.Rounded.Info,
                        title = "About ${appState.assistantName}",
                        onClick = onOpenAbout
                    )
                    NovaSettingsRow(
                        icon = Icons.Rounded.BugReport,
                        title = "Debug & Latency",
                        onClick = onOpenDebug
                    )
                }
            }
        }
    }

    if (showKeyDialog) {
        AlertDialog(
            onDismissRequest = { showKeyDialog = false },
            containerColor = c.surface,
            title = { Text("Gemini API Key", color = c.textPrimary) },
            text = {
                Column {
                    Text(
                        "Get a free key from aistudio.google.com/apikey",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    NovaTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        placeholder = "AIzaSy..."
                    )
                    Spacer(Modifier.height(10.dp))
                    NovaButton(
                        text = "Open Google AI Studio (Get Key)",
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
            },
            confirmButton = {
                NovaButton(
                    text = "Save",
                    onClick = {
                        ApiKeyStore.saveKey(ctx, keyDraft)
                        hasKey = ApiKeyStore.hasKey(ctx)
                        showKeyDialog = false
                    }
                )
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hasKey) {
                        NovaButton(
                            text = "Clear",
                            variant = NovaButtonVariant.TEXT,
                            onClick = {
                                ApiKeyStore.clearKey(ctx)
                                hasKey = false
                                showKeyDialog = false
                            }
                        )
                    }
                    NovaButton(
                        text = "Cancel",
                        variant = NovaButtonVariant.TEXT,
                        onClick = { showKeyDialog = false }
                    )
                }
            }
        )
    }

    if (showLangDialog) {
        AlertDialog(
            onDismissRequest = { showLangDialog = false },
            containerColor = c.surface,
            title = { Text("Select Language", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LanguagePreference.entries.forEach { lang ->
                        NovaGlassCard(onClick = {
                            appState.applyLanguage(lang)
                            showLangDialog = false
                        }) {
                            Text(lang.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(lang.description, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            },
            confirmButton = {
                NovaButton(text = "Close", variant = NovaButtonVariant.TEXT, onClick = { showLangDialog = false })
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            containerColor = c.surface,
            title = { Text("Select Theme", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        NovaGlassCard(onClick = {
                            appState.applyThemeMode(mode)
                            showThemeDialog = false
                        }) {
                            Text(mode.displayName, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            },
            confirmButton = {
                NovaButton(text = "Close", variant = NovaButtonVariant.TEXT, onClick = { showThemeDialog = false })
            }
        )
    }

    if (showVoiceDialog) {
        val voices = listOf("Aoede", "Kore", "Puck", "Charon", "Fenrir")
        AlertDialog(
            onDismissRequest = { showVoiceDialog = false },
            containerColor = c.surface,
            title = { Text("Voice & Speech", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    voices.forEach { v ->
                        NovaGlassCard(onClick = { appState.applyVoiceName(v) }) {
                            Text(
                                text = if (appState.voiceName == v) "$v (Selected)" else v,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (appState.voiceName == v) c.accent else c.textPrimary
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Speed: ${String.format("%.1fx", appState.speechSpeed)}", color = c.textPrimary)
                    Slider(
                        value = appState.speechSpeed,
                        onValueChange = { appState.applySpeechSpeed(it) },
                        valueRange = 0.7f..1.4f,
                        colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent)
                    )
                }
            },
            confirmButton = {
                NovaButton(text = "Done", onClick = { showVoiceDialog = false })
            }
        )
    }

    if (showCharacterDialog) {
        AlertDialog(
            onDismissRequest = { showCharacterDialog = false },
            containerColor = c.surface,
            title = { Text("Choose Character", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AvatarCharacter.entries.forEach { ch ->
                        val selected = appState.avatarCharacter == ch
                        NovaGlassCard(onClick = {
                            if (ch == AvatarCharacter.CUSTOM) {
                                showCharacterDialog = false
                                photoPicker.launch("image/*")
                            } else {
                                appState.applyAvatarCharacter(ch)
                                appState.applyUseAnimeAvatar(true)
                                showCharacterDialog = false
                            }
                        }) {
                            Text(
                                text = if (selected) "${ch.displayName} (Selected)" else ch.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) c.accent else c.textPrimary
                            )
                            Text(ch.subtitle, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            },
            confirmButton = {
                NovaButton(text = "Close", variant = NovaButtonVariant.TEXT, onClick = { showCharacterDialog = false })
            }
        )
    }
}
