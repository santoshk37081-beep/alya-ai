package com.Lia.assistant.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.Lia.assistant.voice.VoiceSessionManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.assistantDataStore by preferencesDataStore(name = "assistant_settings")

object PersonalityRepository {
    private val KEY_PERSONALITY = stringPreferencesKey("personality")
    private val KEY_LANGUAGE = stringPreferencesKey("language")
    private val KEY_ASSISTANT_NAME = stringPreferencesKey("assistant_name")
    private val KEY_VOICE_NAME = stringPreferencesKey("voice_name")

    fun personalityFlow(ctx: Context): Flow<Personality> =
        ctx.assistantDataStore.data.map { prefs ->
            val raw = prefs[KEY_PERSONALITY] ?: NovaPreferences.getString(ctx, NovaPreferences.Keys.PERSONALITY, Personality.NORMAL.name)
            runCatching { Personality.valueOf(raw) }.getOrDefault(Personality.NORMAL)
        }

    fun languageFlow(ctx: Context): Flow<LanguagePreference> =
        ctx.assistantDataStore.data.map { prefs ->
            val raw = prefs[KEY_LANGUAGE] ?: NovaPreferences.getString(ctx, NovaPreferences.Keys.LANGUAGE, LanguagePreference.AUTO.name)
            runCatching { LanguagePreference.valueOf(raw) }.getOrDefault(LanguagePreference.AUTO)
        }

    fun assistantNameFlow(ctx: Context): Flow<String> =
        ctx.assistantDataStore.data.map { prefs ->
            prefs[KEY_ASSISTANT_NAME]?.takeIf { it.isNotBlank() }
                ?: NovaPreferences.getString(ctx, NovaPreferences.Keys.ASSISTANT_NAME, AssistantBrand.NAME).ifBlank { AssistantBrand.NAME }
        }

    fun voiceNameFlow(ctx: Context): Flow<String> =
        ctx.assistantDataStore.data.map { prefs ->
            prefs[KEY_VOICE_NAME]?.takeIf { it.isNotBlank() }
                ?: NovaPreferences.getString(ctx, NovaPreferences.Keys.VOICE_NAME, "Aoede").ifBlank { "Aoede" }
        }

    suspend fun getPersonality(ctx: Context): Personality = personalityFlow(ctx).first()
    suspend fun getLanguage(ctx: Context): LanguagePreference = languageFlow(ctx).first()
    suspend fun getAssistantName(ctx: Context): String = assistantNameFlow(ctx).first()
    suspend fun getVoiceName(ctx: Context): String = voiceNameFlow(ctx).first()

    suspend fun setPersonality(ctx: Context, value: Personality) {
        ctx.assistantDataStore.edit { it[KEY_PERSONALITY] = value.name }
        NovaPreferences.putString(ctx, NovaPreferences.Keys.PERSONALITY, value.name)
        VoiceSessionManager.refreshInstructions(ctx)
    }

    suspend fun setLanguage(ctx: Context, value: LanguagePreference) {
        ctx.assistantDataStore.edit { it[KEY_LANGUAGE] = value.name }
        NovaPreferences.putString(ctx, NovaPreferences.Keys.LANGUAGE, value.name)
        VoiceSessionManager.refreshInstructions(ctx)
    }

    suspend fun setAssistantName(ctx: Context, value: String) {
        val clean = value.trim().ifBlank { AssistantBrand.NAME }
        ctx.assistantDataStore.edit { it[KEY_ASSISTANT_NAME] = clean }
        NovaPreferences.putString(ctx, NovaPreferences.Keys.ASSISTANT_NAME, clean)
        VoiceSessionManager.refreshInstructions(ctx)
    }

    suspend fun setVoiceName(ctx: Context, value: String) {
        val clean = value.trim().ifBlank { "Aoede" }
        ctx.assistantDataStore.edit { it[KEY_VOICE_NAME] = clean }
        NovaPreferences.putString(ctx, NovaPreferences.Keys.VOICE_NAME, clean)
        VoiceSessionManager.refreshInstructions(ctx)
    }
}
