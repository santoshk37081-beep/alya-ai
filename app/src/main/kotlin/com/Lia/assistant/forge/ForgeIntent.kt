package com.Lia.assistant.forge

object ForgeIntent {
    private val subjects = listOf(
        "website", "web site", "webpage", "web page", "landing page",
        "portfolio site", "site", "वेबसाइट"
    )
    private val buildVerbs = listOf(
        "build", "create", "make", "design", "generate", "forge", "code",
        "bana", "banao", "banaao", "banaye", "banaiye", "बनाओ", "बना"
    )
    private val questionPrefixes = listOf(
        "what is", "how to", "how do", "why", "can you explain", "tell me about",
        "kya hota hai", "kaise bante", "क्या है"
    )

    fun extract(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return null
        val lower = trimmed.lowercase()
        if (trimmed.endsWith("?") && questionPrefixes.any { lower.startsWith(it) }) {
            return null
        }
        val hasSubject = subjects.any { lower.contains(it) }
        val hasVerb = buildVerbs.any { lower.contains(it) }
        return if (hasSubject && hasVerb) trimmed else null
    }
}
