package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BundledCatalog
import com.example.data.DetectResult
import com.example.data.Mood
import com.example.data.MoodMusicRepository
import com.example.data.MoodPreferences
import com.example.data.SavedSong
import com.example.data.ScanRecord
import com.example.data.ServerStatus
import com.example.data.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppDestination {
    STUDIO,
    LIBRARY,
    SERVER,
}

data class MoodTuneUiState(
    val currentDestination: AppDestination = AppDestination.STUDIO,
    val serverUrl: String = MoodPreferences.DEFAULT_SERVER_URL,
    val serverStatus: ServerStatus = ServerStatus.Checking,
    val selectedMood: Mood = Mood.HAPPY,
    val detectedEmotion: String? = null,
    val lastScannedImageUri: Uri? = null,
    val playlist: List<Song> = BundledCatalog.playlist(Mood.HAPPY),
    val isPlaylistLoading: Boolean = false,
    val isPlaylistFromLiveServer: Boolean = false,
    val isDetecting: Boolean = false,
    val scanError: String? = null,
    val scanErrorIsUnreachable: Boolean = false,
    val selectedTrack: Song? = BundledCatalog.playlist(Mood.HAPPY).firstOrNull(),
    val selectedTrackMood: Mood = Mood.HAPPY,
    val isTrackSheetOpen: Boolean = false,
    val isVisualizerActive: Boolean = true,
    val savedSongs: List<SavedSong> = emptyList(),
    val scanHistory: List<ScanRecord> = emptyList(),
    val snackbarMessage: String? = null,
) {
    val savedSongIds: Set<String>
        get() = savedSongs.mapTo(mutableSetOf()) { it.stableId }
}

class MoodTuneViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = MoodPreferences(application.applicationContext)
    private val repository = MoodMusicRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(MoodTuneUiState())
    val uiState: StateFlow<MoodTuneUiState> = _uiState.asStateFlow()

    init {
        observePreferences()
        bootstrapConnection()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferences.serverUrlFlow.collect { url ->
                _uiState.update { it.copy(serverUrl = url) }
            }
        }
        viewModelScope.launch {
            preferences.savedSongsFlow.collect { saved ->
                _uiState.update { it.copy(savedSongs = saved) }
            }
        }
        viewModelScope.launch {
            preferences.scanHistoryFlow.collect { history ->
                _uiState.update { it.copy(scanHistory = history) }
            }
        }
    }

    private fun bootstrapConnection() {
        viewModelScope.launch {
            val savedUrl = preferences.serverUrlFlow.first()
            _uiState.update { it.copy(serverUrl = savedUrl, serverStatus = ServerStatus.Checking) }
            val status = repository.checkHealth(savedUrl)
            _uiState.update { it.copy(serverStatus = status) }
            loadMoodPlaylist(_uiState.value.selectedMood, urlOverride = savedUrl, clearDetectedEmotion = false)
        }
    }

    fun navigateTo(destination: AppDestination) {
        _uiState.update { it.copy(currentDestination = destination) }
    }

    fun refreshHealthAndPlaylist() {
        viewModelScope.launch {
            val url = _uiState.value.serverUrl
            _uiState.update { it.copy(serverStatus = ServerStatus.Checking) }
            val status = repository.checkHealth(url)
            _uiState.update { it.copy(serverStatus = status) }
            loadMoodPlaylist(_uiState.value.selectedMood, urlOverride = url, clearDetectedEmotion = false)
        }
    }

    fun saveAndTestServerUrl(rawUrl: String) {
        if (!MoodPreferences.isValidServerUrl(rawUrl)) {
            _uiState.update { it.copy(snackbarMessage = "Enter a valid http:// or https:// URL.") }
            return
        }
        val normalized = MoodPreferences.normalizeServerUrl(rawUrl)
        viewModelScope.launch {
            preferences.setServerUrl(normalized)
            _uiState.update {
                it.copy(
                    serverUrl = normalized,
                    serverStatus = ServerStatus.Checking,
                    scanError = null,
                    scanErrorIsUnreachable = false,
                )
            }
            val status = repository.checkHealth(normalized)
            val feedback = when (status) {
                is ServerStatus.Connected -> "Connected (${status.latencyMs} ms)"
                is ServerStatus.Offline -> "Saved URL, but server is offline"
                ServerStatus.Checking -> null
            }
            _uiState.update { it.copy(serverStatus = status, snackbarMessage = feedback) }
            loadMoodPlaylist(_uiState.value.selectedMood, urlOverride = normalized, clearDetectedEmotion = false)
        }
    }

    fun selectMood(mood: Mood) {
        loadMoodPlaylist(mood, clearDetectedEmotion = true)
    }

    fun openMoodFromHistory(mood: Mood) {
        _uiState.update { it.copy(currentDestination = AppDestination.STUDIO) }
        loadMoodPlaylist(mood, clearDetectedEmotion = false)
    }

    private fun loadMoodPlaylist(
        mood: Mood,
        urlOverride: String? = null,
        clearDetectedEmotion: Boolean = true,
    ) {
        val url = urlOverride ?: _uiState.value.serverUrl
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedMood = mood,
                    detectedEmotion = if (clearDetectedEmotion) null else it.detectedEmotion,
                    isPlaylistLoading = true,
                    scanError = if (clearDetectedEmotion) null else it.scanError,
                    scanErrorIsUnreachable = if (clearDetectedEmotion) false else it.scanErrorIsUnreachable,
                )
            }
            val result = repository.fetchPlaylist(url, mood)
            _uiState.update { current ->
                val activeTrack = if (current.selectedTrackMood != result.mood || current.selectedTrack == null) {
                    result.songs.firstOrNull()
                } else {
                    current.selectedTrack
                }
                current.copy(
                    selectedMood = result.mood,
                    playlist = result.songs,
                    isPlaylistLoading = false,
                    isPlaylistFromLiveServer = result.isLiveServer,
                    selectedTrack = activeTrack,
                    selectedTrackMood = if (activeTrack == current.selectedTrack) current.selectedTrackMood else result.mood,
                    serverStatus = if (result.isLiveServer && current.serverStatus is ServerStatus.Offline) {
                        ServerStatus.Connected(statusText = "running", latencyMs = 1L)
                    } else {
                        current.serverStatus
                    },
                )
            }
        }
    }

    fun analyzeImage(imageUri: Uri) {
        val url = _uiState.value.serverUrl
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDetecting = true,
                    lastScannedImageUri = imageUri,
                    scanError = null,
                    scanErrorIsUnreachable = false,
                )
            }
            when (val result = repository.detectEmotion(url, imageUri)) {
                is DetectResult.Success -> {
                    preferences.addScanRecord(
                        ScanRecord(
                            emotion = result.emotion,
                            moodKey = result.mood.apiKey,
                            timestampMillis = System.currentTimeMillis(),
                            serverUrl = url,
                        )
                    )
                    _uiState.update {
                        it.copy(
                            isDetecting = false,
                            detectedEmotion = result.emotion,
                            selectedMood = result.mood,
                            playlist = result.songs,
                            isPlaylistFromLiveServer = true,
                            selectedTrack = result.songs.firstOrNull(),
                            selectedTrackMood = result.mood,
                            isVisualizerActive = true,
                            serverStatus = if (it.serverStatus is ServerStatus.Connected) {
                                it.serverStatus
                            } else {
                                ServerStatus.Connected(statusText = "running", latencyMs = 1L)
                            },
                            snackbarMessage = "Detected ${result.emotion} · Loaded ${result.mood.apiKey.replaceFirstChar { c -> c.uppercase() }} playlist",
                        )
                    }
                }

                is DetectResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            isDetecting = false,
                            scanError = result.message,
                            scanErrorIsUnreachable = result.isUnreachable,
                            serverStatus = if (result.isUnreachable) {
                                ServerStatus.Offline("Server unreachable")
                            } else {
                                it.serverStatus
                            },
                        )
                    }
                }
            }
        }
    }

    fun dismissScanError() {
        _uiState.update { it.copy(scanError = null, scanErrorIsUnreachable = false) }
    }

    fun selectTrack(song: Song, mood: Mood, openSheet: Boolean = false) {
        _uiState.update {
            it.copy(
                selectedTrack = song,
                selectedTrackMood = mood,
                isVisualizerActive = true,
                isTrackSheetOpen = openSheet || it.isTrackSheetOpen,
            )
        }
    }

    fun setTrackSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isTrackSheetOpen = open) }
    }

    fun toggleVisualizer() {
        _uiState.update { it.copy(isVisualizerActive = !it.isVisualizerActive) }
    }

    fun skipNextTrack() {
        val state = _uiState.value
        val tracks = state.playlist
        if (tracks.isEmpty()) return
        val currentIdx = tracks.indexOfFirst { it.stableId == state.selectedTrack?.stableId }
        val nextIdx = if (currentIdx < 0) 0 else (currentIdx + 1) % tracks.size
        _uiState.update {
            it.copy(
                selectedTrack = tracks[nextIdx],
                selectedTrackMood = state.selectedMood,
                isVisualizerActive = true,
            )
        }
    }

    fun skipPreviousTrack() {
        val state = _uiState.value
        val tracks = state.playlist
        if (tracks.isEmpty()) return
        val currentIdx = tracks.indexOfFirst { it.stableId == state.selectedTrack?.stableId }
        val prevIdx = if (currentIdx <= 0) tracks.lastIndex else currentIdx - 1
        _uiState.update {
            it.copy(
                selectedTrack = tracks[prevIdx],
                selectedTrackMood = state.selectedMood,
                isVisualizerActive = true,
            )
        }
    }

    fun toggleSaveTrack(song: Song, mood: Mood) {
        viewModelScope.launch {
            val nowSaved = preferences.toggleSavedSong(song, mood)
            _uiState.update {
                it.copy(snackbarMessage = if (nowSaved) "Saved to Library" else "Removed from Library")
            }
        }
    }

    fun clearScanHistory() {
        viewModelScope.launch {
            preferences.clearScanHistory()
            _uiState.update { it.copy(snackbarMessage = "Scan history cleared") }
        }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
