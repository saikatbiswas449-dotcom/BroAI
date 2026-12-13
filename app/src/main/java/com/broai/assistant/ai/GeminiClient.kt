package com.broai.assistant.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiClient {

    private val baseUrl =
        "https://generativelanguage.googleapis.com/v1beta"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun findModels(apiKey: String): List<String> {

        val models = mutableListOf<String>()
        var pageToken = ""

        do {
            val url = okhttp3.HttpUrl.Builder()
                .scheme("https")
                .host("generativelanguage.googleapis.com")
                .addPathSegments("v1beta/models")
                .addQueryParameter("pageSize", "100")
                .apply {
                    if (pageToken.isNotBlank()) {
                        addQueryParameter("pageToken", pageToken)
                    }
                }
                .build()

            val request = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", apiKey)
                .get()
                .build()

            client.newCall(request).execute().use { response ->

                if (!response.isSuccessful) {
                    throw IllegalStateException(
                        "Model list Error: ${response.code}"
                    )
                }

                val json = JSONObject(
                    response.body?.string() ?: "{}"
                )

                val list = json.optJSONArray("models")
                    ?: JSONArray()

                for (i in 0 until list.length()) {

                    val model = list.getJSONObject(i)

                    val name = model.optString("name")

                    val methods = model.optJSONArray(
                        "supportedGenerationMethods"
                    ) ?: JSONArray()

                    var supported = false

                    for (j in 0 until methods.length()) {
                        if (methods.optString(j) ==
                            "generateContent") {
                            supported = true
                        }
                    }

                    if (
                        supported &&
                        name.startsWith("models/gemini-") &&
                        !name.contains("image") &&
                        !name.contains("audio") &&
                        !name.contains("tts") &&
                        !name.contains("embedding") &&
                        !name.contains("live") &&
                        !name.contains("robotics")
                    ) {
                        models.add(name)
                    }
                }

                pageToken = json.optString(
                    "nextPageToken", ""
                )
            }

        } while (pageToken.isNotBlank())

        return models.distinct().sortedBy {
            when {
                it.contains("flash") &&
                !it.contains("preview") &&
                !it.contains("experimental") -> 0

                it.contains("flash") -> 1

                !it.contains("preview") -> 2

                else -> 3
            }
        }
    }

    suspend fun ask(
        apiKey: String,
        message: String
    ): String = withContext(Dispatchers.IO) {

        if (apiKey.isBlank()) {
            return@withContext "Boss, API Key যোগ করো।"
        }

        try {

            val models = findModels(apiKey)

            if (models.isEmpty()) {
                return@withContext "Boss, কোনো উপযুক্ত Gemini model পাওয়া যায়নি।"
            }

            val prompt = """
                You are Bro AI.
                You are a helpful personal assistant.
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

            var lastError = ""

            for (model in models.take(5)) {

                val request = Request.Builder()
                    .url("$baseUrl/$model:generateContent")
                    .addHeader("x-goog-api-key", apiKey)
                    .post(
                        body.toString().toRequestBody(
                            "application/json".toMediaType()
                        )
                    )
                    .build()

                client.newCall(request).execute().use { response ->

                    if (response.isSuccessful) {

                        val json = JSONObject(
                            response.body?.string() ?: "{}"
                        )

                        val parts = json
                            .optJSONArray("candidates")
                            ?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts")

                        val answer = StringBuilder()

                        if (parts != null) {
                            for (i in 0 until parts.length()) {
                                val part = parts.optJSONObject(i)

                                if (part?.optBoolean("thought") != true) {
                                    answer.append(
                                        part?.optString("text") ?: ""
                                    )
                                }
                            }
                        }

                        return@withContext answer.toString()
                            .ifBlank {
                                "Boss, কোনো উত্তর পাওয়া যায়নি।"
                            }
                    }

                    lastError = "Gemini Error: ${response.code}"

                    if (response.code == 401 ||
                        response.code == 403) {
                        return@withContext "Boss, API Key বা permission পরীক্ষা করো।"
                    }

                    if (response.code == 429) {
                        return@withContext "Boss, API limit হয়েছে। পরে চেষ্টা করো।"
                    }
                }
            }

            "Boss, $lastError"

        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            "Boss, ${e.message}"
        } catch (e: Exception) {
            "Boss, Gemini সংযোগে সমস্যা হয়েছে।"
        }
    }
}
