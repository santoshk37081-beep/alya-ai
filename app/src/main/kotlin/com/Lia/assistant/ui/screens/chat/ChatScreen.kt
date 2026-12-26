package com.Lia.assistant.ui.screens.chat

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.ApiKeyStore
import com.Lia.assistant.data.ChatMessage
import com.Lia.assistant.data.NovaAppState
import com.Lia.assistant.data.NovaOrbState
import com.Lia.assistant.forge.ForgeController
import com.Lia.assistant.forge.ForgeIntent
import com.Lia.assistant.ui.components.NovaMessageBubble
import com.Lia.assistant.ui.components.NovaTextField
import com.Lia.assistant.ui.components.NovaTypingDots
import com.Lia.assistant.ui.fx.LiaOrb3D
import com.Lia.assistant.ui.theme.LocalBottomBarInset
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.voice.ChatPromptBuilder
import com.Lia.assistant.voice.ChatReplyResult
import com.Lia.assistant.voice.ChatTurn
import com.Lia.assistant.voice.GeminiTextClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale

private fun encodeImageBase64(ctx: Context, uri: Uri): String? {
    return try {
        val stream = ctx.contentResolver.openInputStream(uri) ?: return null
        val raw = BitmapFactory.decodeStream(stream)
        stream.close()
        if (raw == null) return null
        val maxSide = 1024
        val scale = minOf(1f, maxSide.toFloat() / maxOf(raw.width, raw.height).toFloat())
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt(), (raw.height * scale).toInt(), true)
        } else {
            raw
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}

