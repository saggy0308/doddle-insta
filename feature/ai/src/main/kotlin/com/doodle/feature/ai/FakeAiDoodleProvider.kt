package com.doodle.feature.ai

import com.doodle.core.common.DoodleResult
import com.doodle.core.model.AiProviderType
import com.doodle.core.model.DoodlePlan
import com.doodle.core.model.GenerationRequest
import com.doodle.core.model.Stroke
import com.doodle.core.model.StrokePoint
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Deterministic, offline provider. Returns one of a few procedural doodles
 * chosen from the prompt + seed, so the full trigger→preview→draw pipeline can
 * be exercised without a network or API key (dev, CI, demos). Also used by unit
 * tests as a stable fixture.
 */
class FakeAiDoodleProvider(
    private val artificialDelayMs: Long = 250L,
) : AiDoodleProvider {

    override val type: AiProviderType = AiProviderType.FAKE

    override suspend fun generate(request: GenerationRequest): DoodleResult<DoodlePlan> {
        if (artificialDelayMs > 0) delay(artificialDelayMs)
        val choice = (request.prompt + (request.seed ?: 0)).hashCode().mod(SHAPES)
        val strokes = when (choice) {
            0 -> star()
            1 -> heart()
            2 -> spiral()
            else -> smiley()
        }
        return DoodleResult.success(DoodlePlan(canvasAspect = request.canvasAspect, strokes = strokes))
    }

    private fun circle(cx: Float, cy: Float, r: Float, steps: Int = 32, width: Float = 0.012f): Stroke {
        val pts = ArrayList<StrokePoint>(steps + 1)
        for (i in 0..steps) {
            val a = 2 * PI * i / steps
            pts += StrokePoint((cx + r * cos(a)).toFloat(), (cy + r * sin(a)).toFloat())
        }
        return Stroke(points = pts, width = width)
    }

    private fun smiley(): List<Stroke> {
        val face = circle(0.5f, 0.5f, 0.4f)
        val leftEye = circle(0.37f, 0.4f, 0.04f, steps = 12)
        val rightEye = circle(0.63f, 0.4f, 0.04f, steps = 12)
        val smile = ArrayList<StrokePoint>()
        for (i in 0..20) {
            val t = i / 20f
            val a = PI * (0.15 + 0.7 * t) // lower arc
            smile += StrokePoint((0.5 + 0.22 * cos(a)).toFloat(), (0.55 + 0.22 * sin(a)).toFloat())
        }
        return listOf(face, leftEye, rightEye, Stroke(points = smile, width = 0.012f))
    }

    private fun star(points: Int = 5): List<Stroke> {
        val outer = 0.42f
        val inner = 0.17f
        val pts = ArrayList<StrokePoint>()
        val total = points * 2
        for (i in 0..total) {
            val r = if (i % 2 == 0) outer else inner
            val a = -PI / 2 + PI * i / points
            pts += StrokePoint((0.5 + r * cos(a)).toFloat(), (0.5 + r * sin(a)).toFloat())
        }
        return listOf(Stroke(points = pts, width = 0.014f))
    }

    private fun heart(): List<Stroke> {
        val pts = ArrayList<StrokePoint>()
        val steps = 60
        for (i in 0..steps) {
            val t = 2 * PI * i / steps
            val x = 16 * sin(t) * sin(t) * sin(t)
            val y = 13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t)
            pts += StrokePoint((0.5 + x / 40.0).toFloat(), (0.5 - y / 40.0).toFloat())
        }
        return listOf(Stroke(points = pts, width = 0.014f))
    }

    private fun spiral(): List<Stroke> {
        val pts = ArrayList<StrokePoint>()
        val steps = 120
        for (i in 0..steps) {
            val t = i / steps.toDouble()
            val a = t * 4 * 2 * PI
            val r = 0.05 + 0.35 * t
            pts += StrokePoint((0.5 + r * cos(a)).toFloat(), (0.5 + r * sin(a)).toFloat())
        }
        return listOf(Stroke(points = pts, width = 0.012f))
    }

    private companion object {
        const val SHAPES = 4
    }
}
