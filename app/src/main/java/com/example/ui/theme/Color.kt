package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Midnight Studio neutrals
val StudioBackground = Color(0xFF0C1018)
val StudioSurface = Color(0xFF141A26)
val StudioSurfaceElevated = Color(0xFF1B2333)
val StudioSurfaceHighest = Color(0xFF242E42)
val StudioOutline = Color(0xFF2F3A52)
val StudioOutlineSubtle = Color(0xFF20283A)

val InkPrimary = Color(0xFFF3F6FC)
val InkSecondary = Color(0xFFACB6CC)
val InkMuted = Color(0xFF7B87A1)

// Status tones
val StatusOnline = Color(0xFF4CE0A8)
val StatusOnlineContainer = Color(0xFF123328)
val StatusWarning = Color(0xFFFFC15E)
val StatusWarningContainer = Color(0xFF3A2B14)
val StatusError = Color(0xFFFF7A7A)
val StatusErrorContainer = Color(0xFF3B1A1E)

// Happy mood (warm golden amber + sunlit coral)
val HappyPrimary = Color(0xFFFFBA52)
val HappySecondary = Color(0xFFFF825C)
val HappyContainer = Color(0xFF3B2814)
val HappyGlow = Color(0xFF4A2E11)
val OnHappyPrimary = Color(0xFF241300)

// Sad mood (twilight sapphire + soft mist blue)
val SadPrimary = Color(0xFF7EB2FF)
val SadSecondary = Color(0xFFA2C9FF)
val SadContainer = Color(0xFF162947)
val SadGlow = Color(0xFF14284A)
val OnSadPrimary = Color(0xFF071B36)

// Angry -> Calming reset mood (tranquil sage emerald + seafoam)
val AngryPrimary = Color(0xFF5AD9B5)
val AngrySecondary = Color(0xFF8BE5C9)
val AngryContainer = Color(0xFF12342C)
val AngryGlow = Color(0xFF10362F)
val OnAngryPrimary = Color(0xFF04211A)

// Neutral mood (iridescent lavender violet + pearl mist)
val NeutralPrimary = Color(0xFFC0A6FF)
val NeutralSecondary = Color(0xFFD6C7FF)
val NeutralContainer = Color(0xFF2A2145)
val NeutralGlow = Color(0xFF281F44)
val OnNeutralPrimary = Color(0xFF1A0E36)

data class MoodPalette(
    val primary: Color,
    val secondary: Color,
    val container: Color,
    val glow: Color,
    val onPrimary: Color,
)

val HappyPalette = MoodPalette(
    primary = HappyPrimary,
    secondary = HappySecondary,
    container = HappyContainer,
    glow = HappyGlow,
    onPrimary = OnHappyPrimary,
)

val SadPalette = MoodPalette(
    primary = SadPrimary,
    secondary = SadSecondary,
    container = SadContainer,
    glow = SadGlow,
    onPrimary = OnSadPrimary,
)

val AngryPalette = MoodPalette(
    primary = AngryPrimary,
    secondary = AngrySecondary,
    container = AngryContainer,
    glow = AngryGlow,
    onPrimary = OnAngryPrimary,
)

val NeutralPalette = MoodPalette(
    primary = NeutralPrimary,
    secondary = NeutralSecondary,
    container = NeutralContainer,
    glow = NeutralGlow,
    onPrimary = OnNeutralPrimary,
)
