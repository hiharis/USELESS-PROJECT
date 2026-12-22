package com.example.data

import com.example.ui.theme.AngryPalette
import com.example.ui.theme.HappyPalette
import com.example.ui.theme.MoodPalette
import com.example.ui.theme.NeutralPalette
import com.example.ui.theme.SadPalette
import com.squareup.moshi.JsonClass

/**
 * The four moods supported by the Python backend.
 * Each mood carries its API key, display label, emoji, short message, and accent palette.
 */
enum class Mood(
    val apiKey: String,
    val label: String,
    val emoji: String,
    val message: String,
    val palette: MoodPalette,
) {
    HAPPY(
        apiKey = "happy",
        label = "Happy",
        emoji = "😄",
        message = "Keep the good energy going with upbeat tracks.",
        palette = HappyPalette,
    ),
    SAD(
        apiKey = "sad",
        label = "Sad",
        emoji = "😔",
        message = "Take a breath with songs that understand the moment.",
        palette = SadPalette,
    ),
    ANGRY(
        apiKey = "angry",
        label = "Angry",
        emoji = "😠",
        message = "Unwind and cool down with soothing picks.",
        palette = AngryPalette,
    ),
    NEUTRAL(
        apiKey = "neutral",
        label = "Neutral",
        emoji = "😌",
        message = "Easy, balanced tunes for a steady vibe.",
        palette = NeutralPalette,
    );

    companion object {
        fun fromApiKey(value: String?): Mood =
            entries.firstOrNull { it.apiKey.equals(value, ignoreCase = true) } ?: NEUTRAL
    }
}

/** A single song item returned by the backend. */
@JsonClass(generateAdapter = true)
data class Song(
    val title: String,
    val artist: String,
)

/** Response body from GET /songs/{mood}. */
@JsonClass(generateAdapter = true)
data class SongsResponse(
    val mood: String,
    val songs: List<Song>,
)

/** Response body from POST /detect. */
@JsonClass(generateAdapter = true)
data class DetectResponse(
    val emotion: String,
    val mood: String,
    val songs: List<Song>,
)

/** FastAPI error body format: {"detail": "message"}. */
@JsonClass(generateAdapter = true)
data class ApiErrorResponse(
    val detail: String? = null,
)
