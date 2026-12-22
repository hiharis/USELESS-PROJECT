package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApiResult
import com.example.data.Mood
import com.example.data.MoodMusicRepository
import com.example.data.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Everything shown on the main MoodTunes screen.
 */
data class MoodTunesUiState(
    val serverUrl: String = MoodTuneViewModel.DEFAULT_SERVER_URL,
    val currentMood: Mood = Mood.NEUTRAL,
    val hasDetectedOnce: Boolean = false,
    val detectedEmotion: String? = null,
    val songs: List<Song> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val showCamera: Boolean = false,
    val showSettingsDialog: Boolean = false,
)

/**
 * Holds app state and calls the Python server via MoodMusicRepository.
 * Uses SharedPreferences (no database) just to remember the server address.
 */
class MoodTuneViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val repository = MoodMusicRepository()

    private val _uiState = MutableStateFlow(
        MoodTunesUiState(
            serverUrl = prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL) ?: DEFAULT_SERVER_URL,
        )
    )
    val uiState: StateFlow<MoodTunesUiState> = _uiState.asStateFlow()

    /** Opens the in-app front camera scanner. */
    fun openCamera() {
        _uiState.update { it.copy(showCamera = true, errorMessage = null) }
    }

    /** Closes the camera scanner without uploading. */
    fun closeCamera() {
        _uiState.update { it.copy(showCamera = false) }
    }

    /** Shows or hides the Server Settings dialog. */
    fun setSettingsDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showSettingsDialog = visible) }
    }

    /** Saves the server address to SharedPreferences. */
    fun saveServerUrl(newUrl: String) {
        val cleaned = newUrl.trim().trimEnd('/')
        prefs.edit().putString(KEY_SERVER_URL, cleaned).apply()
        _uiState.update {
            it.copy(
                serverUrl = cleaned,
                showSettingsDialog = false,
                errorMessage = null,
            )
        }
    }

    /** Uploads the captured selfie JPEG to POST {baseUrl}/detect. */
    fun uploadMoodPhoto(jpegBytes: ByteArray) {
        val baseUrl = _uiState.value.serverUrl
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    showCamera = false,
                    isLoading = true,
                    errorMessage = null,
                )
            }
            when (val result = repository.detectMood(baseUrl, jpegBytes)) {
                is ApiResult.Success -> {
                    val mood = Mood.fromApiKey(result.data.mood)
                    val emotionText = result.data.emotion.replaceFirstChar { it.uppercase() }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            hasDetectedOnce = true,
                            currentMood = mood,
                            detectedEmotion = emotionText,
                            songs = result.data.songs,
                            errorMessage = null,
                        )
                    }
                }

                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    /** Manual mood chip backup: calls GET {baseUrl}/songs/{mood}. */
    fun selectMoodManually(mood: Mood) {
        val baseUrl = _uiState.value.serverUrl
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    currentMood = mood,
                    detectedEmotion = mood.label,
                    hasDetectedOnce = true,
                    isLoading = true,
                    errorMessage = null,
                )
            }
            when (val result = repository.fetchSongs(baseUrl, mood)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            currentMood = Mood.fromApiKey(result.data.mood),
                            songs = result.data.songs,
                            errorMessage = null,
                        )
                    }
                }

                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            songs = emptyList(),
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun showError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    companion object {
        private const val PREFS_NAME = "moodtunes_prefs"
        private const val KEY_SERVER_URL = "server_url"
        // Default points to host PC from an Android emulator; change in Settings for a real phone
        const val DEFAULT_SERVER_URL = "http://10.0.2.2:8000"
    }
}
