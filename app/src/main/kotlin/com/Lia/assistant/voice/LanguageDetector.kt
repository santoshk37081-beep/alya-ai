package com.Lia.assistant.voice

enum class DetectedLanguage { HINDI, HINGLISH, ENGLISH, UNKNOWN }

object LanguageDetector {
    private val HINGLISH_MARKERS = setOf(
        "hai", "hain", "ho", "kya", "kyun", "kaise", "nahi", "haan", "mujhe", "tumhe",
        "aap", "mera", "meri", "mere", "yaar", "bhai", "accha", "theek", "matlab",
        "karna", "karo", "raha", "rahi", "rahe", "chahiye", "batao", "suno", "dekho",
        "abhi", "phir", "lekin", "bahut", "thoda", "kuch", "sab", "wala", "wali",
        "kholo", "banao", "chalao", "band", "bolo", "sun", "tum", "hum", "mein", "ko",
        "ka", "ki", "ke", "se", "par", "bhi", "aur", "toh", "na"
    )

    fun detect(text: String): DetectedLanguage {
        if (text.isBlank()) return DetectedLanguage.UNKNOWN
        if (text.any { it in '\u0900'..'\u097F' }) return DetectedLanguage.HINDI
        val words = text.lowercase().split(Regex("[^a-zA-Z']+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return DetectedLanguage.UNKNOWN
        val hits = words.count { it in HINGLISH_MARKERS }
        if (words.size <= 4) {
            return if (hits >= 1) DetectedLanguage.HINGLISH else DetectedLanguage.ENGLISH
        }
        val ratio = hits.toDouble() / words.size.toDouble()
        return if (hits >= 2 || ratio >= 0.15) DetectedLanguage.HINGLISH else DetectedLanguage.ENGLISH
    }
}
