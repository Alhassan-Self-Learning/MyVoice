package com.myvoice.app.ai.gemini

import com.myvoice.app.ai.AiException
import com.myvoice.app.ai.AiProblem
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * The two calls the app needs from the Gemini API. Failures are thrown as [AiException].
 * Requests and answers hold the owner's words, so nothing here may be logged.
 */
class GeminiApi(
    private val baseUrl: String = "https://generativelanguage.googleapis.com",
    private val retryDelayMs: Long = 2_000,
) {
    /** Returns the text Gemini wrote in answer to [request], a `GenerateContentRequest`. */
    suspend fun generate(apiKey: String, request: JsonObject): String {
        val body = request.toString()
        var response = post(apiKey, MODEL, body)
        if (response.code == HttpURLConnection.HTTP_NOT_FOUND) {
            // Google retires models. The alias keeps an old install working until the next update.
            response = post(apiKey, LATEST_MODEL, body)
        } else if (response.code in BUSY) {
            delay(retryDelayMs)
            response = post(apiKey, MODEL, body)
        }
        return response.requireSuccess().answerText()
    }

    /** Returns normally when Google accepts [apiKey]. Sends no words. */
    suspend fun checkKey(apiKey: String) {
        val response = call("$baseUrl/v1beta/models/$MODEL", apiKey)
        // A retired model says nothing about the key.
        if (response.code != HttpURLConnection.HTTP_NOT_FOUND) response.requireSuccess()
    }

    private suspend fun post(apiKey: String, model: String, body: String) =
        call("$baseUrl/v1beta/models/$model:generateContent", apiKey, body)

    private suspend fun call(url: String, apiKey: String, body: String? = null): Response =
        withContext(Dispatchers.IO) {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                connection.setRequestProperty("x-goog-api-key", apiKey)
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    connection.outputStream.use { it.write(body.toByteArray()) }
                }
                val code = connection.responseCode
                val stream = if (code < 400) connection.inputStream else connection.errorStream
                Response(code, stream?.use { it.readBytes().decodeToString() }.orEmpty())
            } catch (_: IOException) {
                throw AiException(AiProblem.OFFLINE)
            } finally {
                connection.disconnect()
            }
        }

    private fun Response.requireSuccess(): Response {
        if (code in 200..299) return this
        throw AiException(
            when {
                // Google answers 400, not 401, for a key it does not know.
                code == 400 && "API_KEY_INVALID" in body -> AiProblem.KEY_REJECTED
                code == 401 || code == 403 -> AiProblem.KEY_REJECTED
                code == 429 -> AiProblem.LIMIT_REACHED
                else -> AiProblem.UNAVAILABLE
            },
        )
    }

    private fun Response.answerText(): String {
        val answer = try {
            json.decodeFromString<GenerateContentResponse>(body)
        } catch (_: SerializationException) {
            throw AiException(AiProblem.BAD_ANSWER)
        }
        if (answer.promptFeedback?.blockReason != null) throw AiException(AiProblem.BLOCKED)
        val candidate = answer.candidates.firstOrNull() ?: throw AiException(AiProblem.BAD_ANSWER)
        when (candidate.finishReason) {
            null, "STOP" -> Unit
            "SAFETY", "BLOCKLIST", "PROHIBITED_CONTENT", "SPII", "RECITATION" -> throw AiException(AiProblem.BLOCKED)
            // Anything else, such as MAX_TOKENS, means that the answer was cut short.
            else -> throw AiException(AiProblem.BAD_ANSWER)
        }
        return candidate.content?.parts.orEmpty().filterNot { it.thought }.joinToString("") { it.text.orEmpty() }
    }

    private class Response(val code: Int, val body: String)

    @Serializable
    private data class GenerateContentResponse(
        val candidates: List<Candidate> = emptyList(),
        val promptFeedback: PromptFeedback? = null,
    )

    @Serializable
    private data class Candidate(val content: Content? = null, val finishReason: String? = null)

    @Serializable
    private data class Content(val parts: List<Part> = emptyList())

    @Serializable
    private data class Part(val text: String? = null, val thought: Boolean = false)

    @Serializable
    private data class PromptFeedback(val blockReason: String? = null)

    companion object {
        /** Google's newest stable Flash model in December 2026. */
        const val MODEL = "gemini-3.8-flash"
        const val LATEST_MODEL = "gemini-flash-latest"

        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 60_000
        private val BUSY = listOf(500, 502, 503, 504)
        private val json = Json { ignoreUnknownKeys = true }
    }
}
