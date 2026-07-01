package com.doodle.core.model

/**
 * Everything an [com.doodle.core.model] AI provider needs to produce a
 * [DoodlePlan]. Constructed by the AI repository from the user's prompt / image
 * plus the [ScreenAnalysis]. Contains only the minimal context necessary — no
 * raw screenshot.
 *
 * @param referenceImageBase64 optional base64 (no data-uri prefix) of a
 *   user-supplied reference image to convert into a doodle.
 * @param referenceImageMediaType e.g. "image/png" or "image/jpeg". Required
 *   when [referenceImageBase64] is set.
 * @param seed varies successive regenerations so the user gets different results.
 */
data class GenerationRequest(
    val prompt: String,
    val canvasWidthPx: Int,
    val canvasHeightPx: Int,
    val targetRegion: RectPx?,
    val lastMessageText: String? = null,
    val referenceImageBase64: String? = null,
    val referenceImageMediaType: String? = null,
    val seed: Int? = null,
) {
    val canvasAspect: Float
        get() = if (canvasHeightPx == 0) 1f else canvasWidthPx.toFloat() / canvasHeightPx

    val hasReferenceImage: Boolean
        get() = !referenceImageBase64.isNullOrBlank()

    /**
     * Stable identity used as a cache key (excludes [seed] deliberately? No —
     * seed is part of the identity so different regenerations don't collide).
     * The reference image is represented by its length + a cheap hash to avoid
     * hashing megabytes on the main path.
     */
    fun cacheSignature(providerId: String, model: String): String = buildString {
        append(providerId).append('|')
        append(model).append('|')
        append(prompt.trim()).append('|')
        append(canvasAspect).append('|')
        append(targetRegion?.let { "${it.width}x${it.height}" } ?: "full").append('|')
        append(seed ?: 0).append('|')
        append(referenceImageBase64?.let { "img:${it.length}:${it.hashCode()}" } ?: "noimg")
    }
}
