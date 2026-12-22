package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Dark background and card surface colors
val StudioBackground = Color(0xFF0E1118)
val StudioSurface = Color(0xFF161B26)
val StudioSurfaceElevated = Color(0xFF1E2534)
val StudioSurfaceHighest = Color(0xFF283145)
val StudioOutline = Color(0xFF313B52)
val StudioOutlineSubtle = Color(0xFF232B3D)

val InkPrimary = Color(0xFFF5F7FC)
val InkSecondary = Color(0xFFAEB8CC)
val InkMuted = Color(0xFF7D89A3)

// Status colors
val StatusError = Color(0xFFFF7A7A)
val StatusErrorContainer = Color(0xFF3E191E)

// Holds the accent colors that change with the user's mood
data class MoodPalette(
    val primary: Color,
    val secondary: Color,
    val container: Color,
    val glow: Color,
    val onPrimary: Color,
)

// Happy -> Yellow
val HappyPalette = MoodPalette(
    primary = Color(0xFFFFD54F),
    secondary = Color(0xFFFFE57F),
    container = Color(0xFF3B3012),
    glow = Color(0xFF47370D),
    onPrimary = Color(0xFF261C00),
)

// Sad -> Blue
val SadPalette = MoodPalette(
    primary = Color(0xFF64B5F6),
    secondary = Color(0xFF90CAF9),
    container = Color(0xFF132A47),
    glow = Color(0xFF10284A),
    onPrimary = Color(0xFF051C36),
)

// Angry -> Red
val AngryPalette = MoodPalette(
    primary = Color(0xFFFF6B6B),
    secondary = Color(0xFFFF9A9A),
    container = Color(0xFF40181C),
    glow = Color(0xFF4A161C),
    onPrimary = Color(0xFF2E070A),
)

// Neutral -> Purple
val NeutralPalette = MoodPalette(
    primary = Color(0xFFB794F6),
    secondary = Color(0xFFD6BCFA),
    container = Color(0xFF2A1E47),
    glow = Color(0xFF291B4A),
    onPrimary = Color(0xFF1B0E38),
)
