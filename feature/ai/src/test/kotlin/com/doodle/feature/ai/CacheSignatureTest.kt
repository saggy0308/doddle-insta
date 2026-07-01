package com.doodle.feature.ai

import com.doodle.core.model.GenerationRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CacheSignatureTest {

    private fun request(seed: Int? = null) = GenerationRequest(
        prompt = "a tiny dragon",
        canvasWidthPx = 1080,
        canvasHeightPx = 2400,
        targetRegion = null,
        seed = seed,
    )

    @Test
    fun `same request yields same signature`() {
        assertEquals(
            request().cacheSignature("ANTHROPIC", "claude-opus-4-8"),
            request().cacheSignature("ANTHROPIC", "claude-opus-4-8"),
        )
    }

    @Test
    fun `different seed yields different signature`() {
        assertNotEquals(
            request(seed = 1).cacheSignature("ANTHROPIC", "claude-opus-4-8"),
            request(seed = 2).cacheSignature("ANTHROPIC", "claude-opus-4-8"),
        )
    }

    @Test
    fun `different model yields different signature`() {
        assertNotEquals(
            request().cacheSignature("ANTHROPIC", "claude-opus-4-8"),
            request().cacheSignature("ANTHROPIC", "claude-haiku-4-5"),
        )
    }
}
