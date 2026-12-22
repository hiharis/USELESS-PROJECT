package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

val LocalMoodPalette = staticCompositionLocalOf { NeutralPalette }

val MoodTuneShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun MoodTuneTheme(
    moodPalette: MoodPalette = NeutralPalette,
    content: @Composable () -> Unit,
) {
    val animSpec = tween<androidx.compose.ui.graphics.Color>(durationMillis = 480)
    val primary by animateColorAsState(moodPalette.primary, animSpec, label = "moodPrimary")
    val secondary by animateColorAsState(moodPalette.secondary, animSpec, label = "moodSecondary")
    val container by animateColorAsState(moodPalette.container, animSpec, label = "moodContainer")
    val glow by animateColorAsState(moodPalette.glow, animSpec, label = "moodGlow")
    val onPrimary by animateColorAsState(moodPalette.onPrimary, animSpec, label = "moodOnPrimary")

    val animatedMood = MoodPalette(
        primary = primary,
        secondary = secondary,
        container = container,
        glow = glow,
        onPrimary = onPrimary,
    )

    val colorScheme = darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = container,
        onPrimaryContainer = InkPrimary,
        secondary = secondary,
        onSecondary = onPrimary,
        secondaryContainer = StudioSurfaceElevated,
        onSecondaryContainer = InkPrimary,
        tertiary = secondary,
        onTertiary = onPrimary,
        background = StudioBackground,
        onBackground = InkPrimary,
        surface = StudioSurface,
        onSurface = InkPrimary,
        surfaceVariant = StudioSurfaceElevated,
        onSurfaceVariant = InkSecondary,
        surfaceContainerLowest = StudioBackground,
        surfaceContainerLow = StudioSurface,
        surfaceContainer = StudioSurfaceElevated,
        surfaceContainerHigh = StudioSurfaceHighest,
        surfaceContainerHighest = StudioSurfaceHighest,
        outline = StudioOutline,
        outlineVariant = StudioOutlineSubtle,
        error = StatusError,
        onError = StudioBackground,
        errorContainer = StatusErrorContainer,
        onErrorContainer = InkPrimary,
    )

    CompositionLocalProvider(LocalMoodPalette provides animatedMood) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MoodTuneTypography,
            shapes = MoodTuneShapes,
            content = content,
        )
    }
}
