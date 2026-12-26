package com.Lia.assistant.ui.screens.forge

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.HapticFeedbackConstants
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.Lia.assistant.forge.ForgeController
import com.Lia.assistant.forge.ForgePhase
import com.Lia.assistant.forge.ForgeStage
import com.Lia.assistant.forge.ForgeUiState
import com.Lia.assistant.ui.components.NovaButton
import com.Lia.assistant.ui.components.NovaButtonVariant
import com.Lia.assistant.ui.components.NovaGlassCard
import com.Lia.assistant.ui.components.NovaTextField
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.NovaShapes
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.ui.theme.VoiceDisplayStyle
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ForgeScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val c = LocalNovaColors.current
    val view = LocalView.current
    val state by ForgeController.state.collectAsState()

    var showToolbar by remember { mutableStateOf(true) }
    var showEditDialog by remember { mutableStateOf(false) }
    var editPrompt by remember { mutableStateOf("") }
    var showListDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")
    ) { uri: Uri? ->
        val srcFile = state.file
        if (uri != null && srcFile != null && srcFile.exists()) {
            runCatching {
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    srcFile.inputStream().use { it.copyTo(out) }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        ForgeController.isForgeScreenVisible = true
        onDispose { ForgeController.isForgeScreenVisible = false }
    }

    LaunchedEffect(state.stage) {
        if (state.phase == ForgePhase.BUILDING) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    LaunchedEffect(state.phase, showToolbar) {
        if (state.phase == ForgePhase.DONE && showToolbar) {
            delay(4000)
            showToolbar = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (state.phase == ForgePhase.DONE) {
            val html = remember(state.buildId, state.file) {
                state.file?.takeIf { it.exists() }?.readText() ?: ForgeController.partialHtml()
            }
            GeneratedSiteView(
                html = html,
                modifier = Modifier.fillMaxSize()
            )

            // Always-visible handle to bring toolbar back
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(c.surfaceGlass)
                    .clickable { showToolbar = !showToolbar },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = "Toggle Forge Toolbar",
                    tint = c.accent
                )
            }

            if (showToolbar) {
                ResultToolbar(
                    onBack = onBack,
                    onShare = { state.file?.let { shareHtmlFile(ctx, it) } },
                    onSave = {
                        val name = state.file?.name ?: "alya_website.html"
                        saveLauncher.launch(name)
                    },
                    onOpenBrowser = { state.file?.let { openInBrowser(ctx, it) } },
                    onEdit = {
                        editPrompt = ""
                        showEditDialog = true
                    },
                    onRebuild = { ForgeController.retry(ctx) },
                    onList = { showListDialog = true },
                    onDelete = { showDeleteConfirm = true },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(NovaSpacing.md)
                )
            }
        } else {
            ForgeStageScene(
                state = state,
                modifier = Modifier.fillMaxSize()
            )
            ForgeHud(
                state = state,
                onCancel = {
                    ForgeController.cancel()
                    onBack()
                },
                onRetry = { ForgeController.retry(ctx) },
                onBack = onBack,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = c.surface,
            title = { Text("Edit Website", color = c.textPrimary) },
            text = {
                NovaTextField(
                    value = editPrompt,
                    onValueChange = { editPrompt = it },
                    placeholder = "e.g., Change accent color to emerald and add a pricing table"
                )
            },
            confirmButton = {
                NovaButton(
                    text = "Apply Edit",
                    onClick = {
                        if (editPrompt.isNotBlank()) {
                            ForgeController.edit(ctx, editPrompt)
                        }
                        showEditDialog = false
                    }
                )
            },
            dismissButton = {
                NovaButton(text = "Cancel", variant = NovaButtonVariant.TEXT, onClick = { showEditDialog = false })
            }
        )
    }

    if (showListDialog) {
        val files = remember(state.buildId) { ForgeController.listSavedWebsites(ctx) }
        AlertDialog(
            onDismissRequest = { showListDialog = false },
            containerColor = c.surface,
            title = { Text("My Websites", color = c.textPrimary) },
            text = {
                if (files.isEmpty()) {
                    Text("No saved websites yet.", color = c.textSecondary)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(files, key = { it.absolutePath }) { f ->
                            NovaGlassCard(onClick = {
                                ForgeController.openSaved(f)
                                showListDialog = false
                            }) {
                                Text(f.nameWithoutExtension, style = MaterialTheme.typography.titleMedium)
                                Text("${f.length() / 1024} KB", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                NovaButton(text = "Close", variant = NovaButtonVariant.TEXT, onClick = { showListDialog = false })
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = c.surface,
            title = { Text("Delete Website?", color = c.textPrimary) },
            text = { Text("This removes the saved HTML file from your phone.", color = c.textSecondary) },
            confirmButton = {
                NovaButton(
                    text = "Delete",
                    onClick = {
                        state.file?.let { ForgeController.deleteSavedWebsite(it) }
                        showDeleteConfirm = false
                        onBack()
                    }
                )
            },
            dismissButton = {
                NovaButton(text = "Keep", variant = NovaButtonVariant.TEXT, onClick = { showDeleteConfirm = false })
            }
        )
    }
}

@Composable
private fun ForgeStageScene(state: ForgeUiState, modifier: Modifier = Modifier) {
    val c = LocalNovaColors.current
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.phase) {
        while (state.phase == ForgePhase.BUILDING) {
            tick++
            delay(32L)
        }
    }

    Canvas(modifier = modifier.background(c.background)) {
        val center = Offset(size.width / 2f, size.height * 0.42f)
        val r = minOf(size.width, size.height) * 0.28f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(c.accent.copy(alpha = 0.35f), c.lagoon.copy(alpha = 0.14f), Color.Transparent),
                center = center,
                radius = r * 1.9f
            ),
            radius = r * 1.9f,
            center = center
        )
        val count = 18
        for (i in 0 until count) {
            val angle = (tick * 0.03f) + i * (2f * Math.PI.toFloat() / count)
            val px = center.x + cos(angle) * r * (0.7f + 0.3f * state.progress)
            val py = center.y + sin(angle) * r * 0.55f
            drawCircle(
                color = if (i % 2 == 0) c.accent else c.lagoon,
                radius = 4.dp.toPx(),
                center = Offset(px, py)
            )
        }
    }
}

@Composable
private fun ForgeHud(
    state: ForgeUiState,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalNovaColors.current
    Column(
        modifier = modifier.padding(NovaSpacing.lg),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NovaGlassCard(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.prompt.ifBlank { "Website Forge" },
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary
                )
            }
            Spacer(Modifier.width(10.dp))
            IconButton(
                onClick = onCancel,
                modifier = Modifier
                    .size(48.dp)
                    .background(c.surfaceRaised, CircleShape)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Cancel Forge", tint = c.textPrimary)
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "${(state.progress * 100).toInt()}%",
                style = VoiceDisplayStyle,
                color = c.accent
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (state.phase == ForgePhase.FAILED) state.error ?: "Build failed" else state.stage.label,
                style = MaterialTheme.typography.titleMedium,
                color = if (state.phase == ForgePhase.FAILED) c.error else c.textPrimary,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ForgeStage.entries.forEach { st ->
                    val active = st.index <= state.stage.index
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .background(if (active) c.accent else c.surfaceBorder, NovaShapes.pill)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Text("${state.metrics.chars / 1024} KB", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                Text("${state.metrics.sections} sections", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                Text("${state.metrics.tokensPerSec} tok/s", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                Text("${state.metrics.elapsedSec}s", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
            }
            if (state.log.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                NovaGlassCard {
                    state.log.takeLast(4).forEach { line ->
                        Text(line, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.phase == ForgePhase.FAILED || state.phase == ForgePhase.CANCELLED) {
                NovaButton(text = "Back", variant = NovaButtonVariant.SECONDARY, onClick = onBack, modifier = Modifier.weight(1f))
                NovaButton(text = "Retry", onClick = onRetry, modifier = Modifier.weight(1f))
            } else {
                NovaButton(
                    text = "Cancel Build",
                    variant = NovaButtonVariant.SECONDARY,
                    onClick = onCancel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                )
            }
        }
    }
}

@Composable
private fun ResultToolbar(
    onBack: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onOpenBrowser: () -> Unit,
    onEdit: () -> Unit,
    onRebuild: () -> Unit,
    onList: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalNovaColors.current
    NovaGlassCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.textPrimary) }
            IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, "Edit", tint = c.accent) }
            IconButton(onClick = onRebuild) { Icon(Icons.Rounded.Refresh, "Rebuild", tint = c.textPrimary) }
            IconButton(onClick = onShare) { Icon(Icons.Rounded.Share, "Share", tint = c.textPrimary) }
            IconButton(onClick = onSave) { Icon(Icons.Rounded.Download, "Save", tint = c.textPrimary) }
            IconButton(onClick = onOpenBrowser) { Icon(Icons.Rounded.OpenInBrowser, "Open in Browser", tint = c.textPrimary) }
            IconButton(onClick = onList) { Icon(Icons.Rounded.Folder, "My Websites", tint = c.textPrimary) }
            IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, "Delete", tint = c.error) }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GeneratedSiteView(
    html: String,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = false
                    allowFileAccess = false
                    allowContentAccess = false
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    setGeolocationEnabled(false)
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val url = request?.url ?: return false
                        if (url.scheme == "http" || url.scheme == "https") {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                            return true
                        }
                        return false
                    }
                }
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL("https://localhost/", html, "text/html", "UTF-8", null)
        }
    )
}

private fun shareHtmlFile(ctx: android.content.Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.forgefiles", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/html"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(intent, "Share Website").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun openInBrowser(ctx: android.content.Context, file: File) {
    runCatching {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.forgefiles", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "text/html")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }
}
