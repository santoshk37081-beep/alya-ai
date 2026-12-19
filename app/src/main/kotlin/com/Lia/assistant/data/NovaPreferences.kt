package com.Lia.assistant.data

import android.content.Context

object NovaPreferences {
    private const val PREFS = "nova_prefs"

    object Keys {
        const val THEME_MODE = "theme_mode"
        const val REDUCED_MOTION = "reduced_motion"
        const val ORB_STYLE = "orb_style"
        const val PERSONALITY = "personality"
        const val USER_NAME = "user_name"
        const val VOICE_INPUT_ENABLED = "voice_input_enabled"
        const val WAKE_WORD_ENABLED = "wake_word_enabled"
        const val LANGUAGE = "language"
        const val HAS_ONBOARDED = "has_onboarded"
        const val VOICE_NAME = "voice_name"
        const val RESPONSE_STYLE = "response_style"
        const val SPEECH_SPEED = "speech_speed"
        const val VOICE_VOLUME = "voice_volume"
        const val ASSISTANT_NAME = "assistant_name"
        const val USE_ANIME_AVATAR = "use_anime_avatar"
        const val SELECTED_CHARACTER = "selected_character"
        const val CUSTOM_AVATAR_PATH = "custom_avatar_path"
    }

    fun getString(ctx: Context, key: String, def: String = ""): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(key, def) ?: def

    fun putString(ctx: Context, key: String, value: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(key, value).apply()
    }

    fun getBoolean(ctx: Context, key: String, def: Boolean = false): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(key, def)

    fun putBoolean(ctx: Context, key: String, value: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(key, value).apply()
    }

    fun getFloat(ctx: Context, key: String, def: Float = 1f): Float =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getFloat(key, def)

    fun putFloat(ctx: Context, key: String, value: Float) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putFloat(key, value).apply()
    }
}
