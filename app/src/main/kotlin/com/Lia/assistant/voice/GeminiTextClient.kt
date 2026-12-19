package com.Lia.assistant.voice

import android.util.Log
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ChatTurn(
    val isUser: Boolean,
    val text: String,
    val imageBase64: String? = null,
    val imageMimeType: String = "image/jpeg"
)

sealed interface ChatReplyResult {
    data class Success(val text: String) : ChatReplyResult
    data class Error(val message: String) : ChatReplyResult
}

object GeminiTextClient {
    private const val TAG = "GeminiTextClient"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    internal val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var cachedModel: String? = null

    internal fun resolveModel(apiKey: String): String? {
        cachedModel?.let { return it }
        if (apiKey.isBlank()) return null
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models?key=$apiKey")
            .get()
            .build()
        return try {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "ListModels failed: HTTP ${resp.code}")
                    return null
                }
                val body = resp.body?.string().orEmpty()
                val arr = JSONObject(body).optJSONArray("models") ?: return null
                var fallback: String? = null
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    val fullName = m.optString("name", "")
                    val shortName = fullName.removePrefix("models/")
                    val methods = m.optJSONArray("supportedGenerationMethods")
                    var supportsGenerate = false
                    if (methods != null) {
                        for (j in 0 until methods.length()) {
                            if (methods.optString(j) == "generateContent") {
                                supportsGenerate = true
                                break
                            }
                        }
                    }
                    if (!supportsGenerate || shortName.isBlank()) continue
                    if (fallback == null) fallback = shortName
                    val lower = shortName.lowercase()
                    if (lower.contains("flash") &&
                        !lower.contains("live") &&
                        !lower.contains("image") &&
                        !lower.contains("tts")
                    ) {
                        cachedModel = shortName
                        return shortName
                    }
                }
                cachedModel = fallback
                fallback
            }
        } catch (e: Exception) {
            Log.w(TAG, "ListModels exception: ${e.javaClass.simpleName}")
            null
        }
    }

    fun reply(
        apiKey: String,
        systemInstruction: String,
        history: List<ChatTurn>
    ): ChatReplyResult {
        if (apiKey.isBlank()) {
            return ChatReplyResult.Error("No Gemini API key yet - add one in Settings.")
        }
        val cleanHistory = history.filter { it.text.isNotBlank() || !it.imageBase64.isNullOrBlank() }
        if (cleanHistory.isEmpty()) {
            return ChatReplyResult.Error("Type a message first.")
        }
        val model = resolveModel(apiKey)
            ?: return ChatReplyResult.Error("Couldn't reach Gemini to find a chat model. Check your API key or internet.")

        val contents = JSONArray()
        for (turn in cleanHistory) {
            val partsArray = JSONArray()
            if (!turn.imageBase64.isNullOrBlank()) {
                partsArray.put(
                    JSONObject().put(
                        "inlineData",
                        JSONObject()
                            .put("mimeType", turn.imageMimeType)
                            .put("data", turn.imageBase64)
                    )
                )
            }
            val promptText = if (turn.text.isNotBlank()) turn.text else "What is in this image?"
            partsArray.put(JSONObject().put("text", promptText))
            contents.put(
                JSONObject()
                    .put("role", if (turn.isUser) "user" else "model")
                    .put("parts", partsArray)
            )
        }
        val payload = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
            )
            .put("contents", contents)

        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .addHeader("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()

        return try {
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val reason = runCatching {
                        JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
                    }.getOrDefault("")
                    Log.w(TAG, "generateContent HTTP ${resp.code}: $reason")
                    val msg = when (resp.code) {
                        400, 401, 403 -> "Invalid or unauthorized Gemini API key. Check Settings."
                        429 -> "Gemini rate limit reached. Try again in a few seconds."
                        503 -> "Gemini is busy right now. Try again shortly."
                        else -> reason.ifBlank { "Gemini returned HTTP ${resp.code}" }
                    }
                    return ChatReplyResult.Error(msg)
                }
                val root = JSONObject(raw)
                val candidates = root.optJSONArray("candidates")
                val first = candidates?.optJSONObject(0)
                val parts = first?.optJSONObject("content")?.optJSONArray("parts")
                val sb = StringBuilder()
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        sb.append(parts.optJSONObject(i)?.optString("text", "").orEmpty())
                    }
                }
                val replyText = sb.toString().trim()
                if (replyText.isBlank()) {
                    val finish = first?.optString("finishReason", "") ?: ""
                    val msg = if (finish == "SAFETY") {
                        "That reply was filtered for safety."
                    } else {
                        "Gemini returned an empty reply."
                    }
                    ChatReplyResult.Error(msg)
                } else {
                    ChatReplyResult.Success(replyText)
                }
            }
        } catch (_: IOException) {
            ChatReplyResult.Error("Couldn't reach Gemini. Check your internet connection.")
        } catch (e: Exception) {
            Log.w(TAG, "reply error: ${e.javaClass.simpleName}")
            ChatReplyResult.Error("Something went wrong while talking to Gemini.")
        }
    }
}
