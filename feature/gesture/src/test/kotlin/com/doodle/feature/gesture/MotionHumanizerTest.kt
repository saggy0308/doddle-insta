package com.doodle.feature.gesture

import com.doodle.core.common.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionHumanizerTest {

    private val humanizer = MotionHumanizer()

    private fun line(): List<Vec2> =
        (0..100 step 5).map { Vec2(it.toFloat(), 0f) } // 0..100 px horizontal line

    @Test
    fun `is deterministic for the same seed`() {
        val config = GestureConfig(seed = 99L)
        val a = humanizer.humanize(listOf(line()), config)
        val b = humanizer.humanize(listOf(line()), config)

        assertEquals(a.size, b.size)
        val sa = a.first()
        val sb = b.first()
        assertEquals(sa.size, sb.size)
        sa.indices.forEach { i ->
            assertEquals(sa[i].durationMs, sb[i].durationMs)
            assertEquals(sa[i].points.size, sb[i].points.size)
            sa[i].points.indices.forEach { j ->
                assertEquals(sa[i].points[j].x, sb[i].points[j].x, 0f)
                assertEquals(sa[i].points[j].y, sb[i].points[j].y, 0f)
            }
        }
    }

    @Test
    fun `segments are contiguous within a stroke`() {
        val segments = humanizer.humanize(listOf(line()), GestureConfig(seed = 1L)).first()
        for (i in 0 until segments.size - 1) {
            val endOfThis = segments[i].points.last()
            val startOfNext = segments[i + 1].points.first()
            assertEquals(endOfThis.x, startOfNext.x, 0f)
            assertEquals(endOfThis.y, startOfNext.y, 0f)
        }
    }

    @Test
    fun `total duration respects configured bounds`() {
        val config = GestureConfig(seed = 3L, minStrokeMs = 100, maxStrokeMs = 5000)
        val segments = humanizer.humanize(listOf(line()), config).first()
        val total = segments.sumOf { it.durationMs }
        assertTrue("total=$total", total in config.minStrokeMs..config.maxStrokeMs)
        assertTrue(segments.all { it.durationMs >= 1L })
    }

    @Test
    fun `strokes with fewer than two points are dropped`() {
        val result = humanizer.humanize(listOf(listOf(Vec2(1f, 1f))), GestureConfig())
        assertTrue(result.isEmpty())
    }
}
