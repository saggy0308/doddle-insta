package com.doodle.feature.gesture

import com.doodle.core.common.Geometry
import com.doodle.core.common.Vec2
import com.doodle.core.model.DoodlePlan
import com.doodle.core.model.DoodleTransform
import com.doodle.core.model.RectPx

/**
 * Pure mapping from a normalized [DoodlePlan] + user [DoodleTransform] onto
 * absolute screen-pixel strokes within a target [RectPx]. No Android
 * dependencies, so it is fully unit-testable.
 */
object DoodleLayout {

    /** Fraction of the target region the doodle fills at scale = 1. */
    private const val FILL_FRACTION = 0.9f

    fun map(
        plan: DoodlePlan,
        transform: DoodleTransform,
        region: RectPx,
    ): List<List<Vec2>> {
        if (!plan.isDrawable || !region.isValid()) return emptyList()

        val aspect = if (plan.canvasAspect <= 0f) 1f else plan.canvasAspect

        // "Contain" a box of the plan's aspect ratio inside the region.
        var boxW = region.width * FILL_FRACTION
        var boxH = boxW / aspect
        if (boxH > region.height * FILL_FRACTION) {
            boxH = region.height * FILL_FRACTION
            boxW = boxH * aspect
        }
        val boxLeft = region.left + (region.width - boxW) / 2f
        val boxTop = region.top + (region.height - boxH) / 2f

        // Normalized -> box-space pixels.
        val base: List<List<Vec2>> = plan.strokes.map { stroke ->
            stroke.points.map { p -> Vec2(boxLeft + p.x * boxW, boxTop + p.y * boxH) }
        }

        // Transform about the doodle centroid, then offset by a fraction of the region.
        val centroid = Geometry.centroid(base.flatten())
        val offset = Vec2(
            transform.offsetXFraction * region.width,
            transform.offsetYFraction * region.height,
        )

        return base.map { strokePoints ->
            strokePoints.map { p ->
                val scaled = centroid + (p - centroid) * transform.scale
                val rotated = Geometry.rotate(scaled, centroid, transform.rotationDegrees)
                rotated + offset
            }
        }
    }
}
