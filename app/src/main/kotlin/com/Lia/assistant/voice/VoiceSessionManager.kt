package com.Lia.assistant.voice

import android.content.Context
import com.Lia.assistant.action.ActionExecutor
import com.Lia.assistant.action.InstalledAppLabelCache
import com.Lia.assistant.data.ApiKeyStore
import com.Lia.assistant.data.AssistantBrand
import com.Lia.assistant.data.LanguagePreference
import com.Lia.assistant.data.NovaOrbState
import com.Lia.assistant.data.Personality
import com.Lia.assistant.data.PersonalityRepository
import com.Lia.assistant.forge.ForgeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

object VoiceSessionManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectMutex = Mutex()
    private val reconnectMutex = Mutex()
    private val epoch = AtomicLong(0)

    private val _state = MutableStateFlow(NovaOrbState.IDLE)
    val state: StateFlow<NovaOrbState> = _state.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _muted = MutableStateFlow(false)
    val muted: StateFlow<Boolean> = _muted.asStateFlow()

    private val _statusText = MutableStateFlow("Tap the orb to talk")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    private val _isActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _currentPersonality = MutableStateFlow(Personality.NORMAL)
    val currentPersonality: StateFlow<Personality> = _currentPersonality.asStateFlow()

    private val _currentLanguage = MutableStateFlow(LanguagePreference.AUTO)
    val currentLanguage: StateFlow<LanguagePreference> = _currentLanguage.asStateFlow()

    private val _detectedLanguage = MutableStateFlow(DetectedLanguage.UNKNOWN)
    val detectedLanguage: StateFlow<DetectedLanguage> = _detectedLanguage.asStateFlow()

    private val _vadActive = MutableStateFlow(false)
    val vadActive: StateFlow<Boolean> = _vadActive.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private var liveClient: GeminiLiveClient? = null
    private var audioIO: LiveAudioIO? = null
    private var reconnectJob: Job? = null
    private var playbackWatchdogJob: Job? = null
    private var isPlayingTurn = false
    private var reconnectAttempts = 0
    private var appCtx: Context? = null

    fun start(ctx: Context) {
        if (_isActive.value) return
        val context = ctx.applicationContext
        appCtx = context
        val key = ApiKeyStore.getKey(context)
        if (key.isBlank()) {
            _state.value = NovaOrbState.ERROR
            _lastError.value = "Add your Gemini API Key in Settings first"
            _statusText.value = "API Key missing"
            return
        }
        _isActive.value = true
        _muted.value = false
        _lastError.value = null
        _state.value = NovaOrbState.CONNECTING
        _statusText.value = "Connecting..."
        ConversationMemory.clear()
        EmotionDetector.reset()
        VoiceLatencyTracker.reset()
        reconnectAttempts = 0
        InstalledAppLabelCache.prewarm(context)

        audioIO = LiveAudioIO(
            onMicChunk = { chunk ->
                if (!_muted.value && !EchoGuard.isMicMuted()) {
                    liveClient?.sendAudio(chunk)
                }
            },
            onMicAmplitude = { rms ->
                if (_state.value == NovaOrbState.LISTENING) {
                    _amplitude.value = rms
                    _vadActive.value = rms > 0.03f
                }
            }
        )

        scope.launch {
            connectSession(context, isResuming = false)
        }
    }

    private suspend fun connectSession(ctx: Context, isResuming: Boolean) {
        connectMutex.withLock {
            if (!_isActive.value) return
            val myEpoch = epoch.incrementAndGet()
            liveClient?.disconnect()
            val key = ApiKeyStore.getKey(ctx)
            if (key.isBlank()) {
                _state.value = NovaOrbState.ERROR
                _lastError.value = "API Key missing"
                return
            }

            val personality = PersonalityRepository.getPersonality(ctx)
            val lang = PersonalityRepository.getLanguage(ctx)
            val name = PersonalityRepository.getAssistantName(ctx).ifBlank { AssistantBrand.NAME }
            val voice = PersonalityRepository.getVoiceName(ctx).ifBlank { "Aoede" }
            _currentPersonality.value = personality
            _currentLanguage.value = lang

            val instruction = PersonalityPromptBuilder.build(
                personality = personality,
                language = lang,
                detectedLanguage = _detectedLanguage.value,
                recap = if (isResuming) ConversationMemory.recap() else null,
                assistantName = name
            )

            val client = GeminiLiveClient(key, object : GeminiLiveClient.Listener {
                override fun onSetupComplete() {
                    if (epoch.get() != myEpoch || !_isActive.value) return
                    reconnectAttempts = 0
                    isPlayingTurn = false
                    EchoGuard.reset()
                    _lastError.value = null
                    _state.value = NovaOrbState.LISTENING
                    _statusText.value = "$name is listening..."
                    audioIO?.startRecording()
                }

                override fun onAudioChunk(pcmBytes: ByteArray) {
                    if (epoch.get() != myEpoch || !_isActive.value) return
                    if (!isPlayingTurn) {
                        isPlayingTurn = true
                        EchoGuard.notifyPlaybackStarted()
                        VoiceLatencyTracker.markFirstAudio()
                    }
                    val amp = audioIO?.playChunk(pcmBytes) ?: 0f
                    _state.value = NovaOrbState.SPEAKING
                    _amplitude.value = amp
                    _statusText.value = "$name is speaking..."
                    playbackWatchdogJob?.cancel()
                    playbackWatchdogJob = scope.launch {
                        delay(2200)
                        if (epoch.get() == myEpoch && isPlayingTurn) {
                            isPlayingTurn = false
                            EchoGuard.notifyPlaybackStopped()
                            if (_isActive.value) {
                                _state.value = NovaOrbState.LISTENING
                                _statusText.value = "$name is listening..."
                            }
                        }
                    }
                }

                override fun onInputTranscript(text: String) {
                    if (epoch.get() != myEpoch) return
                    ConversationMemory.add(true, text)
                    _detectedLanguage.value = LanguageDetector.detect(text)
                    EmotionDetector.detectAndUpdate(text)
                    _liveTranscript.value = text
                    VoiceLatencyTracker.markSpeechEnd()
                }

                override fun onOutputTranscript(text: String) {
                    if (epoch.get() != myEpoch) return
                    ConversationMemory.add(false, text)
                    EmotionDetector.detectAndUpdate(text)
                    _liveTranscript.value = text
                }

                override fun onToolCall(id: String, name: String, args: JSONObject) {
                    if (epoch.get() != myEpoch || !_isActive.value) return
                    _state.value = NovaOrbState.THINKING
                    _statusText.value = "Working..."
                    if (name == "build_website") {
                        val prompt = args.optString("prompt", "").ifBlank { "modern website" }
                        ForgeController.start(ctx, prompt, isEdit = false)
                        liveClient?.sendToolResponse(id, name, JSONObject().put("result", "forge_started"))
                        return
                    }
                    scope.launch {
                        val res = ActionExecutor.execute(ctx, name, args)
                        if (epoch.get() == myEpoch && _isActive.value) {
                            liveClient?.sendToolResponse(id, name, res)
                        }
                    }
                }

                override fun onTurnComplete() {
                    if (epoch.get() != myEpoch) return
                    playbackWatchdogJob?.cancel()
                    if (isPlayingTurn) {
                        isPlayingTurn = false
                        EchoGuard.notifyPlaybackStopped()
                    }
                    if (_isActive.value) {
                        _state.value = NovaOrbState.LISTENING
                        _amplitude.value = 0f
                        _statusText.value = "${_currentPersonality.value.let { name }} is listening..."
                    }
                }

                override fun onInterrupted() {
                    if (epoch.get() != myEpoch) return
                    playbackWatchdogJob?.cancel()
                    audioIO?.flushPlayback()
                    if (isPlayingTurn) {
                        isPlayingTurn = false
                        EchoGuard.notifyPlaybackStopped()
                    }
                    if (_isActive.value) {
                        _state.value = NovaOrbState.LISTENING
                        _statusText.value = "$name is listening..."
                    }
                }

                override fun onError(message: String) {
                    if (epoch.get() != myEpoch) return
                    playbackWatchdogJob?.cancel()
                    if (isPlayingTurn) {
                        isPlayingTurn = false
                        EchoGuard.notifyPlaybackStopped()
                    }
                    if (_isActive.value) {
                        val isAuthErr = message.contains("401") || message.contains("403") || message.contains("API key", ignoreCase = true)
                        _lastError.value = if (isAuthErr) message else null
                        if (!isAuthErr) scheduleReconnect(ctx)
                    } else {
                        _lastError.value = message
                    }
                }

                override fun onClosed() {
                    if (epoch.get() != myEpoch) return
                    if (_isActive.value) scheduleReconnect(ctx)
                }
            })
            liveClient = client
            client.connect(instruction, voice)
        }
    }

    private fun scheduleReconnect(ctx: Context) {
        scope.launch {
            reconnectMutex.withLock {
                if (!_isActive.value) return@withLock
                if (reconnectJob?.isActive == true) return@withLock
                reconnectAttempts++
                EchoGuard.reset()
                isPlayingTurn = false
                VoiceLatencyTracker.incrementReconnect()
                _state.value = NovaOrbState.CONNECTING
                _statusText.value = "Reconnecting..."
                val waitMs = when {
                    reconnectAttempts <= 2 -> 1200L
                    reconnectAttempts <= 5 -> 2500L
                    else -> 5000L
                }
                reconnectJob = scope.launch {
                    delay(waitMs)
                    if (_isActive.value) {
                        connectSession(ctx, isResuming = true)
                    }
                }
            }
        }
    }

    fun refreshInstructions(ctx: Context) {
        if (!_isActive.value) return
        scope.launch {
            connectSession(ctx.applicationContext, isResuming = true)
        }
    }

    fun sendScreenImageBase64(base64Jpeg: String): Boolean {
        val client = liveClient ?: return false
        if (!_isActive.value) return false
        return client.sendImage(base64Jpeg, "image/jpeg")
    }

    fun toggleMute() {
        _muted.value = !_muted.value
    }

    fun stop() {
        _isActive.value = false
        epoch.incrementAndGet()
        reconnectJob?.cancel()
        reconnectJob = null
        playbackWatchdogJob?.cancel()
        playbackWatchdogJob = null
        isPlayingTurn = false
        liveClient?.disconnect()
        liveClient = null
        audioIO?.release()
        audioIO = null
        EchoGuard.reset()
        ConversationMemory.clear()
        EmotionDetector.reset()
        _amplitude.value = 0f
        _vadActive.value = false
        _state.value = NovaOrbState.IDLE
        _statusText.value = "Tap the orb to talk"
    }
}
