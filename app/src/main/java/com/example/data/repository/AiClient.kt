package com.example.data.repository

import com.example.data.model.AiMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/**
 * The one place SP Launcher talks to the internet (v1.21.0): a small Gemini
 * client used only by the AI chat. Nothing else in the app makes a request, and
 * with AI switched off this code never runs.
 *
 * No SDK, no third-party library — a plain HTTPS POST, so the app stays free of
 * runtime dependencies. The key is the user's own, typed into Settings and kept
 * on the phone.
 */
object AiClient {

    /** Used when the user has not typed a model name of their own. */
    const val DEFAULT_MODEL = "gemini-2.5-flash"

    private const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/"

    sealed class AiResult {
        data class Ok(val text: String) : AiResult()
        data class Error(val message: String) : AiResult()
    }

    /** Trims a typed model name: "models/gemini-2.0-flash " -> "gemini-2.0-flash". */
    fun normaliseModel(raw: String?): String {
        val cleaned = (raw ?: "").trim().removePrefix("models/").trim()
        return cleaned.ifBlank { DEFAULT_MODEL }
    }

    /**
     * Sends the conversation so far and returns the model's reply text.
     * [history] must already contain the new user turn; the last 20 turns are sent.
     */
    suspend fun send(
        apiKey: String,
        model: String,
        systemPrompt: String,
        history: List<AiMessage>
    ): AiResult = withContext(Dispatchers.IO) {
        val key = apiKey.trim()
        if (key.isEmpty()) return@withContext AiResult.Error("Add your Gemini API key first.")
        val modelName = normaliseModel(model)

        val contents = JSONArray()
        history.takeLast(20).forEach { message ->
            contents.put(
                JSONObject().apply {
                    put("role", if (message.fromUser) "user" else "model")
                    put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", message.text))
                    )
                }
            )
        }

        val body = JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemPrompt))
                )
            )
            put("contents", contents)
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.7)
                    put("maxOutputTokens", 2500)
                }
            )
        }

        try {
            val (code, payload) = post("$ENDPOINT$modelName:generateContent", body.toString(), key)
            if (code !in 200..299) {
                return@withContext AiResult.Error(errorMessage(code, payload, modelName))
            }
            val text = readText(payload)
            if (text.isBlank()) {
                AiResult.Error("Gemini sent an empty reply. Try again.")
            } else {
                AiResult.Ok(text)
            }
        } catch (_: UnknownHostException) {
            AiResult.Error("No internet connection.")
        } catch (_: SocketTimeoutException) {
            AiResult.Error("Gemini took too long to answer. Try again.")
        } catch (e: Exception) {
            AiResult.Error("Could not reach Gemini: ${e.javaClass.simpleName}")
        }
    }

    // ------------------------------------------------------------- internals

    private fun post(url: String, body: String, key: String): Pair<Int, String> {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 30_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("x-goog-api-key", key)
        }
        try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return code to text
        } finally {
            connection.disconnect()
        }
    }

    /** Pulls the text out of a Gemini reply: candidates[0].content.parts[*].text. */
    private fun readText(payload: String): String {
        return try {
            val root = JSONObject(payload)
            val candidates = root.optJSONArray("candidates") ?: return ""
            if (candidates.length() == 0) return ""
            val parts = candidates.getJSONObject(0)
                .optJSONObject("content")
                ?.optJSONArray("parts")
                ?: return ""
            val builder = StringBuilder()
            for (i in 0 until parts.length()) {
                builder.append(parts.getJSONObject(i).optString("text", ""))
            }
            builder.toString().trim()
        } catch (_: Exception) {
            ""
        }
    }

    /** Turns an HTTP failure into one plain sentence the user can act on. */
    private fun errorMessage(code: Int, payload: String, modelName: String): String {
        val detail = try {
            JSONObject(payload).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        val base = when (code) {
            400 -> "Gemini rejected the request. Check the model name (\"$modelName\")."
            401, 403 -> "API key is wrong or blocked. Check it in AI settings."
            404 -> "Model \"$modelName\" was not found. Try gemini-2.5-flash."
            429 -> "Free limit reached. Wait a minute and try again."
            in 500..599 -> "Gemini is busy right now. Try again in a bit."
            else -> "Gemini error ($code)."
        }
        return if (detail.isBlank()) base else "$base\n$detail"
    }
}
