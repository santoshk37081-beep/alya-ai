package com.Lia.assistant.voice

object ConversationMemory {
    data class Turn(val isUser: Boolean, val text: String)

    private val turns = mutableListOf<Turn>()
    private const val MAX_TURNS = 12
    private const val MAX_CHARS = 1600

    @Synchronized
    fun add(isUser: Boolean, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        turns.add(Turn(isUser, clean))
        while (turns.size > MAX_TURNS) {
            turns.removeAt(0)
        }
    }

    @Synchronized
    fun clear() {
        turns.clear()
    }

    @Synchronized
    fun recap(): String? {
        if (turns.isEmpty()) return null
        val lines = turns.map { t -> "${if (t.isUser) "User" else "You"}: ${t.text}" }
        val joined = lines.joinToString("\n")
        return if (joined.length > MAX_CHARS) joined.takeLast(MAX_CHARS) else joined
    }
}
