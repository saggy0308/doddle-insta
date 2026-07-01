package com.doodle.feature.ai

import com.doodle.core.common.DoodleError
import com.doodle.core.common.DoodleResult
import com.doodle.core.common.Log
import com.doodle.core.model.AiProviderType
import com.doodle.core.model.DoodlePlan
import com.doodle.core.model.GenerationRequest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/** API key + model id for a single Anthropic call, resolved from settings. */
data class AnthropicCredentials(val apiKey: String, val modelId: String)

/**
 * Reference cloud provider: Anthropic Claude via the Messages API, using
 * structured outputs to force a valid [DoodlePlan] response and adaptive
 * thinking for quality. A thin OkHttp client is used instead of the official
 * Java SDK to keep the APK small — this class is the only place that speaks HTTP.
 */
class AnthropicProvider(
    private val client: OkHttpClient,
    private val credentialsProvider: suspend () -> AnthropicCredentials?,
    private val json: Json = DoodleJson,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val maxAttempts: Int = 3,
) : AiDoodleProvider {

    override val type: AiProviderType = AiProviderType.ANTHROPIC

    override suspend fun generate(request: GenerationRequest): DoodleResult<DoodlePlan> {
        val creds = credentialsProvider()
        if (creds == null || creds.apiKey.isBlank()) {
            return DoodleResult.failure(DoodleError.Auth())
        }

        val bodyJson = buildRequestBody(creds.modelId, request)
        val httpRequest = Request.Builder()
            .url(ENDPOINT)
            .addHeader("x-api-key", creds.apiKey)
            .addHeader("anthropic-version", ANTHROPIC_VERSION)
            .addHeader("content-type", "application/json")
            .post(bodyJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        var lastError: DoodleError = DoodleError.Unknown("No attempt was made.")
        var attempt = 1
        while (attempt <= maxAttempts) {
            when (val outcome = executeOnce(httpRequest)) {
                is Outcome.Done -> return outcome.result
                is Outcome.Retry -> {
                    lastError = outcome.error
                    if (attempt == maxAttempts) break
                    val backoff = outcome.retryAfterMs ?: (BASE_BACKOFF_MS * (1L shl (attempt - 1)))
                    Log.w(TAG, "Attempt $attempt failed (${outcome.error.message}); retrying in ${backoff}ms")
                    delay(backoff)
                }
            }
            attempt++
        }
        return DoodleResult.failure(lastError)
    }

    private sealed interface Outcome {
        data class Done(val result: DoodleResult<DoodlePlan>) : Outcome
        data class Retry(val error: DoodleError, val retryAfterMs: Long? = null) : Outcome
    }

    private suspend fun executeOnce(httpRequest: Request): Outcome = withContext(ioDispatcher) {
        try {
            client.newCall(httpRequest).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                when {
                    response.isSuccessful -> Outcome.Done(parseSuccess(bodyString))
                    response.code == 401 || response.code == 403 ->
                        Outcome.Done(DoodleResult.failure(DoodleError.Auth(errorMessage(bodyString) ?: "Authentication failed.")))
                    response.code == 429 -> {
                        val retryAfter = response.header("retry-after")?.toLongOrNull()
                        Outcome.Retry(DoodleError.RateLimited(retryAfter), retryAfter?.times(1000))
                    }
                    response.code in 500..599 ->
                        Outcome.Retry(DoodleError.Network("Server error ${response.code}."))
                    else ->
                        Outcome.Done(
                            DoodleResult.failure(
                                DoodleError.InvalidResponse(errorMessage(bodyString) ?: "HTTP ${response.code}."),
                            ),
                        )
                }
            }
        } catch (e: IOException) {
            Outcome.Retry(DoodleError.Network("Network error: ${e.message}", e))
        } catch (e: Exception) {
            Outcome.Done(DoodleResult.failure(DoodleError.Unknown("Unexpected error: ${e.message}", e)))
        }
    }

    private fun parseSuccess(bodyString: String): DoodleResult<DoodlePlan> {
        val parsed = try {
            json.decodeFromString<AnthropicResponse>(bodyString)
        } catch (e: Exception) {
            return DoodleResult.failure(DoodleError.InvalidResponse("Could not parse API response.", e))
        }

        if (parsed.stopReason == "refusal") {
            val why = parsed.stopDetails?.category ?: "safety"
            return DoodleResult.failure(DoodleError.Refused("The model declined this request ($why)."))
        }

        val text = parsed.content.firstOrNull { it.type == "text" && !it.text.isNullOrBlank() }?.text
            ?: return DoodleResult.failure(DoodleError.InvalidResponse("The response contained no drawing data."))

        val plan = try {
            json.decodeFromString<DoodlePlan>(text)
        } catch (e: Exception) {
            return DoodleResult.failure(DoodleError.InvalidResponse("The drawing data was malformed.", e))
        }

        return if (plan.isDrawable) {
            DoodleResult.success(plan)
        } else {
            DoodleResult.failure(DoodleError.InvalidResponse("The model returned an empty doodle."))
        }
    }

    private fun errorMessage(bodyString: String): String? =
        runCatching { json.decodeFromString<ErrorEnvelope>(bodyString).error?.message }.getOrNull()

    private fun buildRequestBody(modelId: String, request: GenerationRequest): String {
        val schemaElement = json.parseToJsonElement(DoodleSchema.SCHEMA_JSON)
        val obj = buildJsonObject {
            put("model", modelId)
            put("max_tokens", MAX_TOKENS)
            putJsonObject("thinking") { put("type", "adaptive") }
            putJsonArray("system") {
                addJsonObject {
                    put("type", "text")
                    put("text", DoodleSchema.SYSTEM_PROMPT)
                    putJsonObject("cache_control") { put("type", "ephemeral") }
                }
            }
            putJsonObject("output_config") {
                putJsonObject("format") {
                    put("type", "json_schema")
                    put("schema", schemaElement)
                }
            }
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "user")
                    putJsonArray("content") {
                        addJsonObject {
                            put("type", "text")
                            put("text", DoodleSchema.userText(request))
                        }
                        if (request.hasReferenceImage) {
                            addJsonObject {
                                put("type", "image")
                                putJsonObject("source") {
                                    put("type", "base64")
                                    put("media_type", request.referenceImageMediaType ?: "image/png")
                                    put("data", request.referenceImageBase64!!)
                                }
                            }
                        }
                    }
                }
            }
        }
        return obj.toString()
    }

    // --- Response DTOs ---

    @Serializable
    private data class AnthropicResponse(
        val content: List<Block> = emptyList(),
        @SerialName("stop_reason") val stopReason: String? = null,
        @SerialName("stop_details") val stopDetails: StopDetails? = null,
    )

    @Serializable
    private data class Block(val type: String = "", val text: String? = null)

    @Serializable
    private data class StopDetails(val category: String? = null, val explanation: String? = null)

    @Serializable
    private data class ErrorEnvelope(val error: ErrorBody? = null)

    @Serializable
    private data class ErrorBody(val type: String? = null, val message: String? = null)

    private companion object {
        const val TAG = "AnthropicProvider"
        const val ENDPOINT = "https://api.anthropic.com/v1/messages"
        const val ANTHROPIC_VERSION = "2023-06-01"
        const val MAX_TOKENS = 16000
        const val BASE_BACKOFF_MS = 800L
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
