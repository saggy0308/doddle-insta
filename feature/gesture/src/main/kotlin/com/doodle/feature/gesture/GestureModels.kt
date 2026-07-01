package com.doodle.feature.gesture

import android.graphics.Path
import com.doodle.core.common.Vec2

/**
 * A contiguous slice of a single pen stroke, drawn over [durationMs]. Splitting
 * a stroke into segments with independent durations is what lets the finger vary
 * speed within one continuous line (via `StrokeDescription.continueStroke`).
 * Consecutive segments share their boundary point so the line stays continuous.
 */
data class SegmentSpec(
    val points: List<Vec2>,
    val durationMs: Long,
)

/** Segment paired with its built Android [Path], ready for dispatch. */
data class GestureSegment(
    val path: Path,
    val durationMs: Long,
)

/** One continuous pen stroke = an ordered list of contiguous [GestureSegment]s. */
typealias HumanizedStroke = List<GestureSegment>

/**
 * Tuning parameters for how strokes are resampled, jittered, and timed. Seeded
 * so tests are deterministic; at runtime seed from the wall clock for organic
 * variation between runs.
 */
data class GestureConfig(
    val baseSpeedPxPerSec: Float = 900f,
    val speedMultiplier: Float = 1f,
    val minStrokeMs: Long = 180L,
    val maxStrokeMs: Long = 6000L,
    val resampleSpacingPx: Float = 7f,
    val jitterStdDevPx: Float = 1.4f,
    val segmentPointCount: Int = 6,
    val seed: Long = 42L,
) {
    val effectiveSpeed: Float get() = (baseSpeedPxPerSec * speedMultiplier).coerceAtLeast(80f)
}
