package com.Lia.assistant.voice

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object ConversationMemory {
    data class Turn(
        val isUser: Boolean,
        val text: String,
        val timestamp: Long = System.currentTimeMillis()
    )

    private val turns = mutableListOf<Turn>()
    private const val FILE_NAME = "alya_memory.json"
    private const val MAX_DISK_TURNS = 2000
    private const val RECENT_RECAP_TURNS = 16
    private const val MAX_RECAP_CHARS = 2200

    @Volatile
    private var loaded = false
    private var appFilesDir: File? = null

    @Synchronized
    fun init(ctx: Context) {
        appFilesDir = ctx.applicationContext.filesDir
        if (loaded) return
        loaded = true
        loadFromDisk()
    }

    @Synchronized
    private fun loadFromDisk() {
        val dir = appFilesDir ?: return
        val file = File(dir, FILE_NAME)
        if (!file.exists()) return
        try {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            turns.clear()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val text = obj.optString("text", "").trim()
                if (text.isEmpty()) continue
                turns.add(
                    Turn(
                        isUser = obj.optBoolean("isUser", true),
                        text = text,
                        timestamp = obj.optLong("ts", 0L)
                    )
                )
            }
        } catch (_: Exception) {
        }
    }

    @Synchronized
    private fun saveToDisk() {
        val dir = appFilesDir ?: return
        try {
            val arr = JSONArray()
            val start = (turns.size - MAX_DISK_TURNS).coerceAtLeast(0)
            for (i in start until turns.size) {
                val t = turns[i]
                arr.put(
                    JSONObject()
                        .put("isUser", t.isUser)
                        .put("text", t.text)
                        .put("ts", t.timestamp)
                )
            }
            File(dir, FILE_NAME).writeText(arr.toString(), Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    @Synchronized
    fun add(isUser: Boolean, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        // Avoid saving duplicate consecutive fragments
        val last = turns.lastOrNull()
        if (last != null && last.isUser == isUser && last.text == clean) return
        turns.add(Turn(isUser, clean))
        while (turns.size > MAX_DISK_TURNS) {
            turns.removeAt(0)
        }
        saveToDisk()
    }

    @Synchronized
    fun clear() {
        turns.clear()
        appFilesDir?.let { File(it, FILE_NAME).delete() }
    }

    @Synchronized
    fun recap(): String? {
        if (turns.isEmpty()) return null
        val slice = if (turns.size > RECENT_RECAP_TURNS) {
            turns.takeLast(RECENT_RECAP_TURNS)
        } else {
            turns
        }
        val lines = slice.map { t -> "${if (t.isUser) "User" else "You"}: ${t.text}" }
        val joined = lines.joinToString("\n")
        return if (joined.length > MAX_RECAP_CHARS) joined.takeLast(MAX_RECAP_CHARS) else joined
    }

    @Synchronized
    fun search(query: String, limit: Int = 15): List<String> {
        val q = query.trim().lowercase()
        val matches = if (q.isEmpty()) {
            turns.takeLast(limit)
        } else {
            val words = q.split(Regex("\\s+")).filter { it.length >= 2 }
            turns.filter { t ->
                val lower = t.text.lowercase()
                words.any { lower.contains(it) }
            }.takeLast(limit)
        }
        return matches.map { t -> "${if (t.isUser) "User" else "You"}: ${t.text}" }
    }

    @Synchronized
    fun totalCount(): Int = turns.size
}
