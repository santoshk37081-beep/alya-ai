package com.Lia.assistant.data

enum class ThemeMode(val displayName: String) {
    DARK("Night Indigo"),
    LIGHT("Daylight"),
    SYSTEM("System Default")
}

enum class NovaOrbStyle(val displayName: String, val subtitle: String) {
    NOVA("Nova 3D", "GPU glowing energy sphere"),
    AURORA("Aurora", "Flowing northern rings"),
    PLASMA("Plasma", "Orbiting cosmic particles"),
    GLASS("Glass", "Translucent crystal sheen"),
    ENERGY("Energy", "High-pulse reactor"),
    MINIMAL("Minimal", "Calm subtle halo"),
    ARCHER("Archer", "400-star golden spiral")
}

enum class LanguagePreference(val displayName: String, val description: String) {
    AUTO("Auto (Smart)", "Follows whatever you speak"),
    HINDI("Hindi", "Replies in Hindi"),
    HINGLISH("Hinglish", "Natural Hindi + English mix"),
    ENGLISH("English", "Replies in clear English")
}

enum class NovaOrbState {
    IDLE, LISTENING, THINKING, SPEAKING, CONNECTING, ERROR
}

data class ChatMessage(
    val id: String,
    val text: String,
    val isUser: Boolean,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val forgePrompt: String? = null,
    val imageBase64: String? = null,
    val imageMimeType: String = "image/jpeg"
)

data class SavedConversation(
    val id: String,
    val title: String,
    val timestamp: Long,
    val preview: String
)
