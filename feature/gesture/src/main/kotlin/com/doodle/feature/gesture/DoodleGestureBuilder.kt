package com.doodle.feature.gesture

import com.doodle.core.model.DoodlePlan
import com.doodle.core.model.DoodleTransform
import com.doodle.core.model.RectPx

/**
 * Top-level entry point for the gesture engine: maps a [DoodlePlan] into
 * screen-space, humanizes the motion, and builds dispatchable
 * [HumanizedStroke]s. The accessibility executor consumes the result.
 */
class DoodleGestureBuilder(
    private val humanizer: MotionHumanizer = MotionHumanizer(),
    private val pathFactory: GesturePathFactory = GesturePathFactory(),
) {

    fun build(
        plan: DoodlePlan,
        transform: DoodleTransform,
        region: RectPx,
        config: GestureConfig,
    ): List<HumanizedStroke> {
        val screenStrokes = DoodleLayout.map(plan, transform, region)
        val specs = humanizer.humanize(screenStrokes, config)
        return specs.mapNotNull { segments ->
            val built = segments.mapNotNull { spec ->
                pathFactory.toPath(spec.points)?.let { GestureSegment(it, spec.durationMs) }
            }
            built.ifEmpty { null }
        }
    }

    /** Rough total wall-clock time to draw everything, for progress estimation. */
    fun totalDurationMs(strokes: List<HumanizedStroke>, interStrokePauseMs: Long = 90L): Long {
        val drawing = strokes.sumOf { stroke -> stroke.sumOf { it.durationMs } }
        val pauses = (strokes.size - 1).coerceAtLeast(0) * interStrokePauseMs
        return drawing + pauses
    }
}
