package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.moodTuneDataStore: DataStore<Preferences> by preferencesDataStore(name = "moodtune_prefs")

class MoodPreferences(private val context: Context) {
    private val moshi = Moshi.Builder().build()
    private val savedSongsAdapter = moshi.adapter<List<SavedSong>>(
        Types.newParameterizedType(List::class.java, SavedSong::class.java)
    )
    private val scanHistoryAdapter = moshi.adapter<List<ScanRecord>>(
        Types.newParameterizedType(List::class.java, ScanRecord::class.java)
    )

    val serverUrlFlow: Flow<String> = context.moodTuneDataStore.data.map { prefs ->
        prefs[KEY_SERVER_URL]?.takeIf { it.isNotBlank() } ?: DEFAULT_SERVER_URL
    }

    val savedSongsFlow: Flow<List<SavedSong>> = context.moodTuneDataStore.data.map { prefs ->
        val raw = prefs[KEY_SAVED_SONGS] ?: return@map emptyList()
        runCatching { savedSongsAdapter.fromJson(raw).orEmpty() }.getOrDefault(emptyList())
    }

    val scanHistoryFlow: Flow<List<ScanRecord>> = context.moodTuneDataStore.data.map { prefs ->
        val raw = prefs[KEY_SCAN_HISTORY] ?: return@map emptyList()
        runCatching { scanHistoryAdapter.fromJson(raw).orEmpty() }.getOrDefault(emptyList())
    }

    suspend fun setServerUrl(url: String) {
        val normalized = normalizeServerUrl(url)
        context.moodTuneDataStore.edit { prefs ->
            prefs[KEY_SERVER_URL] = normalized
        }
    }

    suspend fun toggleSavedSong(song: Song, mood: Mood): Boolean {
        var isNowSaved = false
        context.moodTuneDataStore.edit { prefs ->
            val current = prefs[KEY_SAVED_SONGS]?.let {
                runCatching { savedSongsAdapter.fromJson(it).orEmpty() }.getOrDefault(emptyList())
            }.orEmpty().toMutableList()

            val idx = current.indexOfFirst { it.stableId == song.stableId }
            if (idx >= 0) {
                current.removeAt(idx)
                isNowSaved = false
            } else {
                current.add(
                    0,
                    SavedSong(
                        title = song.title,
                        artist = song.artist,
                        moodKey = mood.apiKey,
                        savedAtMillis = System.currentTimeMillis(),
                    ),
                )
                isNowSaved = true
            }
            prefs[KEY_SAVED_SONGS] = savedSongsAdapter.toJson(current)
        }
        return isNowSaved
    }

    suspend fun addScanRecord(record: ScanRecord) {
        context.moodTuneDataStore.edit { prefs ->
            val current = prefs[KEY_SCAN_HISTORY]?.let {
                runCatching { scanHistoryAdapter.fromJson(it).orEmpty() }.getOrDefault(emptyList())
            }.orEmpty().toMutableList()
            current.add(0, record)
            val trimmed = current.take(MAX_HISTORY_ITEMS)
            prefs[KEY_SCAN_HISTORY] = scanHistoryAdapter.toJson(trimmed)
        }
    }

    suspend fun clearScanHistory() {
        context.moodTuneDataStore.edit { prefs ->
            prefs.remove(KEY_SCAN_HISTORY)
        }
    }

    companion object {
        const val DEFAULT_SERVER_URL = "http://10.0.2.2:8000"
        const val LOCALHOST_SERVER_URL = "http://127.0.0.1:8000"
        private const val MAX_HISTORY_ITEMS = 25

        private val KEY_SERVER_URL = stringPreferencesKey("server_url")
        private val KEY_SAVED_SONGS = stringPreferencesKey("saved_songs")
        private val KEY_SCAN_HISTORY = stringPreferencesKey("scan_history")

        fun normalizeServerUrl(input: String): String {
            return input.trim().trimEnd('/')
        }

        fun isValidServerUrl(input: String): Boolean {
            val trimmed = input.trim()
            return (trimmed.startsWith("http://") || trimmed.startsWith("https://")) &&
                trimmed.length > 10 &&
                !trimmed.contains(" ")
        }
    }
}
