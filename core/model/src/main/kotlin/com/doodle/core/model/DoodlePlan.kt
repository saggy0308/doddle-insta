package com.doodle.core.model

import kotlinx.serialization.Serializable

/**
 * A resolution-independent, vector description of a doodle produced by an
 * [com.doodle.core.model] AI provider.
 *
 * All coordinates are **normalized to the range [0, 1]** relative to a virtual
 * canvas whose aspect ratio is [canvasAspect] (width / height). The app maps
 * these coordinates onto the on-screen target region at draw time, so the same
 * plan works on any screen size. This is the "structured drawing commands"
 * representation — never a bitmap.
 */
@Serializable
data class DoodlePlan(
    val canvasAspect: Float = 1f,
    val strokes: List<Stroke> = emptyList(),
) {
    /** True when there is nothing meaningful to draw. */
    val isDrawable: Boolean
        get() = strokes.any { it.points.size >= 2 }

    val strokeCount: Int get() = strokes.size

    val totalPoints: Int get() = strokes.sumOf { it.points.size }
}

/**
 * A single continuous pen stroke, expressed as an ordered polyline of
 * [points]. The gesture engine smooths this polyline into a Bézier path before
 * replay, so the AI only needs to emit sampled points.
 *
 * @param width normalized stroke thickness as a fraction of the smaller canvas
 *   dimension (e.g. 0.01 ≈ 1% of the canvas height for a portrait canvas).
 */
@Serializable
data class Stroke(
    val points: List<StrokePoint> = emptyList(),
    val width: Float = DEFAULT_WIDTH,
) {
    companion object {
        const val DEFAULT_WIDTH = 0.012f
    }
}

/** A point in normalized [0, 1] canvas space. */
@Serializable
data class StrokePoint(
    val x: Float,
    val y: Float,
)
