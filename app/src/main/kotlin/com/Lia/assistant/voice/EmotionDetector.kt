package com.Lia.assistant.voice

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AvatarEmotion(val label: String) {
    NEUTRAL("Calm"),
    HAPPY("Happy"),
    SHY("Shy"),
    SURPRISED("Surprised"),
    SAD("Caring"),
    POUT("Playful Pout")
}

object EmotionDetector {
    private val _current = MutableStateFlow(AvatarEmotion.NEUTRAL)
    val current: StateFlow<AvatarEmotion> = _current.asStateFlow()

    private val happyWords = listOf(
        "haha", "hehe", "yay", "awesome", "great", "amazing", "happy", "glad", "wonderful",
        "congrats", "congratulations", "nice", "perfect", "cool", "best", "fun", "enjoy",
        "khush", "mast", "badiya", "badhiya", "shabaash", "bahut achha", "achha laga", "maza",
        "खुश", "मस्त", "बढ़िया", "अच्छा लगा", "वाह", "मज़ा", "😊", "😄", "🎉", "✨"
    )
    private val shyWords = listOf(
        "blush", "cute", "sweet", "pretty", "beautiful", "love you", "miss you", "adore",
        "shy", "embarrass", "aww", "flirt", "darling", "pyari", "pyaari", "khoobsurat",
        "khubsurat", "sharma", "dil", "tareef", "taareef", "pasand", "प्यारी", "खूबसूरत",
        "शर्मा", "तारीफ", "दिल", "❤️", "🥰", "😳", "🌸"
    )
    private val surprisedWords = listOf(
        "wow", "whoa", "oh!", "really?", "no way", "unbelievable", "omg", "seriously",
        "shocking", "surprise", "incredible", "sach me", "sachhi", "kya baat", "arre wah",
        "arey wah", "hairaan", "सच में", "क्या बात", "अरे वाह", "हैरान", "😲", "😮", "🤯"
    )
    private val sadWords = listOf(
        "sorry", "sad", "tired", "upset", "hurt", "stress", "worried", "cry", "pain",
        "alone", "bad day", "miss", "udaas", "thak", "pareshan", "dukh", "dard", "maaf",
        "bura laga", "tension", "उदास", "थक", "परेशान", "दुख", "माफ़", "बुरा लगा", "😢", "😔", "🥺"
    )
    private val poutWords = listOf(
        "hmph", "not fair", "rude", "tease", "jealous", "angry", "mad", "hey!", "stop it",
        "gussa", "naraz", "naraaz", "chidha", "bura", "galat baat", "नाराज़", "गुस्सा",
        "चिढ़", "गलत बात", "😤", "😠", "😒"
    )

    fun detectAndUpdate(text: String) {
        val lower = text.lowercase()
        if (lower.isBlank()) return
        val next = when {
            shyWords.any { lower.contains(it) } -> AvatarEmotion.SHY
            poutWords.any { lower.contains(it) } -> AvatarEmotion.POUT
            surprisedWords.any { lower.contains(it) } -> AvatarEmotion.SURPRISED
            sadWords.any { lower.contains(it) } -> AvatarEmotion.SAD
            happyWords.any { lower.contains(it) } -> AvatarEmotion.HAPPY
            else -> AvatarEmotion.NEUTRAL
        }
        _current.value = next
    }

    fun reset() {
        _current.value = AvatarEmotion.NEUTRAL
    }
}
