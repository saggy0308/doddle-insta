package com.doodle.feature.ai

import com.doodle.core.common.DoodleResult
import com.doodle.core.model.AiProviderType
import com.doodle.core.model.DoodlePlan
import com.doodle.core.model.GenerationRequest
import kotlinx.serialization.json.Json

/** Shared JSON configured to tolerate extra fields from the model / API. */
val DoodleJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    encodeDefaults = true
}

/**
 * Interchangeable AI backend that turns a [GenerationRequest] into a vector
 * [DoodlePlan]. Implementations must not throw — map every failure to a
 * [DoodleResult.Failure] with a structured error.
 */
interface AiDoodleProvider {
    val type: AiProviderType
    suspend fun generate(request: GenerationRequest): DoodleResult<DoodlePlan>
}

/**
 * Runtime selection + caching policy for a generation call, supplied by the app
 * layer from persisted settings. Kept here (not in :core:datastore) so
 * :feature:ai has no dependency on storage.
 *
 * @param modelLabel a stable identifier of the selected model, mixed into the
 *   cache key so switching models never returns a stale doodle.
 */
data class AiRuntimeConfig(
    val providerType: AiProviderType,
    val modelLabel: String,
    val cacheEnabled: Boolean,
    val cacheTtlMillis: Long = DEFAULT_TTL_MILLIS,
) {
    companion object {
        const val DEFAULT_TTL_MILLIS = 7L * 24 * 60 * 60 * 1000 // 7 days
    }
}
