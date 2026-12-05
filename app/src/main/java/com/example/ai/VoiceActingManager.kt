package com.example.ai

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class ActiveVoiceLine(
    val speakerName: String,
    val text: String,
    val isSpeaking: Boolean
)

/**
 * Integrates Android TextToSpeech with character-specific pitch & cadence profiles
 * for NPC voice acting and cinematic cutscene narration.
 */
class VoiceActingManager(context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null
    private var isReady = false
    private val _activeVoiceLine = MutableStateFlow<ActiveVoiceLine?>(null)
    val activeVoiceLine: StateFlow<ActiveVoiceLine?> = _activeVoiceLine.asStateFlow()

    var voiceEnabled: Boolean = true

    init {
        try {
            tts = TextToSpeech(context.applicationContext, this)
        } catch (_: Exception) {
            isReady = false
        }
    }

    @Volatile private var isSpeakingNow = false
    private var lastAmbientMs = 0L

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    isSpeakingNow = true
                }
                override fun onDone(utteranceId: String?) {
                    isSpeakingNow = false
                    _activeVoiceLine.value = _activeVoiceLine.value?.copy(isSpeaking = false)
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    isSpeakingNow = false
                    _activeVoiceLine.value = _activeVoiceLine.value?.copy(isSpeaking = false)
                }
            })
            isReady = true
        }
    }

    fun speak(speakerName: String, line: String, profile: VoiceProfile) {
        _activeVoiceLine.value = ActiveVoiceLine(speakerName, line, isSpeaking = true)
        if (!voiceEnabled || !isReady) return
        try {
            tts?.setPitch(profile.pitch)
            tts?.setSpeechRate(profile.rate)
            tts?.speak(line, TextToSpeech.QUEUE_FLUSH, null, "rv_${System.currentTimeMillis()}")
        } catch (_: Exception) {
            // Gracefully stay on visual subtitles if TTS engine is unavailable
        }
    }

    fun speakAmbient(speakerName: String, line: String, profile: VoiceProfile) {
        val now = System.currentTimeMillis()
        if (!voiceEnabled || !isReady || isSpeakingNow || now - lastAmbientMs < 9500L) return
        lastAmbientMs = now
        try {
            tts?.setPitch(profile.pitch)
            tts?.setSpeechRate(profile.rate)
            tts?.speak(line, TextToSpeech.QUEUE_ADD, null, "amb_$now")
        } catch (_: Exception) {
            // Safe fallback
        }
    }

    fun stop() {
        isSpeakingNow = false
        _activeVoiceLine.value = null
        try {
            tts?.stop()
        } catch (_: Exception) {}
    }

    fun shutdown() {
        stop()
        try {
            tts?.shutdown()
        } catch (_: Exception) {}
    }
}
