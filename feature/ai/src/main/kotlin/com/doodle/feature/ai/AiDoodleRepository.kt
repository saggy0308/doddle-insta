package com.doodle.feature.ai

import com.doodle.core.common.DoodleError
import com.doodle.core.common.DoodleResult
import com.doodle.core.common.Log
import com.doodle.core.database.DoodleCacheDao
import com.doodle.core.database.DoodleCacheEntry
import com.doodle.core.model.AiProviderType
import com.doodle.core.model.DoodlePlan
import com.doodle.core.model.GenerationRequest
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Selects the active [AiDoodleProvider] and adds a read-through cache so
 * identical requests avoid repeat network calls. This is the single entry point
 * the session layer uses for generation.
 */
class AiDoodleRepository(
    private val providers: Map<AiProviderType, AiDoodleProvider>,
    private val cacheDao: DoodleCacheDao,
    private val json: Json = DoodleJson,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {

    suspend fun generate(
        request: GenerationRequest,
        config: AiRuntimeConfig,
    ): DoodleResult<DoodlePlan> {
        val provider = providers[config.providerType]
            ?: return DoodleResult.failure(DoodleError.Unknown("Selected AI provider is unavailable."))

        val signature = request.cacheSignature(config.providerType.name, config.modelLabel)

        if (config.cacheEnabled) {
            readCache(signature)?.let { cached ->
                Log.d(TAG, "Cache hit for ${request.let { Log.redact(it.prompt) }}")
                return DoodleResult.success(cached)
            }
        }

        val result = provider.generate(request)
        if (result is DoodleResult.Success && config.cacheEnabled && result.value.isDrawable) {
            writeCache(signature, result.value, config.cacheTtlMillis)
        }
        return result
    }

    suspend fun clearCache() = cacheDao.clear()

    private suspend fun readCache(signature: String): DoodlePlan? {
        val entry = cacheDao.get(signature) ?: return null
        return runCatching { json.decodeFromString<DoodlePlan>(entry.planJson) }
            .getOrNull()
            ?.takeIf { it.isDrawable }
    }

    private suspend fun writeCache(signature: String, plan: DoodlePlan, ttlMillis: Long) {
        runCatching {
            val now = clock()
            cacheDao.put(DoodleCacheEntry(signature, json.encodeToString(plan), now))
            cacheDao.evictOlderThan(now - ttlMillis)
        }.onFailure { Log.w(TAG, "Cache write failed", it) }
    }

    private companion object {
        const val TAG = "AiDoodleRepository"
    }
}
