package com.Lia.assistant.voice

class ToolCallDeduplicator(private val maxEntries: Int = 256) {
    private val seen = LinkedHashSet<String>()

    @Synchronized
    fun shouldProcess(id: String): Boolean {
        if (id.isBlank()) return true
        if (seen.contains(id)) return false
        seen.add(id)
        if (seen.size > maxEntries) {
            val it = seen.iterator()
            if (it.hasNext()) {
                it.next()
                it.remove()
            }
        }
        return true
    }

    @Synchronized
    fun clear() {
        seen.clear()
    }
}
