package com.Lia.assistant.ui.screens.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Image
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
import com.Lia.assistant.voice.ConversationMemory
import com.Lia.assistant.voice.EncodedImage
import com.Lia.assistant.voice.GeminiTextClient
import com.Lia.assistant.voice.ImageEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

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
    var input by remember { mutableStateOf("") }
    var isTyping by remember { mutableStateOf(false) }
    var pendingImage by remember { mutableStateOf<EncodedImage?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    ImageEncoder.encodeUri(ctx, uri)
                }
                if (encoded != null) {
                    pendingImage = encoded
                } else {
                    messages.add(
                        ChatMessage(
                            id = "e_${System.currentTimeMillis()}",
                            text = "Couldn't read that photo. Please try another one.",
                            isUser = false,
                            isError = true
                        )
                    )
                }
            }
        }
    }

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

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    LaunchedEffect(Unit) {
        ConversationMemory.init(ctx)
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    ImageEncoder.encodeBitmap(bitmap)
                }
                if (encoded != null) pendingImage = encoded
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    fun sendText(textToSend: String) {
        val clean = textToSend.trim()
        val img = pendingImage
        if ((clean.isBlank() && img == null) || isTyping) return
        input = ""
        pendingImage = null
        val displayText = if (clean.isNotBlank()) clean else "Photo attached"
        val userMsg = ChatMessage(
            id = "u_${System.currentTimeMillis()}",
            text = if (img != null && clean.isBlank()) "📷 $displayText" else if (img != null) "📷 $clean" else clean,
            isUser = true,
            imageBase64 = img?.base64,
            imageMimeType = img?.mimeType ?: "image/jpeg"
        )
        messages.add(userMsg)

        val forgeCmd = if (img == null) ForgeIntent.extract(clean) else null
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

        isTyping = true
        val history = messages.filter { !it.isError }.map {
            ChatTurn(
                isUser = it.isUser,
                text = it.text.removePrefix("📷 ").trim(),
                imageBase64 = it.imageBase64,
                imageMimeType = it.imageMimeType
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
                        delay(20L)
                    }
                    ConversationMemory.add(true, displayText)
                    ConversationMemory.add(false, full)
                    appState.addConversationRecord(displayText, full)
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
            Column {
                Text(appState.assistantName, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                Text(
                    if (isTyping) "Typing..." else "Here to help",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary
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

        val attached = pendingImage
        if (attached != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = NovaSpacing.md, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    bitmap = attached.previewBitmap.asImageBitmap(),
                    contentDescription = "Attached photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    "Photo ready to send",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { pendingImage = null },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Remove photo",
                        tint = c.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        val canSend = (input.isNotBlank() || pendingImage != null) && !isTyping
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = NovaSpacing.md, vertical = NovaSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { cameraLauncher.launch(null) },
                enabled = !isTyping,
                modifier = Modifier
                    .size(40.dp)
                    .background(c.surfaceRaised, CircleShape)
            ) {
                Icon(
                    Icons.Rounded.CameraAlt,
                    contentDescription = "Take photo",
                    tint = c.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(6.dp))
            IconButton(
                onClick = { imagePicker.launch("image/*") },
                enabled = !isTyping,
                modifier = Modifier
                    .size(44.dp)
                    .background(c.surfaceRaised, CircleShape)
            ) {
                Icon(
                    Icons.Rounded.Image,
                    contentDescription = "Attach photo",
                    tint = if (pendingImage != null) c.accent else c.textSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
            NovaTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = "Message ${appState.assistantName}...",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { sendText(input) }),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = { sendText(input) },
                enabled = canSend,
                modifier = Modifier
                    .size(48.dp)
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
