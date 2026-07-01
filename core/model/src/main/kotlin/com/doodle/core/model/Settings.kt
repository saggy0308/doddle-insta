package com.doodle.core.model

/** Which AI provider implementation to use for generation. */
enum class AiProviderType {
    /** Anthropic Claude via the Messages API (reference cloud implementation). */
    ANTHROPIC,

    /** Deterministic local stub — no network. Used for offline dev, tests, demos. */
    FAKE,
}

/** Anthropic model options exposed in settings. Values are exact API model IDs. */
enum class AnthropicModel(val id: String, val displayName: String) {
    OPUS_4_8("claude-opus-4-8", "Claude Opus 4.8 (most capable)"),
    HAIKU_4_5("claude-haiku-4-5", "Claude Haiku 4.5 (fast, cheap)"),
    ;

    companion object {
        val DEFAULT = OPUS_4_8

        fun fromId(id: String?): AnthropicModel = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/**
 * User-configurable app settings, persisted via DataStore. Excludes the API
 * key, which lives in encrypted storage.
 */
data class DoodleSettings(
    val providerType: AiProviderType = AiProviderType.ANTHROPIC,
    val anthropicModel: AnthropicModel = AnthropicModel.DEFAULT,
    val triggerWindowMs: Long = DEFAULT_TRIGGER_WINDOW_MS,
    val defaultSpeedMultiplier: Float = 1f,
    val defaultStrokeWidthMultiplier: Float = 1f,
    val cacheEnabled: Boolean = true,
) {
    companion object {
        const val DEFAULT_TRIGGER_WINDOW_MS = 1200L
        const val MIN_TRIGGER_WINDOW_MS = 600L
        const val MAX_TRIGGER_WINDOW_MS = 2500L
    }
}
