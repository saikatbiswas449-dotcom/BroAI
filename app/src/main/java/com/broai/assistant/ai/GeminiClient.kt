package com.broai.assistant.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun ask(
        apiKey: String,
        message: String
    ): String = withContext(Dispatchers.IO) {

        if (apiKey.isBlank()) {
            return@withContext "Settings থেকে API Key যোগ করো।"
        }

        try {
            val prompt = """
                You are Bro AI, a helpful personal assistant.
                Address the user as Boss.
                Reply in the user's language.
                Support Bengali, Hindi and English.

                User: $message
            """.trimIndent()

            val body = JSONObject().put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(
                            JSONObject().put("text", prompt)
                        )
                    )
                )
            )

            val request = Request.Builder()
                .url(
                    "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
                )
                .addHeader("x-goog-api-key", apiKey)
                .post(
                    body.toString().toRequestBody(
                        "application/json".toMediaType()
                    )
                )
                .build()

            client.newCall(request).execute().use { response ->

                if (!response.isSuccessful) {
                    return@withContext when (response.code) {
                        400 -> "API request সঠিক নয়।"
                        401, 403 -> "API Key পরীক্ষা করো।"
                        404 -> "Gemini model পাওয়া যায়নি।"
                        429 -> "API limit শেষ। পরে চেষ্টা করো।"
                        else -> "Gemini Error: ${response.code}"
                    }
                }

                val json = JSONObject(
                    response.body?.string() ?: "{}"
                )

                val parts = json.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")

                val answer = StringBuilder()

                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        answer.append(
                            parts.optJSONObject(i)
                                ?.optString("text") ?: ""
                        )
                    }
                }

                answer.toString().ifBlank {
                    "Boss, কোনো উত্তর পাওয়া যায়নি।"
                }
            }

        } catch (e: Exception) {
            "Boss, Gemini সংযোগে সমস্যা হয়েছে।"
        }
    }
}
