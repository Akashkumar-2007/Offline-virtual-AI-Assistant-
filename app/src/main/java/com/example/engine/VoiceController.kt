package com.example.engine

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.Emotion
import com.example.data.Viseme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

data class VoiceUiState(
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val micRmsLevel: Float = 0f,
    val isSpeaking: Boolean = false,
    val speechViseme: Viseme = Viseme.CLOSED,
    val speechAmplitude: Float = 0f,
    val ttsReady: Boolean = false,
    val speechRecognizerAvailable: Boolean = true,
    val statusNote: String = ""
)

class VoiceController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onFinalTranscript: (String) -> Unit
) {
    private val _state = MutableStateFlow(VoiceUiState())
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private var tts: TextToSpeech? = null
    private var recognizer: SpeechRecognizer? = null
    private var lipSyncJob: Job? = null

    var voiceEnabled: Boolean = true
    var pitchScale: Float = 1.0f
    var rateScale: Float = 1.0f

    init {
        initTts()
        val available = SpeechRecognizer.isRecognitionAvailable(context)
        _state.value = _state.value.copy(speechRecognizerAvailable = available)
    }

    private fun initTts() {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                val ready = status == TextToSpeech.SUCCESS
                if (ready) {
                    tts?.language = Locale.US
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _state.value = _state.value.copy(isSpeaking = true)
                        }

                        override fun onDone(utteranceId: String?) {
                            stopLipSync()
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            stopLipSync()
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            stopLipSync()
                        }
                    })
                }
                _state.value = _state.value.copy(ttsReady = ready)
            }
        } catch (_: Throwable) {
            _state.value = _state.value.copy(ttsReady = false)
        }
    }

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.value = _state.value.copy(
                isListening = false,
                statusNote = "Offline speech recognizer unavailable on this device. Use text input."
            )
            return
        }
        stopSpeaking()
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _state.value = _state.value.copy(
                            isListening = true,
                            partialTranscript = "",
                            statusNote = "Listening offline…"
                        )
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {
                        val norm = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        _state.value = _state.value.copy(micRmsLevel = norm)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _state.value = _state.value.copy(isListening = false, micRmsLevel = 0f)
                    }

                    override fun onError(error: Int) {
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that—try speaking closer."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                            SpeechRecognizer.ERROR_AUDIO -> "Audio input error."
                            else -> "Voice input stopped (code $error). You can type too."
                        }
                        _state.value = _state.value.copy(
                            isListening = false,
                            micRmsLevel = 0f,
                            partialTranscript = "",
                            statusNote = msg
                        )
                    }

                    override fun onResults(results: Bundle?) {
                        val text = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                            .trim()
                        _state.value = _state.value.copy(
                            isListening = false,
                            micRmsLevel = 0f,
                            partialTranscript = "",
                            statusNote = ""
                        )
                        if (text.isNotEmpty()) {
                            onFinalTranscript(text)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        _state.value = _state.value.copy(partialTranscript = partial)
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toString())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            recognizer?.startListening(intent)
        } catch (_: Throwable) {
            _state.value = _state.value.copy(
                isListening = false,
                statusNote = "Could not start microphone listener."
            )
        }
    }

    fun stopListening() {
        try {
            recognizer?.stopListening()
        } catch (_: Throwable) {
        }
        _state.value = _state.value.copy(isListening = false, micRmsLevel = 0f)
    }

    fun speak(text: String, emotion: Emotion) {
        stopLipSync()
        val durationMs = (text.length * 52L / (emotion.ttsRate * rateScale).coerceAtLeast(0.6f))
            .toLong()
            .coerceIn(700L, 6500L)

        // Always drive lightweight vowel viseme lip-sync so subtitles feel alive even if TTS is muted/unavailable
        startLipSyncSequence(text, durationMs)

        if (!voiceEnabled || !_state.value.ttsReady) return

        try {
            val pitch = (emotion.ttsPitch * pitchScale).coerceIn(0.7f, 1.75f)
            val rate = (emotion.ttsRate * rateScale).coerceIn(0.7f, 1.45f)
            tts?.setPitch(pitch)
            tts?.setSpeechRate(rate)
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        } catch (_: Throwable) {
            // Subtitle lip-sync still runs gracefully
        }
    }

    private fun startLipSyncSequence(text: String, maxDurationMs: Long) {
        val sequence = buildVisemeSequence(text)
        if (sequence.isEmpty()) return
        val stepMs = (maxDurationMs / sequence.size).coerceIn(45L, 140L)

        lipSyncJob = scope.launch {
            _state.value = _state.value.copy(isSpeaking = true)
            var idx = 0
            while (isActive && idx < sequence.size) {
                val viseme = sequence[idx]
                _state.value = _state.value.copy(
                    isSpeaking = true,
                    speechViseme = viseme,
                    speechAmplitude = if (viseme == Viseme.CLOSED) 0.08f else viseme.openAmount
                )
                delay(stepMs)
                idx++
            }
            stopLipSync()
        }
    }

    private fun buildVisemeSequence(text: String): List<Viseme> {
        val list = ArrayList<Viseme>(text.length.coerceAtMost(80))
        val lower = text.lowercase(Locale.ROOT)
        for (ch in lower) {
            val v = when (ch) {
                'a' -> Viseme.A
                'e' -> Viseme.E
                'i', 'y' -> Viseme.I
                'o' -> Viseme.O
                'u' -> Viseme.U
                ' ', ',', '.', '!', '?', '-', ';' -> Viseme.CLOSED
                else -> continue
            }
            if (list.lastOrNull() != v || v == Viseme.CLOSED) {
                list.add(v)
            }
            if (list.size >= 64) break
        }
        return if (list.isEmpty()) listOf(Viseme.E, Viseme.A, Viseme.CLOSED) else list
    }

    private fun stopLipSync() {
        lipSyncJob?.cancel()
        lipSyncJob = null
        _state.value = _state.value.copy(
            isSpeaking = false,
            speechViseme = Viseme.CLOSED,
            speechAmplitude = 0f
        )
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Throwable) {
        }
        stopLipSync()
    }

    fun release() {
        stopSpeaking()
        try {
            recognizer?.destroy()
            recognizer = null
        } catch (_: Throwable) {
        }
        try {
            tts?.shutdown()
            tts = null
        } catch (_: Throwable) {
        }
    }
}
