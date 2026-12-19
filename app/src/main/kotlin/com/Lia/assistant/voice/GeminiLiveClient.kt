package com.Lia.assistant.voice

import android.util.Base64
import com.Lia.assistant.action.LiaToolCatalog
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiLiveClient(
    private val apiKey: String,
    private val listener: Listener
) {
    interface Listener {
        fun onSetupComplete()
        fun onAudioChunk(pcmBytes: ByteArray)
        fun onInputTranscript(text: String)
        fun onOutputTranscript(text: String)
        fun onToolCall(id: String, name: String, args: JSONObject)
        fun onTurnComplete()
        fun onInterrupted()
        fun onError(message: String)
        fun onClosed()
    }

    companion object {
        const val MODEL = "models/gemini-3.1-flash-live-preview"
        private const val WS_BASE =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"
    }

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .connectTimeout(25, TimeUnit.SECONDS)
        .pingInterval(0, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val deduplicator = ToolCallDeduplicator()
    @Volatile
    private var webSocket: WebSocket? = null
    @Volatile
    private var closedByClient = false

    fun connect(systemInstruction: String, voiceName: String = "Aoede") {
        closedByClient = false
        deduplicator.clear()
        val req = Request.Builder()
            .url("$WS_BASE?key=$apiKey")
            .build()
        webSocket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val setup = JSONObject().apply {
                    put("setup", JSONObject().apply {
                        put("model", MODEL)
                        put("generationConfig", JSONObject().apply {
                            put("responseModalities", JSONArray().put("AUDIO"))
                            put("speechConfig", JSONObject().apply {
                                put("voiceConfig", JSONObject().apply {
                                    put("prebuiltVoiceConfig", JSONObject().apply {
                                        put("voiceName", voiceName.ifBlank { "Aoede" })
                                    })
                                })
                            })
                        })
                        put("systemInstruction", JSONObject().apply {
                            put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
                        })
                        put("inputAudioTranscription", JSONObject())
                        put("outputAudioTranscription", JSONObject())
                        val decls = LiaToolCatalog.declarations()
                        if (decls.length() > 0) {
                            put("tools", JSONArray().put(JSONObject().put("functionDeclarations", decls)))
                        }
                    })
                }
                webSocket.send(setup.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncoming(text)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                handleIncoming(bytes.utf8())
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!closedByClient) {
                    listener.onError(t.message ?: "Live connection error")
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!closedByClient) {
                    listener.onClosed()
                }
            }
        })
    }

    private fun handleIncoming(raw: String) {
        try {
            val root = JSONObject(raw)
            if (root.has("setupComplete")) {
                listener.onSetupComplete()
            }
            if (root.has("toolCall")) {
                val calls = root.optJSONObject("toolCall")?.optJSONArray("functionCalls")
                if (calls != null) {
                    for (i in 0 until calls.length()) {
                        val fc = calls.optJSONObject(i) ?: continue
                        val id = fc.optString("id", "")
                        val name = fc.optString("name", "")
                        val args = fc.optJSONObject("args") ?: JSONObject()
                        if (deduplicator.shouldProcess(id)) {
                            listener.onToolCall(id, name, args)
                        }
                    }
                }
            }
            val sc = root.optJSONObject("serverContent") ?: return
            if (sc.optBoolean("interrupted", false)) {
                listener.onInterrupted()
            }
            sc.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let {
                listener.onInputTranscript(it)
            }
            sc.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let {
                listener.onOutputTranscript(it)
            }
            val parts = sc.optJSONObject("modelTurn")?.optJSONArray("parts")
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val p = parts.optJSONObject(i) ?: continue
                    val inline = p.optJSONObject("inlineData") ?: continue
                    val mime = inline.optString("mimeType", "")
                    val b64 = inline.optString("data", "")
                    if (mime.startsWith("audio/") && b64.isNotEmpty()) {
                        val pcm = Base64.decode(b64, Base64.DEFAULT)
                        listener.onAudioChunk(pcm)
                    }
                }
            }
            if (sc.optBoolean("turnComplete", false)) {
                listener.onTurnComplete()
            }
        } catch (_: Exception) {
        }
    }

    fun sendAudio(pcmBytes: ByteArray): Boolean {
        val ws = webSocket ?: return false
        val b64 = Base64.encodeToString(pcmBytes, Base64.NO_WRAP)
        val payload = JSONObject().apply {
            put("realtimeInput", JSONObject().apply {
                put("audio", JSONObject().apply {
                    put("mimeType", "audio/pcm;rate=16000")
                    put("data", b64)
                })
            })
        }
        return try {
            ws.send(payload.toString())
        } catch (_: Exception) {
            false
        }
    }

    fun sendImage(base64Data: String, mimeType: String = "image/jpeg") {
        val ws = webSocket ?: return
        val payload = JSONObject().apply {
            put("realtimeInput", JSONObject().apply {
                put("video", JSONObject().apply {
                    put("mimeType", mimeType)
                    put("data", base64Data)
                })
            })
        }
        ws.send(payload.toString())
    }

    fun sendUserText(text: String) {
        val ws = webSocket ?: return
        val payload = JSONObject().apply {
            put("clientContent", JSONObject().apply {
                put("turns", JSONArray().put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().put(JSONObject().put("text", text)))
                }))
                put("turnComplete", true)
            })
        }
        ws.send(payload.toString())
    }

    fun sendToolResponse(id: String, name: String, resultJson: JSONObject) {
        val ws = webSocket ?: return
        val payload = JSONObject().apply {
            put("toolResponse", JSONObject().apply {
                put("functionResponses", JSONArray().put(JSONObject().apply {
                    put("id", id)
                    put("name", name)
                    put("response", resultJson)
                }))
            })
        }
        ws.send(payload.toString())
    }

    fun disconnect() {
        closedByClient = true
        try {
            webSocket?.close(1000, "Client closed")
        } catch (_: Exception) {
        }
        webSocket = null
    }
}
