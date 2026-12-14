package com.broai.assistant.voice

import android.content.Context
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig

class MultilingualSpeechEngine(
    context: Context
) {

    private val appContext = context.applicationContext

    private var recognizer: OfflineRecognizer? = null

    @Synchronized
    fun initialize() {

        if (recognizer != null) return

        val whisper = OfflineWhisperModelConfig(
            encoder = "whisper/tiny-encoder.int8.onnx",
            decoder = "whisper/tiny-decoder.int8.onnx",
            language = "",
            task = "transcribe"
        )

        val model = OfflineModelConfig(
            whisper = whisper,
            tokens = "whisper/tiny-tokens.txt",
            numThreads = 2,
            debug = false,
            provider = "cpu",
            modelType = "whisper"
        )

        val config = OfflineRecognizerConfig(
            modelConfig = model
        )

        recognizer = OfflineRecognizer(
            assetManager = appContext.assets,
            config = config
        )
    }

    @Synchronized
    fun recognize(samples: FloatArray): String {

        if (samples.isEmpty()) return ""

        initialize()

        val engine = recognizer ?: return ""

        val stream = engine.createStream()

        try {

            stream.acceptWaveform(
                samples = samples,
                sampleRate = 16000
            )

            engine.decode(stream)

            return engine.getResult(stream).text.trim()

        } finally {

            stream.release()
        }
    }

    @Synchronized
    fun release() {

        recognizer?.release()
        recognizer = null
    }
}
