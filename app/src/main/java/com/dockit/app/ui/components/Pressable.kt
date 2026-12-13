package com.dockit.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dockit.app.ui.theme.EaseOut
import com.dockit.app.ui.theme.pressScale

@Composable
fun AppCard(
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    pressedColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    elevation: Dp = 0.dp,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val background by animateColorAsState(
        targetValue = if (pressed && enabled && onClick != null) pressedColor else containerColor,
        animationSpec = tween(120, easing = EaseOut),
        label = "cardBackground",
    )
    var base = modifier
    if (elevation > 0.dp) {
        base = base.shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
            spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
        )
    }
    base = base
        .pressScale(interaction, enabled && onClick != null)
        .clip(shape)
        .background(background)

    if (onClick != null) {
        base = base.clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        )
    }
    Box(modifier = base, content = content)
}

@Composable
fun GradientActionCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: List<Color>,
    shape: Shape = RoundedCornerShape(28.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .pressScale(interaction)
            .clip(shape)
            .background(Brush.linearGradient(colors))
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        content = content,
    )
}
