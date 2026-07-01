package com.doodle.core.common

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Minimal 2D vector used by the geometry/gesture layers (no Android deps). */
data class Vec2(val x: Float, val y: Float) {
    operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
    operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
    operator fun times(s: Float) = Vec2(x * s, y * s)

    fun distanceTo(o: Vec2): Float = hypot(x - o.x, y - o.y)
    fun length(): Float = hypot(x, y)
}

object Geometry {

    /** Linear interpolation between [a] and [b] at parameter [t] in [0, 1]. */
    fun lerp(a: Vec2, b: Vec2, t: Float): Vec2 =
        Vec2(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    /**
     * Evaluate a cubic Bézier defined by [p0], [c1], [c2], [p3] at [t] in [0, 1].
     */
    fun cubicBezier(p0: Vec2, c1: Vec2, c2: Vec2, p3: Vec2, t: Float): Vec2 {
        val u = 1f - t
        val tt = t * t
        val uu = u * u
        val uuu = uu * u
        val ttt = tt * t
        var p = p0 * uuu
        p += c1 * (3f * uu * t)
        p += c2 * (3f * u * tt)
        p += p3 * ttt
        return p
    }

    /**
     * Compute the two cubic Bézier control points for the segment [p1] -> [p2]
     * using the Catmull-Rom spline through [p0], [p1], [p2], [p3]. This yields a
     * smooth curve through the original polyline points — the basis for
     * hand-drawn-looking strokes.
     *
     * @param tension 0 = uniform Catmull-Rom (default), higher = tighter.
     */
    fun catmullRomControlPoints(
        p0: Vec2,
        p1: Vec2,
        p2: Vec2,
        p3: Vec2,
        tension: Float = 0f,
    ): Pair<Vec2, Vec2> {
        val f = (1f - tension) / 6f
        val c1 = Vec2(p1.x + (p2.x - p0.x) * f, p1.y + (p2.y - p0.y) * f)
        val c2 = Vec2(p2.x - (p3.x - p1.x) * f, p2.y - (p3.y - p1.y) * f)
        return c1 to c2
    }

    /** Rotate [p] clockwise by [degrees] about [pivot]. */
    fun rotate(p: Vec2, pivot: Vec2, degrees: Float): Vec2 {
        val rad = Math.toRadians(degrees.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        val dx = p.x - pivot.x
        val dy = p.y - pivot.y
        return Vec2(
            pivot.x + dx * c - dy * s,
            pivot.y + dx * s + dy * c,
        )
    }

    /** Centroid (mean) of a non-empty list of points; (0,0) for empty input. */
    fun centroid(points: List<Vec2>): Vec2 {
        if (points.isEmpty()) return Vec2(0f, 0f)
        var sx = 0f
        var sy = 0f
        for (p in points) { sx += p.x; sy += p.y }
        return Vec2(sx / points.size, sy / points.size)
    }

    /** Total length of a polyline. */
    fun pathLength(points: List<Vec2>): Float {
        if (points.size < 2) return 0f
        var len = 0f
        for (i in 1 until points.size) len += points[i - 1].distanceTo(points[i])
        return len
    }
}
