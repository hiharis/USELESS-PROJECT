package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Mood
import com.example.data.ServerStatus
import com.example.ui.theme.LocalMoodPalette
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusOnlineContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun MoodCoverArt(
    mood: Mood,
    size: Dp,
    cornerRadius: Dp = 18.dp,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painterResource(id = mood.artworkRes),
        contentDescription = stringResource(id = mood.labelRes),
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                shape = RoundedCornerShape(cornerRadius),
            ),
    )
}

@Composable
fun ServerStatusPill(
    status: ServerStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (bg, fg, icon, text) = when (status) {
        is ServerStatus.Connected -> StatusVisual(
            bg = StatusOnlineContainer,
            fg = StatusOnline,
            icon = Icons.Rounded.CloudDone,
            label = stringResource(R.string.status_connected),
        )
        is ServerStatus.Offline -> StatusVisual(
            bg = StatusWarningContainer,
            fg = StatusWarning,
            icon = Icons.Rounded.CloudOff,
            label = stringResource(R.string.status_offline),
        )
        ServerStatus.Checking -> StatusVisual(
            bg = MaterialTheme.colorScheme.surfaceContainerHigh,
            fg = MaterialTheme.colorScheme.onSurfaceVariant,
            icon = Icons.Rounded.Sync,
            label = stringResource(R.string.status_checking),
        )
    }

    Surface(
        onClick = onClick,
        color = bg.copy(alpha = 0.92f),
        shape = CircleShape,
        modifier = modifier
            .height(48.dp)
            .border(1.dp, fg.copy(alpha = 0.28f), CircleShape)
            .testTag("server_status_pill"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                tint = fg,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private data class StatusVisual(
    val bg: Color,
    val fg: Color,
    val icon: ImageVector,
    val label: String,
)

@Composable
fun AmbientSoundwave(
    isActive: Boolean,
    barCount: Int = 18,
    modifier: Modifier = Modifier,
) {
    val moodPalette = LocalMoodPalette.current
    val transition = rememberInfiniteTransition(label = "soundwave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )

    Canvas(modifier = modifier) {
        val totalSpacing = size.width * 0.34f
        val barWidth = (size.width - totalSpacing) / barCount
        val gap = if (barCount > 1) totalSpacing / (barCount - 1) else 0f
        val centerY = size.height / 2f
        val brush = Brush.verticalGradient(
            colors = listOf(moodPalette.primary, moodPalette.secondary),
        )

        for (i in 0 until barCount) {
            val normalizedPos = i.toFloat() / (barCount - 1).coerceAtLeast(1)
            val envelope = sin(normalizedPos * PI).toFloat().coerceAtLeast(0.18f)
            val dynamic = if (isActive) {
                (0.45f + 0.55f * ((sin(phase + i * 0.62f) + 1f) / 2f))
            } else {
                0.24f
            }
            val barHeight = (size.height * envelope * dynamic).coerceAtLeast(4.dp.toPx())
            val x = i * (barWidth + gap)
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x = x, y = centerY - barHeight / 2f),
                size = Size(width = barWidth, height = barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                alpha = if (isActive) 0.92f else 0.4f,
            )
        }
    }
}

@Composable
fun ScanErrorBanner(
    message: String,
    isUnreachable: Boolean,
    onRetry: (() -> Unit)?,
    onOpenServer: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = StatusErrorContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, StatusError.copy(alpha = 0.32f), RoundedCornerShape(18.dp))
            .testTag("scan_error_banner"),
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 10.dp, end = 6.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = StatusError,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_error_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss error",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            if (isUnreachable || onRetry != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 2.dp, start = 24.dp),
                ) {
                    if (isUnreachable) {
                        TextButton(
                            onClick = onOpenServer,
                            modifier = Modifier.testTag("error_open_server_button"),
                        ) {
                            Text(stringResource(R.string.server_settings_action), color = StatusError)
                        }
                    }
                    if (onRetry != null) {
                        TextButton(
                            onClick = onRetry,
                            modifier = Modifier.testTag("error_retry_button"),
                        ) {
                            Text(stringResource(R.string.retry_action), color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val moodPalette = LocalMoodPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
            .padding(horizontal = 28.dp, vertical = 40.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(moodPalette.container),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = moodPalette.primary,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        Surface(
            onClick = onAction,
            color = moodPalette.primary,
            shape = CircleShape,
            modifier = Modifier
                .height(48.dp)
                .testTag("empty_state_cta"),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = moodPalette.onPrimary,
                )
            }
        }
    }
}
