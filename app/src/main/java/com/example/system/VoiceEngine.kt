package com.example.system

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.AssistantLanguage
import com.example.data.VoiceOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceEngine"

class VoiceEngine(
    private val context: Context,
    private val onListeningStarted: () -> Unit,
    private val onPartialTranscript: (String) -> Unit,
    private val onFinalTranscript: (String) -> Unit,
    private val onSpeechError: (String) -> Unit,
    private val onTtsStateChanged: (Boolean) -> Unit
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var currentLanguage: AssistantLanguage = AssistantLanguage.ENGLISH
    private var currentPitch = 1.0f
    private var currentRate = 1.0f
    private var currentVoiceName: String = ""

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _micActive = MutableStateFlow(false)
    val micActive: StateFlow<Boolean> = _micActive.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    init {
        initTts()
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    refreshAvailableVoices()
                    applyVoiceConfig(currentLanguage, currentPitch, currentRate, currentVoiceName)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            mainHandler.post { onTtsStateChanged(true) }
                        }

                        override fun onDone(utteranceId: String?) {
                            mainHandler.post { onTtsStateChanged(false) }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            mainHandler.post { onTtsStateChanged(false) }
                        }
                    })
                } else {
                    Log.w(TAG, "TextToSpeech init failed with status $status")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "TextToSpeech exception", e)
        }
    }

    private fun refreshAvailableVoices() {
        val voices = try {
            tts?.voices
                ?.filter { voice ->
                    val lang = voice.locale?.language?.lowercase().orEmpty()
                    (lang == "en" || lang == "hi") && !voice.isNetworkConnectionRequired
                }
                ?.sortedBy { it.name }
                ?.take(8)
                ?.mapIndexed { idx, voice ->
                    val tag = voice.locale?.toLanguageTag().orEmpty()
                    val region = voice.locale?.country?.uppercase().orEmpty()
                    val langLabel = if (voice.locale?.language == "hi") "HI" else "EN"
                    VoiceOption(
                        name = voice.name,
                        displayLabel = "$langLabel${if (region.isNotBlank()) "-$region" else ""} #${idx + 1}",
                        localeTag = tag
                    )
                }.orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
        _availableVoices.value = voices
    }

    fun applyVoiceConfig(
        language: AssistantLanguage,
        pitch: Float,
        rate: Float,
        voiceName: String = currentVoiceName
    ) {
        currentLanguage = language
        currentPitch = pitch.coerceIn(0.6f, 1.5f)
        currentRate = rate.coerceIn(0.6f, 1.5f)
        currentVoiceName = voiceName
        if (!ttsReady) return

        val matchedVoice = if (voiceName.isNotBlank()) {
            try {
                tts?.voices?.firstOrNull { it.name == voiceName }
            } catch (_: Exception) {
                null
            }
        } else null

        if (matchedVoice != null) {
            tts?.voice = matchedVoice
        } else {
            val locale = Locale.forLanguageTag(language.localeTag)
            val result = tts?.setLanguage(locale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.US)
            }
        }
        tts?.setPitch(currentPitch)
        tts?.setSpeechRate(currentRate)
    }

    fun speak(text: String) {
        if (!ttsReady || text.isBlank()) return
        try {
            tts?.stop()
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        } catch (e: Exception) {
            Log.w(TAG, "TTS speak error", e)
        }
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
            onTtsStateChanged(false)
        } catch (_: Exception) {
        }
    }

    fun startListening(language: AssistantLanguage) {
        mainHandler.post {
            stopSpeaking() // Support voice interruption
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onSpeechError("Speech recognition service is unavailable on this device.")
                return@post
            }
            try {
                if (speechRecognizer == null) {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                        setRecognitionListener(listener)
                    }
                }
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.localeTag)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                _micActive.value = true
                onListeningStarted()
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                _micActive.value = false
                _amplitude.value = 0f
                Log.e(TAG, "Failed to start listening", e)
                onSpeechError(e.localizedMessage ?: "Unable to start microphone.")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            _micActive.value = false
            _amplitude.value = 0f
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
            }
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _micActive.value = true
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _amplitude.value = normalized
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            _micActive.value = false
            _amplitude.value = 0f
        }

        override fun onError(error: Int) {
            _micActive.value = false
            _amplitude.value = 0f
            val message = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Try speaking again."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Network issue during voice capture."
                else -> "Voice recognition unavailable ($error)."
            }
            onSpeechError(message)
        }

        override fun onResults(results: Bundle?) {
            _micActive.value = false
            _amplitude.value = 0f
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (text.isNotEmpty()) {
                onFinalTranscript(text)
            } else {
                onSpeechError("Could not understand speech.")
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isNotEmpty()) {
                onPartialTranscript(partial)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    fun release() {
        mainHandler.post {
            try {
                speechRecognizer?.destroy()
                speechRecognizer = null
                tts?.stop()
                tts?.shutdown()
                tts = null
            } catch (_: Exception) {
            }
        }
    }
}
