package com.Lia.assistant.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.Lia.assistant.data.ChatMessage
import com.Lia.assistant.ui.theme.LocalNovaColors
import com.Lia.assistant.ui.theme.LocalNovaReducedMotion
import com.Lia.assistant.ui.theme.NovaShapes
import com.Lia.assistant.ui.theme.NovaSpacing
import com.Lia.assistant.ui.theme.depthSurface

enum class NovaButtonVariant { PRIMARY, SECONDARY, TEXT }

@Composable
fun NovaGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardMod = modifier
        .depthSurface(shape = NovaShapes.medium, elevation = 10.dp)
        .clip(NovaShapes.medium)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        .padding(NovaSpacing.md)

    Column(modifier = cardMod, content = content)
}

@Composable
fun NovaButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: NovaButtonVariant = NovaButtonVariant.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val c = LocalNovaColors.current
    val reduced = LocalNovaReducedMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced && enabled) 0.96f else 1f,
        label = "btnScale"
    )

    val bg = when (variant) {
        NovaButtonVariant.PRIMARY -> if (enabled) c.accent else c.surfaceRaised
        NovaButtonVariant.SECONDARY -> c.surfaceRaised
        NovaButtonVariant.TEXT -> Color.Transparent
    }
    val fg = when (variant) {
        NovaButtonVariant.PRIMARY -> if (enabled) c.onAccent else c.textTertiary
        NovaButtonVariant.SECONDARY -> c.textPrimary
        NovaButtonVariant.TEXT -> c.accent
    }
    val borderMod = if (variant == NovaButtonVariant.SECONDARY) {
        Modifier.border(1.dp, c.surfaceBorder, NovaShapes.pill)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .scale(scale)
            .defaultMinSize(minHeight = 48.dp)
            .clip(NovaShapes.pill)
            .background(bg, NovaShapes.pill)
            .then(borderMod)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(color = fg, fontWeight = FontWeight.SemiBold)
        )
    }
}

@Composable
fun NovaTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    val c = LocalNovaColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = c.textTertiary) },
        singleLine = singleLine,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        trailingIcon = trailingIcon,
        shape = NovaShapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.textPrimary,
            unfocusedTextColor = c.textPrimary,
            focusedContainerColor = c.surfaceGlass,
            unfocusedContainerColor = c.surfaceGlass,
            focusedBorderColor = c.accent,
            unfocusedBorderColor = c.surfaceBorder,
            cursorColor = c.accent
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun NovaTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    val c = LocalNovaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = NovaSpacing.md, vertical = NovaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = c.textPrimary
                )
            }
            Spacer(Modifier.width(4.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary
                )
            }
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun NovaSectionHeader(title: String, modifier: Modifier = Modifier) {
    val c = LocalNovaColors.current
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            color = c.accent,
            fontWeight = FontWeight.Bold
        ),
        modifier = modifier.padding(
            top = NovaSpacing.md,
            bottom = NovaSpacing.xs,
            start = NovaSpacing.xs
        )
    )
}

@Composable
fun NovaSettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    checked: Boolean? = null,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val c = LocalNovaColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(NovaShapes.small)
            .let {
                if (onClick != null) it.clickable(onClick = onClick) else it
            }
            .padding(horizontal = NovaSpacing.sm, vertical = NovaSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(c.surfaceRaised, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
            }
        }
        if (!value.isNullOrBlank()) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = c.accent,
                modifier = Modifier.padding(end = 6.dp)
            )
        }
        if (checked != null && onCheckedChange != null) {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = c.onAccent,
                    checkedTrackColor = c.accent
                )
            )
        } else if (onClick != null) {
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = c.textTertiary
            )
        }
    }
}

@Composable
fun NovaMessageBubble(
    message: ChatMessage,
    modifier: Modifier = Modifier,
    footer: @Composable (() -> Unit)? = null
) {
    val c = LocalNovaColors.current
    val bg = when {
        message.isError -> c.error.copy(alpha = 0.22f)
        message.isUser -> c.userBubble
        else -> c.assistantBubble
    }
    val align = if (message.isUser) Alignment.End else Alignment.Start
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = align
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .background(bg, NovaShapes.medium)
                .border(
                    width = 1.dp,
                    color = if (message.isError) c.error.copy(alpha = 0.5f) else c.surfaceBorder,
                    shape = NovaShapes.medium
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = c.textPrimary
            )
            if (footer != null) {
                Spacer(Modifier.height(6.dp))
                footer()
            }
        }
    }
}

@Composable
fun NovaEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val c = LocalNovaColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(NovaSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .background(c.surfaceRaised, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
    }
}

@Composable
fun NovaTypingDots(modifier: Modifier = Modifier) {
    val c = LocalNovaColors.current
    val reduced = LocalNovaReducedMotion.current
    val phase = if (reduced) {
        0f
    } else {
        val inf = rememberInfiniteTransition(label = "typing")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Restart),
            label = "dotPhase"
        )
        p
    }
    Row(
        modifier = modifier.semantics { contentDescription = "Typing" },
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { i ->
            val active = !reduced && kotlin.math.abs(phase - i) < 0.75f
            Box(
                modifier = Modifier
                    .size(if (active) 8.dp else 6.dp)
                    .background(if (active) c.accent else c.textTertiary, CircleShape)
            )
        }
    }
}
