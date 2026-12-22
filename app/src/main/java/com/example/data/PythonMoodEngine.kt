package com.example.data

import android.content.Context
import com.chaquo.python.PyException
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Thin Kotlin bridge to app/src/main/python/mood.py via Chaquopy.
 * All mood thresholds, classification decisions, and song lists live in Python.
 */
class PythonMoodEngine(private val context: Context) {

    @Synchronized
    private fun ensureStarted() {
        if (!Python.isStarted()) {
            Python.start(AndroidPlatform(context.applicationContext))
        }
    }

    private fun moodModule() = Python.getInstance().getModule("mood")

    /** Saves the averaged neutral face baseline inside Python mood.py. */
    suspend fun calibrate(measurementsJson: String): PythonResult<String> = withContext(Dispatchers.IO) {
        runPython("Calibration failed") {
            val raw = moodModule().callAttr("calibrate", measurementsJson).toString()
            val json = JSONObject(raw)
            json.getJSONObject("baseline").toString()
        }
    }

    /** Sends averaged scan measurements to Python mood.detect() and parses the result. */
    suspend fun detect(
        measurements: FaceMeasurements,
        frameCount: Int,
        region: MusicRegion,
    ): PythonResult<MoodDetectionOutput> =
        withContext(Dispatchers.IO) {
            runPython("Mood detection failed") {
                val raw = moodModule().callAttr("detect", measurements.toJsonString(), region.apiKey).toString()
                val json = JSONObject(raw)
                val mood = Mood.fromKey(json.getString("mood"))
                val resolvedRegion = MusicRegion.fromKey(json.optString("region", region.apiKey))
                val songs = parseSongs(json.getJSONArray("songs"))
                val debug = DebugSnapshot(
                    source = "camera",
                    region = resolvedRegion,
                    frameCount = frameCount,
                    calibrated = json.optBoolean("calibrated", false),
                    measurements = parseDoubleMap(json.getJSONObject("measurements")),
                    baseline = parseDoubleMap(json.getJSONObject("baseline")),
                    deltas = parseDoubleMap(json.getJSONObject("deltas")),
                    scores = parseDoubleMap(json.getJSONObject("scores")),
                )
                MoodDetectionOutput(mood = mood, songs = songs, debug = debug)
            }
        }

    /** Calls Python mood.detect_text(text, region) for both Voice and Text tabs. */
    suspend fun detectText(
        text: String,
        sourceLabel: String,
        region: MusicRegion,
    ): PythonResult<TextDetectionOutput> =
        withContext(Dispatchers.IO) {
            runPython("Text mood detection failed") {
                val raw = moodModule().callAttr("detect_text", text, region.apiKey).toString()
                val json = JSONObject(raw)
                val resolvedRegion = MusicRegion.fromKey(json.optString("region", region.apiKey))
                val debug = DebugSnapshot(
                    source = sourceLabel,
                    region = resolvedRegion,
                    scores = parseDoubleMap(json.optJSONObject("scores") ?: JSONObject()),
                    matchedWords = parseStringList(json.optJSONArray("matched_words")),
                    inputText = json.optString("text", text),
                )
                if (json.optBoolean("matched", false)) {
                    TextDetectionOutput.Matched(
                        mood = Mood.fromKey(json.getString("mood")),
                        songs = parseSongs(json.getJSONArray("songs")),
                        debug = debug,
                    )
                } else {
                    TextDetectionOutput.NoMatch(
                        message = json.optString(
                            "message",
                            "I couldn't recognize a mood. Try words like happy, sad, angry, or calm."
                        ),
                        debug = debug,
                    )
                }
            }
        }

    /** Fetches the 5 songs for a mood and region directly from Python mood.get_songs(). */
    suspend fun getSongs(mood: Mood, region: MusicRegion): PythonResult<SongsOutput> = withContext(Dispatchers.IO) {
        runPython("Could not load songs from Python") {
            val raw = moodModule().callAttr("get_songs", mood.apiKey, region.apiKey).toString()
            val json = JSONObject(raw)
            SongsOutput(
                mood = Mood.fromKey(json.getString("mood")),
                region = MusicRegion.fromKey(json.optString("region", region.apiKey)),
                songs = parseSongs(json.getJSONArray("songs")),
            )
        }
    }

    private fun <T> runPython(prefix: String, block: () -> T): PythonResult<T> {
        return try {
            ensureStarted()
            PythonResult.Success(block())
        } catch (e: PyException) {
            PythonResult.Error("$prefix (Python error): ${e.message ?: "Unknown Python exception"}")
        } catch (e: Throwable) {
            PythonResult.Error("$prefix: ${e.localizedMessage ?: e::class.simpleName}")
        }
    }

    private fun parseSongs(array: JSONArray): List<Song> = buildList {
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            add(
                Song(
                    title = obj.getString("title"),
                    artist = obj.getString("artist"),
                )
            )
        }
    }

    private fun parseDoubleMap(obj: JSONObject): Map<String, Double> = buildMap {
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            put(key, obj.optDouble(key, 0.0))
        }
    }

    private fun parseStringList(array: JSONArray?): List<String> = buildList {
        if (array == null) return@buildList
        for (i in 0 until array.length()) {
            add(array.optString(i))
        }
    }
}
