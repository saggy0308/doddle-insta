package com.doodle.feature.gesture

import android.graphics.Path
import com.doodle.core.common.Vec2

/**
 * Builds a smooth Android [Path] through a list of points using quadratic
 * smoothing between midpoints (the standard finger-painting smoothing trick).
 * Each path is a single continuous contour so it is valid for a gesture stroke.
 */
class GesturePathFactory {

    /** @return a non-empty path, or null if the input can't form a drawable segment. */
    fun toPath(points: List<Vec2>): Path? {
        if (points.size < 2) return null
        val path = Path()
        path.moveTo(points[0].x, points[0].y)

        if (points.size == 2) {
            path.lineTo(points[1].x, points[1].y)
        } else {
            for (i in 1 until points.size - 1) {
                val midX = (points[i].x + points[i + 1].x) / 2f
                val midY = (points[i].y + points[i + 1].y) / 2f
                path.quadTo(points[i].x, points[i].y, midX, midY)
            }
            path.lineTo(points.last().x, points.last().y)
        }

        return if (path.isEmpty) null else path
    }
}
