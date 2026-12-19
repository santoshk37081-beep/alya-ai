package com.Lia.assistant.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import com.Lia.assistant.ui.fx.AvatarCharacter
import kotlinx.coroutines.launch

class NovaAppState(private val ctx: Context) {
    private val ioScope = CoroutineScope(Dispatchers.IO)

    var themeMode by mutableStateOf(
        runCatching { ThemeMode.valueOf(NovaPreferences.getString(ctx, NovaPreferences.Keys.THEME_MODE, ThemeMode.DARK.name)) }
            .getOrDefault(ThemeMode.DARK)
    )
    var reducedMotion by mutableStateOf(NovaPreferences.getBoolean(ctx, NovaPreferences.Keys.REDUCED_MOTION, false))
    var orbStyle by mutableStateOf(
        runCatching { NovaOrbStyle.valueOf(NovaPreferences.getString(ctx, NovaPreferences.Keys.ORB_STYLE, NovaOrbStyle.NOVA.name)) }
            .getOrDefault(NovaOrbStyle.NOVA)
    )
    var personality by mutableStateOf(
        runCatching { Personality.valueOf(NovaPreferences.getString(ctx, NovaPreferences.Keys.PERSONALITY, Personality.NORMAL.name)) }
            .getOrDefault(Personality.NORMAL)
    )
    var assistantName by mutableStateOf(
        NovaPreferences.getString(ctx, NovaPreferences.Keys.ASSISTANT_NAME, AssistantBrand.NAME).ifBlank { AssistantBrand.NAME }
    )
    var userName by mutableStateOf(NovaPreferences.getString(ctx, NovaPreferences.Keys.USER_NAME, ""))
    var language by mutableStateOf(
        runCatching { LanguagePreference.valueOf(NovaPreferences.getString(ctx, NovaPreferences.Keys.LANGUAGE, LanguagePreference.AUTO.name)) }
            .getOrDefault(LanguagePreference.AUTO)
    )
    var voiceName by mutableStateOf(
        NovaPreferences.getString(ctx, NovaPreferences.Keys.VOICE_NAME, "Aoede").ifBlank { "Aoede" }
    )
    var speechSpeed by mutableFloatStateOf(NovaPreferences.getFloat(ctx, NovaPreferences.Keys.SPEECH_SPEED, 1.0f))
    var voiceVolume by mutableFloatStateOf(NovaPreferences.getFloat(ctx, NovaPreferences.Keys.VOICE_VOLUME, 1.0f))
    var hasOnboarded by mutableStateOf(NovaPreferences.getBoolean(ctx, NovaPreferences.Keys.HAS_ONBOARDED, false))
    var useAnimeAvatar by mutableStateOf(NovaPreferences.getBoolean(ctx, NovaPreferences.Keys.USE_ANIME_AVATAR, true))
    var avatarCharacter by mutableStateOf(
        runCatching { AvatarCharacter.valueOf(NovaPreferences.getString(ctx, NovaPreferences.Keys.SELECTED_CHARACTER, AvatarCharacter.ALYA.name)) }
            .getOrDefault(AvatarCharacter.ALYA)
    )
    var customAvatarPath by mutableStateOf(NovaPreferences.getString(ctx, NovaPreferences.Keys.CUSTOM_AVATAR_PATH, ""))
    var conversations by mutableStateOf<List<SavedConversation>>(emptyList())

    fun applyThemeMode(mode: ThemeMode) {
        themeMode = mode
        NovaPreferences.putString(ctx, NovaPreferences.Keys.THEME_MODE, mode.name)
    }

    fun applyReducedMotion(enabled: Boolean) {
        reducedMotion = enabled
        NovaPreferences.putBoolean(ctx, NovaPreferences.Keys.REDUCED_MOTION, enabled)
    }

    fun applyOrbStyle(style: NovaOrbStyle) {
        orbStyle = style
        NovaPreferences.putString(ctx, NovaPreferences.Keys.ORB_STYLE, style.name)
    }

    fun applyPersonality(p: Personality) {
        personality = p
        NovaPreferences.putString(ctx, NovaPreferences.Keys.PERSONALITY, p.name)
        ioScope.launch { PersonalityRepository.setPersonality(ctx, p) }
    }

    fun applyAssistantName(name: String) {
        val clean = name.trim().ifBlank { AssistantBrand.NAME }
        assistantName = clean
        NovaPreferences.putString(ctx, NovaPreferences.Keys.ASSISTANT_NAME, clean)
        ioScope.launch { PersonalityRepository.setAssistantName(ctx, clean) }
    }

    fun applyUserName(name: String) {
        userName = name.trim()
        NovaPreferences.putString(ctx, NovaPreferences.Keys.USER_NAME, userName)
    }

    fun applyLanguage(lang: LanguagePreference) {
        language = lang
        NovaPreferences.putString(ctx, NovaPreferences.Keys.LANGUAGE, lang.name)
        ioScope.launch { PersonalityRepository.setLanguage(ctx, lang) }
    }

    fun applyVoiceName(voice: String) {
        voiceName = voice.trim().ifBlank { "Aoede" }
        NovaPreferences.putString(ctx, NovaPreferences.Keys.VOICE_NAME, voiceName)
        ioScope.launch { PersonalityRepository.setVoiceName(ctx, voiceName) }
    }

    fun applySpeechSpeed(speed: Float) {
        speechSpeed = speed.coerceIn(0.6f, 1.6f)
        NovaPreferences.putFloat(ctx, NovaPreferences.Keys.SPEECH_SPEED, speechSpeed)
    }

    fun applyVoiceVolume(vol: Float) {
        voiceVolume = vol.coerceIn(0.1f, 1.0f)
        NovaPreferences.putFloat(ctx, NovaPreferences.Keys.VOICE_VOLUME, voiceVolume)
    }

    fun applyAvatarCharacter(ch: AvatarCharacter) {
        avatarCharacter = ch
        NovaPreferences.putString(ctx, NovaPreferences.Keys.SELECTED_CHARACTER, ch.name)
    }

    fun applyCustomAvatarPath(path: String) {
        customAvatarPath = path
        NovaPreferences.putString(ctx, NovaPreferences.Keys.CUSTOM_AVATAR_PATH, path)
    }

    fun applyUseAnimeAvatar(enabled: Boolean) {
        useAnimeAvatar = enabled
        NovaPreferences.putBoolean(ctx, NovaPreferences.Keys.USE_ANIME_AVATAR, enabled)
    }

    fun applyHasOnboarded(done: Boolean) {
        hasOnboarded = done
        NovaPreferences.putBoolean(ctx, NovaPreferences.Keys.HAS_ONBOARDED, done)
    }

    fun addConversationRecord(title: String, preview: String) {
        val item = SavedConversation(
            id = System.currentTimeMillis().toString(),
            title = title.take(40).ifBlank { "Conversation" },
            timestamp = System.currentTimeMillis(),
            preview = preview.take(120)
        )
        conversations = (listOf(item) + conversations).take(30)
    }
}
