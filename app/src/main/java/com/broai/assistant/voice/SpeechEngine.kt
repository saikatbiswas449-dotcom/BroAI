package com.broai.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class SpeechEngine(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null

    fun startListening(
        language: String = "bn-IN",
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
        onListening: (Boolean) -> Unit
    ) {

        release()

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onListening(false)
            onError("Speech Recognition পাওয়া যাচ্ছে না।")
            return
        }

        try {

            recognizer = SpeechRecognizer
                .createSpeechRecognizer(context)

            recognizer?.setRecognitionListener(
                object : RecognitionListener {

                    override fun onReadyForSpeech(
                        params: Bundle?
                    ) {
                        onListening(true)
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(
                        rmsdB: Float
                    ) {}

                    override fun onBufferReceived(
                        buffer: ByteArray?
                    ) {}

                    override fun onEndOfSpeech() {
                        onListening(false)
                    }

                    override fun onError(error: Int) {

                        onListening(false)

                        val message = when (error) {

                            SpeechRecognizer.ERROR_AUDIO ->
                                "Microphone সমস্যা হয়েছে।"

                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Internet connection পরীক্ষা করো।"

                            SpeechRecognizer.ERROR_NO_MATCH ->
                                "Boss, তোমার কথা বুঝতে পারিনি।"

                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                "Boss, কোনো কথা শুনতে পাইনি।"

                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                "Microphone Permission প্রয়োজন।"

                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                                "Microphone ব্যস্ত আছে।"

                            else ->
                                "Speech Error: $error"
                        }

                        onError(message)
                    }

                    override fun onResults(
                        results: Bundle?
                    ) {

                        onListening(false)

                        val text = results
                            ?.getStringArrayList(
                                SpeechRecognizer.RESULTS_RECOGNITION
                            )
                            ?.firstOrNull()
                            .orEmpty()

                        if (text.isNotBlank()) {
                            onResult(text)
                        } else {
                            onError(
                                "Boss, আবার বলো।"
                            )
                        }
                    }

                    override fun onPartialResults(
                        partialResults: Bundle?
                    ) {}

                    override fun onEvent(
                        eventType: Int,
                        params: Bundle?
                    ) {}
                }
            )

            val intent = Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            ).apply {

                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )

                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    language
                )

                putExtra(
                    RecognizerIntent.EXTRA_MAX_RESULTS,
                    1
                )

                putExtra(
                    RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                    false
                )
            }

            recognizer?.startListening(intent)

        } catch (e: SecurityException) {

            release()
            onListening(false)
            onError("Microphone Permission প্রয়োজন।")

        } catch (e: Exception) {

            release()
            onListening(false)
            onError("Voice Recognition চালু হয়নি।")
        }
    }

    fun stopListening() {
        recognizer?.stopListening()
    }

    fun release() {
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
    }
}
