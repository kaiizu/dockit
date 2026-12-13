package com.dockit.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dockit.app.ui.text.tr
import com.dockit.app.ui.theme.EaseOut
import com.dockit.app.ui.theme.LocalReducedMotion

@Composable
fun ToolScreen(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    error: String?,
    onDismissError: () -> Unit,
    bottomBar: @Composable () -> Unit,
    backEnabled: Boolean = true,
    scrollState: ScrollState = rememberScrollState(),
    onViewportBounds: ((Int, Int) -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reduced = LocalReducedMotion.current

    LaunchedEffect(error) {
        if (error != null) {
            if (reduced) {
                scrollState.scrollTo(0)
            } else {
                scrollState.animateScrollTo(0, tween(220, easing = EaseOut))
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = bottomBar,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .onGloballyPositioned { coordinates ->
                    val bounds = coordinates.boundsInWindow()
                    onViewportBounds?.invoke(bounds.top.toInt(), bounds.bottom.toInt())
                }
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIconButton(
                    icon = Icons.Rounded.ArrowBack,
                    contentDescription = tr("Volver"),
                    onClick = onBack,
                    container = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                    enabled = backEnabled,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "DocKit",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(22.dp))
            ErrorBanner(
                message = error.orEmpty(),
                onDismiss = onDismissError,
            )
            content()
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
fun ToolBottomBar(
    hint: String? = null,
    background: Color = MaterialTheme.colorScheme.background,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        AnimatedVisibility(
            visible = hint != null,
            enter = fadeIn(tween(140, easing = EaseOut)) + expandVertically(tween(160, easing = EaseOut)),
            exit = fadeOut(tween(100)) + shrinkVertically(tween(120)),
        ) {
            Text(
                text = hint.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 9.dp),
            )
        }
        content()
    }
}

@Composable
fun BottomInfoRow(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
