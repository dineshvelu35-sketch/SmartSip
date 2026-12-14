package com.smartsip.dailygk.domain.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.smartsip.dailygk.data.model.Language
import com.smartsip.dailygk.data.model.ReadingSpeed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * Thin wrapper around Android's on-device [TextToSpeech] engine (spec section 9: "Audio / Text-
 * to-Speech support"). 100% on-device, no network calls, matching the app's fully-offline
 * guarantee. Tamil/Telugu/Hindi voice availability varies by device/OEM TTS engine — when a
 * language isn't installed, [SpeechState.languageUnsupported] is surfaced so the UI can offer to
 * open the system "Install voice data" settings instead of silently doing nothing.
 */
class TtsHelper(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null

    private val _state = MutableStateFlow(SpeechState())
    val state: StateFlow<SpeechState> = _state

    data class SpeechState(
        val isReady: Boolean = false,
        val isSpeaking: Boolean = false,
        val languageUnsupported: Boolean = false,
    )

    fun initialize(onReady: () -> Unit = {}) {
        if (tts != null) {
            onReady()
            return
        }
        tts = TextToSpeech(appContext) { status ->
            _state.value = _state.value.copy(isReady = status == TextToSpeech.SUCCESS)
            if (status == TextToSpeech.SUCCESS) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.value = _state.value.copy(isSpeaking = true)
                    }
                    override fun onDone(utteranceId: String?) {
                        _state.value = _state.value.copy(isSpeaking = false)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.value = _state.value.copy(isSpeaking = false)
                    }
                })
                onReady()
            }
        }
    }

    private fun localeFor(language: Language): Locale = when (language) {
        Language.ENGLISH -> Locale.US
        Language.TAMIL -> Locale.Builder().setLanguage("ta").setRegion("IN").build()
        Language.TELUGU -> Locale.Builder().setLanguage("te").setRegion("IN").build()
        Language.HINDI -> Locale.Builder().setLanguage("hi").setRegion("IN").build()
    }

    fun speak(text: String, language: Language, speed: ReadingSpeed) {
        val engine = tts ?: return
        val locale = localeFor(language)
        val result = engine.setLanguage(locale)
        val unsupported = result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED
        _state.value = _state.value.copy(languageUnsupported = unsupported)
        if (unsupported) return

        engine.setSpeechRate(speed.ttsRate)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "smartsip_utterance_${System.nanoTime()}")
    }

    fun stop() {
        tts?.stop()
        _state.value = _state.value.copy(isSpeaking = false)
    }

    fun shutdown() {
        tts?.shutdown()
        tts = null
    }
}
