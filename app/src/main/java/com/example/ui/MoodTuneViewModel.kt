package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DebugSnapshot
import com.example.data.FaceMeasurements
import com.example.data.InputTab
import com.example.data.Mood
import com.example.data.MusicRegion
import com.example.data.PythonMoodEngine
import com.example.data.PythonResult
import com.example.data.ScanMode
import com.example.data.Song
import com.example.data.TextDetectionOutput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI state for the single MoodTunes screen across Camera, Voice, and Text tabs.
 */
data class MoodTunesUiState(
    val selectedTab: InputTab = InputTab.CAMERA,
    val selectedRegion: MusicRegion = MusicRegion.PAKISTANI,
    val currentMood: Mood = Mood.NEUTRAL,
    val isCalibrated: Boolean = false,
    val hasDetectedOnce: Boolean = false,
    val songs: List<Song> = emptyList(),
    val isLoading: Boolean = false,
    val statusText: String? = null,
    val errorMessage: String? = null,
    val errorSuggestsTextTab: Boolean = false,
    val activeScanMode: ScanMode? = null,
    val isDebugEnabled: Boolean = false,
    val debugSnapshot: DebugSnapshot? = null,
    val infoBanner: String? = null,
    // Voice tab state
    val isListening: Boolean = false,
    val recognizedText: String = "",
    // Text tab state
    val textInput: String = "",
)

/**
 * Connects CameraX/ML Kit, SpeechRecognizer voice input, and text input
 * to Python mood.py via Chaquopy. All mood rules and song lists live in Python.
 */
class MoodTuneViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val pythonEngine = PythonMoodEngine(application.applicationContext)

    private val _uiState = MutableStateFlow(
        MoodTunesUiState(
            selectedRegion = MusicRegion.fromKey(
                prefs.getString(KEY_SELECTED_REGION, MusicRegion.PAKISTANI.apiKey)
            )
        )
    )
    val uiState: StateFlow<MoodTunesUiState> = _uiState.asStateFlow()

    init {
        restoreSavedCalibration()
    }

    private fun restoreSavedCalibration() {
        val savedBaseline = prefs.getString(KEY_BASELINE_JSON, null) ?: return
        viewModelScope.launch {
            when (val result = pythonEngine.calibrate(savedBaseline)) {
                is PythonResult.Success -> _uiState.update { it.copy(isCalibrated = true) }
                is PythonResult.Error -> _uiState.update { it.copy(errorMessage = result.message) }
            }
        }
    }

    fun selectTab(tab: InputTab) {
        _uiState.update {
            it.copy(
                selectedTab = tab,
                errorMessage = null,
                errorSuggestsTextTab = false,
                infoBanner = null,
            )
        }
    }

    /** Saves the chosen music region and immediately refreshes songs for the current mood. */
    fun selectRegion(region: MusicRegion) {
        val currentState = _uiState.value
        prefs.edit().putString(KEY_SELECTED_REGION, region.apiKey).apply()
        if (currentState.selectedRegion == region) return

        _uiState.update {
            it.copy(
                selectedRegion = region,
                errorMessage = null,
                errorSuggestsTextTab = false,
            )
        }

        if (currentState.hasDetectedOnce || currentState.songs.isNotEmpty()) {
            val moodToRefresh = currentState.currentMood
            viewModelScope.launch {
                _uiState.update {
                    it.copy(
                        isLoading = true,
                        statusText = "Loading songs…",
                    )
                }
                when (val result = pythonEngine.getSongs(moodToRefresh, region)) {
                    is PythonResult.Success -> {
                        if (_uiState.value.selectedRegion == region) {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    statusText = null,
                                    currentMood = result.value.mood,
                                    songs = result.value.songs,
                                    debugSnapshot = it.debugSnapshot?.copy(region = result.value.region),
                                    errorMessage = null,
                                )
                            }
                        }
                    }

                    is PythonResult.Error -> {
                        if (_uiState.value.selectedRegion == region) {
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

    fun openScanner(mode: ScanMode) {
        _uiState.update {
            it.copy(
                activeScanMode = mode,
                errorMessage = null,
                errorSuggestsTextTab = false,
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

    fun updateTextInput(value: String) {
        _uiState.update { it.copy(textInput = value) }
    }

    fun submitTextMood() {
        val input = _uiState.value.textInput.trim()
        if (input.isEmpty()) {
            _uiState.update {
                it.copy(
                    errorMessage = "Please type a few words about how you feel.",
                    errorSuggestsTextTab = false,
                )
            }
            return
        }
        analyzeText(input, sourceLabel = "text")
    }

    fun setVoiceListening(listening: Boolean) {
        _uiState.update {
            it.copy(
                isListening = listening,
                errorMessage = if (listening) null else it.errorMessage,
                errorSuggestsTextTab = if (listening) false else it.errorSuggestsTextTab,
                infoBanner = if (listening) null else it.infoBanner,
            )
        }
    }

    fun onVoicePartialResult(text: String) {
        _uiState.update { it.copy(recognizedText = text) }
    }

    fun onVoiceFinalResult(text: String) {
        _uiState.update { it.copy(isListening = false, recognizedText = text) }
        analyzeText(text, sourceLabel = "voice")
    }

    fun onVoiceError(message: String) {
        _uiState.update {
            it.copy(
                isListening = false,
                isLoading = false,
                errorMessage = message,
                errorSuggestsTextTab = true,
            )
        }
    }

    /** Calls Python mood.detect_text(text, region) for both Voice and Text tabs. */
    private fun analyzeText(text: String, sourceLabel: String) {
        val region = _uiState.value.selectedRegion
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    statusText = "Analyzing your mood…",
                    errorMessage = null,
                    errorSuggestsTextTab = false,
                    infoBanner = null,
                )
            }
            when (val result = pythonEngine.detectText(text, sourceLabel, region)) {
                is PythonResult.Success -> when (val output = result.value) {
                    is TextDetectionOutput.Matched -> {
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

                    is TextDetectionOutput.NoMatch -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                statusText = null,
                                debugSnapshot = output.debug,
                                errorMessage = output.message,
                                errorSuggestsTextTab = sourceLabel == "voice",
                            )
                        }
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
                    errorSuggestsTextTab = false,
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
                    val region = _uiState.value.selectedRegion
                    when (val result = pythonEngine.detect(measurements, frameCount, region)) {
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

    /** Manual mood button backup — asks Python mood.get_songs(mood, region) directly. */
    fun selectMoodManually(mood: Mood) {
        val region = _uiState.value.selectedRegion
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    statusText = "Loading songs…",
                    errorMessage = null,
                    errorSuggestsTextTab = false,
                    infoBanner = null,
                )
            }
            when (val result = pythonEngine.getSongs(mood, region)) {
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
        _uiState.update {
            it.copy(
                activeScanMode = null,
                isListening = false,
                isLoading = false,
                errorMessage = message,
                errorSuggestsTextTab = false,
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, errorSuggestsTextTab = false) }
    }

    fun clearInfo() {
        _uiState.update { it.copy(infoBanner = null) }
    }

    companion object {
        private const val PREFS_NAME = "moodtunes_ondevice_prefs"
        private const val KEY_BASELINE_JSON = "neutral_baseline_json"
        private const val KEY_SELECTED_REGION = "selected_region"
    }
}
