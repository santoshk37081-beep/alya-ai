package com.Lia.assistant.voice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object EchoGuard {
    const val ECHO_TAIL_MS = 450L
    private const val WATCHDOG_MS = 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var activePlaybacks = 0
    @Volatile
    private var muted = false
    private var tailJob: Job? = null
    private var watchdogJob: Job? = null

    @Synchronized
    fun notifyPlaybackStarted() {
        activePlaybacks++
        tailJob?.cancel()
        tailJob = null
        muted = true
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            delay(WATCHDOG_MS)
            reset()
        }
    }

    @Synchronized
    fun notifyPlaybackStopped() {
        if (activePlaybacks > 0) activePlaybacks--
        if (activePlaybacks == 0) {
            tailJob?.cancel()
            tailJob = scope.launch {
                delay(ECHO_TAIL_MS)
                synchronized(EchoGuard) {
                    if (activePlaybacks == 0) {
                        muted = false
                        watchdogJob?.cancel()
                    }
                }
            }
        }
    }

    fun isMicMuted(): Boolean = muted

    @Synchronized
    fun reset() {
        activePlaybacks = 0
        muted = false
        tailJob?.cancel()
        tailJob = null
        watchdogJob?.cancel()
        watchdogJob = null
    }
}
