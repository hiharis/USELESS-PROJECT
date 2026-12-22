package com.example.data

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Result events emitted by [VoiceRecognizerController].
 */
sealed interface VoiceEvent {
    data object Ready : VoiceEvent
    data class PartialText(val text: String) : VoiceEvent
    data class FinalText(val text: String) : VoiceEvent
    data class Error(val message: String) : VoiceEvent
}

/**
 * Wraps Android SpeechRecognizer, preferring on-device English recognition when available.
 */
class VoiceRecognizerController(
    private val context: Context,
    private val onEvent: (VoiceEvent) -> Unit,
) {
    private var recognizer: SpeechRecognizer? = null

    val isOnDevicePreferred: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    fun isAvailable(): Boolean = isOnDevicePreferred || SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening() {
        stopAndRelease()

        val created = try {
            if (isOnDevicePreferred && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else if (SpeechRecognizer.isRecognitionAvailable(context)) {
                SpeechRecognizer.createSpeechRecognizer(context)
            } else {
                onEvent(
                    VoiceEvent.Error(
                        "Speech recognition is not available on this phone. Switch to the Text tab instead."
                    )
                )
                return
            }
        } catch (e: Exception) {
            onEvent(
                VoiceEvent.Error(
                    "Could not start speech recognition (${e.localizedMessage ?: "unavailable"}). Switch to the Text tab instead."
                )
            )
            return
        }

        created.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                onEvent(VoiceEvent.Ready)
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                val message = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        "No speech detected. Try speaking again or switch to the Text tab."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Microphone permission denied. Allow mic access or switch to the Text tab."
                    SpeechRecognizer.ERROR_AUDIO ->
                        "Audio recording error. Try again or switch to the Text tab."
                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Speech service needed network access. Try again or switch to the Text tab."
                    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                    SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                        "English on-device speech pack is unavailable. Try the Text tab instead."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                        "Speech recognizer is busy. Wait a second and try again, or use the Text tab."
                    SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT ->
                        "Speech recognition is unavailable here. Switch to the Text tab instead."
                    else ->
                        "Voice recognition error ($error). Try again or switch to the Text tab."
                }
                onEvent(VoiceEvent.Error(message))
            }

            override fun onResults(results: Bundle?) {
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (spoken.isEmpty()) {
                    onEvent(
                        VoiceEvent.Error(
                            "No speech detected. Try speaking again or switch to the Text tab."
                        )
                    )
                } else {
                    onEvent(VoiceEvent.FinalText(spoken))
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                    .orEmpty()
                if (partial.isNotEmpty()) {
                    onEvent(VoiceEvent.PartialText(partial))
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        recognizer = created

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }

        try {
            created.startListening(intent)
        } catch (e: Exception) {
            onEvent(
                VoiceEvent.Error(
                    "Speech recognition failed to start (${e.localizedMessage ?: "error"}). Switch to the Text tab instead."
                )
            )
            stopAndRelease()
        }
    }

    fun stopListening() {
        runCatching { recognizer?.stopListening() }
    }

    fun stopAndRelease() {
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
    }
}
