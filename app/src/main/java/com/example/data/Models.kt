package com.example.data

import com.example.ui.theme.AngryPalette
import com.example.ui.theme.HappyPalette
import com.example.ui.theme.MoodPalette
import com.example.ui.theme.NeutralPalette
import com.example.ui.theme.SadPalette
import org.json.JSONObject

/**
 * UI presentation metadata for the four moods returned by Python (mood.py).
 * Mood decisions and song lists live exclusively in app/src/main/python/mood.py.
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
        fun fromKey(value: String?): Mood =
            entries.firstOrNull { it.apiKey.equals(value?.trim(), ignoreCase = true) } ?: NEUTRAL
    }
}

/** Music region preference passed to Python mood.py (song lists live exclusively in Python). */
enum class MusicRegion(
    val apiKey: String,
    val label: String,
) {
    PAKISTANI(apiKey = "pakistani", label = "Pakistani"),
    INDIAN(apiKey = "indian", label = "Indian"),
    AMERICAN(apiKey = "american", label = "American"),
    EUROPEAN(apiKey = "european", label = "European");

    companion object {
        fun fromKey(value: String?): MusicRegion =
            entries.firstOrNull { it.apiKey.equals(value?.trim(), ignoreCase = true) } ?: PAKISTANI
    }
}

/** The three input tabs shown on the main MoodTunes screen. */
enum class InputTab {
    CAMERA,
    VOICE,
    TEXT,
}

/** Whether the camera is capturing a neutral baseline or scanning the user's mood. */
enum class ScanMode {
    CALIBRATE,
    SCAN,
}

/** A song returned by mood.py (title + artist). */
data class Song(
    val title: String,
    val artist: String,
)

/**
 * Four face-width-normalized measurements sent to Python mood.py.
 */
data class FaceMeasurements(
    val smile: Float,
    val mouthCornerHeight: Float,
    val eyebrowHeight: Float,
    val eyebrowGap: Float,
) {
    fun toJsonString(): String = JSONObject().apply {
        put("smile", smile.toDouble())
        put("mouth_corner_height", mouthCornerHeight.toDouble())
        put("eyebrow_height", eyebrowHeight.toDouble())
        put("eyebrow_gap", eyebrowGap.toDouble())
    }.toString()

    companion object {
        /** Averages measurements collected across multiple camera frames. */
        fun averageOf(frames: List<FaceMeasurements>): FaceMeasurements {
            val count = frames.size.toFloat()
            return FaceMeasurements(
                smile = frames.sumOf { it.smile.toDouble() }.toFloat() / count,
                mouthCornerHeight = frames.sumOf { it.mouthCornerHeight.toDouble() }.toFloat() / count,
                eyebrowHeight = frames.sumOf { it.eyebrowHeight.toDouble() }.toFloat() / count,
                eyebrowGap = frames.sumOf { it.eyebrowGap.toDouble() }.toFloat() / count,
            )
        }
    }
}

/** Debug details returned by Python mood.detect() or mood.detect_text(). */
data class DebugSnapshot(
    val source: String,
    val region: MusicRegion = MusicRegion.PAKISTANI,
    val frameCount: Int = 0,
    val calibrated: Boolean = false,
    val measurements: Map<String, Double> = emptyMap(),
    val baseline: Map<String, Double> = emptyMap(),
    val deltas: Map<String, Double> = emptyMap(),
    val scores: Map<String, Double> = emptyMap(),
    val matchedWords: List<String> = emptyList(),
    val inputText: String? = null,
)

/** Result wrapper for Python calls so any Chaquopy / JSON error is shown clearly. */
sealed interface PythonResult<out T> {
    data class Success<T>(val value: T) : PythonResult<T>
    data class Error(val message: String) : PythonResult<Nothing>
}

data class MoodDetectionOutput(
    val mood: Mood,
    val songs: List<Song>,
    val debug: DebugSnapshot,
)

sealed interface TextDetectionOutput {
    data class Matched(
        val mood: Mood,
        val songs: List<Song>,
        val debug: DebugSnapshot,
    ) : TextDetectionOutput

    data class NoMatch(
        val message: String,
        val debug: DebugSnapshot,
    ) : TextDetectionOutput
}

data class SongsOutput(
    val mood: Mood,
    val region: MusicRegion,
    val songs: List<Song>,
)
