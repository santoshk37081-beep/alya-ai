package com.Lia.assistant.forge

import android.util.Log
import com.Lia.assistant.voice.GeminiTextClient
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface ForgeStreamEvent {
    data class Chunk(val delta: String, val accumulated: String) : ForgeStreamEvent
    data class Completed(val html: String) : ForgeStreamEvent
    data class Failed(val message: String) : ForgeStreamEvent
}

object WebsiteForgeClient {
    private const val TAG = "WebsiteForgeClient"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val streamClient by lazy {
        GeminiTextClient.httpClient.newBuilder()
            .readTimeout(180, TimeUnit.SECONDS)
            .build()
    }

    fun streamWebsite(
        apiKey: String,
        systemInstruction: String,
        userPrompt: String
    ): Flow<ForgeStreamEvent> = flow {
        val model = GeminiTextClient.resolveModel(apiKey)
        if (model == null) {
            emit(ForgeStreamEvent.Failed("Couldn't reach Gemini to resolve a model. Check your API key or network."))
            return@flow
        }

        var attempt = 0
        var retryHint: String? = null
        while (attempt < 2) {
            currentCoroutineContext().ensureActive()
            val result = executeOnce(apiKey, model, systemInstruction, userPrompt, retryHint) { delta, acc ->
                emit(ForgeStreamEvent.Chunk(delta, acc))
            }
            when (result) {
                is AttemptOutcome.Success -> {
                    emit(ForgeStreamEvent.Completed(result.html))
                    return@flow
                }
                is AttemptOutcome.Overloaded -> {
                    if (attempt == 0) {
                        attempt++
                        delay(4000)
                        continue
                    } else {
                        emit(ForgeStreamEvent.Failed("Gemini is busy right now. Please try again in a moment."))
                        return@flow
                    }
                }
                is AttemptOutcome.IncompleteOrRecitation -> {
                    if (attempt == 0) {
                        attempt++
                        retryHint = "Write completely original markup, copy and code; finish the whole page through </html>."
                        continue
                    } else {
                        emit(ForgeStreamEvent.Failed("Gemini stopped before finishing the page."))
                        return@flow
                    }
                }
                is AttemptOutcome.Error -> {
                    emit(ForgeStreamEvent.Failed(result.message))
                    return@flow
                }
            }
        }
    }

    private sealed interface AttemptOutcome {
        data class Success(val html: String) : AttemptOutcome
        data object Overloaded : AttemptOutcome
        data object IncompleteOrRecitation : AttemptOutcome
        data class Error(val message: String) : AttemptOutcome
    }

    private suspend fun executeOnce(
        apiKey: String,
        model: String,
        systemInstruction: String,
        userPrompt: String,
        retryHint: String?,
        onChunk: suspend (String, String) -> Unit
    ): AttemptOutcome {
        val effectiveUserPrompt = if (retryHint != null) "$userPrompt\n\n$retryHint" else userPrompt
        val genConfig = JSONObject()
        if (model.contains("2.5")) {
            genConfig.put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
        }
        val payload = JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
            )
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", effectiveUserPrompt)))
                )
            )
            .put("generationConfig", genConfig)

        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:streamGenerateContent?alt=sse")
            .addHeader("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()

        val call = streamClient.newCall(req)
        val acc = StringBuilder()
        var lastFinishReason: String? = null

        return try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    val code = resp.code
                    val errText = resp.body?.string().orEmpty()
                    Log.w(TAG, "Stream HTTP $code")
                    if (code == 503 || errText.contains("UNAVAILABLE", ignoreCase = true)) {
                        return AttemptOutcome.Overloaded
                    }
                    if (code in listOf(400, 401, 403)) {
                        return AttemptOutcome.Error("Invalid or unauthorized Gemini API key.")
                    }
                    if (code == 429) {
                        return AttemptOutcome.Error("Gemini rate limit reached. Try again shortly.")
                    }
                    return AttemptOutcome.Error("Gemini returned HTTP $code.")
                }

                val source = resp.body?.source()
                    ?: return AttemptOutcome.Error("Empty response stream from Gemini.")
                while (!source.exhausted()) {
                    currentCoroutineContext().ensureActive()
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    SseParser.extractError(line)?.let { err ->
                        Log.w(TAG, "SSE error: $err")
                        if (err.contains("overloaded", true) || err.contains("UNAVAILABLE", true)) {
                            return AttemptOutcome.Overloaded
                        }
                        return AttemptOutcome.Error(err)
                    }
                    SseParser.extractFinishReason(line)?.let { reason ->
                        if (reason != "STOP") {
                            Log.w(TAG, "finishReason=$reason")
                        }
                        lastFinishReason = reason
                    }
                    val delta = SseParser.extractText(line)
                    if (delta.isNotEmpty()) {
                        acc.append(delta)
                        onChunk(delta, acc.toString())
                    }
                }
            }

            var html = ForgeHtml.stripFences(acc.toString())
            val hasClosingHtml = html.lowercase().contains("</html>")
            if (lastFinishReason == "RECITATION" || html.length < 1500) {
                return AttemptOutcome.IncompleteOrRecitation
            }
            if (!hasClosingHtml) {
                if (html.length >= 14000 && ForgeHtml.looksLikeHtml(html)) {
                    html = ForgeHtml.repairTruncated(html)
                } else {
                    return AttemptOutcome.IncompleteOrRecitation
                }
            }
            if (!ForgeHtml.looksLikeHtml(html)) {
                return AttemptOutcome.Error("Output did not look like a valid webpage.")
            }
            AttemptOutcome.Success(ForgeHtml.withSafetyNet(html))
        } catch (_: IOException) {
            AttemptOutcome.Error("Network connection interrupted while building.")
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) {
                call.cancel()
                throw e
            }
            Log.w(TAG, "Stream error: ${e.javaClass.simpleName}")
            AttemptOutcome.Error("Failed to stream website from Gemini.")
        }
    }
}
