package com.Lia.assistant.forge

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.core.app.NotificationCompat
import com.Lia.assistant.MainActivity
import com.Lia.assistant.data.ApiKeyStore
import com.Lia.assistant.data.AssistantBrand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

object ForgeController {
    const val EXTRA_OPEN_FORGE = "extra_open_forge"
    private const val CHANNEL_ID = "alya_forge_ready"
    private const val NOTIF_ID = 4401

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(ForgeUiState())
    val state: StateFlow<ForgeUiState> = _state.asStateFlow()

    private val _pendingOpen = MutableStateFlow(false)
    val pendingOpen: StateFlow<Boolean> = _pendingOpen.asStateFlow()

    @Volatile
    var isForgeScreenVisible: Boolean = false

    @Volatile
    private var livePartialHtml: String = ""

    private var buildJob: Job? = null
    private var lastBuildId = 0L

    fun requestOpen() {
        _pendingOpen.value = true
    }

    fun consumePendingOpen() {
        _pendingOpen.value = false
    }

    fun partialHtml(): String = livePartialHtml

    fun start(ctx: Context, prompt: String, isEdit: Boolean = false): ForgeStartResult {
        val context = ctx.applicationContext
        if (_state.value.phase == ForgePhase.BUILDING) {
            requestOpen()
            return ForgeStartResult.Busy("Already building a website right now.")
        }
        val key = ApiKeyStore.getKey(context)
        if (key.isBlank()) {
            return ForgeStartResult.MissingKey("Add your Gemini API key in Settings first.")
        }
        if (!isOnline(context)) {
            return ForgeStartResult.Offline("You appear to be offline. Connect to the internet to build.")
        }

        val cleanPrompt = prompt.trim().ifBlank { "Modern interactive landing page" }
        val existingHtml = if (isEdit) {
            _state.value.file?.takeIf { it.exists() }?.readText() ?: livePartialHtml
        } else {
            ""
        }
        if (isEdit && existingHtml.isBlank()) {
            return ForgeStartResult.NothingToEdit("Open or build a website first before editing.")
        }

        val id = ++lastBuildId
        livePartialHtml = ""
        val sysPrompt = if (isEdit) {
            ForgeSystemPrompt.forEdit(existingHtml, cleanPrompt)
        } else {
            ForgeSystemPrompt.forNewSite(cleanPrompt)
        }

        _state.value = ForgeUiState(
            phase = ForgePhase.BUILDING,
            prompt = cleanPrompt,
            isEdit = isEdit,
            stage = ForgeStage.ARCHITECTING,
            progress = 0.05f,
            buildId = id,
            log = listOf("Started Forge for \"$cleanPrompt\""),
            logSeq = 1L
        )
        requestOpen()

        buildJob?.cancel()
        buildJob = scope.launch {
            val startMs = System.currentTimeMillis()
            var lastEmitMs = 0L
            var lastKbLogged = 0
            var lastStage = ForgeStage.ARCHITECTING
            val loggedSections = mutableSetOf<String>()

            WebsiteForgeClient.streamWebsite(
                apiKey = key,
                systemInstruction = sysPrompt,
                userPrompt = cleanPrompt
            ).collect { event ->
                when (event) {
                    is ForgeStreamEvent.Chunk -> {
                        val stripped = ForgeHtml.stripFences(event.accumulated)
                        livePartialHtml = stripped
                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 120L) {
                            lastEmitMs = now
                            val stage = ForgeStageDetector.detect(stripped)
                            val sections = ForgeStageDetector.extractSectionNames(stripped)
                            val elapsedSec = ((now - startMs) / 1000L).toInt().coerceAtLeast(1)
                            val tokensPerSec = ((stripped.length / 4f) / elapsedSec).toInt().coerceAtLeast(1)

                            val logs = _state.value.log.toMutableList()
                            var seq = _state.value.logSeq
                            if (stage != lastStage) {
                                lastStage = stage
                                logs.add(stage.label)
                                seq++
                            }
                            for (sec in sections) {
                                if (loggedSections.add(sec)) {
                                    logs.add("Laying out $sec")
                                    seq++
                                }
                            }
                            val kb = stripped.length / 10240
                            if (kb > lastKbLogged) {
                                lastKbLogged = kb
                                logs.add("Generated ${kb * 10} KB of code")
                                seq++
                            }

                            val progress = ((stage.index + 0.5f) / ForgeStage.entries.size)
                                .coerceIn(0.06f, 0.94f)

                            _state.value = _state.value.copy(
                                stage = stage,
                                progress = progress,
                                metrics = ForgeMetrics(
                                    chars = stripped.length,
                                    sections = sections.size,
                                    elapsedSec = elapsedSec,
                                    tokensPerSec = tokensPerSec
                                ),
                                sections = sections,
                                log = logs.takeLast(12),
                                logSeq = seq
                            )
                        }
                    }

                    is ForgeStreamEvent.Completed -> {
                        livePartialHtml = event.html
                        val dir = File(context.filesDir, "Websites").apply { mkdirs() }
                        val outFile = File(dir, "website_${System.currentTimeMillis()}.html")
                        outFile.writeText(event.html)
                        val sections = ForgeStageDetector.extractSectionNames(event.html)
                        val elapsedSec = ((System.currentTimeMillis() - startMs) / 1000L).toInt().coerceAtLeast(1)
                        val logs = (_state.value.log + "Website ready (${event.html.length / 1024} KB)").takeLast(12)
                        _state.value = _state.value.copy(
                            phase = ForgePhase.DONE,
                            stage = ForgeStage.FINISHING,
                            progress = 1f,
                            metrics = ForgeMetrics(
                                chars = event.html.length,
                                sections = sections.size,
                                elapsedSec = elapsedSec,
                                tokensPerSec = ((event.html.length / 4f) / elapsedSec).toInt().coerceAtLeast(1)
                            ),
                            sections = sections,
                            log = logs,
                            logSeq = _state.value.logSeq + 1,
                            file = outFile,
                            error = null
                        )
                        if (!isForgeScreenVisible) {
                            postReadyNotification(context, cleanPrompt)
                        }
                    }

                    is ForgeStreamEvent.Failed -> {
                        val logs = (_state.value.log + "Error: ${event.message}").takeLast(12)
                        _state.value = _state.value.copy(
                            phase = ForgePhase.FAILED,
                            error = event.message,
                            log = logs,
                            logSeq = _state.value.logSeq + 1
                        )
                    }
                }
            }
        }
        return ForgeStartResult.Started("Opening the Forge to build your website.")
    }

    fun edit(ctx: Context, change: String): ForgeStartResult = start(ctx, change, isEdit = true)

    fun retry(ctx: Context): ForgeStartResult {
        val current = _state.value
        return start(ctx, current.prompt.ifBlank { "Modern landing page" }, isEdit = current.isEdit)
    }

    fun cancel() {
        buildJob?.cancel()
        buildJob = null
        if (_state.value.phase == ForgePhase.BUILDING) {
            _state.value = _state.value.copy(
                phase = ForgePhase.CANCELLED,
                log = (_state.value.log + "Build cancelled").takeLast(12),
                logSeq = _state.value.logSeq + 1
            )
        }
    }

    fun reset() {
        buildJob?.cancel()
        buildJob = null
        livePartialHtml = ""
        _state.value = ForgeUiState()
    }

    fun openSaved(file: File) {
        if (!file.exists()) return
        val html = runCatching { file.readText() }.getOrDefault("")
        livePartialHtml = html
        val sections = ForgeStageDetector.extractSectionNames(html)
        _state.value = ForgeUiState(
            phase = ForgePhase.DONE,
            prompt = file.nameWithoutExtension.replace('_', ' '),
            stage = ForgeStage.FINISHING,
            progress = 1f,
            metrics = ForgeMetrics(chars = html.length, sections = sections.size),
            sections = sections,
            file = file,
            buildId = ++lastBuildId
        )
        requestOpen()
    }

    fun listSavedWebsites(ctx: Context): List<File> {
        val dir = File(ctx.filesDir, "Websites")
        if (!dir.exists()) return emptyList()
        return dir.listFiles { f -> f.isFile && f.extension.equals("html", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun deleteSavedWebsite(file: File): Boolean {
        val deleted = runCatching { file.delete() }.getOrDefault(false)
        if (deleted && _state.value.file?.absolutePath == file.absolutePath) {
            reset()
        }
        return deleted
    }

    private fun isOnline(ctx: Context): Boolean {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun postReadyNotification(ctx: Context, prompt: String) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "${AssistantBrand.NAME} Website Forge",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            nm.createNotificationChannel(ch)
        }
        val intent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_FORGE, true)
        }
        val pi = PendingIntent.getActivity(
            ctx,
            NOTIF_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Your website is ready")
            .setContentText(prompt.take(60))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { nm.notify(NOTIF_ID, notif) }
    }
}
