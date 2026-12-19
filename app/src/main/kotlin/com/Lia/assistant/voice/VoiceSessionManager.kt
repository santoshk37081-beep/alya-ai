package com.Lia.assistant.voice

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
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
import kotlinx.coroutines.channels.Channel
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
    private var playbackQueueJob: Job? = null
    private var playbackChannel: Channel<Pair<Long, ByteArray>>? = null
    @Volatile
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
        ConversationMemory.init(context)
        EmotionDetector.reset()
        VoiceLatencyTracker.reset()
        reconnectAttempts = 0
        InstalledAppLabelCache.prewarm(context)

        audioIO = LiveAudioIO(
            onMicChunk = { chunk ->
                if (!_muted.value && !EchoGuard.isMicMuted()) {
                    val sent = liveClient?.sendAudio(chunk)
                    if (sent == false && _isActive.value && _state.value != NovaOrbState.CONNECTING) {
                        scheduleReconnect(context)
                    }
                }
            },
            onMicAmplitude = { rms ->
                if (_state.value == NovaOrbState.LISTENING) {
                    _amplitude.value = rms
                    _vadActive.value = rms > 0.03f
                }
            }
        )

        startPlaybackWorker()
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
                recap = ConversationMemory.recap(),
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
                    _state.value = NovaOrbState.SPEAKING
                    _statusText.value = "$name is speaking..."
                    // Enqueue off the OkHttp WebSocket reader thread so audio playback never stalls pings!
                    playbackChannel?.trySend(myEpoch to pcmBytes)
                    playbackWatchdogJob?.cancel()
                    playbackWatchdogJob = scope.launch {
                        delay(600)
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
                        val res = try {
                            ActionExecutor.execute(ctx, name, args)
                        } catch (e: Exception) {
                            JSONObject().put("error", e.message ?: "tool_failed")
                        }
                        if (epoch.get() == myEpoch && _isActive.value) {
                            liveClient?.sendToolResponse(id, name, res)
                            if (_state.value == NovaOrbState.THINKING) {
                                _state.value = NovaOrbState.LISTENING
                                _statusText.value = "Listening..."
                            }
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
                        // Show raw error only if it's a permanent key/auth error
                        if (message.contains("401") || message.contains("403") || message.contains("API key", ignoreCase = true)) {
                            _lastError.value = message
                        } else {
                            _lastError.value = null
                        }
                        scheduleReconnect(ctx)
                    } else {
                        _lastError.value = message
                    }
                }

                override fun onClosed() {
                    if (epoch.get() != myEpoch) return
                    playbackWatchdogJob?.cancel()
                    if (isPlayingTurn) {
                        isPlayingTurn = false
                        EchoGuard.notifyPlaybackStopped()
                    }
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
                if (reconnectAttempts > 5) {
                    _state.value = NovaOrbState.ERROR
                    _statusText.value = "Connection lost - tap Stop and reopen Voice Mode"
                    _lastError.value = "Connection lost"
                    return@withLock
                }
                EchoGuard.reset()
                isPlayingTurn = false
                VoiceLatencyTracker.incrementReconnect()
                _state.value = NovaOrbState.CONNECTING
                _statusText.value = "Reconnecting ($reconnectAttempts/5)..."
                reconnectJob = scope.launch {
                    delay(1000L * reconnectAttempts.coerceAtMost(3))
                    connectSession(ctx, isResuming = true)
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
        client.sendImage(base64Jpeg, "image/jpeg")
        return true
    }

    private fun startPlaybackWorker() {
        playbackQueueJob?.cancel()
        playbackChannel?.close()
        val ch = Channel<Pair<Long, ByteArray>>(capacity = Channel.UNLIMITED)
        playbackChannel = ch
        playbackQueueJob = scope.launch {
            for ((chunkEpoch, bytes) in ch) {
                if (!_isActive.value || epoch.get() != chunkEpoch) continue
                val amp = try {
                    audioIO?.playChunk(bytes) ?: 0f
                } catch (_: Exception) {
                    0f
                }
                if (_state.value == NovaOrbState.SPEAKING) {
                    _amplitude.value = amp
                }
            }
        }
    }

    fun sendCameraBitmap(bitmap: Bitmap) {
        val client = liveClient
        if (!_isActive.value || client == null) {
            _lastError.value = "Start voice chat first, then open the camera."
            return
        }
        _statusText.value = "Reading camera photo..."
        scope.launch {
            val encoded = ImageEncoder.encodeBitmap(bitmap)
            if (encoded == null) {
                _lastError.value = "Couldn't read that camera photo."
                _statusText.value = "Listening..."
                return@launch
            }
            _lastError.value = null
            client.sendImage(encoded.base64, encoded.mimeType)
            delay(150)
            client.sendUserText("I just took a photo with my camera to show you. Please look at it and respond naturally.")
            _state.value = NovaOrbState.THINKING
            _statusText.value = "Looking at camera photo..."
        }
    }

    fun sendImage(ctx: Context, uri: Uri) {
        val client = liveClient
        if (!_isActive.value || client == null) {
            _lastError.value = "Start voice chat first, then share a photo."
            return
        }
        val appContext = ctx.applicationContext
        _statusText.value = "Reading photo..."
        scope.launch {
            val encoded = ImageEncoder.encodeUri(appContext, uri)
            if (encoded == null) {
                _lastError.value = "Couldn't read that photo. Please try another one."
                _statusText.value = "Listening..."
                return@launch
            }
            _lastError.value = null
            client.sendImage(encoded.base64, encoded.mimeType)
            delay(150)
            client.sendUserText("I just shared a photo with you. Please look at it and briefly describe what you see.")
            _state.value = NovaOrbState.THINKING
            _statusText.value = "Looking at your photo..."
        }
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
        playbackQueueJob?.cancel()
        playbackQueueJob = null
        playbackChannel?.close()
        playbackChannel = null
        EchoGuard.reset()
        EmotionDetector.reset()
        _amplitude.value = 0f
        _vadActive.value = false
        _state.value = NovaOrbState.IDLE
        _statusText.value = "Tap the orb to talk"
    }
}
