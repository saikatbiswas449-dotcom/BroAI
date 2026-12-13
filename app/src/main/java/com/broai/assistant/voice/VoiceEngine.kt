package com.broai.assistant.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class VoiceEngine(context: Context) {

    private var ready = false
    private var selectedVoice = "MAYA"

    private val tts = TextToSpeech(
        context.applicationContext
    ) { status ->
        ready = status == TextToSpeech.SUCCESS
    }

    fun setVoice(name: String) {
        selectedVoice = name
    }

    fun speak(text: String) {

        if (!ready || text.isBlank()) return

        val cleanText = text
            .replace("*", "")
            .replace("#", "")
            .replace("`", "")

        val locale = when {
            cleanText.any {
                it in '\u0980'..'\u09FF'
            } -> Locale("bn", "IN")

            cleanText.any {
                it in '\u0900'..'\u097F'
            } -> Locale("hi", "IN")

            else -> Locale.US
        }

        val result = tts.setLanguage(locale)

        if (
            result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            return
        }

        if (selectedVoice == "MAYA") {
            tts.setPitch(1.08f)
            tts.setSpeechRate(0.92f)
        } else {
            tts.setPitch(0.88f)
            tts.setSpeechRate(0.95f)
        }

        tts.speak(
            cleanText,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "BRO_AI_VOICE"
        )
    }

    fun stop() {
        tts.stop()
    }

    fun release() {
        ready = false
        tts.stop()
        tts.shutdown()
    }
}
