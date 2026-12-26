package com.Lia.assistant.data

import android.content.Context

object ApiKeyStore {
    private const val PREFS = "nova_prefs"
    private const val KEY = "gemini_api_key"

    fun getKey(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "")?.trim().orEmpty()

    fun saveKey(ctx: Context, key: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, key.trim())
            .apply()
    }

    fun clearKey(ctx: Context) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY)
            .apply()
    }

    fun hasKey(ctx: Context): Boolean = getKey(ctx).isNotBlank()
}
