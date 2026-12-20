package com.example.core

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class TtsSpeakerManager(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var isInitialized = false

    private val _activeKey = MutableStateFlow<String?>(null)
    val activeKey: StateFlow<String?> = _activeKey.asStateFlow()

    override fun onInit(status: Int) {
        isInitialized = status == TextToSpeech.SUCCESS
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                _activeKey.value = null
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _activeKey.value = null
            }
            override fun onError(utteranceId: String?, errorCode: Int) {
                _activeKey.value = null
            }
        })
    }

    /**
     * Toggles speech for the given key. Returns false if the device TTS engine
     * is unavailable or lacks a voice pack for the requested language.
     */
    fun toggleSpeak(key: String, text: String, language: AppLanguage): Boolean {
        val engine = tts ?: return false
        if (_activeKey.value == key) {
            stop()
            return true
        }
        if (!isInitialized || text.isBlank()) return false

        val locale = Locale.forLanguageTag(language.ttsLocaleTag)
        val availability = engine.isLanguageAvailable(locale)
        val usedLocale = if (
            availability == TextToSpeech.LANG_MISSING_DATA ||
            availability == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            if (language != AppLanguage.ENGLISH) {
                return false
            }
            Locale.ENGLISH
        } else {
            locale
        }

        engine.language = usedLocale
        engine.setSpeechRate(0.92f) // Calm, clear pace for accessibility
        _activeKey.value = key
        val utteranceId = "${key}_${UUID.randomUUID()}"
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result == TextToSpeech.ERROR) {
            _activeKey.value = null
            return false
        }
        return true
    }

    fun stop() {
        tts?.stop()
        _activeKey.value = null
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        _activeKey.value = null
    }
}
