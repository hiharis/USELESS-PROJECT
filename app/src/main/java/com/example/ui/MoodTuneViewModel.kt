package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DebugSnapshot
import com.example.data.FaceMeasurements
import com.example.data.Mood
import com.example.data.PythonMoodEngine
import com.example.data.PythonResult
import com.example.data.ScanMode
import com.example.data.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI state for the single MoodTunes screen.
 */
data class MoodTunesUiState(
    val currentMood: Mood = Mood.NEUTRAL,
    val isCalibrated: Boolean = false,
    val hasDetectedOnce: Boolean = false,
    val songs: List<Song> = emptyList(),
    val isLoading: Boolean = false,
    val statusText: String? = null,
    val errorMessage: String? = null,
    val activeScanMode: ScanMode? = null,
    val isDebugEnabled: Boolean = false,
    val debugSnapshot: DebugSnapshot? = null,
    val infoBanner: String? = null,
)

/**
 * Connects CameraX/ML Kit measurements and UI controls to Python mood.py via Chaquopy.
 * No mood rules or song lists are hardcoded in Kotlin.
 */
class MoodTuneViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val pythonEngine = PythonMoodEngine(application.applicationContext)

    private val _uiState = MutableStateFlow(MoodTunesUiState())
    val uiState: StateFlow<MoodTunesUiState> = _uiState.asStateFlow()

    init {
        restoreSavedCalibration()
    }

    /** Restores the previously calibrated neutral baseline into Python on app launch. */
    private fun restoreSavedCalibration() {
        val savedBaseline = prefs.getString(KEY_BASELINE_JSON, null) ?: return
        viewModelScope.launch {
            when (val result = pythonEngine.calibrate(savedBaseline)) {
                is PythonResult.Success -> {
                    _uiState.update { it.copy(isCalibrated = true) }
                }
                is PythonResult.Error -> {
                    _uiState.update { it.copy(errorMessage = result.message) }
                }
            }
        }
    }

    fun startPrimaryAction() {
        val mode = if (_uiState.value.isCalibrated) ScanMode.SCAN else ScanMode.CALIBRATE
        openScanner(mode)
    }

    fun openScanner(mode: ScanMode) {
        _uiState.update {
            it.copy(
                activeScanMode = mode,
                errorMessage = null,
                infoBanner = null,
            )
        }
    }

    fun closeScanner() {
        _uiState.update { it.copy(activeScanMode = null) }
    }

    fun toggleDebug(enabled: Boolean) {
        _uiState.update { it.copy(isDebugEnabled = enabled) }
    }

    /** Receives averaged ML Kit measurements after 2 seconds of front-camera scanning. */
    fun onMeasurementsCaptured(mode: ScanMode, measurements: FaceMeasurements, frameCount: Int) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeScanMode = null,
                    isLoading = true,
                    statusText = if (mode == ScanMode.CALIBRATE) {
                        "Saving neutral baseline…"
                    } else {
                        "Analyzing your mood…"
                    },
                    errorMessage = null,
                    infoBanner = null,
                )
            }

            when (mode) {
                ScanMode.CALIBRATE -> {
                    when (val result = pythonEngine.calibrate(measurements.toJsonString())) {
                        is PythonResult.Success -> {
                            prefs.edit().putString(KEY_BASELINE_JSON, result.value).apply()
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    statusText = null,
                                    isCalibrated = true,
                                    infoBanner = "Neutral face calibrated ($frameCount frames). Tap Scan my mood!",
                                )
                            }
                        }

                        is PythonResult.Error -> {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    statusText = null,
                                    errorMessage = result.message,
                                )
                            }
                        }
                    }
                }

                ScanMode.SCAN -> {
                    when (val result = pythonEngine.detect(measurements, frameCount)) {
                        is PythonResult.Success -> {
                            val output = result.value
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    statusText = null,
                                    hasDetectedOnce = true,
                                    currentMood = output.mood,
                                    songs = output.songs,
                                    debugSnapshot = output.debug,
                                    errorMessage = null,
                                )
                            }
                        }

                        is PythonResult.Error -> {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    statusText = null,
                                    errorMessage = result.message,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    /** Manual mood button backup — asks Python mood.get_songs(mood) directly. */
    fun selectMoodManually(mood: Mood) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    statusText = "Loading songs…",
                    errorMessage = null,
                    infoBanner = null,
                )
            }
            when (val result = pythonEngine.getSongs(mood)) {
                is PythonResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            statusText = null,
                            hasDetectedOnce = true,
                            currentMood = result.value.mood,
                            songs = result.value.songs,
                            errorMessage = null,
                        )
                    }
                }

                is PythonResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            statusText = null,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun showError(message: String) {
        _uiState.update { it.copy(activeScanMode = null, isLoading = false, errorMessage = message) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun clearInfo() {
        _uiState.update { it.copy(infoBanner = null) }
    }

    companion object {
        private const val PREFS_NAME = "moodtunes_ondevice_prefs"
        private const val KEY_BASELINE_JSON = "neutral_baseline_json"
    }
}
