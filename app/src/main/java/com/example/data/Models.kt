package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.example.R
import com.example.ui.theme.AngryPalette
import com.example.ui.theme.HappyPalette
import com.example.ui.theme.MoodPalette
import com.example.ui.theme.NeutralPalette
import com.example.ui.theme.SadPalette
import com.squareup.moshi.JsonClass

enum class Mood(
    val apiKey: String,
    @param:StringRes val labelRes: Int,
    @param:StringRes val subtitleRes: Int,
    @param:StringRes val mappedEmotionsRes: Int,
    @param:DrawableRes val artworkRes: Int,
    val palette: MoodPalette,
) {
    HAPPY(
        apiKey = "happy",
        labelRes = R.string.mood_happy_label,
        subtitleRes = R.string.mood_happy_subtitle,
        mappedEmotionsRes = R.string.mood_happy_mapped,
        artworkRes = R.drawable.img_mood_happy,
        palette = HappyPalette,
    ),
    SAD(
        apiKey = "sad",
        labelRes = R.string.mood_sad_label,
        subtitleRes = R.string.mood_sad_subtitle,
        mappedEmotionsRes = R.string.mood_sad_mapped,
        artworkRes = R.drawable.img_mood_sad,
        palette = SadPalette,
    ),
    ANGRY(
        apiKey = "angry",
        labelRes = R.string.mood_angry_label,
        subtitleRes = R.string.mood_angry_subtitle,
        mappedEmotionsRes = R.string.mood_angry_mapped,
        artworkRes = R.drawable.img_mood_angry,
        palette = AngryPalette,
    ),
    NEUTRAL(
        apiKey = "neutral",
        labelRes = R.string.mood_neutral_label,
        subtitleRes = R.string.mood_neutral_subtitle,
        mappedEmotionsRes = R.string.mood_neutral_mapped,
        artworkRes = R.drawable.img_mood_neutral,
        palette = NeutralPalette,
    );

    companion object {
        fun fromApiKey(value: String?): Mood =
            entries.firstOrNull { it.apiKey.equals(value, ignoreCase = true) } ?: NEUTRAL
    }
}

@JsonClass(generateAdapter = true)
data class Song(
    val title: String,
    val artist: String,
) {
    val stableId: String get() = "${title.lowercase().trim()}|${artist.lowercase().trim()}"
}

@JsonClass(generateAdapter = true)
data class SavedSong(
    val title: String,
    val artist: String,
    val moodKey: String,
    val savedAtMillis: Long,
) {
    val mood: Mood get() = Mood.fromApiKey(moodKey)
    val asSong: Song get() = Song(title = title, artist = artist)
    val stableId: String get() = asSong.stableId
}

@JsonClass(generateAdapter = true)
data class ScanRecord(
    val emotion: String,
    val moodKey: String,
    val timestampMillis: Long,
    val serverUrl: String,
) {
    val mood: Mood get() = Mood.fromApiKey(moodKey)
}

@JsonClass(generateAdapter = true)
data class HealthResponse(
    val status: String,
)

@JsonClass(generateAdapter = true)
data class SongsResponse(
    val mood: String,
    val songs: List<Song>,
)

@JsonClass(generateAdapter = true)
data class DetectResponse(
    val emotion: String,
    val mood: String,
    val songs: List<Song>,
)

@JsonClass(generateAdapter = true)
data class ApiErrorResponse(
    val detail: String? = null,
)

sealed interface ServerStatus {
    data object Checking : ServerStatus
    data class Connected(val statusText: String, val latencyMs: Long) : ServerStatus
    data class Offline(val reason: String) : ServerStatus
}

sealed interface DetectResult {
    data class Success(
        val emotion: String,
        val mood: Mood,
        val songs: List<Song>,
    ) : DetectResult

    data class Failure(
        val message: String,
        val isUnreachable: Boolean = false,
        val httpCode: Int? = null,
    ) : DetectResult
}

data class PlaylistResult(
    val mood: Mood,
    val songs: List<Song>,
    val isLiveServer: Boolean,
    val errorNote: String? = null,
)

/**
 * Exact fallback playlist catalog mirroring SONGS in the FastAPI backend
 * so users can browse the four mood playlists even before starting uvicorn.
 */
object BundledCatalog {
    val songsByMood: Map<Mood, List<Song>> = mapOf(
        Mood.HAPPY to listOf(
            Song("Happy", "Pharrell Williams"),
            Song("Uptown Funk", "Mark Ronson ft. Bruno Mars"),
            Song("Can't Stop the Feeling!", "Justin Timberlake"),
            Song("Walking on Sunshine", "Katrina and the Waves"),
            Song("Good as Hell", "Lizzo"),
        ),
        Mood.SAD to listOf(
            Song("Someone Like You", "Adele"),
            Song("Fix You", "Coldplay"),
            Song("Let Her Go", "Passenger"),
            Song("Say Something", "A Great Big World"),
            Song("Someone You Loved", "Lewis Capaldi"),
        ),
        Mood.ANGRY to listOf(
            Song("Weightless", "Marconi Union"),
            Song("Here Comes the Sun", "The Beatles"),
            Song("Let It Be", "The Beatles"),
            Song("Banana Pancakes", "Jack Johnson"),
            Song("Three Little Birds", "Bob Marley"),
        ),
        Mood.NEUTRAL to listOf(
            Song("Sunflower", "Post Malone and Swae Lee"),
            Song("Perfect", "Ed Sheeran"),
            Song("Riptide", "Vance Joy"),
            Song("Counting Stars", "OneRepublic"),
            Song("Viva la Vida", "Coldplay"),
        ),
    )

    fun playlist(mood: Mood): List<Song> = songsByMood[mood].orEmpty()
}
