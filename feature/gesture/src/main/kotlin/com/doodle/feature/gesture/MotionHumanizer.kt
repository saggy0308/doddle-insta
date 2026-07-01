package com.doodle.feature.gesture

import com.doodle.core.common.Geometry
import com.doodle.core.common.SeededRandom
import com.doodle.core.common.Vec2
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Turns geometric screen-space strokes into timed, slightly-imperfect segments
 * that read as hand-drawn rather than robotic:
 *  - resamples to even spacing so timing is well-behaved,
 *  - adds small Gaussian positional jitter (wobble),
 *  - splits each stroke into segments and gives them ease-in/ease-out plus a
 *    little per-segment speed variation.
 *
 * Deterministic for a given [GestureConfig.seed] — the wobble is reproducible in
 * tests while looking organic at runtime.
 */
class MotionHumanizer {

    fun humanize(strokesScreen: List<List<Vec2>>, config: GestureConfig): List<List<SegmentSpec>> {
        val rng = SeededRandom(config.seed)
        return strokesScreen.mapNotNull { stroke -> humanizeStroke(stroke, config, rng) }
    }

    private fun humanizeStroke(
        stroke: List<Vec2>,
        config: GestureConfig,
        rng: SeededRandom,
    ): List<SegmentSpec>? {
        if (stroke.size < 2) return null

        val resampled = resample(stroke, config.resampleSpacingPx)
        val jittered = applyJitter(resampled, config.jitterStdDevPx, rng)
        if (jittered.size < 2) return null

        val totalLength = Geometry.pathLength(jittered)
        val totalDuration = ((totalLength / config.effectiveSpeed) * 1000f)
            .roundToLong()
            .coerceIn(config.minStrokeMs, config.maxStrokeMs)

        val segments = splitIntoSegments(jittered, config.segmentPointCount)
        return assignDurations(segments, totalDuration, config, rng)
    }

    /** Even-spacing resample of a polyline (keeps first and last points). */
    private fun resample(points: List<Vec2>, spacing: Float): List<Vec2> {
        if (points.size < 2 || spacing <= 0f) return points
        val out = ArrayList<Vec2>()
        out += points.first()
        var carry = 0f
        for (i in 1 until points.size) {
            var a = points[i - 1]
            val b = points[i]
            var segLen = a.distanceTo(b)
            while (carry + segLen >= spacing) {
                val remain = spacing - carry
                val t = if (segLen == 0f) 0f else remain / segLen
                val p = Geometry.lerp(a, b, t)
                out += p
                a = p
                segLen = a.distanceTo(b)
                carry = 0f
            }
            carry += segLen
        }
        if (out.last().distanceTo(points.last()) > 0.01f) out += points.last()
        return out
    }

    private fun applyJitter(points: List<Vec2>, stdDev: Float, rng: SeededRandom): List<Vec2> {
        if (stdDev <= 0f) return points
        val last = points.lastIndex
        return points.mapIndexed { i, p ->
            // Keep the exact endpoints stable so strokes connect cleanly.
            if (i == 0 || i == last) p
            else Vec2(p.x + rng.jitter(stdDev), p.y + rng.jitter(stdDev))
        }
    }

    /** Split into contiguous segments that overlap by one point (shared boundary). */
    private fun splitIntoSegments(points: List<Vec2>, segmentPointCount: Int): List<List<Vec2>> {
        val step = max(1, segmentPointCount - 1)
        val segments = ArrayList<List<Vec2>>()
        var start = 0
        while (start < points.lastIndex) {
            val end = minOf(start + step, points.lastIndex)
            segments += points.subList(start, end + 1)
            start = end
        }
        return segments
    }

    /**
     * Distribute [totalDuration] across [segments] weighted by length and an
     * ease profile (ends slower), plus mild per-segment jitter.
     */
    private fun assignDurations(
        segments: List<List<Vec2>>,
        totalDuration: Long,
        config: GestureConfig,
        rng: SeededRandom,
    ): List<SegmentSpec> {
        if (segments.isEmpty()) return emptyList()
        if (segments.size == 1) {
            return listOf(SegmentSpec(segments[0], totalDuration.coerceAtLeast(config.minStrokeMs)))
        }

        val weights = DoubleArray(segments.size)
        var sum = 0.0
        for (i in segments.indices) {
            val length = Geometry.pathLength(segments[i]).toDouble().coerceAtLeast(0.001)
            val u = i.toDouble() / (segments.size - 1)          // 0..1 position
            val ease = 1.0 + 0.6 * (1.0 - sin(PI * u))          // slower at both ends
            val noise = 1.0 + rng.range(-0.12f, 0.12f)          // subtle speed variation
            val w = length * ease * noise
            weights[i] = w
            sum += w
        }

        var allocated = 0L
        return segments.mapIndexed { i, seg ->
            val duration = if (i == segments.lastIndex) {
                (totalDuration - allocated).coerceAtLeast(1L)
            } else {
                val d = (totalDuration * (weights[i] / sum)).roundToLong().coerceAtLeast(1L)
                allocated += d
                d
            }
            SegmentSpec(seg, duration)
        }
    }
}