@Composable
fun ChatScreen(
    appState: NovaAppState,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    val c = LocalNovaColors.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val bottomInset = LocalBottomBarInset.current

    val messages = remember { mutableStateListOf<ChatMessage>() }
    val messageImages = remember { mutableStateMapOf<String, String>() }
    var input by remember { mutableStateOf("") }
    var pendingImageBase64 by remember { mutableStateOf<String?>(null) }
    var isTyping by remember { mutableStateOf(false) }
    var autoSpeak by remember { mutableStateOf(true) }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(ctx) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(ctx) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance?.language = Locale("hi", "IN")
                ttsReady = true
            }
        }
        instance
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val b64 = withContext(Dispatchers.IO) { encodeImageBase64(ctx, uri) }
                if (b64 != null) pendingImageBase64 = b64
            }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                input = if (input.isBlank()) spoken else "$input $spoken"
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    fun sendText(textToSend: String) {
        val img = pendingImageBase64
        val clean = textToSend.trim().ifBlank { if (img != null) "Is photo ko dekhkar batao kya hai" else "" }
        if (clean.isBlank() || isTyping) return
        input = ""
        pendingImageBase64 = null
        val userId = "u_${System.currentTimeMillis()}"
        val display = if (img != null) "[Photo] $clean" else clean
        val userMsg = ChatMessage(id = userId, text = display, isUser = true)
        messages.add(userMsg)
        if (img != null) messageImages[userId] = img

        if (img == null) {
            val forgeCmd = ForgeIntent.extract(clean)
            if (forgeCmd != null) {
                val res = ForgeController.start(ctx, forgeCmd, isEdit = false)
                val msgText = when (res) {
                    is com.Lia.assistant.forge.ForgeStartResult.Started -> "Opening the Forge..."
                    is com.Lia.assistant.forge.ForgeStartResult.MissingKey -> res.message
                    is com.Lia.assistant.forge.ForgeStartResult.Offline -> res.message
                    is com.Lia.assistant.forge.ForgeStartResult.Busy -> res.message
                    is com.Lia.assistant.forge.ForgeStartResult.NothingToEdit -> res.message
                }
                messages.add(ChatMessage(id = "a_${System.currentTimeMillis()}", text = msgText, isUser = false))
                return
            }
        }

        isTyping = true
        val history = messages.filter { !it.isError }.map {
            ChatTurn(
                isUser = it.isUser,
                text = it.text.removePrefix("[Photo] "),
                imageBase64 = messageImages[it.id]
            )
        }
        val sys = ChatPromptBuilder.build(appState.personality, appState.language, appState.assistantName)
        val key = ApiKeyStore.getKey(ctx)

        scope.launch {
            val result = withContext(Dispatchers.IO) {
                GeminiTextClient.reply(key, sys, history)
            }
            isTyping = false
            when (result) {
                is ChatReplyResult.Success -> {
                    val full = result.text
                    val id = "a_${System.currentTimeMillis()}"
                    messages.add(ChatMessage(id = id, text = "", isUser = false, isStreaming = true))
                    if (autoSpeak && ttsReady) {
                        tts.speak(full, TextToSpeech.QUEUE_FLUSH, null, id)
                    }
                    val words = full.split(" ")
                    val sb = StringBuilder()
                    for (i in words.indices) {
                        if (i > 0) sb.append(' ')
                        sb.append(words[i])
                        val idx = messages.indexOfFirst { it.id == id }
                        if (idx >= 0) {
                            messages[idx] = messages[idx].copy(
                                text = sb.toString(),
                                isStreaming = i < words.lastIndex
                            )
                        }
                        delay(18L)
                    }
                    appState.addConversationRecord(clean, full)
                }
                is ChatReplyResult.Error -> {
                    messages.add(
                        ChatMessage(
                            id = "e_${System.currentTimeMillis()}",
                            text = result.message,
                            isUser = false,
                            isError = true
                        )
                    )
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomInset)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NovaSpacing.md, vertical = NovaSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.textPrimary)
            }
            LiaOrb3D(
                state = if (isTyping) NovaOrbState.THINKING else NovaOrbState.IDLE,
                style = appState.orbStyle,
                size = 38.dp,
                assistantName = appState.assistantName
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(appState.assistantName, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Text(
                    if (isTyping) "Thinking..." else if (autoSpeak) "Voice reply ON" else "Here to help",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary
                )
            }
            IconButton(
                onClick = {
                    autoSpeak = !autoSpeak
                    if (!autoSpeak) tts.stop()
                },
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    if (autoSpeak) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                    contentDescription = "Auto voice reply",
                    tint = if (autoSpeak) c.accent else c.textSecondary
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = NovaSpacing.md, vertical = NovaSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                NovaMessageBubble(
                    message = msg,
                    footer = if (!msg.isUser && !msg.isStreaming) {
                        {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = {
                                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Alya", msg.text))
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy",
                                        tint = c.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (ttsReady) {
                                            tts.speak(msg.text, TextToSpeech.QUEUE_FLUSH, null, msg.id)
                                        }
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "Speak",
                                        tint = c.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                if (msg.isError) {
                                    IconButton(
                                        onClick = {
                                            val lastUser = messages.lastOrNull { it.isUser }?.text
                                            if (!lastUser.isNullOrBlank()) sendText(lastUser)
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Refresh,
                                            contentDescription = "Retry",
                                            tint = c.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else null
                )
            }
            if (isTyping) {
                item {
                    Row(modifier = Modifier.padding(start = 8.dp, top = 4.dp)) {
                        NovaTypingDots()
                    }
                }
            }
        }

        if (pendingImageBase64 != null) {
            Row(
                modifier = Modifier
                    .padding(horizontal = NovaSpacing.md, vertical = 4.dp)
                    .background(c.surfaceRaised, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Image, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "Photo attached — ready to send",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { pendingImageBase64 = null }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove photo", tint = c.textSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NovaSpacing.sm, vertical = NovaSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { imagePicker.launch("image/*") },
                enabled = !isTyping,
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    Icons.Rounded.Image,
                    contentDescription = "Attach photo",
                    tint = if (pendingImageBase64 != null) c.accent else c.textSecondary
                )
            }
            IconButton(
                onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "बोलिए...")
                    }
                    try { speechLauncher.launch(intent) } catch (_: Exception) {}
                },
                enabled = !isTyping,
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    Icons.Rounded.Mic,
                    contentDescription = "Voice input",
                    tint = c.textSecondary
                )
            }
            NovaTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = "Message ${appState.assistantName}...",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { sendText(input) }),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            val canSend = (input.isNotBlank() || pendingImageBase64 != null) && !isTyping
            IconButton(
                onClick = { sendText(input) },
                enabled = canSend,
                modifier = Modifier
                    .size(46.dp)
                    .background(if (canSend) c.accent else c.surfaceRaised, CircleShape)
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send",
                    tint = if (canSend) c.onAccent else c.textTertiary
                )
            }
        }
    }
}
