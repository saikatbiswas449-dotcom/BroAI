
package com.broai.assistant.voice

import android.app.*
import android.content.Intent
import android.os.*
import android.speech.SpeechRecognizer
import com.broai.assistant.MainActivity
import com.broai.assistant.control.PhoneControlEngine
import com.broai.assistant.accessibility.BroAccessibilityService
import java.util.Locale

class BackgroundVoiceService : Service() {

    private lateinit var speech: SpeechEngine
    private lateinit var voice: VoiceEngine
    private lateinit var phone: PhoneControlEngine

    private val handler = Handler(Looper.getMainLooper())

    private var running = false
    private var activated = false
    private var activationTime = 0L

    companion object {
        const val CHANNEL_ID = "bro_voice_service"
        const val NOTIFICATION_ID = 101
        const val ACTION_STOP = "com.broai.assistant.STOP_VOICE"
    }

    override fun onCreate() {
        super.onCreate()

        speech = SpeechEngine(this)
        voice = VoiceEngine(this)
        phone = PhoneControlEngine(this)

        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(
            NOTIFICATION_ID,
            createNotification()
        )

        if (!running) {
            running = true
            listenAgain(500)
        }

        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {

        val channel = NotificationChannel(
            CHANNEL_ID,
            "BRO AI Voice Assistant",
            NotificationManager.IMPORTANCE_LOW
        )

        getSystemService(
            NotificationManager::class.java
        ).createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(
                this,
                BackgroundVoiceService::class.java
            ).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("BRO AI is active")
            .setContentText("Microphone active - Say Hey Bro or Hey Maya")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    null,
                    "Stop",
                    stopIntent
                ).build()
            )
            .build()
    }

    private fun listenAgain(wait: Long) {

        handler.removeCallbacksAndMessages(null)

        if (!running) return

        handler.postDelayed({

            if (running) {
                startListening()
            }

        }, wait)
    }

    private fun startListening() {

        if (!running) return

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            stopSelf()
            return
        }

        val prefs = getSharedPreferences(
            "bro_voice_settings", 0
        )

        val language = prefs.getString(
            "language", "bn-IN"
        ) ?: "bn-IN"

        speech.startListening(
            language = language,

            onResult = { result ->
                handleCommand(result)
            },

            onError = {
                listenAgain(2500)
            },

            onListening = {}
        )
    }

    private fun handleCommand(raw: String) {

        if (!running) return

        val text = raw.lowercase(Locale.ROOT)
            .trim()
            .trimEnd('.', '।', '!')
            .trim()

        val wakeWords = listOf(
            "hey bro",
            "hey maya",
            "হেই ব্রো",
            "হে ব্রো",
            "হেই মায়া",
            "হে মায়া",
            "হেই মায়া",
            "हे ब्रो",
            "हे माया"
        )

        val wake = wakeWords.firstOrNull {
            text == it || text.startsWith("$it ")
        }

        if (wake != null) {

            activated = true
            activationTime = SystemClock.elapsedRealtime()

            val command = text.removePrefix(wake).trim()

            if (command.isNotBlank()) {
                activated = false
                executeCommand(command)
            } else {
                speak("বলো Boss।")
                listenAgain(3000)
            }

            return
        }

        if (
            activated &&
            SystemClock.elapsedRealtime() -
                activationTime < 15000
        ) {

            activated = false
            executeCommand(text)

        } else {

            activated = false
            listenAgain(1000)
        }
    }

    private fun executeCommand(text: String) {

        val prefs = getSharedPreferences(
            "bro_voice_settings", 0
        )

        if (!prefs.getBoolean("phone_control", false)) {
            speak("Boss, Phone Control চালু করো।")
            listenAgain(4000)
            return
        }

        val service =
            BroAccessibilityService.getInstance()

        val result = try {

            when (text) {

                "হোমে যাও",
                "হোম স্ক্রিনে যাও",
                "go home" -> actionResult(
                    service?.goHome()
                )

                "পিছনে যাও",
                "ব্যাক করো",
                "go back" -> actionResult(
                    service?.goBack()
                )

                "নিচে স্ক্রল করো",
                "scroll down" -> actionResult(
                    service?.scrollDown()
                )

                "উপরে স্ক্রল করো",
                "scroll up" -> actionResult(
                    service?.scrollUp()
                )

                "নোটিফিকেশন দেখাও",
                "open notifications" -> actionResult(
                    service?.openNotifications()
                )

                "রিসেন্ট অ্যাপ খোলো",
                "open recent apps" -> actionResult(
                    service?.openRecentApps()
                )

                "ইউটিউব খোলো",
                "open youtube",
                "হোয়াটসঅ্যাপ খোলো",
                "open whatsapp",
                "ক্রোম খোলো",
                "open chrome",
                "ভলিউম বাড়াও",
                "volume up",
                "ভলিউম কমাও",
                "volume down",
                "ব্যাটারি কত",
                "battery status",
                "সেটিংস খোলো",
                "open settings" -> {
                    phone.execute(text)
                        ?: "Boss, কাজটি বুঝতে পারিনি।"
                }

                else ->
                    "Boss, এই Command এখনও যুক্ত করা হয়নি।"
            }

        } catch (e: Exception) {

            "Boss, কাজটি করতে পারলাম না।"
        }

        speak(result)
        listenAgain(5000)
    }

    private fun actionResult(success: Boolean?): String {

        return when (success) {
            true -> "ঠিক আছে Boss।"
            false -> "Boss, কাজটি করতে পারলাম না।"
            null -> "Boss, Accessibility চালু করো।"
        }
    }

    private fun speak(text: String) {

        val prefs = getSharedPreferences(
            "bro_voice_settings", 0
        )

        if (!prefs.getBoolean("enabled", true)) return

        voice.setVoice(
            prefs.getString("voice", "MAYA") ?: "MAYA"
        )

        voice.speak(text)
    }

    override fun onDestroy() {

        running = false
        activated = false

        handler.removeCallbacksAndMessages(null)

        speech.release()
        voice.release()

        stopForeground(STOP_FOREGROUND_REMOVE)

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}

// END OF BACKGROUND VOICE SERVICE
