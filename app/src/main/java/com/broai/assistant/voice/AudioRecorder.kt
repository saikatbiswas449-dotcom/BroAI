package com.broai.assistant.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder

class AudioRecorder {

    companion object {
        const val SAMPLE_RATE = 16000
    }

    @Volatile
    private var recording = false

    fun isRecording(): Boolean = recording

    @SuppressLint("MissingPermission")
    @Synchronized
    fun record(seconds: Int = 5): FloatArray {

        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        require(minBuffer > 0) {
            "Invalid microphone buffer"
        }

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuffer, 4096)
        )

        try {

            check(
                recorder.state ==
                    AudioRecord.STATE_INITIALIZED
            ) {
                "Microphone initialization failed"
            }

            val totalSamples =
                SAMPLE_RATE * seconds.coerceIn(1, 15)

            val output = FloatArray(totalSamples)
            val buffer = ShortArray(2048)

            var offset = 0

            recorder.startRecording()
            recording = true

            while (recording && offset < totalSamples) {

                val count = recorder.read(
                    buffer,
                    0,
                    minOf(
                        buffer.size,
                        totalSamples - offset
                    )
                )

                if (count < 0) {
                    error("Microphone read failed: $count")
                }

                for (i in 0 until count) {
                    output[offset++] =
                        buffer[i] / 32768.0f
                }
            }

            return output.copyOf(offset)

        } finally {

            recording = false

            try {
                recorder.stop()
            } catch (_: Exception) {
            }

            recorder.release()
        }
    }

    fun stop() {
        recording = false
    }
}
