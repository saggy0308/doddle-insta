package com.doodle.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeometryTest {

    @Test
    fun `lerp midpoint`() {
        val mid = Geometry.lerp(Vec2(0f, 0f), Vec2(10f, 20f), 0.5f)
        assertEquals(5f, mid.x, 1e-4f)
        assertEquals(10f, mid.y, 1e-4f)
    }

    @Test
    fun `centroid of square is center`() {
        val c = Geometry.centroid(
            listOf(Vec2(0f, 0f), Vec2(2f, 0f), Vec2(2f, 2f), Vec2(0f, 2f)),
        )
        assertEquals(1f, c.x, 1e-4f)
        assertEquals(1f, c.y, 1e-4f)
    }

    @Test
    fun `rotate 90 degrees about origin`() {
        val r = Geometry.rotate(Vec2(1f, 0f), Vec2(0f, 0f), 90f)
        assertEquals(0f, r.x, 1e-3f)
        assertEquals(1f, r.y, 1e-3f)
    }

    @Test
    fun `cubic bezier endpoints`() {
        val p0 = Vec2(0f, 0f)
        val p3 = Vec2(10f, 10f)
        val start = Geometry.cubicBezier(p0, Vec2(3f, 0f), Vec2(7f, 10f), p3, 0f)
        val end = Geometry.cubicBezier(p0, Vec2(3f, 0f), Vec2(7f, 10f), p3, 1f)
        assertEquals(0f, start.x, 1e-3f)
        assertEquals(10f, end.x, 1e-3f)
    }

    @Test
    fun `path length of unit segments`() {
        val len = Geometry.pathLength(listOf(Vec2(0f, 0f), Vec2(3f, 0f), Vec2(3f, 4f)))
        assertEquals(7f, len, 1e-3f) // 3 + 4
    }

    @Test
    fun `seeded random is deterministic`() {
        val a = SeededRandom(123L)
        val b = SeededRandom(123L)
        repeat(5) { assertEquals(a.nextFloat(), b.nextFloat(), 0f) }
    }

    @Test
    fun `jitter magnitude is bounded on average`() {
        val rng = SeededRandom(7L)
        val samples = (0 until 1000).map { rng.jitter(2f) }
        val mean = samples.average()
        assertTrue("mean near 0 but was $mean", kotlin.math.abs(mean) < 0.5)
    }
}
