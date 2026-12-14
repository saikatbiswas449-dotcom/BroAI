
package com.broai.assistant.voice

import android.content.Context
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.util.Base64
import android.widget.Toast
import com.broai.assistant.data.ApiKeyStore
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Call
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.json.JSONArray
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

class VoiceEngine(context: Context) {

    private val appContext = context.applicationContext
    private val keyStore = ApiKeyStore(appContext)

    private var ready = false
    private var released = false
    private var selectedVoice = "MAYA"

    private var player: MediaPlayer? = null
    private var audioFile: File? = null
    private var voiceJob: Job? = null

    @Volatile
    private var activeCall: Call? = null

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()

    private val tts = TextToSpeech(
        appContext
    ) { status ->
        ready = status == TextToSpeech.SUCCESS
    }

    fun setVoice(name: String) {
        selectedVoice = name
    }

    fun speak(text: String) {

        if (released || text.isBlank()) return

        stop()

        val cleanText = text
            .replace("*", "")
            .replace("#", "")
            .replace("`", "")
            .trim()

        if (cleanText.isBlank()) return

        val voiceName = if (
            selectedVoice == "MAYA"
        ) "Sulafat" else "Iapetus"

        if (!keyStore.hasApiKey()) {
            speakOffline(cleanText)
            return
        }

        voiceJob = scope.launch {

            try {

                val audio = withContext(
                    Dispatchers.IO
                ) {
                    generateVoice(
                        keyStore.getApiKey(),
                        cleanText,
                        voiceName
                    )
                }

                ensureActive()

                playAudio(audio, cleanText)

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                if (isActive && !released) {

                    Toast.makeText(
                        appContext,
                        "Neural Voice unavailable. Using Android Voice.",
                        Toast.LENGTH_SHORT
                    ).show()

                    speakOffline(cleanText)
                }
            }
        }
    }

    private fun generateVoice(
        apiKey: String,
        text: String,
        voiceName: String
    ): ByteArray {

        val voiceStyle = if (
            voiceName == "Sulafat"
        ) {
            """
            Speak in a sweet, soft, warm and
            caring feminine voice.

            Use a gentle smile in your voice.
            Sound natural, expressive and friendly.
            Speak with a relaxed conversational pace,
            soft intonation and clear pronunciation.

            Use natural pauses and subtle emotions.
            Avoid robotic speech, exaggerated emotion
            and unnecessary dramatic expressions.

            For Bengali, use natural Indian Bengali
            pronunciation with a gentle West Bengal
            conversational accent.

            For Hindi and English, speak naturally
            with clear pronunciation.

            Read only the supplied text.
            """.trimIndent()
        } else {
            """
            Speak in a warm, calm, friendly
            masculine voice.

            Sound confident, natural and helpful.
            Use clear pronunciation, gentle emotion
            and a relaxed conversational pace.

            Use natural Indian Bengali pronunciation
            for Bengali text and clear natural
            pronunciation for Hindi and English.

            Avoid robotic speech.
            Read only the supplied text.
            """.trimIndent()
        }

        val style = JSONObject()
            .put("type", "speech_metadata")
            .put("style", voiceStyle)

        val content = JSONObject()
            .put("type", "text")
            .put("text", text)
            .put(
                "annotations",
                JSONArray().put(style)
            )

        val input = JSONObject()
            .put("type", "user_input")
            .put(
                "content",
                JSONArray().put(content)
            )

        val speechConfig = JSONArray()
            .put(
                JSONObject()
                    .put("voice", voiceName)
            )

        val body = JSONObject()
            .put(
                "model",
                "gemini-3.8-flash-tts"
            )
            .put(
                "input",
                JSONArray().put(input)
            )
            .put(
                "response_format",
                JSONObject()
                    .put("type", "audio")
                    .put("mime_type", "audio/wav")
            )
            .put(
                "generation_config",
                JSONObject()
                    .put(
                        "speech_config",
                        speechConfig
                    )
            )

        val request = Request.Builder()
            .url(
                "https://generativelanguage.googleapis.com/v1beta/interactions"
            )
            .header(
                "x-goog-api-key",
                apiKey
            )
            .post(
                body.toString().toRequestBody(
                    "application/json".toMediaType()
                )
            )
            .build()

        val call = client.newCall(request)

        activeCall = call

        try {

            call.execute().use { response ->

                if (!response.isSuccessful) {
                    throw IllegalStateException(
                        "Voice API error: ${response.code}"
                    )
                }

                val result = JSONObject(
                    response.body?.string().orEmpty()
                )

                val steps = result.optJSONArray(
                    "steps"
                ) ?: throw IllegalStateException(
                    "No audio response"
                )

                for (i in steps.length() - 1 downTo 0) {

                    val step = steps.optJSONObject(i)
                        ?: continue

                    if (
                        step.optString("type") !=
                        "model_output"
                    ) continue

                    val parts = step.optJSONArray(
                        "content"
                    ) ?: continue

                    for (j in parts.length() - 1 downTo 0) {

                        val part = parts.optJSONObject(j)
                            ?: continue

                        if (
                            part.optString("type") ==
                            "audio"
                        ) {

                            val data = part.optString(
                                "data"
                            )

                            if (data.isNotBlank()) {

                                return Base64.decode(
                                    data,
                                    Base64.DEFAULT
                                )
                            }
                        }
                    }
                }

                throw IllegalStateException(
                    "Audio not found"
                )
            }

        } finally {

            if (activeCall === call) {
                activeCall = null
            }
        }
    }

    private fun playAudio(
        audio: ByteArray,
        fallbackText: String
    ) {

        if (released) return

        clearPlayer()

        val file = File.createTempFile(
            "bro_voice_",
            ".wav",
            appContext.cacheDir
        )

        audioFile = file

        try {

            file.writeBytes(audio)

            val media = MediaPlayer()

            player = media

            media.setDataSource(
                file.absolutePath
            )

            media.setOnPreparedListener {

                if (
                    player === media &&
                    !released
                ) {
                    media.start()
                }
            }

            media.setOnCompletionListener {

                if (player === media) {
                    clearPlayer()
                }
            }

            media.setOnErrorListener { _, _, _ ->

                if (player === media) {

                    clearPlayer()

                    if (!released) {
                        speakOffline(fallbackText)
                    }
                }

                true
            }

            media.prepareAsync()

        } catch (e: Exception) {

            clearPlayer()
            throw e
        }
    }

    private fun speakOffline(text: String) {

        if (!ready || released) return

        val locale = when {

            text.any {
                it in '\u0980'..'\u09FF'
            } -> Locale("bn", "IN")

            text.any {
                it in '\u0900'..'\u097F'
            } -> Locale("hi", "IN")

            else -> Locale("en", "IN")
        }

        val result = tts.setLanguage(locale)

        if (
            result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            return
        }

        if (selectedVoice == "MAYA") {

            tts.setPitch(1.10f)
            tts.setSpeechRate(0.88f)

        } else {

            tts.setPitch(0.92f)
            tts.setSpeechRate(0.90f)
        }

        tts.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "BRO_AI_VOICE"
        )
    }

    private fun clearPlayer() {

        val oldPlayer = player
        player = null

        try {
            oldPlayer?.release()
        } catch (_: Exception) {}

        audioFile?.delete()
        audioFile = null
    }

    fun stop() {

        voiceJob?.cancel()
        voiceJob = null

        activeCall?.cancel()
        activeCall = null

        clearPlayer()

        if (!released) {
            tts.stop()
        }
    }

    fun release() {

        if (released) return

        stop()

        released = true
        ready = false

        scope.cancel()
        tts.shutdown()
    }
}
