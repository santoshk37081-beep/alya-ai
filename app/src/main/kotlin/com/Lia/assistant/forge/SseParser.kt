package com.Lia.assistant.forge

import org.json.JSONObject

object SseParser {
    fun extractText(jsonLine: String): String {
        val raw = jsonLine.removePrefix("data:").trim()
        if (raw.isBlank() || raw == "[DONE]") return ""
        return runCatching {
            val root = JSONObject(raw)
            val candidates = root.optJSONArray("candidates") ?: return ""
            val parts = candidates.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts") ?: return ""
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                sb.append(parts.optJSONObject(i)?.optString("text", "").orEmpty())
            }
            sb.toString()
        }.getOrDefault("")
    }

    fun extractFinishReason(jsonLine: String): String? {
        val raw = jsonLine.removePrefix("data:").trim()
        if (raw.isBlank() || raw == "[DONE]") return null
        return runCatching {
            val root = JSONObject(raw)
            val reason = root.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optString("finishReason", "")
                .orEmpty()
            reason.ifBlank { null }
        }.getOrNull()
    }

    fun extractError(jsonLine: String): String? {
        val raw = jsonLine.removePrefix("data:").trim()
        if (raw.isBlank() || raw == "[DONE]") return null
        return runCatching {
            val err = JSONObject(raw).optJSONObject("error") ?: return null
            err.optString("message", "").ifBlank { err.optString("status", "Unknown error") }
        }.getOrNull()
    }
}
