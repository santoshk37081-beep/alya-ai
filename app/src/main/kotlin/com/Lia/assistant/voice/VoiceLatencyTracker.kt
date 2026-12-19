package com.Lia.assistant.voice

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object VoiceLatencyTracker {
    private val _reconnectCount = MutableStateFlow(0)
    val reconnectCount: StateFlow<Int> = _reconnectCount.asStateFlow()

    private val _lastTurnLatencyMs = MutableStateFlow(0L)
    val lastTurnLatencyMs: StateFlow<Long> = _lastTurnLatencyMs.asStateFlow()

    @Volatile
    private var speechEndMs = 0L

    fun markSpeechEnd(nowMs: Long = System.currentTimeMillis()) {
        speechEndMs = nowMs
    }

    fun markFirstAudio(nowMs: Long = System.currentTimeMillis()) {
        if (speechEndMs > 0L && nowMs >= speechEndMs) {
            _lastTurnLatencyMs.value = nowMs - speechEndMs
        }
    }

    fun incrementReconnect() {
        _reconnectCount.value = _reconnectCount.value + 1
    }

    fun reset() {
        _reconnectCount.value = 0
        _lastTurnLatencyMs.value = 0L
        speechEndMs = 0L
    }
}
