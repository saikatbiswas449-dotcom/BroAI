
package com.broai.assistant.control

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.BatteryManager
import android.provider.Settings
import java.util.Locale

class PhoneControlEngine(context: Context) {

    private val appContext = context.applicationContext

    private val audioManager =
        appContext.getSystemService(
            Context.AUDIO_SERVICE
        ) as AudioManager

    fun execute(command: String): String? {

        val text = command
            .lowercase(Locale.ROOT)
            .trim()

        val openCommand = hasAny(
            text,
            "খোলো", "খুলে দাও",
            "চালু করো", "ওপেন করো",
            "open", "launch",
            "खोलो", "खोल दो"
        )

        return when {

            openCommand && hasAny(
                text, "youtube", "ইউটিউব", "यूट्यूब"
            ) -> openApp(
                "com.google.android.youtube",
                "YouTube"
            )

            openCommand && hasAny(
                text, "whatsapp", "হোয়াটসঅ্যাপ",
                "হোয়াটসঅ্যাপ", "হোয়াটসঅ্যাপ",
                "व्हाट्सएप"
            ) -> openApp(
                "com.whatsapp",
                "WhatsApp"
            )

            openCommand && hasAny(
                text, "chrome", "ক্রোম", "क्रोम"
            ) -> openApp(
                "com.android.chrome",
                "Chrome"
            )

            hasAny(
                text,
                "আওয়াজ বাড়াও",
                "আওয়াজ বাড়াও",
                "ভলিউম বাড়াও",
                "ভলিউম বাড়াও",
                "সাউন্ড বাড়াও",
                "volume up",
                "increase volume",
                "आवाज बढ़ाओ",
                "वॉल्यूम बढ़ाओ"
            ) -> changeVolume(true)

            hasAny(
                text,
                "আওয়াজ কমাও",
                "আওয়াজ কমাও",
                "ভলিউম কমাও",
                "সাউন্ড কমাও",
                "volume down",
                "decrease volume",
                "आवाज कम करो",
                "वॉल्यूम कम करो"
            ) -> changeVolume(false)

            hasAny(
                text,
                "ব্যাটারি কত",
                "চার্জ কত",
                "battery status",
                "battery percentage",
                "बैटरी कितनी",
                "चार्ज कितना"
            ) -> batteryStatus()

            openCommand && hasAny(
                text,
                "settings",
                "সেটিংস",
                "सेटिंग"
            ) -> openSettings()

            else -> null
        }
    }

    private fun hasAny(
        text: String,
        vararg words: String
    ): Boolean {

        return words.any {
            text.contains(it)
        }
    }

    private fun openApp(
        packageName: String,
        appName: String
    ): String {

        return try {

            val intent = appContext
                .packageManager
                .getLaunchIntentForPackage(
                    packageName
                )

            if (intent == null) {

                "Boss, $appName ফোনে খুঁজে পাচ্ছি না।"

            } else {

                intent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK
                )

                appContext.startActivity(intent)

                "অবশ্যই Boss, $appName খুলে দিলাম।"
            }

        } catch (e: Exception) {

            "দুঃখিত Boss, $appName খুলতে পারলাম না।"
        }
    }

    private fun changeVolume(
        increase: Boolean
    ): String {

        return try {

            val direction = if (increase) {
                AudioManager.ADJUST_RAISE
            } else {
                AudioManager.ADJUST_LOWER
            }

            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                direction,
                AudioManager.FLAG_SHOW_UI
            )

            if (increase) {
                "ঠিক আছে Boss, মিডিয়ার আওয়াজ বাড়িয়ে দিলাম।"
            } else {
                "ঠিক আছে Boss, মিডিয়ার আওয়াজ কমিয়ে দিলাম।"
            }

        } catch (e: Exception) {

            "Boss, আওয়াজ পরিবর্তন করতে পারলাম না।"
        }
    }

    private fun batteryStatus(): String {

        return try {

            val batteryManager =
                appContext.getSystemService(
                    Context.BATTERY_SERVICE
                ) as BatteryManager

            val battery = batteryManager
                .getIntProperty(
                    BatteryManager.BATTERY_PROPERTY_CAPACITY
                )

            if (battery in 0..100) {

                "Boss, তোমার ফোনে এখন $battery শতাংশ চার্জ আছে।"

            } else {

                "Boss, ব্যাটারির তথ্য পাওয়া যাচ্ছে না।"
            }

        } catch (e: Exception) {

            "Boss, ব্যাটারির তথ্য পড়তে পারলাম না।"
        }
    }

    private fun openSettings(): String {

        return try {

            val intent = Intent(
                Settings.ACTION_SETTINGS
            )

            intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
            )

            appContext.startActivity(intent)

            "ঠিক আছে Boss, ফোনের সেটিংস খুলে দিলাম।"

        } catch (e: Exception) {

            "Boss, সেটিংস খুলতে পারলাম না।"
        }
    }
}
