package com.doodle.feature.ai

import com.doodle.core.common.DoodleResult
import com.doodle.core.database.DoodleCacheDao
import com.doodle.core.database.DoodleCacheEntry
import com.doodle.core.model.AiProviderType
import com.doodle.core.model.DoodlePlan
import com.doodle.core.model.GenerationRequest
import com.doodle.core.model.Stroke
import com.doodle.core.model.StrokePoint
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiDoodleRepositoryTest {

    private val samplePlan = DoodlePlan(
        canvasAspect = 1f,
        strokes = listOf(Stroke(points = listOf(StrokePoint(0f, 0f), StrokePoint(1f, 1f)))),
    )

    private class CountingProvider(private val plan: DoodlePlan) : AiDoodleProvider {
        override val type = AiProviderType.FAKE
        var calls = 0
        override suspend fun generate(request: GenerationRequest): DoodleResult<DoodlePlan> {
            calls++
            return DoodleResult.success(plan)
        }
    }

    private fun request() = GenerationRequest(
        prompt = "smiley",
        canvasWidthPx = 1000,
        canvasHeightPx = 1000,
        targetRegion = null,
    )

    private val config = AiRuntimeConfig(
        providerType = AiProviderType.FAKE,
        modelLabel = "fake",
        cacheEnabled = true,
    )

    @Test
    fun `miss calls provider and stores result`() = runTest {
        val dao = mockk<DoodleCacheDao>(relaxed = true)
        coEvery { dao.get(any()) } returns null
        val provider = CountingProvider(samplePlan)
        val repo = AiDoodleRepository(mapOf(AiProviderType.FAKE to provider), dao, DoodleJson)

        val result = repo.generate(request(), config)

        assertTrue(result is DoodleResult.Success)
        assertEquals(1, provider.calls)
        coVerify(exactly = 1) { dao.put(any()) }
    }

    @Test
    fun `hit returns cached plan without calling provider`() = runTest {
        val dao = mockk<DoodleCacheDao>(relaxed = true)
        val signature = request().cacheSignature(AiProviderType.FAKE.name, "fake")
        coEvery { dao.get(signature) } returns
            DoodleCacheEntry(signature, DoodleJson.encodeToString(samplePlan), 0L)
        val provider = CountingProvider(samplePlan)
        val repo = AiDoodleRepository(mapOf(AiProviderType.FAKE to provider), dao, DoodleJson)

        val result = repo.generate(request(), config)

        assertTrue(result is DoodleResult.Success)
        assertEquals(0, provider.calls)
        coVerify(exactly = 0) { dao.put(any()) }
    }

    @Test
    fun `cache disabled skips reads and writes`() = runTest {
        val dao = mockk<DoodleCacheDao>(relaxed = true)
        val provider = CountingProvider(samplePlan)
        val repo = AiDoodleRepository(mapOf(AiProviderType.FAKE to provider), dao, DoodleJson)

        val result = repo.generate(request(), config.copy(cacheEnabled = false))

        assertTrue(result is DoodleResult.Success)
        assertEquals(1, provider.calls)
        coVerify(exactly = 0) { dao.get(any()) }
        coVerify(exactly = 0) { dao.put(any()) }
    }
}
